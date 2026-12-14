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
    void decryptReversesEncrypt() throws Exception {
        String plain = "{\"host\":\"db.example\",\"user\":\"테스트\"}";
        assertEquals(plain, Crypto.decrypt(Crypto.encrypt(plain, PHONE), PHONE));
    }
}
