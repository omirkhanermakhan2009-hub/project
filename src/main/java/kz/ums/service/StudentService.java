package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.DuplicateIinException;
import kz.ums.exception.UmsException;
import kz.ums.exception.ValidationException;
import kz.ums.interfaces.GradeProvider;
import kz.ums.interfaces.StudentProvider;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.Student;
import kz.ums.model.StudentStatus;
import kz.ums.model.User;
import kz.ums.repository.StudentRepository;
import kz.ums.util.I18n;
import kz.ums.util.Validators;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Бизнес-правила для студентов. Экраны и другие модули работают с этим классом (или с интерфейсом
 * StudentProvider), а о таблицах и SQL не знают.
 */
public class StudentService implements StudentProvider {

    static final int MIN_AGE = 15;

    private static final Comparator<Student> BY_NAME = Comparator
            .comparing(Student::getLastName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Student::getFirstName, String.CASE_INSENSITIVE_ORDER);

    private final StudentRepository students;
    private final GradeProvider grades;

    public StudentService(StudentRepository students, GradeProvider grades) {
        this.students = students;
        this.grades = grades;
    }

    // ---------- изменение данных (право EDIT_STUDENTS: только ADMIN) ----------

    public Student create(Student student) throws UmsException {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        validate(student);
        if (student.getEnrolledOn() == null) {
            student.setEnrolledOn(LocalDate.now());
        }
        return students.save(student);   // повторный ИИН даст DuplicateIinException
    }

    public void update(Student student) throws UmsException {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        validate(student);
        students.update(student);
    }

    public void delete(Long id) {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        students.delete(id);
    }

    /** Меняет статус. Для отчисления причина обязательна. */
    public void changeStatus(Long studentId, StudentStatus status, String reason) throws UmsException {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        Student student = students.findById(studentId)
                .orElseThrow(() -> new ValidationException(I18n.get("err.student.notFound")));
        student.setStatus(status);
        student.setStatusReason(Validators.isBlank(reason) ? null : reason.trim());
        validate(student);
        students.update(student);
    }

    @Override
    public void assignToGroup(Long studentId, Long groupId) {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        if (students.findById(studentId).isEmpty()) {
            throw new IllegalArgumentException(I18n.format("err.student.notFoundId", String.valueOf(studentId)));
        }
        students.updateGroup(studentId, groupId);
    }

    // ---------- чтение (право VIEW_STUDENTS: ADMIN и TEACHER) ----------

    @Override
    public List<Student> findAll() {
        AccessPolicy.require(Permission.VIEW_STUDENTS);
        return attachAll(students.findAll());
    }

    /** Студент может открыть только свою запись (нужно, например, чтобы узнать свою группу для расписания). */
    @Override
    public Optional<Student> findById(Long id) {
        if (!AccessPolicy.can(Permission.VIEW_STUDENTS) && !isOwnRecord(id)) {
            throw new AccessDeniedException(I18n.format("err.access.denied", Permission.VIEW_STUDENTS.name()));
        }
        return students.findById(id).map(this::attach);
    }

    @Override
    public List<Student> findByGroup(Long groupId) {
        AccessPolicy.require(Permission.VIEW_STUDENTS);
        return attachAll(students.findByGroup(groupId));
    }

    // ---------- поиск и сортировка ----------

    /** Поиск по части ФИО или ИИН. Пустой запрос возвращает всех. */
    public List<Student> search(String query) {
        AccessPolicy.require(Permission.VIEW_STUDENTS);
        if (Validators.isBlank(query)) {
            return attachAll(students.findAll());
        }
        return attachAll(students.search(query));
    }

    /**
     * Возвращает новый отсортированный список (исходный не меняется).
     * Сортировка здесь, через Comparator, а не в SQL: так одно правило работает для любого списка
     * (результат поиска, группа), а для GPA в базе вообще нет такого столбца.
     */
    public List<Student> sortBy(List<Student> list, SortField field, boolean ascending) {
        Comparator<Student> comparator = switch (field) {
            case LAST_NAME -> BY_NAME;
            case IIN -> Comparator.comparing(Student::getIin);
            case GROUP -> Comparator
                    .comparing(Student::getGroupId, Comparator.nullsLast(Comparator.<Long>naturalOrder()))
                    .thenComparing(BY_NAME);
            case GPA -> {
                // GPA считает модуль оценок; запрашиваем один раз на студента, а не при каждом сравнении
                Map<Long, BigDecimal> gpaById = new HashMap<>();
                for (Student s : list) {
                    gpaById.put(s.getId(), grades.gpaOf(s.getId()));
                }
                yield Comparator.<Student, BigDecimal>comparing(s -> gpaById.get(s.getId())).thenComparing(BY_NAME);
            }
        };
        List<Student> sorted = new ArrayList<>(list);
        sorted.sort(ascending ? comparator : comparator.reversed());
        return sorted;
    }

    // ---------- импорт из CSV ----------

    /**
     * Загружает студентов из CSV (UTF-8, разделитель «;»).
     * Колонки: фамилия;имя;отчество;ИИН;дата рождения (2005-01-31);e-mail;телефон;id группы.
     * Обязательны первые четыре. Неверная строка не прерывает импорт: её ошибка попадает в результат.
     */
    public ImportResult importFromCsv(Path file) throws UmsException {
        AccessPolicy.require(Permission.EDIT_STUDENTS);
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UmsException(I18n.format("err.file.read", String.valueOf(file)), e);
        }

        // Set для быстрой проверки «этот ИИН уже есть»: и в базе, и выше в этом же файле
        Set<String> knownIins = new HashSet<>();
        for (Student existing : students.findAll()) {
            knownIins.add(existing.getIin());
        }

        List<String> errors = new ArrayList<>();
        int imported = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).replace("﻿", "").trim();
            if (line.isEmpty() || (i == 0 && isHeader(line))) {
                continue;
            }
            int lineNumber = i + 1;
            try {
                Student student = parseRow(line);
                if (knownIins.contains(student.getIin())) {
                    throw new DuplicateIinException(student.getIin());
                }
                create(student);
                knownIins.add(student.getIin());
                imported++;
            } catch (UmsException | IllegalArgumentException | DateTimeParseException e) {
                errors.add(I18n.format("err.csv.row", String.valueOf(lineNumber), e.getMessage()));
            }
        }
        return new ImportResult(imported, errors);
    }

    private static boolean isHeader(String line) {
        String lower = line.toLowerCase();
        return lower.contains("iin") || lower.contains("иин");
    }

    private static Student parseRow(String line) {
        String[] c = line.split(";", -1);
        if (c.length < 4) {
            throw new IllegalArgumentException(I18n.format("err.csv.columns", String.valueOf(c.length)));
        }
        Long groupId = c.length > 7 && !c[7].isBlank() ? Long.valueOf(c[7].trim()) : null;
        Student s = new Student(c[0], c[1], c[2], c[3].trim(), groupId);
        if (c.length > 4 && !c[4].isBlank()) {
            s.setBirthDate(LocalDate.parse(c[4].trim()));
        }
        if (c.length > 5) {
            s.setEmail(c[5]);
        }
        if (c.length > 6) {
            s.setPhone(c[6]);
        }
        return s;
    }

    // ---------- проверки ----------

    private void validate(Student s) throws ValidationException {
        if (s.getBirthDate() != null
                && Period.between(s.getBirthDate(), LocalDate.now()).getYears() < MIN_AGE) {
            throw new ValidationException(I18n.format("err.student.age", String.valueOf(MIN_AGE)));
        }
        if (s.getStatus() == StudentStatus.EXPELLED && Validators.isBlank(s.getStatusReason())) {
            throw new ValidationException(I18n.get("err.student.expelReason"));
        }
    }

    /** Подключает к студенту источник оценок, чтобы student.getGpa() и getGrades() работали (интерфейс Gradable). */
    private Student attach(Student student) {
        student.setGradeProvider(grades);
        return student;
    }

    private List<Student> attachAll(List<Student> list) {
        list.forEach(this::attach);
        return list;
    }

    private boolean isOwnRecord(Long studentId) {
        User user = SessionContext.getInstance().getCurrentUser();
        return user != null && user.getRole() == Role.STUDENT && studentId != null
                && studentId.equals(user.getPersonId());
    }
}
