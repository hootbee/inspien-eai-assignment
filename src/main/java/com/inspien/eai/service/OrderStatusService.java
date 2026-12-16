package com.inspien.eai.service;

import com.inspien.eai.client.FtpUploader;
import com.inspien.eai.config.ApplicantProperties;
import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.dto.StatusResponse.OrderView;
import com.inspien.eai.dto.StatusResponse.ReceiptView;
import com.inspien.eai.dto.StatusResponse.ShipmentView;
import com.inspien.eai.dto.StatusResponse;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.repository.ShipmentRepository;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Requirement 4: "which order got how far". Builds each order's progress live from the
 * three systems it passes through, so there is no extra state to keep in sync:
 *   ORDER_TB (received, STATUS) -> FTP listing (receipt) -> SHIPMENT_TB (shipment)
 *
 * What went wrong (rejected items, failed uploads, aborted runs) is in logs/error.log.
 */
@Service
@RequiredArgsConstructor
public class OrderStatusService {

    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;
    private final FtpUploader ftpUploader;
    private final ReceiptService receiptService;
    private final ApplicantProperties applicant;

    /** @param orderId one order, or null for all */
    // ponytail: reads every shipment and FTP name per call; fine for hundreds, add paging if it grows
    public StatusResponse getOrderStatus(String orderId) {
        List<Order> orders = orderId == null
                ? orderRepository.findByApplicantKeyOrderByOrderId(applicant.getKey())
                : orderRepository.findById(new Order.Key(orderId, applicant.getKey())).map(List::of).orElse(List.of());
        Map<String, Shipment> shipmentByOrder = shipmentRepository.findByApplicantKeyOrderByShipmentId(applicant.getKey()).stream()
                .collect(Collectors.toMap(Shipment::getOrderId, Function.identity(), (a, b) -> a));
        Set<String> ftpFiles = null;
        String ftpError = null;
        try (FtpUploader.Session ftp = ftpUploader.open()) {
            ftpFiles = ftp.listFileNames();
        } catch (IOException e) {
            ftpError = e.getMessage(); // still show DB progress when FTP is down
        }

        List<OrderView> views = new ArrayList<>();
        for (Order o : orders) {
            String file = receiptService.fileName(o);
            Boolean uploaded = ftpFiles == null ? null : ftpFiles.contains(file);
            Shipment s = shipmentByOrder.get(o.getOrderId());
            views.add(new OrderView(o.getOrderId(), o.getUserId(), o.getItemId(), formatTime(o.getCreateTime()), o.getStatus(),
                    new ReceiptView(file, uploaded),
                    s == null ? null : new ShipmentView(s.getShipmentId(), formatTime(s.getCreateDate())),
                    decideStage(o, uploaded, s)));
        }
        Map<String, Long> countByStage = views.stream()
                .collect(Collectors.groupingBy(OrderView::getStage, TreeMap::new, Collectors.counting()));
        return new StatusResponse(views.size(), countByStage, ftpError, views);
    }

    /** COMPLETED, or what the order is still waiting for. receiptUploaded null = FTP unreachable. */
    static String decideStage(Order order, Boolean receiptUploaded, Shipment shipment) {
        List<String> waiting = new ArrayList<>();
        if (receiptUploaded == null) {
            waiting.add("RECEIPT(unknown)");
        } else if (!receiptUploaded) {
            waiting.add("RECEIPT");
        }
        if (shipment == null) {
            waiting.add("SHIPMENT");
        } else if (Order.STATUS_NEW.equals(order.getStatus())) {
            waiting.add("STATUS_UPDATE"); // shipment exists, next shipment run sets STATUS to Y
        }
        return waiting.isEmpty() ? "COMPLETED" : "WAITING " + String.join(", ", waiting);
    }

    private static String formatTime(LocalDateTime time) {
        return time == null ? null : ReceiptService.DATE_TIME.format(time);
    }
}
