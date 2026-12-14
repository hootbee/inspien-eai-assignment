package com.inspien.eai.setup;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * Decrypts the connection info from the recruiting API (assignment slide 5):
 * AES-128 / ECB / PKCS5Padding, key = first 16 bytes of SHA-1(phone number as UTF-8).
 */
public final class Crypto {

    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";

    private Crypto() {}

    static SecretKeySpec keyFrom(String phone) throws GeneralSecurityException {
        byte[] sha1 = MessageDigest.getInstance("SHA-1").digest(phone.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(Arrays.copyOf(sha1, 16), "AES");
    }

    public static String decrypt(String base64CipherText, String phone) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, keyFrom(phone));
        byte[] plain = cipher.doFinal(Base64.getDecoder().decode(base64CipherText.trim()));
        return new String(plain, StandardCharsets.UTF_8);
    }

    /** Only used by the test to check that decrypt reverses a known encryption. */
    static String encrypt(String plainText, String phone) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, keyFrom(phone));
        return Base64.getEncoder().encodeToString(cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8)));
    }
}
