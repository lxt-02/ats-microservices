package com.ats.candidate.domain;

import com.ats.candidate.domain.service.CvDataExtractor;
import com.ats.candidate.domain.valueobject.ParsedCvData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CvDataExtractorTest {

    private static final Map<String, String> SKILLS = Stream.of("Java", "JavaScript", "Spring Boot", "Go", "SQL", "C#", ".NET",
            "Node.js", "Docker", "Project Management")
            .collect(Collectors.toMap(Function.identity(), Function.identity()));
    private static final YearMonth NOW = YearMonth.of(2026, 12);
    private final CvDataExtractor extractor = new CvDataExtractor();

    @Test
    void englishCv() {
        String text = """
                CURRICULUM VITAE
                JOHN MICHAEL SMITH
                john.smith@Example.com | +84 912 345 678
                WORK EXPERIENCE
                Backend Developer, ABC (2018 - 2022)
                Java and Spring Boot microservices, SQL tuning, Docker
                EDUCATION:
                BSc Computer Science
                SKILLS
                C#, .NET, Node.js
                I like to go hiking.
                """;
        CvDataExtractor.Result result = extractor.extract(text, SKILLS, NOW);
        ParsedCvData data = result.data();

        assertEquals("John Michael Smith", data.fullName());
        assertEquals("john.smith@example.com", data.email());
        assertEquals("+84 912 345 678", data.phone());
        assertEquals(Set.of("Java", "Spring Boot", "SQL", "Docker", "C#", ".NET", "Node.js"), Set.copyOf(data.skills()));
        assertEquals(List.of("Backend Developer, ABC (2018 - 2022)",
                "Java and Spring Boot microservices, SQL tuning, Docker"), data.experience());
        assertEquals(List.of("BSc Computer Science"), data.education());
        assertTrue(result.missingFields().isEmpty());
    }

    @Test
    void vietnameseCvWithLabels() {
        String text = """
                Họ và tên: Nguyễn Thị Bích Ngọc
                Email: ngoc@example.vn
                Điện thoại: 0987.654.321
                KINH NGHIỆM LÀM VIỆC
                Lập trình viên Java tại Công ty X
                HỌC VẤN
                Đại học Bách khoa
                """;
        ParsedCvData data = extractor.extract(text, SKILLS, NOW).data();
        assertEquals("Nguyễn Thị Bích Ngọc", data.fullName());
        assertEquals("0987.654.321", data.phone());
        assertEquals(List.of("Lập trình viên Java tại Công ty X"), data.experience());
        assertEquals(List.of("Đại học Bách khoa"), data.education());
        assertEquals(List.of("Java"), data.skills());
    }

    @Test
    void reportsMissingFieldsAndIgnoresYearRangesAsPhones() {
        CvDataExtractor.Result result = extractor.extract("Worked 2018 - 2022 on things\nNo contact", SKILLS, NOW);
        assertNull(result.data().phone());
        assertNull(result.data().email());
        assertFalse(result.data().skills().contains("Go"));
        assertEquals(List.of("fullName", "email", "phone", "skills"), result.missingFields());
    }

    @Test
    void anAlternativeNameStandsForItsSkill() {
        ParsedCvData data = extractor.extract("SKILLS\nReactJS, React", Map.of("React", "React", "ReactJS", "React"),
                NOW).data();
        assertEquals(List.of("React"), data.skills());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "01/2023 - 12/2023 | 12",
            "ABC (2018 - 2022) | 48",
            "Jan 2021 to present | 72",
            "September 2020 – Feb. 2021 | 6",
            "01/06/2022 - 31/07/2022 | 2",
            "2022-03 - 2022-05 | 3",
            "Từ tháng 1/2024 đến tháng 3/2024 | 3",
            "Tháng 11 năm 2026 - hiện tại | 2",
            "10/2026 đến nay | 3",
            "2022 - 2022 | 1",
            "03/2026 - 12/2030 | 10",
            "13/2023 - 14/2023 | ",
            "12/2023 - 01/2023 | ",
            "Since 2019 | ",
            "Budget 1000 - 2000 USD | "
    })
    void workPeriodsAreRead(String line, Integer months) {
        assertEquals(months, extractor.extract("EXPERIENCE\n" + line, SKILLS, NOW).data().experienceMonths());
    }

    @Test
    void overlappingPeriodsCountOnceAndEducationNever() {
        String text = """
                WORK EXPERIENCE
                Developer, ABC 01/2023 - 12/2023
                Freelancer 07/2023 - 06/2024
                Trainee 02/2023 - 03/2023
                EDUCATION
                University 2015 - 2019
                """;
        assertEquals(18, extractor.extract(text, SKILLS, NOW).data().experienceMonths());
        assertNull(extractor.extract("EDUCATION\n2015 - 2019", SKILLS, NOW).data().experienceMonths());
    }
}
