package com.inspien.eai.domain;

import java.time.LocalDateTime;

/**
 * One ORDER_TB row: an ITEM joined with its customer HEADER.
 * status and createTime are set on insert (N, SYSDATE), so they are null until the row is read back.
 */
public record Order(String orderId, String userId, String itemId, String name, String address,
                    String itemName, String price, String status, LocalDateTime createTime) {

    /** ORDER_ID is assigned only right before insert, inside the DB transaction. */
    public Order withOrderId(String id) {
        return new Order(id, userId, itemId, name, address, itemName, price, status, createTime);
    }
}
