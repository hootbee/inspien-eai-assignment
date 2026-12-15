package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inspien.eai.domain.Order;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ReceiptServiceTest {

    private final Order order = new Order("A001", "USER09", "ITEM45", "한지민", "서울특별시 성동구",
            "<선글라스> & 케이스", "95000", "N", LocalDateTime.of(2026, 12, 14, 20, 53, 48));

    @Test
    void fileNameHasApplicantNameAndOrderId() {
        ReceiptService service = new ReceiptService(null, null, null, "이준형");
        assertEquals("이준형_A001.xml", service.fileName(order));
    }

    @Test
    void rendersOnlyAccountingFieldsAsEscapedUtf8Xml() {
        String xml = new String(ReceiptService.render(order, LocalDateTime.of(2026, 12, 15, 9, 0, 0)), StandardCharsets.UTF_8);
        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"));
        assertTrue(xml.contains("<ORDER_DATE>2026-12-14 20:53:48</ORDER_DATE>"));
        assertTrue(xml.contains("<ISSUE_DATE>2026-12-15 09:00:00</ISSUE_DATE>"));
        assertTrue(xml.contains("<ITEM_NAME>&lt;선글라스&gt; &amp; 케이스</ITEM_NAME>"));
        assertFalse(xml.contains("한지민"));
        assertFalse(xml.contains("성동구"));
    }
}
