package com.booking.system.office.service;

import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.PlatformApp;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.office.api.OfficeConfigDtos.Person;
import com.booking.system.office.api.OfficeException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** People lookups by projection, so avatars (MEDIUMTEXT) are never loaded for a list. */
@Component
@RequiredArgsConstructor
public class OfficeDirectory {

    private static final int SEARCH_LIMIT = 20;
    private static final List<AppPermission> OFFICE_PERMISSIONS = Arrays.stream(AppPermission.values())
            .filter(permission -> permission.app() == PlatformApp.OFFICE).toList();
    private static final String PERSON = "select new com.booking.system.office.api.OfficeConfigDtos$Person("
            + "u.id, u.fullName, u.email, u.jobPosition) from User u where ";
    private static final String HAS_OFFICE = "u.status = :active and (u.role = :admin or exists ("
            + "select 1 from UserAppPermission p where p.userId = u.id and p.permission in :permissions))";

    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<Person> search(String keyword) {
        String pattern = "%" + escapeLike(keyword == null ? "" : keyword.trim().toLowerCase()) + "%";
        return officeQuery(" and (lower(u.fullName) like :pattern escape '!' or lower(u.email) like :pattern escape '!')"
                + " order by u.fullName")
                .setParameter("pattern", pattern).setMaxResults(SEARCH_LIMIT).getResultList();
    }

    /** Names for display; includes accounts that have since lost access. */
    @Transactional(readOnly = true)
    public Map<String, Person> byIds(Collection<String> ids) {
        Set<String> wanted = new HashSet<>(ids);
        wanted.removeIf(Objects::isNull);
        Map<String, Person> people = new HashMap<>();
        if (!wanted.isEmpty()) {
            entityManager.createQuery(PERSON + "u.id in :ids", Person.class).setParameter("ids", wanted)
                    .getResultList().forEach(person -> people.put(person.id(), person));
        }
        return people;
    }

    /** Rejects anyone who is inactive or was not granted Office by ADMIN. */
    @Transactional(readOnly = true)
    public void requireOfficeUsers(Collection<String> ids) {
        Set<String> wanted = new HashSet<>(ids);
        if (wanted.isEmpty()) {
            return;
        }
        int found = officeQuery(" and u.id in :ids").setParameter("ids", wanted).getResultList().size();
        if (found != wanted.size()) {
            throw OfficeException.badRequest("Có người chưa được cấp quyền Office hoặc tài khoản đã ngưng hoạt động.");
        }
    }

    static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private TypedQuery<Person> officeQuery(String suffix) {
        return entityManager.createQuery(PERSON + HAS_OFFICE + suffix, Person.class)
                .setParameter("active", UserStatus.ACTIVE).setParameter("admin", RoleEnum.ADMIN)
                .setParameter("permissions", OFFICE_PERMISSIONS);
    }
}
