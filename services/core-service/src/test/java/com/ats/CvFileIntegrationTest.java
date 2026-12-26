package com.ats;

import com.ats.candidate.infrastructure.job.LeftoverCvFilesJob;
import com.ats.support.CoreApiTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** NFR-SEC-07, NFR-SEC-08 and NFR-SAFE-02 for CV files. */
class CvFileIntegrationTest extends CoreApiTest {

    private static final Path FOLDER = Path.of("target/test-cvs");

    @Autowired
    private JdbcTemplate db;
    @Autowired
    private LeftoverCvFilesJob leftovers;

    @Test
    void aCvIsEncryptedAndOpensWithASignedLink() throws Exception {
        Map<String, Object> cv = cv(apply(publishedJob(1), email()));
        byte[] onDisk = Files.readAllBytes(FOLDER.resolve((String) cv.get("file_path")));
        assertEquals("ATS1", new String(onDisk, 0, 4, StandardCharsets.US_ASCII));

        String path = "/api/v1/candidates/" + cv.get("candidate_id") + "/cvs/" + cv.get("id");
        String url = JsonPath.read(send("POST", path + "/link", recruiter(), null).body(), "$.data.url");
        assertEquals("%PDF", new String(download(url, "none"), 0, 4, StandardCharsets.US_ASCII));
        HttpResponse<String> changed = send("GET", url.replace("." + cv.get("id") + ".", ".999."), null, null);
        assertEquals(404, changed.statusCode());
        assertEquals(403, send("POST", path + "/link", token(99, "CANDIDATE"), null).statusCode());
        assertTrue(send("POST", path + "/link", token(99, "RECRUITER"), null).statusCode() >= 403);
    }

    @Test
    void onlyOldFilesWithoutACvAreDeleted() throws Exception {
        Path used = FOLDER.resolve((String) cv(apply(publishedJob(1), email())).get("file_path"));
        Path leftover = Files.writeString(used.resolveSibling("leftover.pdf"), "x");
        Path uploading = Files.writeString(used.resolveSibling("uploading.pdf"), "x");
        FileTime yesterday = FileTime.from(Instant.now().minus(Duration.ofHours(13)));
        Files.setLastModifiedTime(used, yesterday);
        Files.setLastModifiedTime(leftover, yesterday);
        leftovers.execute();
        assertTrue(Files.exists(used) && Files.exists(uploading));
        assertFalse(Files.exists(leftover));
        Files.delete(uploading);
    }

    private Map<String, Object> cv(String application) {
        return db.queryForMap("SELECT v.id, v.candidate_id, v.file_path FROM cvs v JOIN applications a"
                + " ON a.cv_id = v.id WHERE a.id = ?", Long.valueOf(id(application)));
    }
}
