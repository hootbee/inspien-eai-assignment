package com.inspien.eai.service;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Interface 1 business logic: order XML -> validated orders -> ORDER_TB.
 *
 * Partial processing: valid orders are saved, invalid ones are rejected with a reason
 * (logged and returned to the caller). Bad data never reaches ORDER_TB.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final int MAX_BYTES = 100; // every column is VARCHAR2(100 BYTE), DB charset AL32UTF8

    /** An ITEM (or HEADER) that was not saved, and why. itemId is null for HEADER problems. */
    public record Rejection(String userId, String itemId, String reason) {}

    public record Result(String requestId, int receivedItems, List<Order> saved, List<Rejection> rejected) {}

    /** Outcome of validation: orders still without ORDER_ID, plus rejections. */
    record Validated(List<Order> orders, List<Rejection> rejected) {}

    private final OrderRepository orderRepository;
    private final OrderXmlParser parser;
    private final TransactionTemplate transaction; // shop DB, auto-configured by Spring Boot

    public OrderService(OrderRepository orderRepository, OrderXmlParser parser, TransactionTemplate transaction) {
        this.orderRepository = orderRepository;
        this.parser = parser;
        this.transaction = transaction;
    }

    /**
     * synchronized: Tomcat handles requests on many threads, and ORDER_ID is MAX + 1, so two requests
     * at once could pick the same ID. The lock must cover the commit, which is why the transaction is
     * started inside this method with TransactionTemplate: with @Transactional the commit would happen
     * in the proxy after the lock is already released.
     */
    // ponytail: one lock per app instance; use a DB sequence if the app ever runs on several servers
    public synchronized Result receive(String xml) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        Parsed parsed = parser.parse(xml);
        log.info("[{}] received {} HEADER, {} ITEM", requestId, parsed.headers().size(), parsed.items().size());

        Validated result;
        try {
            result = transaction.execute(status -> {
                Validated validated = validate(parsed, orderRepository.findUserItemKeys());
                List<Order> withIds = new ArrayList<>();
                String lastId = orderRepository.findMaxOrderId();
                for (Order order : validated.orders()) {
                    lastId = IdGenerator.next(lastId);
                    withIds.add(order.withOrderId(lastId));
                }
                orderRepository.insertAll(withIds);
                return new Validated(withIds, validated.rejected());
            }); // commit on return, rollback on any exception: all or nothing at DB level
        } catch (RuntimeException e) {
            log.error("[{}] DB error, rolled back: {}", requestId, e.getMessage());
            throw e;
        }

        for (Order o : result.orders()) {
            log.info("[{}] ORDER {} saved (user={}, item={})", requestId, o.orderId(), o.userId(), o.itemId());
        }
        for (Rejection r : result.rejected()) {
            log.warn("[{}] REJECTED user={}, item={}: {}", requestId, r.userId(), r.itemId(), r.reason());
        }
        log.info("[{}] done: saved {}, rejected {}", requestId, result.orders().size(), result.rejected().size());
        return new Result(requestId, parsed.items().size(), result.orders(), result.rejected());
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
