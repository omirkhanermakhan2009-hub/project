package kz.ums.service;

import kz.ums.database.DemoDataLoader;
import kz.ums.exception.AccessDeniedException;
import kz.ums.exception.AuthenticationException;
import kz.ums.exception.UmsException;
import kz.ums.model.Permission;
import kz.ums.model.Role;
import kz.ums.model.User;
import kz.ums.repository.RepositoryTestSupport;
import kz.ums.repository.UserRepository;
import kz.ums.util.PasswordHasher;
import kz.ums.util.Pbkdf2PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    /** Часы, которые тест может переводить вперёд. */
    static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-02T10:00:00Z");

        void advance(Duration d) { now = now.plus(d); }

        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private RepositoryTestSupport support;
    private PasswordHasher hasher;
    private TestClock clock;
    private AuthService auth;

    @BeforeEach
    void setUp() throws Exception {
        SessionContext.getInstance().clear();
        support = new RepositoryTestSupport();
        hasher = new Pbkdf2PasswordHasher();
        clock = new TestClock();
        new DemoDataLoader(support.db, hasher).load();
        auth = new AuthService(new UserRepository(support.db, hasher), hasher, clock);
    }

    @AfterEach
    void tearDown() throws Exception {
        SessionContext.getInstance().clear();
        support.close();
    }

    @Test
    void hashIsVerifiedAndSaltMakesHashesDifferent() {
        String a = hasher.hash("secret123");
        String b = hasher.hash("secret123");
        assertNotEquals(a, b);                       // соль случайная
        assertTrue(hasher.verify("secret123", a));
        assertFalse(hasher.verify("Secret123", a));
        assertFalse(hasher.verify("secret123", "broken-string"));
    }

    @Test
    void loginSucceedsAndStoresUserInSession() throws Exception {
        User user = auth.login("teacher1", "teacher12345");
        assertEquals(Role.TEACHER, user.getRole());
        assertEquals(Role.TEACHER, SessionContext.getInstance().getRole());
    }

    @Test
    void wrongPasswordAndUnknownLoginGiveSameMessage() {
        AuthenticationException wrong = assertThrows(AuthenticationException.class,
                () -> auth.login("admin", "bad-password"));
        AuthenticationException unknown = assertThrows(AuthenticationException.class,
                () -> auth.login("nobody", "bad-password"));
        assertEquals(wrong.getMessage(), unknown.getMessage());
        assertFalse(SessionContext.getInstance().isLoggedIn());
    }

    @Test
    void locksLoginAfterFiveFailuresForFiveMinutes() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThrows(AuthenticationException.class, () -> auth.login("admin", "bad"));
        }
        // даже правильный пароль не пускает, пока блокировка действует
        AuthenticationException locked = assertThrows(AuthenticationException.class,
                () -> auth.login("admin", "admin12345"));
        assertEquals(kz.ums.util.I18n.get(AuthService.LOCKED), locked.getMessage());

        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        assertEquals(Role.ADMIN, auth.login("admin", "admin12345").getRole());
    }

    @Test
    void successfulLoginResetsFailureCounter() throws Exception {
        for (int i = 0; i < 4; i++) {
            assertThrows(AuthenticationException.class, () -> auth.login("admin", "bad"));
        }
        auth.login("admin", "admin12345");
        assertThrows(AuthenticationException.class, () -> auth.login("admin", "bad"));   // это снова 1-я неудача
        auth.login("admin", "admin12345");   // блокировки нет
    }

    @Test
    void eachRoleHasItsOwnPermissions() {
        assertTrue(AccessPolicy.can(Role.ADMIN, Permission.MANAGE_USERS));
        assertTrue(AccessPolicy.can(Role.ADMIN, Permission.MANAGE_SCHEDULE));

        assertTrue(AccessPolicy.can(Role.TEACHER, Permission.EDIT_GRADES));
        assertFalse(AccessPolicy.can(Role.TEACHER, Permission.EDIT_STUDENTS));
        assertFalse(AccessPolicy.can(Role.TEACHER, Permission.MANAGE_USERS));

        assertTrue(AccessPolicy.can(Role.STUDENT, Permission.VIEW_OWN_GRADES));
        assertFalse(AccessPolicy.can(Role.STUDENT, Permission.EDIT_GRADES));
        assertFalse(AccessPolicy.can(Role.STUDENT, Permission.VIEW_STUDENTS));
    }

    @Test
    void requireThrowsWithoutLoginOrPermission() throws Exception {
        assertThrows(AccessDeniedException.class, () -> AccessPolicy.require(Permission.VIEW_SCHEDULE));

        auth.login("student1", "student12345");
        AccessPolicy.require(Permission.VIEW_OWN_GRADES);   // разрешено: исключения нет
        assertThrows(AccessDeniedException.class, () -> AccessPolicy.require(Permission.EDIT_GRADES));
    }

    @Test
    void onlyAdminCanRegisterUsersAndLoginMustBeFree() throws Exception {
        auth.login("teacher1", "teacher12345");
        assertThrows(AccessDeniedException.class,
                () -> auth.registerUser("new1", "password1", Role.STUDENT, null));

        auth.login("admin", "admin12345");
        User created = auth.registerUser("new1", "password1", Role.STUDENT, null);
        assertEquals(Role.STUDENT, created.getRole());
        assertThrows(UmsException.class, () -> auth.registerUser("new1", "password1", Role.STUDENT, null));
        assertThrows(UmsException.class, () -> auth.registerUser("new2", "short", Role.STUDENT, null));

        auth.logout();
        assertEquals(Role.STUDENT, auth.login("new1", "password1").getRole());
    }
}
