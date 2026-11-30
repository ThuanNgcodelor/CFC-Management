package com.booking.system.account.enums;

/**
 * Permissions an ADMIN can grant inside an application. HR access is still carried by
 * {@code users.role} (MANAGER / HR_STAFF) so the existing HR rules stay unchanged.
 */
public enum AppPermission {
    // Đặt và hủy lịch phòng/xe của chính mình.
    BOOKING_USER(PlatformApp.BOOKING),
    // Duyệt lịch phòng họp và quản lý danh sách phòng.
    BOOKING_ROOM_ADMIN(PlatformApp.BOOKING),
    // Duyệt lịch xe và quản lý danh sách xe, loại xe.
    BOOKING_CAR_ADMIN(PlatformApp.BOOKING),
    // Xem văn bản được cấp hoặc mình tham gia, thảo luận, nhận việc; được chọn làm người duyệt.
    OFFICE_USER(PlatformApp.OFFICE),
    // Văn thư: soạn, gửi duyệt và gắn người trong các kho được giao quản lý.
    OFFICE_CLERK(PlatformApp.OFFICE),
    // Cấu hình kho, loại văn bản, người duyệt mặc định và ủy quyền; xem mọi văn bản.
    OFFICE_ADMIN(PlatformApp.OFFICE);

    private final PlatformApp app;

    AppPermission(PlatformApp app) {
        this.app = app;
    }

    public PlatformApp app() {
        return app;
    }
}
