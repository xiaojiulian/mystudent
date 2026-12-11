package com.example.student.util;

import com.example.student.exception.BusinessException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Excel（.xlsx）读写工具（FR-API / design §11）。
 * 模板约定：Sheet1 仅表头（供上传解析），Sheet2「填写说明」含示例；上传只读 Sheet1。
 */
public final class ExcelUtil {

    public static final int MAX_ROWS = 5000;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private ExcelUtil() {
    }

    /**
     * 生成模板：Sheet1 仅表头，Sheet2 填写说明（表头 + 1 行示例）。
     */
    public static byte[] template(String[] headers, String[] example) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet data = workbook.createSheet("Sheet1");
            Row headerRow = data.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
                data.setColumnWidth(i, 16 * 256);
            }

            Sheet notes = workbook.createSheet("填写说明");
            notes.createRow(0).createCell(0).setCellValue("字段说明");
            Row noteHeader = notes.createRow(1);
            for (int i = 0; i < headers.length; i++) {
                noteHeader.createCell(i).setCellValue(headers[i]);
                notes.setColumnWidth(i, 16 * 256);
            }
            if (example != null) {
                Row exampleRow = notes.createRow(2);
                for (int i = 0; i < example.length; i++) {
                    exampleRow.createCell(i).setCellValue(example[i]);
                }
            }
            notes.createRow(4).createCell(0)
                    .setCellValue("请只在下发的 Sheet1 中填写数据；带 * 为必填。上传时忽略本说明页。");

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * 导出：首行为表头，其后为数据行（全部字符串化）。
     */
    public static byte[] export(String[] headers, List<String[]> rows) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("数据");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
                sheet.setColumnWidth(i, 18 * 256);
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                String[] values = rows.get(r);
                for (int c = 0; c < values.length; c++) {
                    row.createCell(c).setCellValue(values[c] == null ? "" : values[c]);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * 读取 Sheet1 数据行（不含表头）。行号以 Excel 的 1 基行号为准，便于错误反馈。
     */
    public static List<RowData> read(InputStream inputStream) {
        try (Workbook workbook = open(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BusinessException(400, "Excel 缺少 Sheet1 数据页");
            }
            int lastRow = sheet.getLastRowNum();
            int headerCells = sheet.getRow(0) == null ? 0 : sheet.getRow(0).getLastCellNum();
            List<RowData> rows = new ArrayList<>();
            for (int i = 1; i <= lastRow; i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlank(row, headerCells)) {
                    continue;
                }
                String[] values = new String[Math.max(headerCells, row.getLastCellNum())];
                for (int c = 0; c < values.length; c++) {
                    values[c] = cellString(row.getCell(c));
                }
                rows.add(new RowData(i + 1, values));
            }
            if (rows.size() > MAX_ROWS) {
                throw new BusinessException(400, "导入行数超过上限 " + MAX_ROWS + " 行");
            }
            return rows;
        } catch (IOException ex) {
            throw new BusinessException(400, "无法解析 Excel 文件，请使用 .xlsx 模板");
        }
    }

    /**
     * 打开工作簿。非 .xlsx 内容会抛 POI 的运行时异常，统一转为 400 可读提示。
     */
    private static Workbook open(InputStream inputStream) {
        try {
            return new XSSFWorkbook(inputStream);
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(400, "无法解析 Excel 文件，请使用 .xlsx 模板");
        }
    }

    private static boolean isBlank(Row row, int cells) {
        for (int c = 0; c < Math.max(cells, row.getLastCellNum()); c++) {
            String value = cellString(row.getCell(c));
            if (value != null && !value.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static String cellString(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    LocalDate date = cell.getLocalDateTimeCellValue().toLocalDate();
                    yield DATE_FORMAT.format(date);
                }
                double value = cell.getNumericCellValue();
                if (value == Math.floor(value) && !Double.isInfinite(value)) {
                    yield String.valueOf((long) value);
                }
                yield String.valueOf(value);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> null;
        };
    }

    /**
     * 一行数据：rowNum 为 Excel 1 基行号。
     */
    public record RowData(int rowNum, String[] values) {

        public String get(int index) {
            return index >= 0 && index < values.length ? values[index] : null;
        }
    }

    /**
     * 构造 .xlsx 下载响应（正确的中文文件名 Content-Disposition）。
     */
    public static org.springframework.http.ResponseEntity<org.springframework.core.io.ByteArrayResource>
    xlsxResponse(byte[] bytes, String filename) {
        String encoded = java.net.URLEncoder.encode(filename, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encoded)
                .contentType(org.springframework.http.MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(bytes.length)
                .body(new org.springframework.core.io.ByteArrayResource(bytes));
    }
}
