package com.cfc.system.booking.repository;

import com.cfc.system.booking.entity.Room;
import com.cfc.system.booking.enums.RoomStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, String> {

    /**
     * Lấy thông tin phòng kèm theo Pessimistic Write Lock (khóa dòng trong CSDL).
     * Dùng để ngăn chặn Race Condition khi nhiều người đặt cùng 1 phòng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Room r WHERE r.id = :roomId")
    Optional<Room> findByIdWithLock(@Param("roomId") String roomId);

    long countByStatus(RoomStatus status);

    List<Room> findAllByOrderByNameAsc();
}
