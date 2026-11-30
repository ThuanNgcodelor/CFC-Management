package com.booking.system.booking.controller;

import com.booking.system.config.SecurityConfig;
import com.booking.system.account.entity.User;
import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.service.AppAccessService;
import com.booking.system.auth.security.JwtAuthFilter;
import com.booking.system.auth.security.JwtUtils;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class DashboardSecurityContractTest {

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mockMvc;
    private JwtUtils jwtUtils;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(TestWebConfig.class);
        context.refresh();

        jwtUtils = context.getBean(JwtUtils.class);
        userRepository = context.getBean(UserRepository.class);
        Filter securityFilter = context.getBean("springSecurityFilterChain", Filter.class);
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void dashboardApisReturn401WithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/client")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/dashboard/admin")).andExpect(status().isUnauthorized());
    }

    @Test
    void employeeTokenCannotAccessApplicationApis() throws Exception {
        stubToken("employee-token", user("employee-id", RoleEnum.EMPLOYEE));

        mockMvc.perform(get("/api/v1/dashboard/client")
                        .header("Authorization", "Bearer employee-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/dashboard/admin")
                        .header("Authorization", "Bearer employee-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanReadAdminDashboard() throws Exception {
        stubToken("admin-token", user("admin-id", RoleEnum.ADMIN));

        mockMvc.perform(get("/api/v1/dashboard/admin")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
    }

    @Test
    void infrastructureEndpointsRequireAdminRole() throws Exception {
        mockMvc.perform(get("/api/v1/infrastructure/security-contract"))
                .andExpect(status().isUnauthorized());
        stubToken("manager-infrastructure-token", user("manager-id", RoleEnum.MANAGER));
        mockMvc.perform(get("/api/v1/infrastructure/security-contract")
                        .header("Authorization", "Bearer manager-infrastructure-token"))
                .andExpect(status().isForbidden());
        stubToken("admin-infrastructure-token", user("admin-infra-id", RoleEnum.ADMIN));
        mockMvc.perform(get("/api/v1/infrastructure/security-contract")
                        .header("Authorization", "Bearer admin-infrastructure-token"))
                .andExpect(status().isOk());
    }

    @Test
    void bookingOnlyAccountUsesBookingApisButIsForbiddenEverywhereElse() throws Exception {
        User user = user("booking-user-id", RoleEnum.EMPLOYEE);
        stubToken("booking-token", user);
        grant(user, AppPermission.BOOKING_USER);

        mockMvc.perform(get("/api/v1/bookings/rooms").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/dashboard/client").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/departments").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/hr/overview").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/dashboard/admin").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer booking-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void hrManagerWithoutBookingPermissionIsForbiddenOnBookingApis() throws Exception {
        stubToken("manager-token", user("manager-id", RoleEnum.MANAGER));

        mockMvc.perform(get("/api/v1/bookings/rooms").header("Authorization", "Bearer manager-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/dashboard/client").header("Authorization", "Bearer manager-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void officeApisNeedAnOfficeGrantAndGiveNothingElse() throws Exception {
        mockMvc.perform(get("/api/v1/office/config")).andExpect(status().isUnauthorized());
        stubToken("manager-office-token", user("manager-office-id", RoleEnum.MANAGER));
        mockMvc.perform(get("/api/v1/office/config").header("Authorization", "Bearer manager-office-token"))
                .andExpect(status().isForbidden());

        User user = user("office-user-id", RoleEnum.EMPLOYEE);
        stubToken("office-token", user);
        grant(user, AppPermission.OFFICE_USER);
        mockMvc.perform(get("/api/v1/office/config").header("Authorization", "Bearer office-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/bookings/rooms").header("Authorization", "Bearer office-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/hr/overview").header("Authorization", "Bearer office-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void appPagesCanBeRefreshedWithoutAToken() throws Exception {
        // Không có controller SPA trong context này: 404 nghĩa là lớp bảo mật đã cho qua.
        for (String path : List.of("/booking", "/booking/resources", "/office", "/office/documents/some-id")) {
            mockMvc.perform(get(path)).andExpect(status().isNotFound());
        }
    }

    @Test
    void adminReachesBookingApisWithoutExplicitGrant() throws Exception {
        stubToken("admin-booking-token", user("admin-booking-id", RoleEnum.ADMIN));

        mockMvc.perform(get("/api/v1/bookings/rooms").header("Authorization", "Bearer admin-booking-token"))
                .andExpect(status().isOk());
    }

    private void grant(User user, AppPermission permission) {
        when(context.getBean(com.booking.system.account.repository.UserAppPermissionRepository.class)
                .findByUserId(user.getId()))
                .thenReturn(List.of(new UserAppPermission(user.getId(), permission, "admin-id", LocalDateTime.now())));
    }

    private void stubToken(String token, User user) {
        when(jwtUtils.validateJwtToken(token)).thenReturn(true);
        when(jwtUtils.getEmailFromJwtToken(token)).thenReturn(user.getEmail());
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    private static User user(String id, RoleEnum role) {
        User user = new User();
        user.setId(id);
        user.setEmail(id + "@example.test");
        user.setFullName(role.name());
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    public static class TestWebConfig {

        @Bean
        JwtUtils jwtUtils() {
            return mock(JwtUtils.class);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        UserAppPermissionRepository userAppPermissionRepository() {
            return mock(UserAppPermissionRepository.class);
        }

        @Bean
        AppAccessService appAccessService(UserAppPermissionRepository permissions, UserRepository userRepository) {
            return new AppAccessService(permissions, mock(PermissionAuditEventRepository.class), userRepository);
        }

        @Bean
        JwtAuthFilter jwtAuthFilter(JwtUtils jwtUtils, UserRepository userRepository, AppAccessService access) {
            return new JwtAuthFilter(jwtUtils, userRepository, access);
        }

        @Bean
        DashboardSecurityController dashboardSecurityController() {
            return new DashboardSecurityController();
        }
    }

    @RestController
    static class DashboardSecurityController {

        @GetMapping("/api/v1/dashboard/client")
        String client() {
            return "ok";
        }

        @GetMapping("/api/v1/dashboard/admin")
        String admin() {
            return "ok";
        }

        @GetMapping("/api/v1/infrastructure/security-contract")
        String infrastructure() { return "ok"; }

        @GetMapping("/api/v1/bookings/rooms")
        String bookings() { return "ok"; }

        @GetMapping("/api/v1/office/config")
        String office() { return "ok"; }

        @GetMapping("/api/v1/departments")
        String departments() { return "ok"; }
    }
}
