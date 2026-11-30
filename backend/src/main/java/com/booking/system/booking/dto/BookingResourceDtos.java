package com.booking.system.booking.dto;

import com.booking.system.booking.entity.Room;
import com.booking.system.booking.entity.Vehicle;
import com.booking.system.booking.entity.VehicleType;
import com.booking.system.booking.enums.RoomStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Room/vehicle management for accounts holding the room/car admin permission. */
public final class BookingResourceDtos {

    private BookingResourceDtos() {
    }

    public record RoomRequest(
            @NotBlank(message = "Tên phòng không được để trống")
            @Size(max = 255, message = "Tên phòng tối đa 255 ký tự")
            String name,

            @Size(max = 255, message = "Vị trí tối đa 255 ký tự")
            String location,

            @NotNull(message = "Sức chứa không được để trống")
            @Min(value = 1, message = "Sức chứa tối thiểu 1 người")
            @Max(value = 1000, message = "Sức chứa tối đa 1000 người")
            Integer capacity,

            @Size(max = 255, message = "Thiết bị tối đa 255 ký tự")
            String equipment,

            @NotNull(message = "Trạng thái không được để trống")
            RoomStatus status
    ) {
    }

    public record VehicleRequest(
            @NotBlank(message = "Biển số không được để trống")
            @Size(max = 32, message = "Biển số tối đa 32 ký tự")
            String licensePlate,

            @NotBlank(message = "Loại xe không được để trống")
            String vehicleTypeId,

            @NotNull(message = "Số chỗ không được để trống")
            @Min(value = 1, message = "Số chỗ tối thiểu 1")
            @Max(value = 100, message = "Số chỗ tối đa 100")
            Integer seatCount,

            @NotNull(message = "Trạng thái không được để trống")
            RoomStatus status
    ) {
    }

    public record VehicleTypeRequest(
            @NotBlank(message = "Tên loại xe không được để trống")
            @Size(max = 100, message = "Tên loại xe tối đa 100 ký tự")
            String name,

            @Size(max = 255, message = "Mô tả tối đa 255 ký tự")
            String description
    ) {
    }

    public record RoomResponse(String id, String name, String location, Integer capacity, String equipment,
                               String imageUrl, RoomStatus status) {
        public static RoomResponse from(Room room) {
            return new RoomResponse(room.getId(), room.getName(), room.getLocation(), room.getCapacity(),
                    room.getEquipment(), room.getImageUrl(), room.getStatus());
        }
    }

    public record VehicleTypeResponse(String id, String name, String description) {
        public static VehicleTypeResponse from(VehicleType type) {
            return type == null ? null : new VehicleTypeResponse(type.getId(), type.getName(), type.getDescription());
        }
    }

    // Same shape as the legacy entity JSON: pages read vehicle.vehicleType?.name.
    public record VehicleResponse(String id, String licensePlate, Integer seatCount, RoomStatus status,
                                  VehicleTypeResponse vehicleType) {
        public static VehicleResponse from(Vehicle vehicle) {
            return new VehicleResponse(vehicle.getId(), vehicle.getLicensePlate(), vehicle.getSeatCount(),
                    vehicle.getStatus(), VehicleTypeResponse.from(vehicle.getVehicleType()));
        }
    }
}
