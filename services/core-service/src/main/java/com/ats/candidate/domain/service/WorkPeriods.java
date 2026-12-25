package com.ats.candidate.domain.service;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SRS 3.9.2, Experience: reads periods such as "01/2023 - 12/2023", "Jan 2021 to present" or "từ 2018 đến 2022" and
 * adds them up; overlapping ones count once. Both months of a period count. An end that is only a year counts up to
 * that year, so 2018 - 2022 is 4 years.
 */
final class WorkPeriods {

    private static final String YEAR = "(?:19|20)\\d{2}";
    private static final String NAMED = "(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?"
            + "|aug(?:ust)?|sept?(?:ember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)";
    private static final String DATE = "(?:(?:thang\\s*|t)?(?:\\d{1,2}[/.-])?\\d{1,2}(?:\\s*[/.-]\\s*|\\s+nam\\s+)" + YEAR
            + "|" + NAMED + "[.,]?\\s+" + YEAR
            + "|" + YEAR + "[/.-]\\d{1,2}(?!\\d)"
            + "|(?:nam\\s+)?" + YEAR + ")";
    private static final String NOW = "(?:present|now|current|today|hien\\s+tai|hien\\s+nay|nay)";
    private static final Pattern PERIOD = Pattern.compile("(?<![\\p{L}\\d/.])(" + DATE
            + ")\\s*(?:[-–—~→]|\\b(?:to|until|till|den|toi)\\b)\\s*(?:(?:den|toi)\\s+)?(" + DATE + "|" + NOW
            + ")(?![\\p{L}\\d])");
    private static final Pattern MONTH_YEAR = Pattern.compile("(\\d{1,2})(?:\\s*[/.-]\\s*|\\s+nam\\s+)(" + YEAR + ")$");
    private static final Pattern NAME_YEAR = Pattern.compile("^(" + NAMED + ")[.,]?\\s+(" + YEAR + ")$");
    private static final Pattern YEAR_MONTH = Pattern.compile("^(" + YEAR + ")[/.-](\\d{1,2})$");
    private static final Pattern YEAR_ONLY = Pattern.compile("(" + YEAR + ")$");
    private static final List<String> MONTHS = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep",
            "oct", "nov", "dec");
    private static final int MIN_YEAR = 1950;

    private WorkPeriods() {
    }

    private record Period(YearMonth start, YearMonth end) {
    }

    /** Null when no period can be read. */
    static Integer totalMonths(List<String> lines, YearMonth now) {
        List<Period> periods = new ArrayList<>();
        for (String line : lines) {
            Matcher matcher = PERIOD.matcher(plain(line));
            while (matcher.find()) {
                Period period = period(matcher.group(1), matcher.group(2), now);
                if (period != null) {
                    periods.add(period);
                }
            }
        }
        if (periods.isEmpty()) {
            return null;
        }
        periods.sort(Comparator.comparing(Period::start));
        long months = 0;
        YearMonth counted = YearMonth.of(MIN_YEAR, 1).minusMonths(1);
        for (Period period : periods) {
            YearMonth from = period.start().isAfter(counted) ? period.start() : counted.plusMonths(1);
            if (!period.end().isBefore(from)) {
                months += ChronoUnit.MONTHS.between(from, period.end()) + 1;
                counted = period.end();
            }
        }
        return (int) months;
    }

    private static Period period(String from, String to, YearMonth now) {
        try {
            YearMonth start = date(from, true);
            YearMonth end = to.matches(NOW) ? now : date(to, false);
            if (end.isBefore(start) && start.getYear() == end.getYear() + 1 && isYearOnly(to)) {
                // "2022 - 2022": at least a month
                end = start;
            }
            if (end.isAfter(now)) {
                end = now;
            }
            return start.getYear() < MIN_YEAR || end.isBefore(start) ? null : new Period(start, end);
        } catch (DateTimeException ex) {
            // e.g. month 13
            return null;
        }
    }

    private static YearMonth date(String text, boolean start) {
        Matcher matcher = NAME_YEAR.matcher(text);
        if (matcher.find()) {
            return YearMonth.of(Integer.parseInt(matcher.group(2)), MONTHS.indexOf(matcher.group(1).substring(0, 3)) + 1);
        }
        matcher = MONTH_YEAR.matcher(text);
        if (matcher.find()) {
            return YearMonth.of(Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(1)));
        }
        matcher = YEAR_MONTH.matcher(text);
        if (matcher.find()) {
            return YearMonth.of(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        }
        matcher = YEAR_ONLY.matcher(text);
        if (!matcher.find()) {
            throw new DateTimeException(text);
        }
        YearMonth january = YearMonth.of(Integer.parseInt(matcher.group(1)), 1);
        return start ? january : january.minusMonths(1);
    }

    private static boolean isYearOnly(String text) {
        return text.matches("(?:nam\\s+)?" + YEAR);
    }

    private static String plain(String line) {
        return Normalizer.normalize(line, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd')
                .replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }
}
