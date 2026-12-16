package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class IdGeneratorTest {

    @Test
    void sequence() {
        assertEquals("A001", IdGenerator.nextId(null));
        assertEquals("A010", IdGenerator.nextId("A009"));
        assertEquals("B001", IdGenerator.nextId("A999"));
        assertThrows(IllegalStateException.class, () -> IdGenerator.nextId("Z999"));
        assertThrows(IllegalStateException.class, () -> IdGenerator.nextId("AB12"));
    }
}
