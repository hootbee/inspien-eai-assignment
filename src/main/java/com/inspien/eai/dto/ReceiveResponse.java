package com.inspien.eai.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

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

    @Getter
    @AllArgsConstructor
    public static class Rejection {
        private final String userId;
        private final String itemId;
        private final String reason;
    }
}
