package com.booking.system.booking.service;

import com.booking.system.account.entity.User;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.service.AppAccessService;
import com.booking.system.booking.dto.BookingResourceDtos.RoomRequest;
import com.booking.system.booking.dto.BookingResourceDtos.RoomResponse;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleRequest;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleResponse;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleTypeRequest;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleTypeResponse;
import com.booking.system.booking.entity.Room;
import com.booking.system.booking.entity.Vehicle;
import com.booking.system.booking.entity.VehicleType;
import com.booking.system.booking.repository.RoomRepository;
import com.booking.system.booking.repository.VehicleRepository;
import com.booking.system.booking.repository.VehicleTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Room and vehicle catalog. Room admins manage rooms, car admins manage vehicles and vehicle
 * types. Nothing is deleted: a resource leaves the booking forms by switching to INACTIVE,
 * so past bookings keep their references.
 */
@Service
@RequiredArgsConstructor
public class BookingResourceService {

    private final RoomRepository roomRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleTypeRepository vehicleTypeRepository;
    private final AppAccessService appAccessService;

    @Transactional(readOnly = true)
    public List<RoomResponse> rooms() {
        return roomRepository.findAllByOrderByNameAsc().stream().map(RoomResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> vehicles() {
        return vehicleRepository.findAllByOrderByLicensePlateAsc().stream().map(VehicleResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleTypeResponse> vehicleTypes() {
        return vehicleTypeRepository.findAllByOrderByNameAsc().stream().map(VehicleTypeResponse::from).toList();
    }

    @Transactional
    public RoomResponse createRoom(User actor, RoomRequest request) {
        requirePermission(actor, AppPermission.BOOKING_ROOM_ADMIN);
        Room room = new Room();
        applyRoom(room, request);
        return RoomResponse.from(roomRepository.save(room));
    }

    @Transactional
    public RoomResponse updateRoom(User actor, String roomId, RoomRequest request) {
        requirePermission(actor, AppPermission.BOOKING_ROOM_ADMIN);
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng họp"));
        applyRoom(room, request);
        return RoomResponse.from(roomRepository.save(room));
    }

    @Transactional
    public VehicleResponse createVehicle(User actor, VehicleRequest request) {
        requirePermission(actor, AppPermission.BOOKING_CAR_ADMIN);
        String plate = normalizePlate(request.licensePlate());
        if (vehicleRepository.existsByLicensePlateIgnoreCase(plate)) {
            throw new IllegalArgumentException("Biển số " + plate + " đã tồn tại");
        }
        Vehicle vehicle = new Vehicle();
        applyVehicle(vehicle, plate, request);
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse updateVehicle(User actor, String vehicleId, VehicleRequest request) {
        requirePermission(actor, AppPermission.BOOKING_CAR_ADMIN);
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy xe"));
        String plate = normalizePlate(request.licensePlate());
        if (vehicleRepository.existsByLicensePlateIgnoreCaseAndIdNot(plate, vehicleId)) {
            throw new IllegalArgumentException("Biển số " + plate + " đã tồn tại");
        }
        applyVehicle(vehicle, plate, request);
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleTypeResponse createVehicleType(User actor, VehicleTypeRequest request) {
        requirePermission(actor, AppPermission.BOOKING_CAR_ADMIN);
        String name = request.name().trim();
        if (vehicleTypeRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("Loại xe '" + name + "' đã tồn tại");
        }
        VehicleType type = new VehicleType();
        type.setName(name);
        type.setDescription(blankToNull(request.description()));
        return VehicleTypeResponse.from(vehicleTypeRepository.save(type));
    }

    private void applyRoom(Room room, RoomRequest request) {
        room.setName(request.name().trim());
        room.setLocation(blankToNull(request.location()));
        room.setCapacity(request.capacity());
        room.setEquipment(blankToNull(request.equipment()));
        room.setStatus(request.status());
    }

    private void applyVehicle(Vehicle vehicle, String plate, VehicleRequest request) {
        VehicleType type = vehicleTypeRepository.findById(request.vehicleTypeId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy loại xe"));
        vehicle.setLicensePlate(plate);
        vehicle.setVehicleType(type);
        vehicle.setSeatCount(request.seatCount());
        vehicle.setStatus(request.status());
    }

    private void requirePermission(User actor, AppPermission permission) {
        if (actor == null || !appAccessService.has(actor, permission)) {
            throw new AccessDeniedException(permission == AppPermission.BOOKING_ROOM_ADMIN
                    ? "Bạn chưa được cấp quyền quản trị phòng họp"
                    : "Bạn chưa được cấp quyền quản trị xe");
        }
    }

    private static String normalizePlate(String plate) {
        return plate.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
