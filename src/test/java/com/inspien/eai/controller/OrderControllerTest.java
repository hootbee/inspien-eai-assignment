package com.inspien.eai.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class OrderControllerTest {

    @Test
    void charsetFromContentTypeDefaultsToEucKr() {
        assertEquals(Charset.forName("EUC-KR"), OrderController.charsetOf(null));
        assertEquals(Charset.forName("EUC-KR"), OrderController.charsetOf("application/xml"));
        assertEquals(Charset.forName("UTF-8"), OrderController.charsetOf("application/xml; charset=\"utf-8\""));
        assertThrows(IllegalArgumentException.class, () -> OrderController.charsetOf("application/xml; charset=NOPE"));
    }

    @Test
    void strictDecodingRejectsBytesInvalidForCharset() {
        byte[] utf8Korean = "한글".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals("한글", OrderController.decode(utf8Korean, Charset.forName("UTF-8")));
        byte[] withBom = "\uFEFF<ITEM/>".getBytes(StandardCharsets.UTF_8);
        assertEquals("<ITEM/>", OrderController.decode(withBom, StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> OrderController.decode(utf8Korean, Charset.forName("EUC-KR")));
    }
}
