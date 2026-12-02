package kz.ums.interfaces;

import kz.ums.model.Room;
import kz.ums.model.TimeSlot;
import kz.ums.model.WeekParity;

/**
 * То, что можно поставить в сетку расписания: занимает слот, аудиторию, преподавателя и группу
 * в определённые недели. Проверка конфликтов (3Г) работает с этим интерфейсом, а не с классом Lesson.
 */
public interface Schedulable {

    TimeSlot getTimeSlot();

    Room getRoom();

    Long getTeacherId();

    Long getGroupId();

    WeekParity getWeekParity();

    /**
     * Встречаются ли два занятия во времени: тот же день и пара, и хотя бы одна общая неделя.
     * ALL пересекается с любой чётностью, ODD и EVEN — нет.
     * Семестр здесь не сравнивается: ConflictChecker сравнивает только занятия одного семестра.
     * default-метод: одна реализация для всех классов, которые реализуют интерфейс.
     */
    default boolean overlaps(Schedulable other) {
        return other != null
                && getTimeSlot().sameSlot(other.getTimeSlot())
                && getWeekParity().intersects(other.getWeekParity());
    }
}
