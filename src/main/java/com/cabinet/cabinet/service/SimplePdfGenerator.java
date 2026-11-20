package com.cabinet.cabinet.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A lightweight, dependency-free Vector PDF generator producing clean,
 * standard ISO-32000 compliant PDF documents for medical reports and slips.
 */
public class SimplePdfGenerator {

    public static class PdfPage {
        private final StringBuilder content = new StringBuilder();
        private final double width;
        private final double height;

        public PdfPage(double width, double height) {
            this.width = width;
            this.height = height;
        }

        public double getWidth() { return width; }
        public double getHeight() { return height; }

        public void drawRect(double x, double y, double w, double h, double r, double g, double b, boolean fill, boolean stroke) {
            content.append(String.format(java.util.Locale.US, "q\n%.2f %.2f %.2f rg\n%.2f %.2f %.2f RG\n1 w\n%.2f %.2f %.2f %.2f re\n",
                    r, g, b, r, g, b, x, y, w, h));
            if (fill && stroke) content.append("B\n");
            else if (fill) content.append("f\n");
            else if (stroke) content.append("S\n");
            content.append("Q\n");
        }

        public void drawLine(double x1, double y1, double x2, double y2, double r, double g, double b, double lineWidth) {
            content.append(String.format(java.util.Locale.US, "q\n%.2f %.2f %.2f RG\n%.2f w\n%.2f %.2f m\n%.2f %.2f l\nS\nQ\n",
                    r, g, b, lineWidth, x1, y1, x2, y2));
        }

        public void drawRoundedRect(double x, double y, double w, double h, double radius, double r, double g, double b, boolean fill) {
            // Approximated rounded box
            drawRect(x + radius, y, w - 2 * radius, h, r, g, b, fill, false);
            drawRect(x, y + radius, w, h - 2 * radius, r, g, b, fill, false);
            drawRect(x, y, w, h, r, g, b, false, true);
        }

        public void drawText(String text, double x, double y, String fontRef, double fontSize, double r, double g, double b) {
            if (text == null) text = "";
            String escaped = escapePdfText(text);
            content.append(String.format(java.util.Locale.US,
                    "BT\n/%s %.2f Tf\n%.2f %.2f %.2f rg\n%.2f %.2f Td\n(%s) Tj\nET\n",
                    fontRef, fontSize, r, g, b, x, y, escaped));
        }

        private String escapePdfText(String s) {
            // Replace non-ASCII accents with standard clean characters for standard Type 1 fonts
            String normalized = normalizeAccents(s);
            StringBuilder sb = new StringBuilder();
            for (char c : normalized.toCharArray()) {
                if (c == '(') sb.append("\\(");
                else if (c == ')') sb.append("\\)");
                else if (c == '\\') sb.append("\\\\");
                else if (c >= 32 && c <= 126) sb.append(c);
                else sb.append(' ');
            }
            return sb.toString();
        }

        private String normalizeAccents(String s) {
            if (s == null) return "";
            return s.replace("é", "e").replace("è", "e").replace("ê", "e").replace("ë", "e")
                    .replace("à", "a").replace("â", "a").replace("ä", "a")
                    .replace("î", "i").replace("ï", "i")
                    .replace("ô", "o").replace("ö", "o")
                    .replace("ù", "u").replace("û", "u").replace("ü", "u")
                    .replace("ç", "c").replace("É", "E").replace("È", "E")
                    .replace("À", "A").replace("Ç", "C");
        }

        public byte[] getContentBytes() {
            return content.toString().getBytes(StandardCharsets.ISO_8859_1);
        }
    }

    private final List<PdfPage> pages = new ArrayList<>();

    public PdfPage addPage(double width, double height) {
        PdfPage p = new PdfPage(width, height);
        pages.add(p);
        return p;
    }

    public PdfPage addA4Page() {
        return addPage(595.28, 841.89); // standard A4 portrait
    }

    public void save(File file) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(buildPdfBytes());
        }
    }

    public byte[] buildPdfBytes() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();

        // Header
        out.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".getBytes(StandardCharsets.ISO_8859_1));

        int objCount = 1;

        // 1: Catalog
        offsets.add(out.size());
        writeString(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        // 2: Pages
        offsets.add(out.size());
        StringBuilder kids = new StringBuilder();
        int firstPageObj = 6;
        for (int i = 0; i < pages.size(); i++) {
            kids.append((firstPageObj + i * 2)).append(" 0 R ");
        }
        writeString(out, String.format("2 0 obj\n<< /Type /Pages /Kids [%s] /Count %d >>\nendobj\n", kids.toString().trim(), pages.size()));

        // 3: Font F1 (Helvetica)
        offsets.add(out.size());
        writeString(out, "3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

        // 4: Font F2 (Helvetica-Bold)
        offsets.add(out.size());
        writeString(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

        // 5: Font F3 (Helvetica-Oblique)
        offsets.add(out.size());
        writeString(out, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Oblique >>\nendobj\n");

        // Pages and Content streams
        int currentObj = 6;
        for (PdfPage page : pages) {
            int pageObj = currentObj++;
            int streamObj = currentObj++;

            byte[] streamBytes = page.getContentBytes();

            // Page Object
            offsets.add(out.size());
            writeString(out, String.format(java.util.Locale.US,
                    "%d 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /Font << /F1 3 0 R /F2 4 0 R /F3 5 0 R >> >> /Contents %d 0 R >>\nendobj\n",
                    pageObj, page.getWidth(), page.getHeight(), streamObj));

            // Content Stream Object
            offsets.add(out.size());
            writeString(out, String.format("%d 0 obj\n<< /Length %d >>\nstream\n", streamObj, streamBytes.length));
            out.write(streamBytes);
            writeString(out, "\nendstream\nendobj\n");
        }

        // XRef
        int xrefOffset = out.size();
        writeString(out, String.format("xref\n0 %d\n0000000000 65535 f \n", offsets.size() + 1));
        for (int offset : offsets) {
            writeString(out, String.format("%010d 00000 n \n", offset));
        }

        // Trailer
        writeString(out, String.format("trailer\n<< /Size %d /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n",
                offsets.size() + 1, xrefOffset));

        return out.toByteArray();
    }

    private void writeString(ByteArrayOutputStream out, String s) throws IOException {
        out.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }
}
