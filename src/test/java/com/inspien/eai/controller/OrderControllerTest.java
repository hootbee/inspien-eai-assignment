package com.inspien.eai.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.Charset;
import org.junit.jupiter.api.Test;

class OrderControllerTest {

    @Test
    void charsetFromContentTypeDefaultsToEucKr() {
        assertEquals(Charset.forName("EUC-KR"), OrderController.charsetOf(null));
        assertEquals(Charset.forName("EUC-KR"), OrderController.charsetOf("application/xml"));
        assertEquals(Charset.forName("UTF-8"), OrderController.charsetOf("application/xml; charset=\"utf-8\""));
    }

    @Test
    void jsonEscaping() {
        assertEquals("\"a\\\"b\\\\c\\n\"", OrderController.str("a\"b\\c\n"));
        assertEquals("null", OrderController.str(null));
    }
}
