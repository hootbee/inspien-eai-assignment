package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inspien.eai.service.OrderXmlParser.Header;
import com.inspien.eai.service.OrderXmlParser.Item;
import com.inspien.eai.service.OrderXmlParser.Parsed;
import org.junit.jupiter.api.Test;

class OrderXmlParserTest {

    private final OrderXmlParser parser = new OrderXmlParser();

    @Test
    void parsesRootlessHeaderAndItemBlocks() {
        Parsed p = parser.parse("""
                <?xml version="1.0" encoding="EUC-KR"?>
                <HEADER><USER_ID>USER01</USER_ID><NAME>김철수</NAME><ADDRESS> 서울특별시 강남구 </ADDRESS></HEADER>
                <ITEM><USER_ID>USER01</USER_ID><ITEM_ID>ITEM45</ITEM_ID><ITEM_NAME>선글라스</ITEM_NAME><PRICE>95000</PRICE></ITEM>
                """);
        Header h = p.getHeaders().get(0);
        assertEquals("USER01", h.getUserId());
        assertEquals("김철수", h.getName());
        assertEquals("서울특별시 강남구", h.getAddress()); // trimmed
        Item i = p.getItems().get(0);
        assertEquals("USER01", i.getUserId());
        assertEquals("ITEM45", i.getItemId());
        assertEquals("선글라스", i.getItemName());
        assertEquals("95000", i.getPrice());
    }

    @Test
    void missingFieldBecomesNull() {
        Parsed p = parser.parse("<ITEM><USER_ID>U1</USER_ID></ITEM>");
        Item i = p.getItems().get(0);
        assertEquals("U1", i.getUserId());
        assertNull(i.getItemId());
        assertNull(i.getPrice());
    }

    @Test
    void rejectsMalformedUnknownAndDoctype() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("<HEADER><USER_ID>U1</HEADER>"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("<CART/>"));
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse("<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><HEADER/>"));
    }
}
