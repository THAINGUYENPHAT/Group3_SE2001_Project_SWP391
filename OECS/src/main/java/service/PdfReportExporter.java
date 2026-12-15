package service;

import model.SalesReport;
import java.sql.Date;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import static service.ReportService.DATE_FORMAT;

public final class PdfReportExporter {

    public void write(
            OutputStream output,
            ReportService.Range range,
            SalesReport report,
            InputStream regularStream,
            InputStream boldStream) throws IOException {
        if (regularStream == null || boldStream == null) {
            throw new IOException("Không tìm thấy font Noto Sans trong WEB-INF/fonts.");
        }

        try (PDDocument document = new PDDocument()) {

            PDType0Font regular = PDType0Font.load(document, regularStream, true);
            PDType0Font bold = PDType0Font.load(document, boldStream, true);

            try (PdfWriter pdf = new PdfWriter(document, regular, bold)) {
                pdf.heading("OECS - BÁO CÁO DOANH THU");
                pdf.paragraph("Từ " + range.start.format(DATE_FORMAT)
                        + " đến " + range.end.format(DATE_FORMAT) + " · Giờ Việt Nam");
                pdf.paragraph("Doanh thu trước hoàn: " + formatMoney(report.getGrossRevenue()) + " VNĐ");
                pdf.paragraph("Tiền hoàn trong kỳ: " + formatMoney(report.getRefundAmount()) + " VNĐ");
                pdf.paragraph("Doanh thu sau hoàn: " + formatMoney(report.getRevenue()) + " VNĐ");
                pdf.paragraph("Đơn giao thành công trong kỳ: " + report.getRevenueOrders());
                pdf.space(10);
                pdf.section("DOANH THU THEO NGÀY · VNĐ");
                if (report.getRevenueByDate().isEmpty()) {
                    pdf.paragraph("Không có doanh thu hoặc hoàn tiền trong kỳ.");
                } else {
                    pdf.beginTable(new String[]{"Ngày", "Số đơn", "Trước hoàn", "Tiền hoàn", "Sau hoàn"},
                            new float[]{80, 45, 125, 125, 125});
                    for (Object[] day : report.getRevenueByDate()) {
                        pdf.tableRow(((Date) day[0]).toLocalDate().format(DATE_FORMAT), String.valueOf(day[4]),
                                formatMoney((BigDecimal) day[1]), formatMoney((BigDecimal) day[2]),
                                formatMoney((BigDecimal) day[3]));
                    }
                    pdf.tableRow("Tổng cộng", String.valueOf(report.getRevenueOrders()),
                            formatMoney(report.getGrossRevenue()), formatMoney(report.getRefundAmount()),
                            formatMoney(report.getRevenue()));
                }
                pdf.space(14);
                pdf.paragraph("Trước hoàn: tổng tiền đơn COMPLETED, PAID theo ngày giao thành công; đã gồm phí giao hàng và giảm giá.");
                pdf.paragraph("Tiền hoàn: khoản SUCCESS theo ngày xử lý thành công, kể cả đơn giao từ kỳ trước. Sau hoàn = trước hoàn - tiền hoàn.");
                pdf.paragraph("Ngày/kỳ chỉ có tiền hoàn có thể có doanh thu sau hoàn âm. Đây không phải báo cáo lợi nhuận.");
            }

            document.save(output);
        }
    }

    private static String formatMoney(BigDecimal value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(
                        new Locale("vi", "VN")
                );

        symbols.setGroupingSeparator('.');

        DecimalFormat formatter = new DecimalFormat("#,##0.##", symbols);

        return formatter.format(
                value == null
                        ? BigDecimal.ZERO
                        : value
        );
    }

    private static class PdfWriter implements AutoCloseable {
        private static final float PAGE_TOP = 780;
        private static final float PAGE_BOTTOM = 48;
        private static final float LEFT = 47;

        private final PDDocument document;
        private final PDType0Font regularFont;
        private final PDType0Font boldFont;

        private PDPageContentStream content;
        private float y;

        private String[] tableHeaders;
        private float[] tableWidths;
        private boolean tableActive = false;
        private int pageNumber = 0;

        PdfWriter(
                PDDocument document,
                PDType0Font regularFont,
                PDType0Font boldFont) throws IOException {
            this.document = document;
            this.regularFont = regularFont;
            this.boldFont = boldFont;

            newPage();
        }

        private void newPage() throws IOException {
            if (content != null) {
                content.close();
            }

            PDPage page = new PDPage(PDRectangle.A4);

            document.addPage(page);

            content = new PDPageContentStream(document, page);

            y = PAGE_TOP;
            pageNumber++;

            if (pageNumber > 1) {
                drawText("OECS - Báo cáo doanh thu (tiếp)", LEFT, y, 10, true);

                y -= 29;
            }
        }

        private void ensureSpace(float height)
                throws IOException {
            if (y - height < PAGE_BOTTOM) {
                newPage();

                // Lặp lại tiêu đề bảng ở trang mới
                if (tableActive && tableHeaders != null) {
                    drawTableHeader();
                }
            }
        }

        void heading(String text) throws IOException {
            tableActive = false;
            ensureSpace(38);

            drawText(text, LEFT, y, 16, true);

            y -= 36;
        }

        void section(String text) throws IOException {
            tableActive = false;
            ensureSpace(35);

            drawText(text, LEFT, y, 11, true);

            y -= 26;
        }

        void paragraph(String text) throws IOException {
            tableActive = false;

            List<String> lines = wrapText(text, regularFont, 10, 500);

            for (String line : lines) {
                ensureSpace(18);

                drawText(line, LEFT, y, 10, false);

                y -= 18;
            }
        }

        void space(float height) throws IOException {
            tableActive = false;
            ensureSpace(height);

            y -= height;
        }

        void beginTable(
                String[] headers,
                float[] widths) throws IOException {
            tableActive = false;

            ensureSpace(25);

            tableHeaders = headers;
            tableWidths = widths;
            tableActive = true;

            drawTableHeader();
        }

        private void drawTableHeader() throws IOException {
            float x = LEFT;

            for (int i = 0; i < tableHeaders.length; i++) {
                drawText(
                        tableHeaders[i],
                        x, y, 9, true
                );

                x += tableWidths[i];
            }

            y -= 22;
        }

        void tableRow(String... cells) throws IOException {
            if (!tableActive) {
                throw new IOException("Chưa khởi tạo bảng PDF.");
            }

            List<List<String>> wrapped = new ArrayList<>();

            int maxLines = 1;

            for (int i = 0; i < cells.length; i++) {
                List<String> lines = wrapText(
                        cells[i],
                        regularFont,
                        9,
                        tableWidths[i] - 12
                );

                wrapped.add(lines);

                maxLines = Math.max(
                        maxLines,
                        lines.size()
                );
            }

            float rowHeight = maxLines * 15 + 6;

            ensureSpace(rowHeight);

            float x = LEFT;

            for (int i = 0; i < wrapped.size(); i++) {
                List<String> lines = wrapped.get(i);

                for (int j = 0; j < lines.size(); j++) {
                    drawText(
                            lines.get(j),
                            x,
                            y - (j * 15),
                            9,
                            false
                    );
                }

                x += tableWidths[i];
            }

            y -= rowHeight;
        }

        private void drawText(
                String text,
                float x,
                float positionY,
                int fontSize,
                boolean bold) throws IOException {
            PDType0Font font = bold ? boldFont : regularFont;

            String safeText = text == null ? "" : text;

            if (safeText.isEmpty()) {
                return;
            }

            content.beginText();

            content.setFont(font, fontSize);

            content.newLineAtOffset(x, positionY);

            content.showText(safeText);

            content.endText();
        }

        private List<String> wrapText(
                String text,
                PDType0Font font,
                int fontSize,
                float maxWidth) throws IOException {
            List<String> result = new ArrayList<>();

            if (text == null || text.trim().isEmpty()) {
                result.add("");
                return result;
            }

            StringBuilder current = new StringBuilder();

            for (String word : text.trim().split("\\s+")) {
                String candidate = current.length() == 0
                        ? word
                        : current + " " + word;

                if (textWidth(candidate, font, fontSize) <= maxWidth) {
                    current.setLength(0);
                    current.append(candidate);
                } else {
                    if (current.length() > 0) {
                        result.add(current.toString());
                        current.setLength(0);
                    }

                    StringBuilder part = new StringBuilder();

                    for (int offset = 0;
                            offset < word.length();) {
                        int cp = word.codePointAt(offset);

                        String ch = new String(
                                Character.toChars(cp)
                        );

                        String test = part.toString() + ch;

                        if (part.length() > 0
                                && textWidth(test, font, fontSize) > maxWidth) {
                            result.add(part.toString());
                            part.setLength(0);
                        }

                        part.append(ch);

                        offset += Character.charCount(cp);
                    }

                    current.append(part);
                }
            }

            if (current.length() > 0) {
                result.add(current.toString());
            }

            return result;
        }

        private float textWidth(
                String text,
                PDType0Font font,
                int fontSize) throws IOException {
            return font.getStringWidth(text)
                    / 1000f * fontSize;
        }

        @Override
        public void close() throws IOException {
            if (content != null) {
                content.close();
                content = null;
            }
        }
    }
}
