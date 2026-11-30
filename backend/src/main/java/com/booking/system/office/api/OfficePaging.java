package com.booking.system.office.api;

/** Caps client-sent paging so no list is unbounded. */
final class OfficePaging {

    private static final int MAX_SIZE = 100;
    private static final int MAX_PAGE = 100_000;

    private OfficePaging() {
    }

    static int page(int requested) {
        return Math.clamp(requested, 0, MAX_PAGE);
    }

    static int size(int requested) {
        return Math.clamp(requested, 1, MAX_SIZE);
    }
}
