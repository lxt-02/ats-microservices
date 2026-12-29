package com.ats.candidate.application.service;

import com.ats.candidate.application.event.CvUploadedEvent;
import com.ats.candidate.application.usecase.ParseCvUseCase;
import io.github.resilience4j.bulkhead.ThreadPoolBulkheadConfig;
import io.github.resilience4j.bulkhead.ThreadPoolBulkheadRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class CvParsingTriggerTest {

    private final ParseCvUseCase parser = mock(ParseCvUseCase.class);

    /** One thread and one place in the queue. */
    private final CvParsingTrigger parsing = new CvParsingTrigger(parser, ThreadPoolBulkheadRegistry.of(
            ThreadPoolBulkheadConfig.custom().coreThreadPoolSize(1).maxThreadPoolSize(1).queueCapacity(1).build()));

    @Test
    void slowCvsNeverHoldUpAnUploadAndNoneIsParsedTwiceAtATime() {
        CountDownLatch slow = new CountDownLatch(1);
        doAnswer(call -> {
            slow.await();
            return null;
        }).when(parser).execute(anyLong());

        parsing.onCvUploaded(new CvUploadedEvent(1L));
        verify(parser, timeout(2000)).execute(1L);
        parsing.onCvUploaded(new CvUploadedEvent(2L));
        parsing.onCvUploaded(new CvUploadedEvent(3L));
        parsing.parseInBackground(1L);

        slow.countDown();
        verify(parser, timeout(2000)).execute(2L);
        verify(parser, after(200).never()).execute(3L);
        verify(parser).execute(1L);
        verify(parser, never()).markFailed(anyLong());

        parsing.parseInBackground(3L);
        verify(parser, timeout(2000)).execute(3L);
    }
}
