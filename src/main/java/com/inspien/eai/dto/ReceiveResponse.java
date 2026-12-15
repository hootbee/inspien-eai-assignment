package com.inspien.eai.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Response of POST /orders, turned into JSON by Spring (Jackson reads the getters). */
@Getter
@AllArgsConstructor
public class ReceiveResponse {

    private final String requestId;
    private final int receivedItems;
    private final int savedCount;
    private final int rejectedCount;
    private final List<SavedOrder> saved;
    private final List<Rejection> rejected;

    @Getter
    @AllArgsConstructor
    public static class SavedOrder {
        private final String orderId;
        private final String userId;
        private final String itemId;
    }

    /** An ITEM (or HEADER) that was not saved, and why. itemId is null for HEADER problems. */
    @Getter
    @AllArgsConstructor
    public static class Rejection {
        private final String userId;
        private final String itemId;
        private final String reason;
    }
}
