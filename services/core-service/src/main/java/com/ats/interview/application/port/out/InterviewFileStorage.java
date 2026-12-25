package com.ats.interview.application.port.out;

/** Where Interview Notes templates and imported notes files are kept. */
public interface InterviewFileStorage {

    /** Stores the file under a generated key ({@code folder/yyyy/MM/uuid.xlsx}) and returns the key. */
    String store(String folder, byte[] content);

    byte[] load(String key);

    /** False when the file could not be deleted. */
    boolean delete(String key);
}
