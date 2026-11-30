package com.booking.system.booking.controller;

import com.booking.system.account.entity.User;
import com.booking.system.booking.dto.BookingResourceDtos.RoomRequest;
import com.booking.system.booking.dto.BookingResourceDtos.RoomResponse;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleRequest;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleResponse;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleTypeRequest;
import com.booking.system.booking.dto.BookingResourceDtos.VehicleTypeResponse;
import com.booking.system.booking.service.BookingResourceService;
import com.booking.system.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Supplier;

@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final BookingResourceService resourceService;

    @GetMapping("/rooms")
    public ResponseEntity<ApiResponse<List<RoomResponse>>> getAllRooms() {
        return ResponseEntity.ok(ApiResponse.success(resourceService.rooms(), "Lấy danh sách phòng thành công"));
    }

    @GetMapping("/cars")
    public ResponseEntity<ApiResponse<List<VehicleResponse>>> getAllCars() {
        return ResponseEntity.ok(ApiResponse.success(resourceService.vehicles(), "Lấy danh sách xe thành công"));
    }

    @GetMapping("/vehicle-types")
    public ResponseEntity<ApiResponse<List<VehicleTypeResponse>>> getVehicleTypes() {
        return ResponseEntity.ok(ApiResponse.success(resourceService.vehicleTypes(), "Lấy danh sách loại xe thành công"));
    }

    @PostMapping("/rooms")
    public ResponseEntity<ApiResponse<RoomResponse>> createRoom(
            @AuthenticationPrincipal User user, @Valid @RequestBody RoomRequest request) {
        return handle(() -> resourceService.createRoom(user, request), "Đã thêm phòng họp");
    }

    @PutMapping("/rooms/{id}")
    public ResponseEntity<ApiResponse<RoomResponse>> updateRoom(
            @AuthenticationPrincipal User user, @PathVariable String id, @Valid @RequestBody RoomRequest request) {
        return handle(() -> resourceService.updateRoom(user, id, request), "Đã cập nhật phòng họp");
    }

    @PostMapping("/cars")
    public ResponseEntity<ApiResponse<VehicleResponse>> createCar(
            @AuthenticationPrincipal User user, @Valid @RequestBody VehicleRequest request) {
        return handle(() -> resourceService.createVehicle(user, request), "Đã thêm xe");
    }

    @PutMapping("/cars/{id}")
    public ResponseEntity<ApiResponse<VehicleResponse>> updateCar(
            @AuthenticationPrincipal User user, @PathVariable String id, @Valid @RequestBody VehicleRequest request) {
        return handle(() -> resourceService.updateVehicle(user, id, request), "Đã cập nhật xe");
    }

    @PostMapping("/vehicle-types")
    public ResponseEntity<ApiResponse<VehicleTypeResponse>> createVehicleType(
            @AuthenticationPrincipal User user, @Valid @RequestBody VehicleTypeRequest request) {
        return handle(() -> resourceService.createVehicleType(user, request), "Đã thêm loại xe");
    }

    private <T> ResponseEntity<ApiResponse<T>> handle(Supplier<T> action, String message) {
        try {
            return ResponseEntity.ok(ApiResponse.success(action.get(), message));
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(403, e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, e.getMessage()));
        }
    }
}
