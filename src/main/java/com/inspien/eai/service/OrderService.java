package com.inspien.eai.service;

import com.inspien.eai.domain.Order;
import com.inspien.eai.repository.Database;
import com.inspien.eai.repository.OrderRepository;
import com.inspien.eai.service.OrderXmlParser.Header;
import com.inspien.eai.service.OrderXmlParser.Item;
import com.inspien.eai.service.OrderXmlParser.Parsed;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Interface 1 business logic: order XML -> validated orders -> ORDER_TB.
 *
 * Partial processing: valid orders are saved, invalid ones are rejected with a reason
 * (logged and returned to the caller). Bad data never reaches ORDER_TB.
 */
public class OrderService {

    private static final Logger log = Logger.getLogger(OrderService.class.getSimpleName());
    private static final int MAX_BYTES = 100; // every column is VARCHAR2(100 BYTE), DB charset AL32UTF8

    /** An ITEM (or HEADER) that was not saved, and why. itemId is null for HEADER problems. */
    public record Rejection(String userId, String itemId, String reason) {}

    public record Result(String requestId, int receivedItems, List<Order> saved, List<Rejection> rejected) {}

    /** Outcome of validation: orders still without ORDER_ID, plus rejections. */
    record Validated(List<Order> orders, List<Rejection> rejected) {}

    private final Database database;
    private final OrderRepository orderRepository;
    private final OrderXmlParser parser;

    public OrderService(Database database, OrderRepository orderRepository, OrderXmlParser parser) {
        this.database = database;
        this.orderRepository = orderRepository;
        this.parser = parser;
    }

    // ponytail: the JDK HttpServer handles requests one at a time, so MAX(ORDER_ID)+1 cannot race.
    // Add a lock (or a DB sequence) if requests ever run in parallel.
    public Result receive(String xml) throws SQLException {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        Parsed parsed = parser.parse(xml);
        log.info("[" + requestId + "] received " + parsed.headers().size() + " HEADER, " + parsed.items().size() + " ITEM");

        List<Order> saved = new ArrayList<>();
        Validated validated;
        try (Connection conn = database.open()) {
            conn.setAutoCommit(false);
            try {
                validated = validate(parsed, orderRepository.findUserItemKeys(conn));
                String lastId = orderRepository.findMaxOrderId(conn);
                for (Order order : validated.orders()) {
                    lastId = IdGenerator.next(lastId);
                    saved.add(order.withOrderId(lastId));
                }
                orderRepository.insertAll(conn, saved);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback(); // all or nothing at DB level; validation rejects are handled above
                log.severe("[" + requestId + "] DB error, rolled back: " + e.getMessage());
                throw e;
            }
        }

        for (Order o : saved) {
            log.info("[" + requestId + "] ORDER " + o.orderId() + " saved (user=" + o.userId() + ", item=" + o.itemId() + ")");
        }
        for (Rejection r : validated.rejected()) {
            log.warning("[" + requestId + "] REJECTED user=" + r.userId() + ", item=" + r.itemId() + ": " + r.reason());
        }
        log.info("[" + requestId + "] done: saved " + saved.size() + ", rejected " + validated.rejected().size());
        return new Result(requestId, parsed.items().size(), saved, validated.rejected());
    }

    /** Joins each ITEM to its HEADER by USER_ID and checks the data. Pure function, unit-tested. */
    static Validated validate(Parsed parsed, Set<String> storedUserItemKeys) {
        List<Rejection> rejected = new ArrayList<>();

        Map<String, Header> headerByUser = new HashMap<>();
        for (Header h : parsed.headers()) {
            String problem = firstProblem(h.userId(), h.name(), h.address());
            if (problem != null) {
                rejected.add(new Rejection(h.userId(), null, "HEADER " + problem));
            } else if (headerByUser.putIfAbsent(h.userId(), h) != null) {
                rejected.add(new Rejection(h.userId(), null, "duplicate HEADER for USER_ID, first one used"));
            }
        }

        List<Order> orders = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>(storedUserItemKeys);
        Set<String> usersWithItems = new HashSet<>();
        for (Item i : parsed.items()) {
            usersWithItems.add(i.userId());
            Header h = headerByUser.get(i.userId());
            String problem = firstProblem(i.userId(), i.itemId(), i.itemName(), i.price());
            if (problem == null && !i.price().matches("\\d+")) {
                problem = "PRICE is not a number: " + i.price();
            }
            if (problem == null && h == null) {
                problem = "no HEADER for USER_ID, NAME and ADDRESS unknown";
            }
            if (problem == null && !seenKeys.add(i.userId() + "|" + i.itemId())) {
                problem = "already received (same USER_ID and ITEM_ID)";
            }
            if (problem != null) {
                rejected.add(new Rejection(i.userId(), i.itemId(), problem));
            } else {
                orders.add(new Order(null, i.userId(), i.itemId(), h.name(), h.address(), i.itemName(), i.price(), null, null));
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
