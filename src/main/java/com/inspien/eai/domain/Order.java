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
 * One ORDER_TB row: an ITEM joined with its customer HEADER.
 * PK is (ORDER_ID, APPLICANT_KEY), mapped with @IdClass.
 */
@Entity
@Table(name = "ORDER_TB")
@IdClass(Order.Key.class)
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA creates entities through this
@AllArgsConstructor(access = AccessLevel.PRIVATE)  // used by @Builder
public class Order implements Persistable<Order.Key> {

    /** Set by interface 1; interface 3 picks these up for shipment. */
    public static final String STATUS_NEW = "N";
    /** Set by interface 3 once the order is in SHIPMENT_TB. */
    public static final String STATUS_SHIPPED = "Y";

    @Id
    @Column(name = "ORDER_ID")
    private String orderId;

    @Id
    @Column(name = "APPLICANT_KEY")
    private String applicantKey;

    @Column(name = "USER_ID")
    private String userId;

    @Column(name = "ITEM_ID")
    private String itemId;

    @Column(name = "NAME")
    private String name;

    @Column(name = "ADDRESS")
    private String address;

    @Column(name = "ITEM_NAME")
    private String itemName;

    @Column(name = "PRICE")
    private String price;

    @Column(name = "STATUS")
    private String status;

    /** Filled by the DB default (SYSDATE), so JPA never writes it. */
    @Column(name = "CREATE_TIME", insertable = false, updatable = false)
    private LocalDateTime createTime;

    /** See isNew(). */
    @Transient
    private boolean stored;

    /** ORDER_ID is assigned only right before saving, inside the DB transaction. */
    public void assignId(String orderId, String applicantKey) {
        this.orderId = orderId;
        this.applicantKey = applicantKey;
    }

    /** Interface 3. JPA sees the change (dirty checking) and writes an UPDATE at commit. */
    public void markShipped() {
        this.status = STATUS_SHIPPED;
    }

    @Override
    public Key getId() {
        return new Key(orderId, applicantKey);
    }

    /**
     * Our IDs are assigned by the app, so Spring Data cannot tell a new order from a stored one
     * by "is the ID null?". It would call merge(): SELECT, then UPDATE if the row exists. If two
     * requests ever picked the same ORDER_ID, the second would overwrite the first order.
     * Saying "new" makes it persist(): a plain INSERT, which fails on the duplicate PK instead.
     */
    @Override
    public boolean isNew() {
        return !stored;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    /** Composite PK class required by @IdClass: same field names as the @Id fields. */
    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private String orderId;
        private String applicantKey;
    }
}
