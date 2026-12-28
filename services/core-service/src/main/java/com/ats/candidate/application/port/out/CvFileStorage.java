package com.ats.candidate.application.port.out;

import java.time.Instant;
import java.util.List;

/** Where CV files are kept (local disk today, object storage later). */
public interface CvFileStorage {

    /** Stores the file and returns its key. */
    String store(byte[] content, String fileName);

    byte[] load(String key);

    /** False when the file could not be deleted. */
    boolean delete(String key);

    /** Keys of the files that were stored before {@code before}. */
    List<String> findOlderThan(Instant before);
}
