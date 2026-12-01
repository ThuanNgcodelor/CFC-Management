package com.booking.system.account.repository;

import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface UserAppPermissionRepository extends JpaRepository<UserAppPermission, String> {

    List<UserAppPermission> findByUserId(String userId);

    List<UserAppPermission> findByUserIdIn(Collection<String> userIds);

    @Query("select p.userId from UserAppPermission p where p.permission = :permission")
    List<String> findUserIdsByPermission(@Param("permission") AppPermission permission);
}
