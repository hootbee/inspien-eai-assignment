package com.inspien.eai.service;

import com.inspien.eai.config.ApplicantProperties;
import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Interface 3: periodic job that registers new orders with the carrier.
 *   1. read STATUS='N' orders from the shop DB (ORDER_TB)
 *   2. insert SHIPMENT_TB rows in the carrier DB, commit
 *   3. set those orders to STATUS='Y' in the shop DB, commit
 *
 * Two separate systems means no single transaction covers both: step 2 runs in the carrier DB's
 * transaction (Spring Data's saveAll is @Transactional, bound by ShipmentDbConfig), step 3 in the
 * shop DB's (OrderService.markOrdersShipped). This class has no @Transactional on purpose.
 * If step 3 fails after step 2 committed, the next run finds the shipment already exists, skips
 * the insert and only retries the status update. So an order is never shipped twice.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentService {

    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final OrderService orderService;
    private final ApplicantProperties applicant;

    /**
     * Right at startup, then shipment.interval.seconds after each run ends. Spring's scheduler has one
     * thread by default, so this never overlaps the receipt job or itself. If a run throws, Spring logs
     * the error (into error.log) and still runs the job again next time.
     */
    @Scheduled(initialDelay = 0, fixedDelayString = "${shipment.interval.seconds}", timeUnit = TimeUnit.SECONDS)
    public void registerShipments() {
        List<Order> pending = orderRepository.findByApplicantKeyAndStatusOrderByOrderId(applicant.getKey(), Order.STATUS_NEW);
        if (pending.isEmpty()) {
            return;
        }

        List<Shipment> existing = shipmentRepository.findByApplicantKeyOrderByShipmentId(applicant.getKey());
        Set<String> shippedOrderIds = existing.stream().map(Shipment::getOrderId).collect(Collectors.toSet());
        String lastShipmentId = existing.isEmpty() ? null : existing.get(existing.size() - 1).getShipmentId();
        List<Shipment> created = buildNewShipments(pending, shippedOrderIds, lastShipmentId, applicant.getKey());

        shipmentRepository.saveAll(created); // carrier DB, committed on return
        for (Shipment s : created) {
            log.info("SHIPMENT {} created for ORDER {}", s.getShipmentId(), s.getOrderId());
        }

        orderService.markOrdersShipped(pending.stream().map(Order::getOrderId).toList()); // shop DB, own transaction
        log.info("Shipment run: {} shipments created, {} orders marked shipped", created.size(), pending.size());
    }

    /** Which shipments to create: one per pending order that has none yet. Pure function, unit-tested. */
    static List<Shipment> buildNewShipments(List<Order> pending, Set<String> alreadyShipped, String lastShipmentId, String applicantKey) {
        List<Shipment> shipments = new ArrayList<>();
        String lastId = lastShipmentId;
        for (Order o : pending) {
            if (alreadyShipped.contains(o.getOrderId())) {
                log.info("ORDER {} already has a shipment, only its status will be updated", o.getOrderId());
                continue;
            }
            lastId = IdGenerator.nextId(lastId);
            shipments.add(Shipment.builder()
                    .shipmentId(lastId).applicantKey(applicantKey)
                    .orderId(o.getOrderId()).itemId(o.getItemId()).address(o.getAddress())
                    .build());
        }
        return shipments;
    }
}
