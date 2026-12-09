package kz.ums.service;

import kz.ums.exception.DuplicateCodeException;
import kz.ums.exception.EntityInUseException;
import kz.ums.model.Permission;
import kz.ums.model.Room;
import kz.ums.model.RoomType;
import kz.ums.repository.RoomRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Аудитории: CRUD и фильтр по типу и вместимости (пригодится расписанию). */
public class RoomService {

    /** По чему сортировать таблицу аудиторий. */
    public enum SortField { NUMBER, CAPACITY }

    private final RoomRepository repository;

    public RoomService(RoomRepository repository) {
        this.repository = repository;
    }

    public List<Room> findAll() {
        return repository.findAll();
    }

    public Optional<Room> findById(Long id) {
        return repository.findById(id);
    }

    public Room create(Room room) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (room.getId() != null) {
            throw new IllegalArgumentException("Аудитория уже сохранена, используйте update");
        }
        return repository.save(room);
    }

    public void update(Room room) throws DuplicateCodeException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        if (room.getId() == null) {
            throw new IllegalArgumentException("Аудитория ещё не сохранена, используйте create");
        }
        repository.update(room);
    }

    public void delete(Long id) throws EntityInUseException {
        AccessPolicy.require(Permission.MANAGE_REFERENCE);
        int references = repository.countReferences(id);
        if (references > 0) {
            throw new EntityInUseException("Аудитория", references);
        }
        repository.delete(id);
    }

    /**
     * Аудитории нужного типа, вмещающие не меньше minCapacity человек.
     * type == null — любой тип. Результат упорядочен по вместимости, чтобы первой шла
     * самая маленькая подходящая аудитория и большие оставались для потоков.
     */
    public List<Room> filter(RoomType type, int minCapacity) {
        List<Room> result = new ArrayList<>();
        for (Room r : repository.findAll()) {
            if ((type == null || r.getType() == type) && r.getCapacity() >= minCapacity) {
                result.add(r);
            }
        }
        result.sort(Comparator.comparingInt(Room::getCapacity).thenComparing(Room::toString));
        return result;
    }

    /**
     * Поиск для экрана: текст ищется в номере, корпусе и оборудовании (без учёта регистра),
     * плюс тот же фильтр по типу и вместимости, что и в filter().
     */
    public List<Room> search(String query, RoomType type, int minCapacity) {
        String q = query == null ? "" : query.trim().toLowerCase();
        List<Room> result = new ArrayList<>();
        for (Room r : filter(type, minCapacity)) {
            String text = (r.getBuilding() + "-" + r.getNumber() + " " + (r.getEquipment() == null ? "" : r.getEquipment())).toLowerCase();
            if (q.isEmpty() || text.contains(q)) {
                result.add(r);
            }
        }
        return result;
    }

    /** Сортировка для таблицы: по корпусу и номеру или по вместимости. Исходный список не меняется. */
    public static List<Room> sort(List<Room> rooms, SortField field, boolean ascending) {
        Comparator<Room> byNumber = Comparator.comparing(Room::getBuilding).thenComparing(Room::getNumber);
        Comparator<Room> order = field == SortField.CAPACITY
                ? Comparator.comparingInt(Room::getCapacity).thenComparing(byNumber)
                : byNumber;
        List<Room> sorted = new ArrayList<>(rooms);
        sorted.sort(ascending ? order : order.reversed());
        return sorted;
    }
}
