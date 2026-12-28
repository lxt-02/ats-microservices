package com.ats.shared.storage;

import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileProtectionTest {

    private static final String KEY = "a-test-key-with-at-least-32-characters";
    private static final byte[] CV = "Nguyen Van A, 0901234567".repeat(5000).getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path folder;

    @Test
    void aStoredFileIsUnreadableWithoutTheKeyAndCannotBeChanged() throws IOException {
        ProtectedFiles files = files(KEY, "", 0);
        String key = files.store("", "pdf", CV);
        byte[] onDisk = Files.readAllBytes(folder.resolve(key));
        assertFalse(new String(onDisk, StandardCharsets.ISO_8859_1).contains("0901234567"));
        assertArrayEquals(CV, files.load(key));
        assertThrows(IllegalStateException.class, () -> files("another-key-with-at-least-32-characters", "", 0)
                .load(key));
        onDisk[onDisk.length - 20] ^= 1;
        Files.write(folder.resolve(key), onDisk);
        assertThrows(IllegalStateException.class, () -> files.load(key));
        assertEquals(List.of(key), files.findOlderThan(Instant.now().plusSeconds(60)));
    }

    @Test
    void aFileFromBeforeTheEncryptionStaysReadable() throws IOException {
        Files.write(folder.resolve("old.pdf"), CV);
        assertArrayEquals(CV, files(KEY, "", 0).load("old.pdf"));
    }

    @Test
    void onlyAFileTheScannerHasCheckedIsStored() throws Exception {
        assertEquals(CV.length, scanned("stream: OK\0"));
        scanned("stream: Eicar-Test-Signature FOUND\0", RuleViolationException.class);
        scanned("INSTREAM size limit exceeded. ERROR\0", ExternalServiceException.class);
        assertThrows(ExternalServiceException.class, () -> files(KEY, "127.0.0.1", 1).store("", "pdf", CV));
    }

    private void scanned(String answer, Class<? extends Exception> expected) throws Exception {
        assertThrows(expected, () -> scanned(answer));
    }

    /** Returns how many bytes a scanner that gives this answer has received. */
    private int scanned(String answer) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            int[] received = new int[1];
            Thread clamav = Thread.startVirtualThread(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream in = new DataInputStream(socket.getInputStream());
                    in.readNBytes("zINSTREAM\0".length());
                    for (int length = in.readInt(); length > 0; length = in.readInt()) {
                        received[0] += in.readNBytes(length).length;
                    }
                    socket.getOutputStream().write(answer.getBytes(StandardCharsets.US_ASCII));
                } catch (IOException ex) {
                    throw new IllegalStateException(ex);
                }
            });
            files(KEY, "127.0.0.1", server.getLocalPort()).store("", "pdf", CV);
            clamav.join();
            return received[0];
        }
    }

    private ProtectedFiles files(String key, String host, int port) {
        FileProtectionProperties properties = new FileProtectionProperties(key, host, port);
        return new FileProtection(properties, new VirusScanner(properties)).folder(folder.toString());
    }
}
