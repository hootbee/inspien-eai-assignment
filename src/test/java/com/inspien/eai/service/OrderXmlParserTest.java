package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertEquals(new Header("USER01", "김철수", "서울특별시 강남구"), p.headers().get(0));
        assertEquals(new Item("USER01", "ITEM45", "선글라스", "95000"), p.items().get(0));
    }

    @Test
    void missingFieldBecomesNull() {
        Parsed p = parser.parse("<ITEM><USER_ID>U1</USER_ID></ITEM>");
        assertEquals(new Item("U1", null, null, null), p.items().get(0));
    }

    @Test
    void rejectsMalformedUnknownAndDoctype() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("<HEADER><USER_ID>U1</HEADER>"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("<CART/>"));
        assertThrows(IllegalArgumentException.class,
                () -> parser.parse("<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><HEADER/>"));
    }
}
