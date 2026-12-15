package com.inspien.eai.service;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Interface 3: periodic job that registers new orders with the carrier.
 *   1. read STATUS='N' orders from the shop DB (ORDER_TB)
 *   2. insert SHIPMENT_TB rows in the carrier DB, commit
 *   3. set those orders to STATUS='Y' in the shop DB, commit
 *
 * Two separate systems means no single transaction covers both (one @Transactional or
 * TransactionTemplate binds one DB). If step 3 fails after step 2 committed, the next run finds
 * the shipment already exists, skips the insert and only retries the status update.
 * So an order is never shipped twice.
 */
@Service
public class ShipmentService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);

    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final TransactionTemplate orderTransaction;
    private final TransactionTemplate shipmentTransaction;

    public ShipmentService(OrderRepository orderRepository, ShipmentRepository shipmentRepository,
                           TransactionTemplate orderTransaction,
                           @Qualifier("shipment") TransactionTemplate shipmentTransaction) {
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
        this.orderTransaction = orderTransaction;
        this.shipmentTransaction = shipmentTransaction;
    }

    /**
     * Right at startup, then shipment.interval.seconds after each run ends. Spring's scheduler has one
     * thread by default, so this never overlaps the receipt job or itself.
     */
    @Scheduled(initialDelay = 0, fixedDelayString = "${shipment.interval.seconds}", timeUnit = TimeUnit.SECONDS)
    public void shipNewOrders() {
        List<Order> pending = orderRepository.findByStatus(OrderRepository.STATUS_NEW);
        if (pending.isEmpty()) {
            return;
        }

        List<Shipment> created = shipmentTransaction.execute(status -> {
            List<Shipment> plan = plan(pending, shipmentRepository.findShippedOrderIds(), shipmentRepository.findMaxShipmentId());
            shipmentRepository.insertAll(plan);
            return plan;
        });
        for (Shipment s : created) {
            log.info("SHIPMENT {} created for ORDER {}", s.shipmentId(), s.orderId());
        }

        List<String> orderIds = pending.stream().map(Order::orderId).toList();
        orderTransaction.executeWithoutResult(status ->
                orderRepository.updateStatus(orderIds, OrderRepository.STATUS_NEW, OrderRepository.STATUS_SHIPPED));
        for (String id : orderIds) {
            log.info("ORDER {} status {} -> {}", id, OrderRepository.STATUS_NEW, OrderRepository.STATUS_SHIPPED);
        }
        log.info("Shipment run: {} shipments created, {} orders marked shipped", created.size(), orderIds.size());
    }

    /** Which shipments to create: one per pending order that has none yet. Pure function, unit-tested. */
    static List<Shipment> plan(List<Order> pending, Set<String> alreadyShipped, String lastShipmentId) {
        List<Shipment> shipments = new ArrayList<>();
        String lastId = lastShipmentId;
        for (Order o : pending) {
            if (alreadyShipped.contains(o.orderId())) {
                log.info("ORDER {} already has a shipment, only its status will be updated", o.orderId());
                continue;
            }
            lastId = IdGenerator.next(lastId);
            shipments.add(new Shipment(lastId, o.orderId(), o.itemId(), o.address(), null));
        }
        return shipments;
    }
}
