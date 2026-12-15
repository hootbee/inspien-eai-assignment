package com.inspien.eai.repository;

import com.inspien.eai.domain.Order;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * ORDER_TB (shop DB) over JdbcTemplate. Every query filters by APPLICANT_KEY (part of the composite PK).
 *
 * No Connection handling here: inside a transaction started by the service (TransactionTemplate),
 * JdbcTemplate automatically uses that transaction's connection.
 * CREATE_TIME is filled by the DB default (SYSDATE).
 */
@Repository
public class OrderRepository {

    /** Set by interface 1; interface 3 picks these up for shipment. */
    public static final String STATUS_NEW = "N";
    /** Set by interface 3 once the order is in SHIPMENT_TB. */
    public static final String STATUS_SHIPPED = "Y";

    private static final String SELECT_ORDER =
            "SELECT ORDER_ID, USER_ID, ITEM_ID, NAME, ADDRESS, ITEM_NAME, PRICE, STATUS, CREATE_TIME FROM ORDER_TB";

    private final JdbcTemplate jdbc;
    private final String applicantKey;

    public OrderRepository(JdbcTemplate jdbc, @Value("${applicant.key}") String applicantKey) {
        this.jdbc = jdbc;
        this.applicantKey = applicantKey;
    }

    /** Current max ORDER_ID, or null when no orders yet. IDs are fixed width, so string MAX works. */
    public String findMaxOrderId() {
        return jdbc.queryForObject("SELECT MAX(ORDER_ID) FROM ORDER_TB WHERE APPLICANT_KEY = ?", String.class, applicantKey);
    }

    /** "USER_ID|ITEM_ID" of every stored order, used to reject re-sent orders. */
    public Set<String> findUserItemKeys() {
        return new HashSet<>(jdbc.query("SELECT USER_ID, ITEM_ID FROM ORDER_TB WHERE APPLICANT_KEY = ?",
                (rs, rowNum) -> rs.getString(1) + "|" + rs.getString(2), applicantKey));
    }

    /** All orders of this applicant, oldest first. */
    public List<Order> findAll() {
        return jdbc.query(SELECT_ORDER + " WHERE APPLICANT_KEY = ? ORDER BY ORDER_ID", OrderRepository::toOrder, applicantKey);
    }

    /** Orders in one STATUS, oldest first. */
    public List<Order> findByStatus(String status) {
        return jdbc.query(SELECT_ORDER + " WHERE APPLICANT_KEY = ? AND STATUS = ? ORDER BY ORDER_ID",
                OrderRepository::toOrder, applicantKey, status);
    }

    /** Moves orders from one STATUS to another; rows not in `from` are left alone. */
    public void updateStatus(List<String> orderIds, String from, String to) {
        if (orderIds.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("UPDATE ORDER_TB SET STATUS = ? WHERE APPLICANT_KEY = ? AND ORDER_ID = ? AND STATUS = ?",
                orderIds.stream().map(id -> new Object[] {to, applicantKey, id, from}).toList());
    }

    public void insertAll(List<Order> orders) {
        if (orders.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO ORDER_TB (ORDER_ID, APPLICANT_KEY, USER_ID, ITEM_ID, NAME, ADDRESS, ITEM_NAME, PRICE, STATUS)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                orders.stream().map(o -> new Object[] {o.orderId(), applicantKey, o.userId(), o.itemId(),
                        o.name(), o.address(), o.itemName(), o.price(), STATUS_NEW}).toList());
    }

    /** One result row -> Order. */
    private static Order toOrder(ResultSet rs, int rowNum) throws SQLException {
        Timestamp created = rs.getTimestamp("CREATE_TIME");
        return new Order(rs.getString("ORDER_ID"), rs.getString("USER_ID"), rs.getString("ITEM_ID"),
                rs.getString("NAME"), rs.getString("ADDRESS"), rs.getString("ITEM_NAME"), rs.getString("PRICE"),
                rs.getString("STATUS"), created == null ? null : created.toLocalDateTime());
    }
}
