package com.cfc.system.hr.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.enums.UserStatus;
import com.cfc.system.hr.importer.HrImportActor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class HrActorResolver {

    public HrImportActor fromPrincipal(User principal) {
        if (principal == null
                || principal.getId() == null
                || principal.getStatus() != UserStatus.ACTIVE) {
            throw new AccessDeniedException("Tài khoản đăng nhập đang hoạt động mới được truy cập phân hệ nhân sự");
        }
        return new HrImportActor(
                "USER:" + principal.getId(),
                principal.getFullName() == null ? principal.getEmail() : principal.getFullName(),
                principal.getRole() == null ? "USER" : principal.getRole().name()
        );
    }
}
