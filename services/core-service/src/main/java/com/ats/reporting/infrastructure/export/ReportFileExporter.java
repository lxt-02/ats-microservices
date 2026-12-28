package com.ats.reporting.infrastructure.export;

import com.ats.reporting.application.port.out.ReportExporter;
import com.ats.reporting.application.response.PipelineReportResponse;
import com.ats.reporting.application.response.SourceReportResponse;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Excel (one sheet per section), PDF and CSV (sections one after another) versions of the recruitment report. */
@Component
public class ReportFileExporter implements ReportExporter {

    private static final DateTimeFormatter GENERATED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ClockConfiguration.BUSINESS_ZONE);

    @Override
    public byte[] xlsx(PipelineReportResponse pipeline, SourceReportResponse sources) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            header.setFont(bold);
            for (Section section : sections(pipeline, sources)) {
                Sheet sheet = workbook.createSheet(section.title());
                int r = 0;
                for (int i = 0; i < section.rows().size(); i++) {
                    Row row = sheet.createRow(r++);
                    List<Object> values = section.rows().get(i);
                    for (int c = 0; c < values.size(); c++) {
                        Object value = values.get(c);
                        var cell = row.createCell(c);
                        if (value instanceof Number number) {
                            cell.setCellValue(number.doubleValue());
                        } else if (value != null) {
                            cell.setCellValue(value.toString());
                        }
                        if (i == 0) {
                            cell.setCellStyle(header);
                        }
                    }
                }
                for (int c = 0; c < 10; c++) {
                    sheet.setColumnWidth(c, 24 * 256);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not write the report", ex);
        }
    }

    @Override
    public byte[] pdf(PipelineReportResponse pipeline, SourceReportResponse sources) {
        try (PdfTables pdf = new PdfTables("Recruitment report")) {
            for (Section section : sections(pipeline, sources)) {
                pdf.table(section.title(), section.rows());
                if (section.title().equals("Funnel")) {
                    pdf.bars("Pipeline chart", pipeline.funnel().stream()
                            .map(stage -> new PdfTables.Bar(stage.label(), stage.count())).toList());
                }
            }
            return pdf.toBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not write the report", ex);
        }
    }

    @Override
    public byte[] csv(PipelineReportResponse pipeline, SourceReportResponse sources) {
        StringBuilder csv = new StringBuilder("﻿"); // BOM: Excel opens UTF-8 correctly
        for (Section section : sections(pipeline, sources)) {
            csv.append(escape(section.title())).append("\r\n");
            for (List<Object> row : section.rows()) {
                csv.append(String.join(",", row.stream().map(ReportFileExporter::escape).toList())).append("\r\n");
            }
            csv.append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private record Section(String title, List<List<Object>> rows) {
    }

    private static List<Section> sections(PipelineReportResponse pipeline, SourceReportResponse sources) {
        List<Section> sections = new ArrayList<>();
        List<List<Object>> summary = new ArrayList<>();
        summary.add(List.of("Metric", "Value"));
        summary.add(List.of("Generated at (GMT+7)", GENERATED.format(pipeline.generatedAt())));
        summary.add(row("From", pipeline.filter().from()));
        summary.add(row("To", pipeline.filter().to()));
        summary.add(row("Job ID", pipeline.filter().jobId()));
        summary.add(row("Department ID", pipeline.filter().departmentId()));
        summary.add(List.of("Applications", pipeline.totalApplications()));
        pipeline.outcomes().forEach((key, value) -> summary.add(List.of(key, value)));
        summary.add(row("Average days to hire", pipeline.averageDaysToHire()));
        summary.add(row("Recruitment cost (VND)", pipeline.totalCost()));
        summary.add(row("Cost per hire (VND)", pipeline.costPerHire()));
        sections.add(new Section("Summary", summary));

        List<List<Object>> funnel = new ArrayList<>();
        funnel.add(List.of("Stage", "Candidates", "% of applications"));
        pipeline.funnel().forEach(s -> funnel.add(row(s.label(), s.count(), s.percentOfApplications())));
        sections.add(new Section("Funnel", funnel));

        List<List<Object>> conversions = new ArrayList<>();
        conversions.add(List.of("Conversion", "From", "To", "Rate %"));
        pipeline.conversions().forEach(c -> conversions.add(row(c.label(), c.from(), c.to(), c.rate())));
        sections.add(new Section("Conversion rates", conversions));

        List<List<Object>> teams = new ArrayList<>();
        teams.add(List.of("Team / Unit", "Candidates assigned"));
        pipeline.teamAssignments().forEach(t -> teams.add(row(t.name(), t.candidates())));
        sections.add(new Section("Team assignment", teams));

        List<List<Object>> bySource = new ArrayList<>();
        bySource.add(List.of("Source", "Applications", "CV passed", "Interviewed", "Offered", "Hired",
                "CV pass %", "Hire %", "Cost (VND)", "Cost per hire"));
        sources.rows().forEach(s -> bySource.add(row(s.source(), s.applications(), s.cvPassed(), s.interviewed(),
                s.offered(), s.hired(), s.cvPassRate(), s.hireRate(), s.cost(), s.costPerHire())));
        sections.add(new Section("Sources", bySource));
        return sections;
    }

    private static List<Object> row(Object... values) {
        List<Object> row = new ArrayList<>();
        for (Object value : values) {
            row.add(value instanceof BigDecimal decimal ? decimal.doubleValue() : value);
        }
        return row;
    }

    /** RFC 4180 quoting, and no formula injection when the CSV is opened in a spreadsheet. */
    private static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (!(value instanceof Number) && !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
