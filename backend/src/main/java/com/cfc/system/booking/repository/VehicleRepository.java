package com.cfc.system.booking.repository;

import com.cfc.system.booking.entity.Vehicle;
import com.cfc.system.booking.enums.RoomStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Vehicle v WHERE v.id = :vehicleId")
    Optional<Vehicle> findByIdWithLock(@Param("vehicleId") String vehicleId);

    long countByStatus(RoomStatus status);

    // Loads the vehicle type in the same query: the JSON exposes vehicleType.name.
    @EntityGraph(attributePaths = "vehicleType")
    List<Vehicle> findAllByOrderByLicensePlateAsc();

    boolean existsByLicensePlateIgnoreCase(String licensePlate);

    boolean existsByLicensePlateIgnoreCaseAndIdNot(String licensePlate, String id);
}
