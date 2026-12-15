package com.inspien.eai.repository;

import com.inspien.eai.domain.Shipment;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SHIPMENT_TB (carrier DB) over the carrier's JdbcTemplate. Every query filters by APPLICANT_KEY.
 * CREATE_DATE is filled by the DB default (SYSDATE).
 */
@Repository
public class ShipmentRepository {

    private final JdbcTemplate jdbc;
    private final String applicantKey;

    public ShipmentRepository(@Qualifier("shipment") JdbcTemplate jdbc, @Value("${applicant.key}") String applicantKey) {
        this.jdbc = jdbc;
        this.applicantKey = applicantKey;
    }

    /** Current max SHIPMENT_ID, or null when no shipments yet. */
    public String findMaxShipmentId() {
        return jdbc.queryForObject("SELECT MAX(SHIPMENT_ID) FROM SHIPMENT_TB WHERE APPLICANT_KEY = ?", String.class, applicantKey);
    }

    /** ORDER_IDs that already have a shipment, so an order is never shipped twice. */
    public Set<String> findShippedOrderIds() {
        return new HashSet<>(jdbc.queryForList("SELECT ORDER_ID FROM SHIPMENT_TB WHERE APPLICANT_KEY = ?", String.class, applicantKey));
    }

    /** All shipments of this applicant, oldest first. */
    public List<Shipment> findAll() {
        return jdbc.query("SELECT SHIPMENT_ID, ORDER_ID, ITEM_ID, ADDRESS, CREATE_DATE FROM SHIPMENT_TB"
                        + " WHERE APPLICANT_KEY = ? ORDER BY SHIPMENT_ID",
                (rs, rowNum) -> {
                    Timestamp created = rs.getTimestamp("CREATE_DATE");
                    return new Shipment(rs.getString("SHIPMENT_ID"), rs.getString("ORDER_ID"), rs.getString("ITEM_ID"),
                            rs.getString("ADDRESS"), created == null ? null : created.toLocalDateTime());
                }, applicantKey);
    }

    public void insertAll(List<Shipment> shipments) {
        if (shipments.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO SHIPMENT_TB (SHIPMENT_ID, APPLICANT_KEY, ORDER_ID, ITEM_ID, ADDRESS) VALUES (?, ?, ?, ?, ?)",
                shipments.stream().map(s -> new Object[] {s.shipmentId(), applicantKey, s.orderId(), s.itemId(), s.address()}).toList());
    }
}
