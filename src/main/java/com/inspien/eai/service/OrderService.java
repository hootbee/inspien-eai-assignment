package com.inspien.eai.service;

import com.inspien.eai.config.ApplicantProperties;
import com.inspien.eai.domain.Order;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.service.OrderXmlParser.Header;
import com.inspien.eai.service.OrderXmlParser.Item;
import com.inspien.eai.service.OrderXmlParser.Parsed;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Interface 1 business logic: order XML -> validated orders -> ORDER_TB.
 *
 * Partial processing: valid orders are saved, invalid ones are rejected with a reason
 * (logged and returned to the caller). Bad data never reaches ORDER_TB.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final int MAX_BYTES = 100; // every column is VARCHAR2(100 BYTE), DB charset AL32UTF8

    /** An ITEM (or HEADER) that was not saved, and why. itemId is null for HEADER problems. */
    @Getter
    @AllArgsConstructor
    public static class Rejection {
        private final String userId;
        private final String itemId;
        private final String reason;
    }

    @Getter
    @AllArgsConstructor
    public static class Result {
        private final String requestId;
        private final int receivedItems;
        private final List<Order> saved;
        private final List<Rejection> rejected;
    }

    /** Outcome of validation: orders still without ORDER_ID, plus rejections. */
    @Getter
    @AllArgsConstructor
    static class Validated {
        private final List<Order> orders;
        private final List<Rejection> rejected;
    }

    private final OrderRepository orderRepository;
    private final OrderXmlParser parser;
    private final ApplicantProperties applicant;

    /**
     * One transaction: all valid orders of the request are saved, or none (rollback on any exception).
     *
     * ORDER_ID is MAX + 1 and Tomcat runs requests in parallel, so two requests at the same moment could
     * pick the same ID. Then the PK makes the second INSERT fail, its whole request rolls back, and the
     * caller gets 409 and sends it again (ApiExceptionHandler). No duplicate and no half-saved request.
     */
    // ponytail: fine for this traffic; use a DB sequence if concurrent orders become common
    @Transactional
    public Result receive(String xml) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        Parsed parsed = parser.parse(xml);
        log.info("[{}] received {} HEADER, {} ITEM", requestId, parsed.getHeaders().size(), parsed.getItems().size());

        List<Order> stored = orderRepository.findByApplicantKeyOrderByOrderId(applicant.getKey());
        Set<String> storedKeys = stored.stream().map(o -> o.getUserId() + "|" + o.getItemId()).collect(Collectors.toSet());
        Validated validated = validate(parsed, storedKeys);

        String lastId = stored.isEmpty() ? null : stored.get(stored.size() - 1).getOrderId(); // sorted by ORDER_ID
        for (Order order : validated.getOrders()) {
            lastId = IdGenerator.next(lastId);
            order.assignId(lastId, applicant.getKey());
        }
        // Flush now, not at commit: a failing INSERT shows up here, before anything is logged as saved.
        orderRepository.saveAllAndFlush(validated.getOrders());

        for (Order o : validated.getOrders()) {
            log.info("[{}] ORDER {} saved (user={}, item={})", requestId, o.getOrderId(), o.getUserId(), o.getItemId());
        }
        for (Rejection r : validated.getRejected()) {
            log.warn("[{}] REJECTED user={}, item={}: {}", requestId, r.getUserId(), r.getItemId(), r.getReason());
        }
        log.info("[{}] done: saved {}, rejected {}", requestId, validated.getOrders().size(), validated.getRejected().size());
        return new Result(requestId, parsed.getItems().size(), validated.getOrders(), validated.getRejected());
    }

    /**
     * Interface 3, last step: STATUS N -> Y. Loads the orders and changes them; JPA writes the
     * UPDATEs at commit (dirty checking). Orders that are no longer N are left alone.
     */
    @Transactional
    public void markShipped(List<String> orderIds) {
        List<Order.Key> keys = orderIds.stream().map(id -> new Order.Key(id, applicant.getKey())).toList();
        for (Order order : orderRepository.findAllById(keys)) {
            if (Order.STATUS_NEW.equals(order.getStatus())) {
                order.markShipped();
                log.info("ORDER {} status {} -> {}", order.getOrderId(), Order.STATUS_NEW, Order.STATUS_SHIPPED);
            }
        }
    }

    /** Joins each ITEM to its HEADER by USER_ID and checks the data. Pure function, unit-tested. */
    static Validated validate(Parsed parsed, Set<String> storedUserItemKeys) {
        List<Rejection> rejected = new ArrayList<>();

        Map<String, Header> headerByUser = new HashMap<>();
        for (Header h : parsed.getHeaders()) {
            String problem = firstProblem(h.getUserId(), h.getName(), h.getAddress());
            if (problem != null) {
                rejected.add(new Rejection(h.getUserId(), null, "HEADER " + problem));
            } else if (headerByUser.putIfAbsent(h.getUserId(), h) != null) {
                rejected.add(new Rejection(h.getUserId(), null, "duplicate HEADER for USER_ID, first one used"));
            }
        }

        List<Order> orders = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>(storedUserItemKeys);
        Set<String> usersWithItems = new HashSet<>();
        for (Item i : parsed.getItems()) {
            usersWithItems.add(i.getUserId());
            Header h = headerByUser.get(i.getUserId());
            String problem = firstProblem(i.getUserId(), i.getItemId(), i.getItemName(), i.getPrice());
            if (problem == null && !i.getPrice().matches("\\d+")) {
                problem = "PRICE is not a number: " + i.getPrice();
            }
            if (problem == null && h == null) {
                problem = "no HEADER for USER_ID, NAME and ADDRESS unknown";
            }
            if (problem == null && !seenKeys.add(i.getUserId() + "|" + i.getItemId())) {
                problem = "already received (same USER_ID and ITEM_ID)";
            }
            if (problem != null) {
                rejected.add(new Rejection(i.getUserId(), i.getItemId(), problem));
            } else {
                orders.add(Order.builder()
                        .userId(i.getUserId()).itemId(i.getItemId())
                        .name(h.getName()).address(h.getAddress())
                        .itemName(i.getItemName()).price(i.getPrice())
                        .status(Order.STATUS_NEW)
                        .build());
            }
        }

        for (String userId : headerByUser.keySet()) {
            if (!usersWithItems.contains(userId)) {
                rejected.add(new Rejection(userId, null, "HEADER without any ITEM, ignored"));
            }
        }
        return new Validated(orders, rejected);
    }

    /** Null when all values are present and fit the column, else what is wrong. */
    private static String firstProblem(String... values) {
        for (String v : values) {
            if (v == null || v.isEmpty()) {
                return "missing required value";
            }
            if (v.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
                return "value longer than " + MAX_BYTES + " bytes"; // value itself left out: may be personal data, may be huge
            }
        }
        return null;
    }
}
