package com.ats.shared.storage;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/** Opens the folders of the modules. */
@Component
@EnableConfigurationProperties(FileProtectionProperties.class)
public class FileProtection {

    private final VirusScanner scanner;
    private final FileCipher cipher;

    public FileProtection(FileProtectionProperties properties, VirusScanner scanner) {
        this.scanner = scanner;
        this.cipher = new FileCipher(properties.encryptionKey());
    }

    public ProtectedFiles folder(String path) {
        return new ProtectedFiles(Path.of(path), scanner, cipher);
    }
}
