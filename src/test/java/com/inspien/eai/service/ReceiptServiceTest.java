package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inspien.eai.config.ApplicantProperties;
import com.inspien.eai.domain.Order;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ReceiptServiceTest {

    private final Order order = Order.builder().orderId("A001").userId("USER09").itemId("ITEM45")
            .name("한지민").address("서울특별시 성동구").itemName("<선글라스> & 케이스").price("95000").status("N")
            .createTime(LocalDateTime.of(2026, 12, 14, 20, 53, 48)).build();

    @Test
    void fileNameHasApplicantNameAndOrderId() {
        ReceiptService service = new ReceiptService(null, null, new ApplicantProperties("이준형", "LJH00033"));
        assertEquals("이준형_A001.xml", service.fileName(order));
    }

    @Test
    void missingApplicantNameStopsStartup() {
        // a blank name would upload files like "_A001.xml", which can never be deleted from FTP
        assertThrows(IllegalStateException.class, () -> new ApplicantProperties(" ", "LJH00033"));
    }

    @Test
    void rendersOnlyAccountingFieldsAsEscapedUtf8Xml() {
        String xml = new String(ReceiptService.toReceiptXml(order, LocalDateTime.of(2026, 12, 15, 9, 0, 0)), StandardCharsets.UTF_8);
        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"));
        assertTrue(xml.contains("<ORDER_DATE>2026-12-14 20:53:48</ORDER_DATE>"));
        assertTrue(xml.contains("<ISSUE_DATE>2026-12-15 09:00:00</ISSUE_DATE>"));
        assertTrue(xml.contains("<ITEM_NAME>&lt;선글라스&gt; &amp; 케이스</ITEM_NAME>"));
        assertFalse(xml.contains("한지민"));
        assertFalse(xml.contains("성동구"));
    }
}
