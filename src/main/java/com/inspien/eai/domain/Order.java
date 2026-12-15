package com.inspien.eai.domain;

import java.time.LocalDateTime;

/**
 * One ORDER_TB row: an ITEM joined with its customer HEADER.
 * createTime is set by the DB (SYSDATE), so it is null until the row is read back.
 */
public record Order(String orderId, String userId, String itemId, String name, String address,
                    String itemName, String price, LocalDateTime createTime) {

    /** ORDER_ID is assigned only right before insert, inside the DB transaction. */
    public Order withOrderId(String id) {
        return new Order(id, userId, itemId, name, address, itemName, price, createTime);
    }
}
