package com.inspien.eai.repository;

import com.inspien.eai.domain.Order;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * ORDER_TB (shop DB). Spring Data JPA writes the implementation; the SQL comes from the method names.
 * Inherited: save, saveAll, saveAllAndFlush, findById, findAllById, ...
 */
public interface OrderRepository extends JpaRepository<Order, Order.Key> {

    /** All orders of one applicant, oldest first. */
    List<Order> findByApplicantKeyOrderByOrderId(String applicantKey);

    /** Orders of one applicant in one STATUS, oldest first. */
    List<Order> findByApplicantKeyAndStatusOrderByOrderId(String applicantKey, String status);
}
