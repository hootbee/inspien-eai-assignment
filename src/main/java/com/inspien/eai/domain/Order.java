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

@Entity
@Table(name = "ORDER_TB")
@IdClass(Order.Key.class)
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Order implements Persistable<Order.Key> {

    public static final String STATUS_NEW = "N";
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

    @Column(name = "CREATE_TIME", insertable = false, updatable = false)
    private LocalDateTime createTime;

    @Transient
    private boolean stored;

    public void assignId(String orderId, String applicantKey) {
        this.orderId = orderId;
        this.applicantKey = applicantKey;
    }

    public void markShipped() {
        this.status = STATUS_SHIPPED;
    }

    @Override
    public Key getId() {
        return new Key(orderId, applicantKey);
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private String orderId;
        private String applicantKey;
    }
}
