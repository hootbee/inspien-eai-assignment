package com.inspien.eai.domain;

/** One SHIPMENT_TB row: what the carrier needs to deliver one order. */
public record Shipment(String shipmentId, String orderId, String itemId, String address) {}
