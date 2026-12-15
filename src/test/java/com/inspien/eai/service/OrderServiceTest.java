package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inspien.eai.domain.Order;
import com.inspien.eai.service.OrderService.Rejection;
import com.inspien.eai.service.OrderService.Validated;
import com.inspien.eai.service.OrderXmlParser.Header;
import com.inspien.eai.service.OrderXmlParser.Item;
import com.inspien.eai.service.OrderXmlParser.Parsed;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    @Test
    void joinsByUserIdAndRejectsBadItems() {
        Parsed parsed = new Parsed(
                List.of(new Header("USER01", "김철수", "강남구"),
                        new Header("USER12", "이준호", "양천구")),       // no ITEM
                List.of(new Item("USER09", "ITEM45", "선글라스", "95000"),  // no HEADER
                        new Item("USER01", "ITEM15", "청바지", "33000"),    // valid
                        new Item("USER01", "ITEM15", "청바지", "33000"),    // duplicate in same request
                        new Item("USER01", "ITEM99", "모자", "free"),       // bad price
                        new Item("USER01", "ITEM07", "가방", "10000")));   // already stored

        Validated v = OrderService.validate(parsed, Set.of("USER01|ITEM07"));

        assertEquals(List.of(new Order(null, "USER01", "ITEM15", "김철수", "강남구", "청바지", "33000", null, null)), v.orders());
        List<String> reasons = v.rejected().stream().map(Rejection::reason).toList();
        assertEquals(5, reasons.size());
        assertTrue(reasons.contains("no HEADER for USER_ID, NAME and ADDRESS unknown"));
        assertTrue(reasons.contains("PRICE is not a number: free"));
        assertTrue(reasons.contains("HEADER without any ITEM, ignored"));
        assertEquals(2, reasons.stream().filter(r -> r.startsWith("already received")).count());
    }

    @Test
    void rejectsValueTooLongForColumn() {
        String longAddress = "가".repeat(34); // 34 x 3 bytes = 102 > VARCHAR2(100 BYTE)
        Parsed parsed = new Parsed(List.of(new Header("U1", "홍길동", longAddress)),
                List.of(new Item("U1", "I1", "펜", "1000")));

        Validated v = OrderService.validate(parsed, Set.of());

        assertTrue(v.orders().isEmpty());
        assertTrue(v.rejected().get(0).reason().startsWith("HEADER value longer than 100 bytes"));
    }
}
