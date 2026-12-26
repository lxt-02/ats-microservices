package com.ats.reporting.infrastructure.export;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/** A PDF of tables under each other on A4 landscape; the first row of a table is its header. */
class PdfTables implements AutoCloseable {

    /** Comes with PDFBox and has the Vietnamese letters, unlike the standard PDF fonts. */
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";
    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGIN = 40;
    private static final float WIDTH = PAGE.getWidth() - 2 * MARGIN;
    private static final float MAX_COLUMN = 140;
    private static final float ROW = 18;
    private static final float PADDING = 5;
    private static final float TEXT = 9;
    private static final float LABEL = 140;
    private static final Color BAR = new Color(79, 70, 229);
    private static final Color HEADER = new Color(230, 236, 245);
    private static final Color LINE = new Color(205, 210, 218);

    private final PDDocument document = new PDDocument();
    private final PDFont font;
    private PDPageContentStream page;
    private float y;

    PdfTables(String title) throws IOException {
        document.getDocumentInformation().setTitle(title);
        try (InputStream file = PDDocument.class.getResourceAsStream(FONT)) {
            font = PDType0Font.load(document, file);
        }
        newPage();
        write(title, MARGIN, y - 18, 18);
        y -= 40;
    }

    void table(String title, List<List<Object>> rows) throws IOException {
        // A table that fits on one page is not split; a longer one starts with at least one row
        float height = 20 + rows.size() * ROW;
        if (y - (height <= PAGE.getHeight() - 2 * MARGIN ? height : 20 + 2 * ROW) < MARGIN) {
            newPage();
        }
        write(title, MARGIN, y - 12, 12);
        y -= 20;
        List<Object> header = rows.getFirst();
        // The first column has the names
        float column = Math.min(MAX_COLUMN, WIDTH / (header.size() + 1));
        List<Object> example = rows.size() > 1 ? rows.get(1) : header;
        header(header, example, column);
        for (List<Object> values : rows.subList(1, rows.size())) {
            if (y - ROW < MARGIN) {
                newPage();
                header(header, example, column);
            }
            row(values, values, column);
        }
        y -= 18;
    }

    /** Horizontal bars, all relative to the longest. */
    void bars(String title, List<Bar> bars) throws IOException {
        if (y - 20 - bars.size() * ROW < MARGIN) {
            newPage();
        }
        write(title, MARGIN, y - 12, 12);
        y -= 20;
        long longest = Math.max(1, bars.stream().mapToLong(Bar::value).max().orElse(1));
        for (Bar bar : bars) {
            write(fit(clean(bar.label()), LABEL - PADDING), MARGIN, y - ROW + 6, TEXT);
            float width = (WIDTH - LABEL - 60) * bar.value() / longest;
            page.setNonStrokingColor(BAR);
            page.addRect(MARGIN + LABEL, y - ROW + 3, Math.max(1, width), ROW - 6);
            page.fill();
            page.setNonStrokingColor(Color.BLACK);
            write(String.valueOf(bar.value()), MARGIN + LABEL + width + PADDING, y - ROW + 6, TEXT);
            y -= ROW;
        }
        y -= 18;
    }

    record Bar(String label, long value) {
    }

    byte[] toBytes() throws IOException {
        page.close();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }

    @Override
    public void close() throws IOException {
        document.close();
    }

    private void newPage() throws IOException {
        if (page != null) {
            page.close();
        }
        PDPage next = new PDPage(PAGE);
        document.addPage(next);
        page = new PDPageContentStream(document, next);
        y = PAGE.getHeight() - MARGIN;
    }

    private void header(List<Object> names, List<Object> example, float column) throws IOException {
        page.setNonStrokingColor(HEADER);
        page.addRect(MARGIN, y - ROW, column * (names.size() + 1), ROW);
        page.fill();
        page.setNonStrokingColor(Color.BLACK);
        row(names, example, column);
    }

    /** Numbers are aligned to the right, as are the names of their columns. */
    private void row(List<Object> values, List<Object> example, float column) throws IOException {
        float left = MARGIN;
        for (int i = 0; i < values.size(); i++) {
            float width = (i == 0 ? 2 * column : column) - 2 * PADDING;
            String text = values.get(i) == null ? "-" : fit(clean(text(values.get(i))), width);
            boolean right = i > 0 && (example.get(i) == null || example.get(i) instanceof Number);
            write(text, left + PADDING + (right ? width - width(text) : 0), y - ROW + 6, TEXT);
            left += width + 2 * PADDING;
        }
        y -= ROW;
        page.setStrokingColor(LINE);
        page.moveTo(MARGIN, y);
        page.lineTo(left, y);
        page.stroke();
    }

    /** 1,250,000 and 33.3. */
    private static String text(Object value) {
        return value instanceof Number number ? new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(
                Locale.ROOT)).format(number) : value.toString();
    }

    private void write(String text, float x, float baseline, float size) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.newLineAtOffset(x, baseline);
        page.showText(text);
        page.endText();
    }

    private float width(String text) throws IOException {
        return font.getStringWidth(text) / 1000 * TEXT;
    }

    private String fit(String text, float max) throws IOException {
        if (width(text) <= max) {
            return text;
        }
        String shorter = text;
        while (!shorter.isEmpty() && width(shorter + "…") > max) {
            shorter = shorter.substring(0, shorter.offsetByCodePoints(shorter.length(), -1));
        }
        return shorter + "…";
    }

    /** A letter the font does not have, e.g. an emoji in a source name, would stop the export. */
    private String clean(String text) {
        StringBuilder clean = new StringBuilder();
        text.codePoints().forEach(letter -> clean.append(known(letter) ? Character.toString(letter) : "?"));
        return clean.toString();
    }

    private boolean known(int letter) {
        try {
            font.encode(Character.toString(letter));
            return !Character.isISOControl(letter);
        } catch (IOException | IllegalArgumentException ex) {
            return false;
        }
    }
}
