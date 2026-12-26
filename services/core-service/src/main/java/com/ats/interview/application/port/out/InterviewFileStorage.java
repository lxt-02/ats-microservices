package com.ats.interview.application.port.out;

import java.time.Instant;
import java.util.List;

/** Where Interview Notes templates and imported notes files are kept. */
public interface InterviewFileStorage {

    /** Stores the file under a generated key ({@code folder/yyyy/MM/uuid.xlsx}) and returns the key. */
    String store(String folder, byte[] content);

    byte[] load(String key);

    /** False when the file could not be deleted. */
    boolean delete(String key);

    /** Keys of the files that were stored before {@code before}. */
    List<String> findOlderThan(Instant before);
}
