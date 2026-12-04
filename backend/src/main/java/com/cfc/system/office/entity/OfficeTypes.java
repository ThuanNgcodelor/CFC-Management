package com.cfc.system.office.entity;

/** Closed value sets of the Office module. */
public final class OfficeTypes {
    private OfficeTypes() {
    }

    public enum Kind { INCOMING, OUTGOING, INTERNAL, ANNOUNCEMENT }

    public enum Status {
        DRAFT, PENDING_APPROVAL, REJECTED, ISSUED, REVOKED;

        public boolean editable() {
            return this == DRAFT || this == REJECTED;
        }

        public boolean published() {
            return this == ISSUED || this == REVOKED;
        }
    }

    public enum ParticipantRole { DRAFTER, APPROVER, RECIPIENT, FOLLOWER, ASSIGNEE }

    public enum ParticipantSource { SYSTEM, MANUAL, APPROVAL_MENTION, TASK }

    public enum AccessLevel { VIEW, MANAGE }

    public enum CatalogCategory { DOCUMENT_TYPE, CONTENT_GROUP, SENDER_GROUP, DEPARTMENT_IN_CHARGE }

    public enum EntityType { DOCUMENT, STORAGE, CATALOG, POLICY, DELEGATION }

    public enum TaskPriority { LOW, MEDIUM, HIGH }
}
