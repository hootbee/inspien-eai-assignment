package com.inspien.eai.service;

import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Requirement 4: "which order got how far". Builds each order's progress live from the
 * three systems it passes through, so there is no extra state to keep in sync:
 *   ORDER_TB (received, STATUS) -> FTP listing (receipt) -> SHIPMENT_TB (shipment)
 *
 * What went wrong (rejected items, failed uploads, aborted runs) is in logs/error.log.
 */
public class OrderStatusService {

    /** One order's progress. receiptUploaded is null when the FTP server could not be reached. */
    public record OrderStatus(Order order, String receiptFile, Boolean receiptUploaded, Shipment shipment) {

        /** COMPLETED, or what the order is still waiting for. */
        public String stage() {
            List<String> waiting = new ArrayList<>();
            if (receiptUploaded == null) {
                waiting.add("RECEIPT(unknown)");
            } else if (!receiptUploaded) {
                waiting.add("RECEIPT");
            }
            if (shipment == null) {
                waiting.add("SHIPMENT");
            } else if (OrderRepository.STATUS_NEW.equals(order.status())) {
                waiting.add("STATUS_UPDATE"); // shipment exists, next shipment run sets STATUS to Y
            }
            return waiting.isEmpty() ? "COMPLETED" : "WAITING " + String.join(", ", waiting);
        }
    }

    /** ftpError is null when the receipt check worked. */
    public record Report(List<OrderStatus> orders, String ftpError) {

        public Map<String, Long> countByStage() {
            return orders.stream().collect(Collectors.groupingBy(OrderStatus::stage, TreeMap::new, Collectors.counting()));
        }
    }

    private final Database orderDb;
    private final Database shipmentDb;
    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final FtpUploader ftpUploader;
    private final ReceiptService receiptService;

    public OrderStatusService(Database orderDb, Database shipmentDb, OrderRepository orderRepository,
                              ShipmentRepository shipmentRepository, FtpUploader ftpUploader, ReceiptService receiptService) {
        this.orderDb = orderDb;
        this.shipmentDb = shipmentDb;
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
        this.ftpUploader = ftpUploader;
        this.receiptService = receiptService;
    }

    /** @param orderId one order, or null for all */
    // ponytail: reads every order, shipment and FTP name per call; fine for hundreds, add paging if it grows
    public Report report(String orderId) throws SQLException {
        List<Order> orders;
        try (Connection conn = orderDb.open()) {
            orders = orderRepository.findAll(conn);
        }
        if (orderId != null) {
            orders = orders.stream().filter(o -> o.orderId().equals(orderId)).toList();
        }
        Map<String, Shipment> shipmentByOrder;
        try (Connection conn = shipmentDb.open()) {
            shipmentByOrder = shipmentRepository.findAll(conn).stream()
                    .collect(Collectors.toMap(Shipment::orderId, Function.identity(), (a, b) -> a));
        }
        Set<String> ftpFiles = null;
        String ftpError = null;
        try (FtpUploader.Session ftp = ftpUploader.open()) {
            ftpFiles = ftp.listFileNames();
        } catch (IOException e) {
            ftpError = e.getMessage(); // still show DB progress when FTP is down
        }

        List<OrderStatus> statuses = new ArrayList<>();
        for (Order o : orders) {
            String file = receiptService.fileName(o);
            statuses.add(new OrderStatus(o, file, ftpFiles == null ? null : ftpFiles.contains(file), shipmentByOrder.get(o.orderId())));
        }
        return new Report(statuses, ftpError);
    }
}
