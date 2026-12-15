package com.inspien.eai.setup;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class CryptoTest {

    private static final String PHONE = "010-1234-5678";

    @Test
    void keyIsFirst16BytesOfSha1() throws Exception {
        // shasum -a 1 of "010-1234-5678" = 658dd4d695d829188d6b27ed3358a00cee1e32b8
        byte[] expected = HexFormat.of().parseHex("658dd4d695d829188d6b27ed3358a00c");
        assertArrayEquals(expected, Crypto.keyFrom(PHONE).getEncoded());
    }

    @Test
    void decryptsCiphertextMadeByOpenssl() throws Exception {
        // Independent reference, so a wrong mode or padding would fail:
        // printf '%s' '{"URL":"jdbc:oracle:thin:@db.example:1521:ORCL"}' \
        //   | openssl enc -aes-128-ecb -K 658dd4d695d829188d6b27ed3358a00c -base64 -A
        String cipherText = "Cj0TaXL8PYV/qz/ijy1X+H9TIWpqDfQhziddwqu07xU0/wJBzoEEynFZ7xd07JZuICInxliUH09atxS5+E1Y1A==";
        assertEquals("{\"URL\":\"jdbc:oracle:thin:@db.example:1521:ORCL\"}", Crypto.decrypt(cipherText, PHONE));
    }
}
