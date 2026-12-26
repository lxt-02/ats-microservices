package com.ats.shared.messaging;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
interface EventMapper {

    int insertOutbox(EventRecord record);

    /** Locks the relay for this transaction; null when another instance is sending. */
    Integer lockRelay();

    List<EventRecord> findUnpublished(@Param("limit") int limit);

    int markPublished(@Param("id") Long id, @Param("now") Instant now);

    long countUnpublished();

    Instant findOldestUnpublished();

    int deletePublished(@Param("before") Instant before);

    boolean isProcessed(@Param("eventId") String eventId);

    /** 0 when the event was processed before. */
    int insertProcessed(EventRecord record);

    String findProcessedMessage(@Param("eventId") String eventId);

    int deleteProcessed(@Param("before") Instant before);
}
