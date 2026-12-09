package kz.ums.service;

import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.interfaces.CourseProvider;
import kz.ums.model.Course;
import kz.ums.model.Permission;
import kz.ums.repository.CourseRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Бизнес-правила курсов. Реализует CourseProvider — через этот интерфейс курсы берёт модуль оценок лидера.
 * Читать курсы может любой, изменять — только тот, у кого есть право MANAGE_REFERENCE (ADMIN).
 */
public class CourseService implements CourseProvider {

    /** По какому полю сортировать список курсов. */
    public enum SortField { CODE, NAME_RU, NAME_KK, CREDITS }

    /** Сравнение названий по правилам русского алфавита (а не по кодам символов Unicode). */
    private static final Collator NAME_ORDER = Collator.getInstance(Locale.of("ru"));

    private final CourseRepository repository;

    public CourseService(CourseRepository repository) {
        this.repository = repository;
    }

    // ---------- чтение (CourseProvider) ----------

    @Override
    public List<Course> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<Course> findById(Long id) {
        return repository.findById(id);
    }

    public Optional<Course> findByCode(String code) {
        return repository.findByCode(code);
    }

    /**
     * Все курсы в виде Map «id → курс», загруженные одним запросом.
     * Нужен, когда в одной операции много раз ищем курс по id (отчёт, расписание):
     * вместо запроса к базе на каждую строку — один findAll. Это не глобальный кэш:
     * Map живёт, пока работает вызвавший метод, поэтому устаревших данных не будет.
     */
    public Map<Long, Course> mapById() {
        Map<Long, Course> result = new HashMap<>();
        for (Course c : repository.findAll()) {
            result.put(c.getId(), c);
        }
        return result;
    }

    // ---------- изменение ----------

    public Course create(Course course) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (course.getId() != null) {
            throw new IllegalArgumentException("Курс уже сохранён, используйте update");
        }
        return repository.save(course);
    }

    public void update(Course course) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (course.getId() == null) {
            throw new IllegalArgumentException("Курс ещё не сохранён, используйте create");
        }
        repository.update(course);
    }

    /** Удалить можно только курс, на который нет нагрузок и оценок. */
    public void delete(Long id) throws EntityInUseException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        int references = repository.countReferences(id);
        if (references > 0) {
            throw new EntityInUseException("course", references);
        }
        repository.delete(id);
    }

    // ---------- поиск и сортировка (требование 14) ----------

    /** Поиск по части кода или названия на любом из двух языков, без учёта регистра. Пустой запрос — все курсы. */
    public List<Course> search(String query) {
        List<Course> all = repository.findAll();
        if (query == null || query.isBlank()) {
            return all;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Course> result = new ArrayList<>();
        for (Course c : all) {
            if (c.getCode().toLowerCase(Locale.ROOT).contains(q)
                    || c.getNameKk().toLowerCase(Locale.ROOT).contains(q)
                    || c.getNameRu().toLowerCase(Locale.ROOT).contains(q)) {
                result.add(c);
            }
        }
        return result;
    }

    /** Возвращает новый отсортированный список; исходный не меняется. */
    public static List<Course> sort(List<Course> courses, SortField field, boolean ascending) {
        Comparator<Course> comparator = switch (field) {
            case CODE -> Comparator.comparing(Course::getCode);
            case NAME_RU -> Comparator.comparing(Course::getNameRu, NAME_ORDER);
            case NAME_KK -> Comparator.comparing(Course::getNameKk, NAME_ORDER);
            // при равных кредитах — по коду, чтобы порядок был всегда один и тот же
            case CREDITS -> Comparator.comparingInt(Course::getCredits).thenComparing(Course::getCode);
        };
        if (!ascending) {
            comparator = comparator.reversed();
        }
        List<Course> result = new ArrayList<>(courses);
        result.sort(comparator);
        return result;
    }

    // ---------- импорт из CSV ----------

    /** Читает CSV в UTF-8 (BOM от Excel убирается) и импортирует курсы. */
    public List<String> importFromCsv(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (!lines.isEmpty() && lines.get(0).startsWith("﻿")) {
            lines.set(0, lines.get(0).substring(1));
        }
        return importLines(lines);
    }

    /**
     * Строки вида: code;nameKk;nameRu;credits;lectureHours;practiceHours;labHours;department
     * (разделитель «;» — его ставит Excel в русской локали). Первая строка может быть заголовком.
     * Ошибочная строка не прерывает импорт: её ошибка попадает в список, остальные строки сохраняются.
     *
     * @return список ошибок вида «Строка 3: ...»; пустой — всё импортировано
     */
    public List<String> importLines(List<String> lines) {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        List<String> errors = new ArrayList<>();
        // Set кодов: уже есть в базе + уже встреченные в этом файле. add() вернёт false на повторе.
        Set<String> codes = new HashSet<>();
        for (Course c : repository.findAll()) {
            codes.add(c.getCode());
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineNumber = i + 1;
            if (line.isBlank() || (i == 0 && line.toLowerCase(Locale.ROOT).startsWith("code;"))) {
                continue;
            }
            String[] p = line.split(";", -1);
            if (p.length != 8) {
                errors.add("Строка " + lineNumber + ": ожидается 8 полей через «;», найдено " + p.length);
                continue;
            }
            try {
                Course course = new Course(p[0], p[1], p[2], Integer.parseInt(p[3].trim()),
                        Integer.parseInt(p[4].trim()), Integer.parseInt(p[5].trim()),
                        Integer.parseInt(p[6].trim()), p[7]);
                if (!codes.add(course.getCode())) {
                    errors.add("Строка " + lineNumber + ": курс " + course.getCode() + " уже есть");
                    continue;
                }
                repository.save(course);
            } catch (NumberFormatException e) {
                errors.add("Строка " + lineNumber + ": кредиты и часы должны быть числами");
            } catch (IllegalArgumentException | DuplicateCodeException e) {
                errors.add("Строка " + lineNumber + ": " + e.getMessage());
            }
        }
        return errors;
    }
}
