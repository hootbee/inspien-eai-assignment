package com.inspien.eai.service;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Interface 3: periodic job that registers new orders with the carrier.
 *   1. read STATUS='N' orders from the shop DB (ORDER_TB)
 *   2. insert SHIPMENT_TB rows in the carrier DB, commit
 *   3. set those orders to STATUS='Y' in the shop DB, commit
 *
 * Two separate systems means no single transaction covers both. If step 3 fails after
 * step 2 committed, the next run finds the shipment already exists, skips the insert
 * and only retries the status update. So an order is never shipped twice.
 */
public class ShipmentService {

    private static final Logger log = Logger.getLogger(ShipmentService.class.getSimpleName());

    private final Database orderDb;
    private final Database shipmentDb;
    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;

    public ShipmentService(Database orderDb, Database shipmentDb,
                           OrderRepository orderRepository, ShipmentRepository shipmentRepository) {
        this.orderDb = orderDb;
        this.shipmentDb = shipmentDb;
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
    }

    /** Background job: never throws, because an uncaught exception would silently stop a scheduled task. */
    public void shipNewOrders() {
        try {
            List<Order> pending;
            try (Connection conn = orderDb.open()) {
                pending = orderRepository.findByStatus(conn, OrderRepository.STATUS_NEW);
            }
            if (pending.isEmpty()) {
                return;
            }

            List<Shipment> created;
            try (Connection conn = shipmentDb.open()) {
                conn.setAutoCommit(false);
                try {
                    created = plan(pending, shipmentRepository.findShippedOrderIds(conn),
                            shipmentRepository.findMaxShipmentId(conn));
                    shipmentRepository.insertAll(conn, created);
                    conn.commit();
                } catch (SQLException | RuntimeException e) {
                    conn.rollback();
                    throw e;
                }
            }
            for (Shipment s : created) {
                log.info("SHIPMENT " + s.shipmentId() + " created for ORDER " + s.orderId());
            }

            List<String> orderIds = pending.stream().map(Order::orderId).toList();
            try (Connection conn = orderDb.open()) {
                conn.setAutoCommit(false);
                try {
                    orderRepository.updateStatus(conn, orderIds, OrderRepository.STATUS_NEW, OrderRepository.STATUS_SHIPPED);
                    conn.commit();
                } catch (SQLException | RuntimeException e) {
                    conn.rollback();
                    throw e;
                }
            }
            for (String id : orderIds) {
                log.info("ORDER " + id + " status " + OrderRepository.STATUS_NEW + " -> " + OrderRepository.STATUS_SHIPPED);
            }
            log.info("Shipment run: " + created.size() + " shipments created, " + orderIds.size() + " orders marked shipped");
        } catch (Exception e) {
            log.log(Level.WARNING, "Shipment run aborted, retry next run", e);
        }
    }

    /** Which shipments to create: one per pending order that has none yet. Pure function, unit-tested. */
    static List<Shipment> plan(List<Order> pending, Set<String> alreadyShipped, String lastShipmentId) {
        List<Shipment> shipments = new ArrayList<>();
        String lastId = lastShipmentId;
        for (Order o : pending) {
            if (alreadyShipped.contains(o.orderId())) {
                log.info("ORDER " + o.orderId() + " already has a shipment, only its status will be updated");
                continue;
            }
            lastId = IdGenerator.next(lastId);
            shipments.add(new Shipment(lastId, o.orderId(), o.itemId(), o.address(), null));
        }
        return shipments;
    }
}
