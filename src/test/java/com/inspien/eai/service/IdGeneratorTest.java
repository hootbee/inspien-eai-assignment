package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class IdGeneratorTest {

    @Test
    void sequence() {
        assertEquals("A001", IdGenerator.next(null));
        assertEquals("A010", IdGenerator.next("A009"));
        assertEquals("B001", IdGenerator.next("A999"));
        assertThrows(IllegalStateException.class, () -> IdGenerator.next("Z999"));
        assertThrows(IllegalStateException.class, () -> IdGenerator.next("AB12"));
    }
}
