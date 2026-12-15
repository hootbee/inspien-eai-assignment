package com.inspien.eai.domain;

import java.time.LocalDateTime;

/**
 * One SHIPMENT_TB row: what the carrier needs to deliver one order.
 * createDate is set by the DB (SYSDATE), so it is null until the row is read back.
 */
public record Shipment(String shipmentId, String orderId, String itemId, String address, LocalDateTime createDate) {}
