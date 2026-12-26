package com.ats.shared.storage;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/** AES-256-GCM (NFR-SEC-07): {@code ATS1}, 12 bytes nonce, then the encrypted file with its checksum. */
class FileCipher {

    private static final byte[] MARK = "ATS1".getBytes(StandardCharsets.US_ASCII);
    private static final int NONCE = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKey key;

    FileCipher(String secret) {
        try {
            key = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(
                    secret.getBytes(StandardCharsets.UTF_8)), "AES");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    byte[] encrypt(byte[] content) {
        byte[] nonce = new byte[NONCE];
        RANDOM.nextBytes(nonce);
        byte[] encrypted = run(Cipher.ENCRYPT_MODE, nonce, content);
        return ByteBuffer.allocate(MARK.length + NONCE + encrypted.length).put(MARK).put(nonce).put(encrypted).array();
    }

    /** Files from before the encryption are returned as they are. */
    byte[] decrypt(byte[] stored) {
        if (stored.length < MARK.length + NONCE || !Arrays.equals(stored, 0, MARK.length, MARK, 0, MARK.length)) {
            return stored;
        }
        int start = MARK.length + NONCE;
        return run(Cipher.DECRYPT_MODE, Arrays.copyOfRange(stored, MARK.length, start),
                Arrays.copyOfRange(stored, start, stored.length));
    }

    private byte[] run(int mode, byte[] nonce, byte[] content) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
            return cipher.doFinal(content);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("The file was changed or encrypted with another key", ex);
        }
    }
}
