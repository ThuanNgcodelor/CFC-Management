package com.booking.system.auth.service;

import com.booking.system.account.entity.User;
import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.account.service.AppAccessService;
import com.booking.system.auth.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final long NINETY_DAYS_MS = 7_776_000_000L;

    @Mock private UserRepository userRepository;
    @Mock private JwtUtils jwtUtils;
    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private OtpService otpService;
    @Mock private OtpMailService otpMailService;
    @Mock private UserAppPermissionRepository permissionRepository;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        // Real access rules over a mocked permission table, so login decisions are the production ones.
        AppAccessService access = new AppAccessService(
                permissionRepository, mock(PermissionAuditEventRepository.class), userRepository);
        authService = new AuthService(userRepository, jwtUtils, redisTemplate, passwordEncoder,
                otpService, otpMailService, access);
        ReflectionTestUtils.setField(authService, "refreshExpirationMs", NINETY_DAYS_MS);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = RoleEnum.class, names = {"ADMIN", "MANAGER", "HR_STAFF"})
    void loginStoresRefreshTokenForNinetyDaysInDeviceSpecificSession(RoleEnum role) {
        User user = activeUser();
        user.setRole(role);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", user.getPassword())).thenReturn(true);
        when(jwtUtils.generateAccessToken(user.getEmail(), user.getRole().name())).thenReturn("access-token");
        when(jwtUtils.generateRefreshToken(eq(user.getEmail()), anyString())).thenReturn("refresh-token");

        var response = authService.authenticate(user.getEmail(), "123456");

        assertThat(response.getRefreshToken()).isEqualTo("refresh-token");
        verify(valueOperations).set(
                org.mockito.ArgumentMatchers.argThat(key -> key.startsWith("refreshToken:" + user.getEmail() + ":")),
                eq("refresh-token"),
                eq(NINETY_DAYS_MS),
                eq(TimeUnit.MILLISECONDS));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = RoleEnum.class, names = {"ADMIN", "MANAGER", "HR_STAFF"})
    void refreshKeepsTheSameDeviceSessionWithoutInvalidatingOtherDevices(RoleEnum role) {
        User user = activeUser();
        user.setRole(role);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String oldToken = "old-refresh-token";
        String sessionId = "ios-device-session";
        String key = "refreshToken:" + user.getEmail() + ":" + sessionId;

        when(jwtUtils.validateJwtToken(oldToken)).thenReturn(true);
        when(jwtUtils.getEmailFromJwtToken(oldToken)).thenReturn(user.getEmail());
        when(jwtUtils.getSessionIdFromRefreshToken(oldToken)).thenReturn(sessionId);
        when(valueOperations.get(key)).thenReturn(oldToken);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(jwtUtils.generateAccessToken(user.getEmail(), user.getRole().name())).thenReturn("new-access-token");
        when(jwtUtils.generateRefreshToken(user.getEmail(), sessionId)).thenReturn("new-refresh-token");

        var response = authService.refreshToken(oldToken);

        assertThat(response.getRefreshToken()).isEqualTo("new-refresh-token");
        verify(valueOperations).set(key, "new-refresh-token", NINETY_DAYS_MS, TimeUnit.MILLISECONDS);
    }

    @Test
    void refreshMigratesLegacyTokenWithoutForcingExistingUserToLoginAgain() {
        User user = activeUser();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String oldToken = "legacy-refresh-token";
        String legacyKey = "refreshToken:" + user.getEmail();

        when(jwtUtils.validateJwtToken(oldToken)).thenReturn(true);
        when(jwtUtils.getEmailFromJwtToken(oldToken)).thenReturn(user.getEmail());
        when(jwtUtils.getSessionIdFromRefreshToken(oldToken)).thenReturn(null);
        when(valueOperations.get(legacyKey)).thenReturn(oldToken);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(jwtUtils.generateAccessToken(user.getEmail(), user.getRole().name())).thenReturn("new-access-token");
        when(jwtUtils.generateRefreshToken(eq(user.getEmail()), anyString())).thenReturn("new-refresh-token");

        authService.refreshToken(oldToken);

        verify(valueOperations).set(
                org.mockito.ArgumentMatchers.argThat(key -> key.startsWith(legacyKey + ":")),
                eq("new-refresh-token"),
                eq(NINETY_DAYS_MS),
                eq(TimeUnit.MILLISECONDS));
        verify(redisTemplate).delete(legacyKey);
    }

    @Test
    void employeeCannotLoginEvenWithCorrectPassword() {
        User user = activeUser();
        user.setRole(RoleEnum.EMPLOYEE);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", user.getPassword())).thenReturn(true);

        assertThatThrownBy(() -> authService.authenticate(user.getEmail(), "123456"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("chưa được cấp quyền sử dụng ứng dụng");
    }

    @Test
    void employeeCannotRefreshAnExistingSession() {
        User user = activeUser();
        user.setRole(RoleEnum.EMPLOYEE);
        String refreshToken = "employee-refresh-token";
        String sessionId = "old-employee-session";
        String key = "refreshToken:" + user.getEmail() + ":" + sessionId;
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(jwtUtils.validateJwtToken(refreshToken)).thenReturn(true);
        when(jwtUtils.getEmailFromJwtToken(refreshToken)).thenReturn(user.getEmail());
        when(jwtUtils.getSessionIdFromRefreshToken(refreshToken)).thenReturn(sessionId);
        when(valueOperations.get(key)).thenReturn(refreshToken);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refreshToken(refreshToken))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("chưa được cấp quyền sử dụng ứng dụng");
    }

    @Test
    void employeeGrantedOnlyBookingCanLoginAndSeesOnlyBookingApp() {
        User user = activeUser();
        user.setRole(RoleEnum.EMPLOYEE);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", user.getPassword())).thenReturn(true);
        when(permissionRepository.findByUserId(user.getId())).thenReturn(List.of(
                new UserAppPermission(user.getId(), AppPermission.BOOKING_USER, "admin-id", LocalDateTime.now())));
        when(jwtUtils.generateAccessToken(user.getEmail(), "EMPLOYEE")).thenReturn("access-token");
        when(jwtUtils.generateRefreshToken(eq(user.getEmail()), anyString())).thenReturn("refresh-token");

        var response = authService.authenticate(user.getEmail(), "123456");

        assertThat(response.getUser().getApps()).containsExactly("BOOKING");
        assertThat(response.getUser().getPermissions()).containsExactly("BOOKING_USER");
    }

    @Test
    void adminSeesEveryApp() {
        User user = activeUser();
        user.setRole(RoleEnum.ADMIN);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", user.getPassword())).thenReturn(true);
        when(jwtUtils.generateAccessToken(user.getEmail(), "ADMIN")).thenReturn("access-token");
        when(jwtUtils.generateRefreshToken(eq(user.getEmail()), anyString())).thenReturn("refresh-token");

        var response = authService.authenticate(user.getEmail(), "123456");

        assertThat(response.getUser().getApps()).containsExactlyInAnyOrder("BOOKING", "HR", "OFFICE");
        assertThat(response.getUser().getPermissions())
                .containsExactlyInAnyOrder("BOOKING_USER", "BOOKING_ROOM_ADMIN", "BOOKING_CAR_ADMIN",
                        "OFFICE_USER", "OFFICE_CLERK", "OFFICE_ADMIN");
    }

    private User activeUser() {
        User user = new User();
        user.setId("user-1");
        user.setEmail("user@example.com");
        user.setFullName("Người dùng");
        user.setPassword("encoded-password");
        user.setRole(RoleEnum.MANAGER);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }
}
