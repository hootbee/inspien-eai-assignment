package com.inspien.eai.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HttpTest {

    @Test
    void jsonEscaping() {
        assertEquals("\"a\\\"b\\\\c\\n\"", Http.str("a\"b\\c\n"));
        assertEquals("null", Http.str(null));
    }
}
