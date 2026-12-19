package com.inspien.eai.repository;

import com.inspien.eai.domain.Order;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Order.Key> {

    List<Order> findByApplicantKeyOrderByOrderId(String applicantKey);

    List<Order> findByApplicantKeyAndStatusOrderByOrderId(String applicantKey, String status);
}
