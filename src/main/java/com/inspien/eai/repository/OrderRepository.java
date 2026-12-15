package com.inspien.eai.repository;

import com.inspien.eai.domain.Order;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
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
    /** Set by interface 3 once the order is in SHIPMENT_TB. */
    public static final String STATUS_SHIPPED = "Y";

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

    /** All orders of this applicant, oldest first. */
    public List<Order> findAll(Connection conn) throws SQLException {
        return find(conn, "", null);
    }

    /** Orders in one STATUS, oldest first. */
    public List<Order> findByStatus(Connection conn, String status) throws SQLException {
        return find(conn, " AND STATUS = ?", status);
    }

    private List<Order> find(Connection conn, String extraCondition, String param) throws SQLException {
        List<Order> orders = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT ORDER_ID, USER_ID, ITEM_ID, NAME, ADDRESS, ITEM_NAME, PRICE, STATUS, CREATE_TIME"
                        + " FROM ORDER_TB WHERE APPLICANT_KEY = ?" + extraCondition + " ORDER BY ORDER_ID")) {
            ps.setString(1, applicantKey);
            if (param != null) {
                ps.setString(2, param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp created = rs.getTimestamp(9);
                    orders.add(new Order(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                            created == null ? null : created.toLocalDateTime()));
                }
            }
        }
        return orders;
    }

    /** Moves orders from one STATUS to another; rows not in `from` are left alone. */
    public void updateStatus(Connection conn, List<String> orderIds, String from, String to) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE ORDER_TB SET STATUS = ? WHERE APPLICANT_KEY = ? AND ORDER_ID = ? AND STATUS = ?")) {
            for (String id : orderIds) {
                ps.setString(1, to);
                ps.setString(2, applicantKey);
                ps.setString(3, id);
                ps.setString(4, from);
                ps.addBatch();
            }
            ps.executeBatch();
        }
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
