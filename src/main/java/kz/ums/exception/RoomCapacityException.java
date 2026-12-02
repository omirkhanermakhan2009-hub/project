package kz.ums.exception;

import kz.ums.model.Conflict;

import java.util.List;

/**
 * Время свободно, но группа не помещается в аудиторию.
 * Наследник ScheduleConflictException: экран, который ловит общее исключение расписания,
 * обработает и это; а кто хочет — поймает именно его и предложит аудиторию побольше.
 */
public class RoomCapacityException extends ScheduleConflictException {

    private final int groupSize;
    private final int capacity;

    public RoomCapacityException(Conflict conflict, int groupSize, int capacity) {
        super(List.of(conflict));
        this.groupSize = groupSize;
        this.capacity = capacity;
    }

    public int getGroupSize() {
        return groupSize;
    }

    public int getCapacity() {
        return capacity;
    }
}
