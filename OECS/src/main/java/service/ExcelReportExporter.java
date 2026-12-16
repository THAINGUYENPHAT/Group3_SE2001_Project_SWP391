package service;

import model.SalesReport;
import java.sql.Date;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import static service.ReportService.DATE_FORMAT;

public final class ExcelReportExporter {

    public void write(OutputStream output, ReportService.Range range, SalesReport report)
            throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Bao cao doanh thu");
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 17);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle moneyStyle = workbook.createCellStyle();
            moneyStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.##"));
            Cell title = sheet.createRow(0).createCell(0);
            title.setCellValue("OECS - BÁO CÁO DOANH THU");
            title.setCellStyle(titleStyle);
            sheet.createRow(2).createCell(0).setCellValue("Từ " + range.start.format(DATE_FORMAT)
                    + " đến " + range.end.format(DATE_FORMAT) + " · Giờ Việt Nam");
            String[] headers = {"Ngày phát sinh", "Đơn giao thành công", "Trước hoàn (VNĐ)",
                "Tiền hoàn (VNĐ)", "Sau hoàn (VNĐ)"};
            Row header = sheet.createRow(4);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }
            int rowIndex = 5;
            for (Object[] item : report.getRevenueByDate()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(((Date) item[0]).toLocalDate().format(DATE_FORMAT));
                row.createCell(1).setCellValue(((Number) item[4]).longValue());
                for (int i = 1; i <= 3; i++) {
                    Cell cell = row.createCell(i + 1);
                    cell.setCellValue(((BigDecimal) item[i]).doubleValue());
                    cell.setCellStyle(moneyStyle);
                }
            }
            if (report.getRevenueByDate().isEmpty()) {
                sheet.createRow(rowIndex++).createCell(0).setCellValue("Không có doanh thu hoặc hoàn tiền trong kỳ.");
            }
            Row total = sheet.createRow(rowIndex++);
            total.createCell(0).setCellValue("Tổng cộng");
            total.createCell(1).setCellValue(report.getRevenueOrders());
            BigDecimal[] amounts = {report.getGrossRevenue(), report.getRefundAmount(), report.getRevenue()};
            for (int i = 0; i < amounts.length; i++) {
                Cell cell = total.createCell(i + 2);
                cell.setCellValue(amounts[i].doubleValue());
                cell.setCellStyle(moneyStyle);
            }
            sheet.createRow(++rowIndex).createCell(0).setCellValue("Trước hoàn: tổng tiền đơn COMPLETED, PAID theo ngày giao thành công; đã gồm phí giao hàng và giảm giá.");
            sheet.createRow(++rowIndex).createCell(0).setCellValue("Tiền hoàn: khoản SUCCESS theo ngày xử lý thành công, kể cả đơn giao từ kỳ trước. Sau hoàn = trước hoàn - tiền hoàn.");
            sheet.createRow(++rowIndex).createCell(0).setCellValue("Ngày/kỳ chỉ có tiền hoàn có thể có doanh thu sau hoàn âm. Đây không phải báo cáo lợi nhuận.");
            sheet.setColumnWidth(0, 23 * 256);
            sheet.setColumnWidth(1, 26 * 256);
            for (int i = 2; i < 5; i++) sheet.setColumnWidth(i, 27 * 256);
            sheet.createFreezePane(0, 5);
            sheet.setDisplayGridlines(false);
            workbook.write(output);
        }
    }
}
