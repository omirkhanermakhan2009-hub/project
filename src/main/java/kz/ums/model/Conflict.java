package kz.ums.model;

/**
 * Одна причина, по которой занятие нельзя поставить. ConflictChecker собирает их списком,
 * чтобы экран показал ВСЕ проблемы сразу, а не по одной за попытку.
 */
public final class Conflict {

    /** Вид конфликта. */
    public enum Type {
        ROOM_BUSY,        // аудитория занята
        TEACHER_BUSY,     // преподаватель занят
        GROUP_BUSY,       // у группы уже есть пара
        ROOM_UNSUITABLE,  // аудитория не подходит виду занятия
        ROOM_CAPACITY     // группа не помещается
    }

    private final Type type;
    private final String message;
    private final Lesson blocking; // занятие, которое мешает; null для проблем с аудиторией

    public Conflict(Type type, String message, Lesson blocking) {
        if (type == null || message == null || message.isBlank()) {
            throw new IllegalArgumentException("У конфликта должны быть вид и сообщение");
        }
        this.type = type;
        this.message = message;
        this.blocking = blocking;
    }

    public Type getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public Lesson getBlocking() {
        return blocking;
    }

    /** Конфликт по времени (кто-то уже занят), а не по аудитории. */
    public boolean isTimeConflict() {
        return type == Type.ROOM_BUSY || type == Type.TEACHER_BUSY || type == Type.GROUP_BUSY;
    }

    @Override
    public String toString() {
        return message;
    }
}
