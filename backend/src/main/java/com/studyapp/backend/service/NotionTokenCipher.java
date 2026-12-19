package com.studyapp.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class NotionTokenCipher {
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final byte[] key;
    private final SecureRandom secureRandom = new SecureRandom();

    public NotionTokenCipher(@Value("${studyapp.notion.token-encryption-key:}") String encodedKey) {
        byte[] decodedKey;

        try {
            decodedKey = encodedKey.isBlank() ? new byte[0] : Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            decodedKey = new byte[0];
        }

        this.key = decodedKey.length == 32 ? decodedKey : new byte[0];
    }

    public boolean isConfigured() {
        return this.key.length == 32;
    }

    public String encrypt(String value) {
        try {
            byte[] nonce = new byte[NONCE_LENGTH];
            this.secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(this.requireKey(), "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] encrypted = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, encrypted, 0, nonce.length);
            System.arraycopy(ciphertext, 0, encrypted, nonce.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (GeneralSecurityException exception) {
            throw new NotionConnectionException();
        }
    }

    public String decrypt(String value) {
        try {
            byte[] encrypted = Base64.getDecoder().decode(value);

            if (encrypted.length <= NONCE_LENGTH) {
                throw new NotionConnectionException();
            }

            byte[] nonce = Arrays.copyOf(encrypted, NONCE_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(this.requireKey(), "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            return new String(cipher.doFinal(ciphertext), java.nio.charset.StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new NotionConnectionException();
        }
    }

    private byte[] requireKey() {

        if (!this.isConfigured()) {
            throw new NotionConnectionException();
        }

        return this.key;
    }
}
