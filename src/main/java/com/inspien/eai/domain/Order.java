package com.inspien.eai.domain;

/** One ORDER_TB row: an ITEM joined with its customer HEADER. */
public record Order(String orderId, String userId, String itemId, String name, String address,
                    String itemName, String price) {

    /** ORDER_ID is assigned only right before insert, inside the DB transaction. */
    public Order withOrderId(String id) {
        return new Order(id, userId, itemId, name, address, itemName, price);
    }
}
