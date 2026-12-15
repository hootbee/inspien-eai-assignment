package com.inspien.eai.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

/**
 * One SHIPMENT_TB row (carrier DB): what the carrier needs to deliver one order.
 * PK is (SHIPMENT_ID, APPLICANT_KEY).
 */
@Entity
@Table(name = "SHIPMENT_TB")
@IdClass(Shipment.Key.class)
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Shipment implements Persistable<Shipment.Key> {

    @Id
    @Column(name = "SHIPMENT_ID")
    private String shipmentId;

    @Id
    @Column(name = "APPLICANT_KEY")
    private String applicantKey;

    @Column(name = "ORDER_ID")
    private String orderId;

    @Column(name = "ITEM_ID")
    private String itemId;

    @Column(name = "ADDRESS")
    private String address;

    /** Filled by the DB default (SYSDATE), so JPA never writes it. */
    @Column(name = "CREATE_DATE", insertable = false, updatable = false)
    private LocalDateTime createDate;

    @Transient
    private boolean stored;

    @Override
    public Key getId() {
        return new Key(shipmentId, applicantKey);
    }

    /** INSERT, never merge: same reason as Order.isNew(). */
    @Override
    public boolean isNew() {
        return !stored;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private String shipmentId;
        private String applicantKey;
    }
}
