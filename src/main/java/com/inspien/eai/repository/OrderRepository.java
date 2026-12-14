package com.inspien.eai.repository;

import com.inspien.eai.domain.Order;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * ORDER_TB over JDBC. Every query filters by APPLICANT_KEY (part of the composite PK).
 *
 * Methods take the Connection as a parameter so the service decides the transaction
 * boundary (what Spring's @Transactional does behind the scenes).
 * CREATE_TIME is filled by the DB default (SYSDATE).
 */
public class OrderRepository {

    /** Set by interface 1; interface 3 picks these up for shipment. */
    public static final String STATUS_NEW = "N";

    private final String applicantKey;

    public OrderRepository(String applicantKey) {
        this.applicantKey = applicantKey;
    }

    /** Current max ORDER_ID, or null when no orders yet. IDs are fixed width, so string MAX works. */
    public String findMaxOrderId(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MAX(ORDER_ID) FROM ORDER_TB WHERE APPLICANT_KEY = ?")) {
            ps.setString(1, applicantKey);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    /** "USER_ID|ITEM_ID" of every stored order, used to reject re-sent orders. */
    public Set<String> findUserItemKeys(Connection conn) throws SQLException {
        Set<String> keys = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT USER_ID, ITEM_ID FROM ORDER_TB WHERE APPLICANT_KEY = ?")) {
            ps.setString(1, applicantKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    keys.add(rs.getString(1) + "|" + rs.getString(2));
                }
            }
        }
        return keys;
    }

    public void insertAll(Connection conn, List<Order> orders) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO ORDER_TB (ORDER_ID, APPLICANT_KEY, USER_ID, ITEM_ID, NAME, ADDRESS, ITEM_NAME, PRICE, STATUS)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (Order o : orders) {
                ps.setString(1, o.orderId());
                ps.setString(2, applicantKey);
                ps.setString(3, o.userId());
                ps.setString(4, o.itemId());
                ps.setString(5, o.name());
                ps.setString(6, o.address());
                ps.setString(7, o.itemName());
                ps.setString(8, o.price());
                ps.setString(9, STATUS_NEW);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
