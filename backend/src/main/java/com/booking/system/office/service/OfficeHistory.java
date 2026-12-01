package com.booking.system.office.service;

import com.booking.system.office.entity.OfficeAuditEvent;
import com.booking.system.office.entity.OfficeTypes.EntityType;
import com.booking.system.office.repository.OfficeAuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OfficeHistory {

    private static final int DETAIL_LIMIT = 2000;
    private static final int EVENT_LIMIT = 200;

    private final OfficeAuditEventRepository events;

    /** Returns the event id, which also identifies the notifications this event causes. */
    public String record(EntityType entityType, String entityId, String action, String actorId, String onBehalfOf,
                         String detail) {
        OfficeAuditEvent event = new OfficeAuditEvent();
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setAction(action);
        event.setActorUserId(actorId);
        event.setOnBehalfOf(onBehalfOf);
        event.setDetail(detail == null || detail.length() <= DETAIL_LIMIT ? detail : detail.substring(0, DETAIL_LIMIT));
        event.setCreatedAt(LocalDateTime.now());
        return events.save(event).getId();
    }

    public List<OfficeAuditEvent> recent(EntityType entityType, String entityId) {
        return events.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId,
                PageRequest.of(0, EVENT_LIMIT)).getContent();
    }
}
