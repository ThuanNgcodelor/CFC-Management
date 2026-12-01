package com.booking.system.booking.service;

import com.booking.system.booking.dto.BookingCarRequest;
import com.booking.system.booking.dto.CancelRequest;
import com.booking.system.booking.entity.BookingCar;
import com.booking.system.account.entity.User;
import com.booking.system.booking.entity.Vehicle;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.booking.enums.BookingStatus;
import com.booking.system.booking.repository.BookingCarRepository;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.service.AppAccessService;
import org.junit.jupiter.api.BeforeEach;
import com.booking.system.booking.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookingCarServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BookingCarRepository bookingCarRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private UserAppPermissionRepository permissionRepository;

    private BookingCarService bookingCarService;

    @BeforeEach
    void setUp() {
        AppAccessService access = new AppAccessService(
                permissionRepository, mock(PermissionAuditEventRepository.class), userRepository);
        bookingCarService = new BookingCarService(
                vehicleRepository, userRepository, access, bookingCarRepository, eventPublisher);
    }

    @Test
    void createBookingIgnoresRequesterIdFromRequestBody() {
        User requester = user("user-1", "Nhan vien", RoleEnum.EMPLOYEE);
        User spoofedRequester = user("user-2", "User khac", RoleEnum.EMPLOYEE);
        Vehicle vehicle = new Vehicle();
        vehicle.setId("vehicle-1");

        BookingCarRequest request = new BookingCarRequest();
        request.setRequesterId(spoofedRequester.getId());
        request.setVehicleId(vehicle.getId());
        request.setDeparture("Office");
        request.setDestination("Airport");
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));

        when(vehicleRepository.findByIdWithLock(vehicle.getId())).thenReturn(Optional.of(vehicle));
        when(userRepository.findById(requester.getId())).thenReturn(Optional.of(requester));
        when(bookingCarRepository.countOverlappingBookings(vehicle.getId(), request.getStartTime(), request.getEndTime())).thenReturn(0L);
        when(bookingCarRepository.save(any(BookingCar.class))).thenAnswer(invocation -> {
            BookingCar booking = invocation.getArgument(0);
            booking.setId("booking-car-1");
            return booking;
        });
        when(userRepository.findByRole(RoleEnum.ADMIN)).thenReturn(List.of());

        BookingCar saved = bookingCarService.createBooking(request, requester);

        assertThat(saved.getRequester().getId()).isEqualTo(requester.getId());
    }

    @Test
    void vehicleUnderMaintenanceCannotBeBooked() {
        User requester = user("user-1", "Nhan vien", RoleEnum.EMPLOYEE);
        Vehicle vehicle = new Vehicle();
        vehicle.setId("vehicle-1");
        vehicle.setStatus(com.booking.system.booking.enums.RoomStatus.MAINTENANCE);
        BookingCarRequest request = new BookingCarRequest();
        request.setVehicleId(vehicle.getId());
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));
        when(vehicleRepository.findByIdWithLock(vehicle.getId())).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> bookingCarService.createBooking(request, requester))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("không hoạt động");
        verify(bookingCarRepository, never()).save(any());
    }

    @Test
    void adminCancelsApprovedCarUsingAuthenticatedPrincipal() {
        User requester = user("user-1", "Nhân viên", RoleEnum.EMPLOYEE);
        User admin = user("admin-1", "Admin", RoleEnum.ADMIN);
        BookingCar booking = new BookingCar();
        booking.setId("booking-car-1");
        booking.setDeparture("Văn phòng");
        booking.setDestination("Sân bay");
        booking.setRequester(requester);
        booking.setStatus(BookingStatus.APPROVED);
        CancelRequest request = new CancelRequest();

        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(bookingCarRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        bookingCarService.cancelBooking(booking.getId(), request, admin);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledBy()).isSameAs(admin);
        assertThat(booking.getCancelReason()).isNull();
        assertThat(booking.getCancelledAt()).isNotNull();
        verify(bookingCarRepository).save(booking);
    }

    private User user(String id, String fullName, RoleEnum role) {
        User user = new User();
        user.setId(id);
        user.setEmail(id + "@example.com");
        user.setFullName(fullName);
        user.setRole(role);
        return user;
    }
}
