package com.booking.system.booking.service;

import com.booking.system.booking.dto.BookingRoomRequest;
import com.booking.system.booking.dto.CancelRequest;
import com.booking.system.booking.entity.BookingRoom;
import com.booking.system.booking.entity.Room;
import com.booking.system.account.entity.User;
import com.booking.system.notification.enums.NotificationType;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.booking.enums.BookingStatus;
import com.booking.system.booking.enums.RoomStatus;
import com.booking.system.notification.event.NotificationEvent;
import com.booking.system.booking.repository.BookingRoomRepository;
import com.booking.system.booking.repository.RoomRepository;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.service.AppAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class BookingRoomServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BookingRoomRepository bookingRoomRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private UserAppPermissionRepository permissionRepository;

    private BookingRoomService bookingRoomService;

    @BeforeEach
    void setUp() {
        AppAccessService access = new AppAccessService(
                permissionRepository, mock(PermissionAuditEventRepository.class), userRepository);
        bookingRoomService = new BookingRoomService(
                roomRepository, userRepository, access, bookingRoomRepository, eventPublisher);
    }

    @Test
    void createBookingPublishesPendingApprovalNotificationForApprover() {
        User requester = user("user-1", "Nhân viên", RoleEnum.EMPLOYEE);
        User admin = user("admin-1", "Quản lý", RoleEnum.ADMIN);
        Room room = new Room();
        room.setId("room-1");
        room.setName("Phòng họp A");
        room.setStatus(RoomStatus.ACTIVE);

        BookingRoomRequest request = new BookingRoomRequest();
        request.setRequesterId(requester.getId());
        request.setRoomId(room.getId());
        request.setTitle("Họp sprint");
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));
        request.setAttendeeCount(6);

        when(roomRepository.findByIdWithLock(room.getId())).thenReturn(Optional.of(room));
        when(userRepository.findById(requester.getId())).thenReturn(Optional.of(requester));
        when(bookingRoomRepository.countOverlappingBookings(room.getId(), request.getStartTime(), request.getEndTime())).thenReturn(0L);
        when(bookingRoomRepository.save(any(BookingRoom.class))).thenAnswer(invocation -> {
            BookingRoom booking = invocation.getArgument(0);
            booking.setId("booking-room-1");
            return booking;
        });
        when(userRepository.findByRole(RoleEnum.ADMIN)).thenReturn(List.of(admin));

        bookingRoomService.createBooking(request, requester);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(eventPublisher, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues())
                .anySatisfy(event -> {
                    assertThat(event.recipientId()).isEqualTo(admin.getId());
                    assertThat(event.senderId()).isEqualTo(requester.getId());
                    assertThat(event.type()).isEqualTo(NotificationType.BOOKING_PENDING_APPROVAL);
                    assertThat(event.targetUrl()).isEqualTo("/admin/approvals");
                });
    }

    @Test
    void createBookingIgnoresRequesterIdFromRequestBody() {
        User requester = user("user-1", "NhÃ¢n viÃªn", RoleEnum.EMPLOYEE);
        User spoofedRequester = user("user-2", "User khÃ¡c", RoleEnum.EMPLOYEE);
        Room room = new Room();
        room.setId("room-1");
        room.setName("PhÃ²ng há»p A");
        room.setStatus(RoomStatus.ACTIVE);

        BookingRoomRequest request = new BookingRoomRequest();
        request.setRequesterId(spoofedRequester.getId());
        request.setRoomId(room.getId());
        request.setTitle("Há»p sprint");
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));
        request.setAttendeeCount(6);

        when(roomRepository.findByIdWithLock(room.getId())).thenReturn(Optional.of(room));
        when(userRepository.findById(requester.getId())).thenReturn(Optional.of(requester));
        when(bookingRoomRepository.countOverlappingBookings(room.getId(), request.getStartTime(), request.getEndTime())).thenReturn(0L);
        when(bookingRoomRepository.save(any(BookingRoom.class))).thenAnswer(invocation -> {
            BookingRoom booking = invocation.getArgument(0);
            booking.setId("booking-room-1");
            return booking;
        });
        when(userRepository.findByRole(RoleEnum.ADMIN)).thenReturn(List.of());

        BookingRoom saved = bookingRoomService.createBooking(request, requester);

        assertThat(saved.getRequester().getId()).isEqualTo(requester.getId());
    }

    @Test
    void adminCancelsApprovedRoomUsingAuthenticatedPrincipal() {
        User requester = user("user-1", "Nhân viên", RoleEnum.EMPLOYEE);
        User admin = user("admin-1", "Admin", RoleEnum.ADMIN);
        BookingRoom booking = new BookingRoom();
        booking.setId("booking-room-1");
        booking.setTitle("Họp khách hàng");
        booking.setRequester(requester);
        booking.setStatus(BookingStatus.APPROVED);
        CancelRequest request = new CancelRequest();
        request.setCancellerId("spoofed-user");

        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(bookingRoomRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        bookingRoomService.cancelBooking(booking.getId(), request, admin);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledBy()).isSameAs(admin);
        assertThat(booking.getCancelReason()).isNull();
        assertThat(booking.getCancelledAt()).isNotNull();
        verify(bookingRoomRepository).save(booking);
    }

    @Test
    void employeeCannotCancelAnotherUsersRoomUsingSpoofedCancellerId() {
        User requester = user("user-1", "Người đặt", RoleEnum.EMPLOYEE);
        User attacker = user("user-2", "Người khác", RoleEnum.EMPLOYEE);
        BookingRoom booking = new BookingRoom();
        booking.setId("booking-room-1");
        booking.setRequester(requester);
        booking.setStatus(BookingStatus.APPROVED);
        CancelRequest request = new CancelRequest();
        request.setCancellerId(requester.getId());

        when(userRepository.findById(attacker.getId())).thenReturn(Optional.of(attacker));
        when(bookingRoomRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingRoomService.cancelBooking(booking.getId(), request, attacker))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(bookingRoomRepository, never()).save(any());
    }

    @Test
    void createBookingNotifiesRoomAdminGrantedByAdmin() {
        User requester = user("user-1", "Nhân viên", RoleEnum.EMPLOYEE);
        User roomAdmin = user("room-admin-1", "Trưởng phòng hành chính", RoleEnum.EMPLOYEE);
        Room room = new Room();
        room.setId("room-1");
        room.setName("Phòng họp A");
        room.setStatus(RoomStatus.ACTIVE);
        BookingRoomRequest request = new BookingRoomRequest();
        request.setRoomId(room.getId());
        request.setTitle("Họp giao ban");
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));

        when(roomRepository.findByIdWithLock(room.getId())).thenReturn(Optional.of(room));
        when(userRepository.findById(requester.getId())).thenReturn(Optional.of(requester));
        when(bookingRoomRepository.countOverlappingBookings(room.getId(), request.getStartTime(), request.getEndTime())).thenReturn(0L);
        when(bookingRoomRepository.save(any(BookingRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.findByRole(RoleEnum.ADMIN)).thenReturn(List.of());
        when(permissionRepository.findUserIdsByPermission(AppPermission.BOOKING_ROOM_ADMIN))
                .thenReturn(List.of(roomAdmin.getId()));
        when(userRepository.findAllById(List.of(roomAdmin.getId()))).thenReturn(List.of(roomAdmin));

        bookingRoomService.createBooking(request, requester);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(eventPublisher, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues())
                .anySatisfy(event -> {
                    assertThat(event.recipientId()).isEqualTo(roomAdmin.getId());
                    assertThat(event.type()).isEqualTo(NotificationType.BOOKING_PENDING_APPROVAL);
                });
    }

    @Test
    void roomAdminCanCancelAnotherUsersRoomBooking() {
        User requester = user("user-1", "Người đặt", RoleEnum.EMPLOYEE);
        User roomAdmin = user("room-admin-1", "Quản trị phòng", RoleEnum.EMPLOYEE);
        BookingRoom booking = new BookingRoom();
        booking.setId("booking-room-1");
        booking.setTitle("Họp");
        booking.setRequester(requester);
        booking.setStatus(BookingStatus.PENDING);
        when(userRepository.findById(roomAdmin.getId())).thenReturn(Optional.of(roomAdmin));
        when(bookingRoomRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(permissionRepository.findByUserId(roomAdmin.getId())).thenReturn(List.of(
                new UserAppPermission(roomAdmin.getId(), AppPermission.BOOKING_ROOM_ADMIN, "admin-1", LocalDateTime.now())));

        bookingRoomService.cancelBooking(booking.getId(), new CancelRequest(), roomAdmin);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledBy()).isSameAs(roomAdmin);
    }

    private User user(String id, String fullName, RoleEnum role) {
        User user = new User();
        user.setId(id);
        user.setEmail(id + "@example.com");
        user.setFullName(fullName);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }
}
