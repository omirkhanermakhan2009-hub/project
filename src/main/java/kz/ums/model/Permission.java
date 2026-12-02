package kz.ums.model;

/** Отдельные права. Какие права у какой роли — в service.AccessPolicy. */
public enum Permission {
    VIEW_STUDENTS,
    EDIT_STUDENTS,
    MANAGE_TEACHERS,
    EDIT_GRADES,
    VIEW_OWN_GRADES,
    VIEW_SCHEDULE,
    MANAGE_SCHEDULE,
    MANAGE_REFERENCE,   // курсы, группы, аудитории, семестры
    VIEW_REPORTS,
    MANAGE_USERS
}
