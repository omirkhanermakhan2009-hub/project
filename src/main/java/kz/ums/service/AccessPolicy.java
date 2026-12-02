package kz.ums.service;

import kz.ums.exception.AccessDeniedException;
import kz.ums.model.Permission;
import kz.ums.model.Role;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Таблица прав: какая роль что может. Правила в одном месте, а не разбросаны по if в экранах.
 * Работает с любой ролью одним кодом (полиморфизм по enum Role).
 */
public final class AccessPolicy {

    private static final Map<Role, Set<Permission>> PERMISSIONS = new EnumMap<>(Role.class);

    static {
        PERMISSIONS.put(Role.ADMIN, EnumSet.allOf(Permission.class));
        PERMISSIONS.put(Role.TEACHER, EnumSet.of(
                Permission.VIEW_STUDENTS,
                Permission.EDIT_GRADES,
                Permission.VIEW_SCHEDULE,
                Permission.VIEW_REPORTS));
        PERMISSIONS.put(Role.STUDENT, EnumSet.of(
                Permission.VIEW_OWN_GRADES,
                Permission.VIEW_SCHEDULE));
    }

    private AccessPolicy() {
    }

    public static Set<Permission> permissionsOf(Role role) {
        return Collections.unmodifiableSet(PERMISSIONS.get(role));
    }

    public static boolean can(Role role, Permission permission) {
        return role != null && PERMISSIONS.get(role).contains(permission);
    }

    /** Может ли текущий пользователь (для показа и скрытия кнопок). */
    public static boolean can(Permission permission) {
        return can(SessionContext.getInstance().getRole(), permission);
    }

    /** Проверка для сервисов: нет права — AccessDeniedException. Проверяет текущего пользователя. */
    public static void require(Permission permission) {
        if (!SessionContext.getInstance().isLoggedIn()) {
            throw new AccessDeniedException(kz.ums.util.I18n.get("err.access.login"));
        }
        require(SessionContext.getInstance().getRole(), permission);
    }

    public static void require(Role role, Permission permission) {
        if (!can(role, permission)) {
            throw new AccessDeniedException(kz.ums.util.I18n.format("err.access.denied", permission.name()));
        }
    }
}
