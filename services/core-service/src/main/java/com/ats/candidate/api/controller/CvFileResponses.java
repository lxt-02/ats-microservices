package com.ats.candidate.api.controller;

import com.ats.candidate.application.response.CvDownload;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

final class CvFileResponses {

    private CvFileResponses() {
    }

    static ResponseEntity<byte[]> attachment(CvDownload file) {
        return response(file, ContentDisposition.attachment());
    }

    /** Shown in the browser when it can, which is a PDF. */
    static ResponseEntity<byte[]> inline(CvDownload file) {
        return response(file, ContentDisposition.inline());
    }

    private static ResponseEntity<byte[]> response(CvDownload file, ContentDisposition.Builder disposition) {
        MediaType type = "PDF".equals(file.fileType()) ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        disposition.filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }
}
