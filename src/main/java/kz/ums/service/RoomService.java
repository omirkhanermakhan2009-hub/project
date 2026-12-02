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
}
