package kz.ums.exception;

/**
 * Запись нельзя удалить: на неё ссылаются другие (у группы есть студенты, по курсу стоят оценки).
 * Checked: экран обязан сказать пользователю, почему удаление не прошло.
 */
public class EntityInUseException extends UmsException {

    private final int references;

    public EntityInUseException(String what, int references) {
        super(what + " нельзя удалить: на него ссылаются ещё " + references + " записей");
        this.references = references;
    }

    /** Сколько записей мешает удалению. */
    public int getReferences() {
        return references;
    }
}
