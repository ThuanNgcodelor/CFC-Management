package com.booking.system.booking.repository;

import com.booking.system.booking.entity.VehicleType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleTypeRepository extends JpaRepository<VehicleType, String> {

    List<VehicleType> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
