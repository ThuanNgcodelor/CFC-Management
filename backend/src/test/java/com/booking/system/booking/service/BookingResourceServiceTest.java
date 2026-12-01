package com.booking.system.booking.service;

import com.booking.system.account.entity.User;
import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.account.service.AppAccessService;
import com.booking.system.booking.dto.BookingResourceDtos.RoomRequest;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleRequest;
import com.booking.system.booking.entity.Room;
import com.booking.system.booking.entity.Vehicle;
import com.booking.system.booking.entity.VehicleType;
import com.booking.system.booking.enums.RoomStatus;
import com.booking.system.booking.repository.RoomRepository;
import com.booking.system.booking.repository.VehicleRepository;
import com.booking.system.booking.repository.VehicleTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingResourceServiceTest {

    @Mock private RoomRepository roomRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private VehicleTypeRepository vehicleTypeRepository;
    @Mock private UserAppPermissionRepository permissionRepository;
    @Mock private UserRepository userRepository;

    private BookingResourceService service;

    @BeforeEach
    void setUp() {
        AppAccessService access = new AppAccessService(
                permissionRepository, mock(PermissionAuditEventRepository.class), userRepository);
        service = new BookingResourceService(roomRepository, vehicleRepository, vehicleTypeRepository, access);
    }

    @Test
    void roomAdminCreatesRoomWithTrimmedValues() {
        User roomAdmin = withGrant("room-admin", AppPermission.BOOKING_ROOM_ADMIN);
        when(roomRepository.save(any(Room.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var room = service.createRoom(roomAdmin, new RoomRequest("  Phòng họp lớn  ", " Tầng 2 ", 20, "  ", RoomStatus.ACTIVE));

        assertThat(room.name()).isEqualTo("Phòng họp lớn");
        assertThat(room.location()).isEqualTo("Tầng 2");
        assertThat(room.equipment()).isNull();
        assertThat(room.capacity()).isEqualTo(20);
    }

    @Test
    void carAdminCannotManageRooms() {
        User carAdmin = withGrant("car-admin", AppPermission.BOOKING_CAR_ADMIN);

        assertThatThrownBy(() -> service.createRoom(carAdmin, new RoomRequest("A", null, 5, null, RoomStatus.ACTIVE)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("quản trị phòng họp");
        verify(roomRepository, never()).save(any());
    }

    @Test
    void bookingUserCannotAddVehicles() {
        User bookingUser = withGrant("booking-user", AppPermission.BOOKING_USER);

        assertThatThrownBy(() -> service.createVehicle(bookingUser,
                new VehicleRequest("65A-12345", "type-1", 7, RoomStatus.ACTIVE)))
                .isInstanceOf(AccessDeniedException.class);
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    void carAdminAddsVehicleWithNormalizedPlateAndType() {
        User carAdmin = withGrant("car-admin", AppPermission.BOOKING_CAR_ADMIN);
        VehicleType type = new VehicleType();
        type.setId("type-1");
        type.setName("Xe 7 chỗ");
        when(vehicleRepository.existsByLicensePlateIgnoreCase("65A-12345")).thenReturn(false);
        when(vehicleTypeRepository.findById("type-1")).thenReturn(Optional.of(type));
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var vehicle = service.createVehicle(carAdmin, new VehicleRequest(" 65a-12345 ", "type-1", 7, RoomStatus.ACTIVE));

        assertThat(vehicle.licensePlate()).isEqualTo("65A-12345");
        assertThat(vehicle.vehicleType().name()).isEqualTo("Xe 7 chỗ");
    }

    @Test
    void duplicatePlateIsRejectedOnUpdate() {
        User carAdmin = withGrant("car-admin", AppPermission.BOOKING_CAR_ADMIN);
        Vehicle existing = new Vehicle();
        existing.setId("vehicle-1");
        when(vehicleRepository.findById("vehicle-1")).thenReturn(Optional.of(existing));
        when(vehicleRepository.existsByLicensePlateIgnoreCaseAndIdNot("65A-99999", "vehicle-1")).thenReturn(true);

        assertThatThrownBy(() -> service.updateVehicle(carAdmin, "vehicle-1",
                new VehicleRequest("65A-99999", "type-1", 7, RoomStatus.ACTIVE)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("đã tồn tại");
        verify(vehicleRepository, never()).save(any());
    }

    private User withGrant(String id, AppPermission permission) {
        User user = new User();
        user.setId(id);
        user.setEmail(id + "@example.test");
        user.setRole(RoleEnum.EMPLOYEE);
        user.setStatus(UserStatus.ACTIVE);
        when(permissionRepository.findByUserId(id))
                .thenReturn(List.of(new UserAppPermission(id, permission, "admin", LocalDateTime.now())));
        return user;
    }
}
