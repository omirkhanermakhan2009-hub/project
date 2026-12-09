package kz.ums.exception;

import kz.ums.model.Conflict;
import kz.ums.util.I18n;

import java.util.List;

/**
 * Занятие нельзя поставить. Исключение с данными: внутри весь список конфликтов,
 * экран расписания выводит их текстом и подсвечивает мешающие ячейки.
 * Checked: место в расписании занято — ожидаемая ситуация, экран обязан её обработать.
 */
public class ScheduleConflictException extends UmsException {

    private final List<Conflict> conflicts;

    public ScheduleConflictException(List<Conflict> conflicts) {
        super(buildMessage(conflicts));
        this.conflicts = List.copyOf(conflicts); // копия только для чтения: снаружи список не изменить
    }

    public List<Conflict> getConflicts() {
        return conflicts;
    }

    private static String buildMessage(List<Conflict> conflicts) {
        StringBuilder sb = new StringBuilder(I18n.format("err.schedule.conflicts", String.valueOf(conflicts.size())));
        for (Conflict c : conflicts) {
            sb.append("\n— ").append(c.getMessage());
        }
        return sb.toString();
    }
}
