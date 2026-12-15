package com.inspien.eai.repository;

import com.inspien.eai.domain.Shipment;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * SHIPMENT_TB (carrier DB) over JDBC. Every query filters by APPLICANT_KEY.
 * CREATE_DATE is filled by the DB default (SYSDATE).
 */
public class ShipmentRepository {

    private final String applicantKey;

    public ShipmentRepository(String applicantKey) {
        this.applicantKey = applicantKey;
    }

    /** Current max SHIPMENT_ID, or null when no shipments yet. */
    public String findMaxShipmentId(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MAX(SHIPMENT_ID) FROM SHIPMENT_TB WHERE APPLICANT_KEY = ?")) {
            ps.setString(1, applicantKey);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    /** ORDER_IDs that already have a shipment, so an order is never shipped twice. */
    public Set<String> findShippedOrderIds(Connection conn) throws SQLException {
        Set<String> ids = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT ORDER_ID FROM SHIPMENT_TB WHERE APPLICANT_KEY = ?")) {
            ps.setString(1, applicantKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getString(1));
                }
            }
        }
        return ids;
    }

    public void insertAll(Connection conn, List<Shipment> shipments) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO SHIPMENT_TB (SHIPMENT_ID, APPLICANT_KEY, ORDER_ID, ITEM_ID, ADDRESS) VALUES (?, ?, ?, ?, ?)")) {
            for (Shipment s : shipments) {
                ps.setString(1, s.shipmentId());
                ps.setString(2, applicantKey);
                ps.setString(3, s.orderId());
                ps.setString(4, s.itemId());
                ps.setString(5, s.address());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
