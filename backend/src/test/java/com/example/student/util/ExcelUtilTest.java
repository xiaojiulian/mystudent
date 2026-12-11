package com.example.student.util;

import com.example.student.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcelUtilTest {

    private static final String[] HEADERS = {"学号*", "姓名*", "性别*"};

    @Test
    void templateHasHeaderOnlyOnSheet1() {
        byte[] bytes = ExcelUtil.template(HEADERS, new String[]{"20240001", "张三", "男"});
        assertTrue(bytes.length > 0);
        // Sheet1 只有表头，读数应得 0 行（D-6：上传只读 Sheet1）
        List<ExcelUtil.RowData> rows = ExcelUtil.read(new ByteArrayInputStream(bytes));
        assertEquals(0, rows.size());
    }

    @Test
    void exportThenReadRoundTripsRowsWithOneBasedLineNumbers() {
        byte[] bytes = ExcelUtil.export(HEADERS, List.of(
                new String[]{"20240001", "张三", "男"},
                new String[]{"20240002", "李四", "女"}));
        List<ExcelUtil.RowData> rows = ExcelUtil.read(new ByteArrayInputStream(bytes));
        assertEquals(2, rows.size());
        assertEquals(2, rows.get(0).rowNum());
        assertArrayEquals(new String[]{"20240001", "张三", "男"}, rows.get(0).values());
        assertEquals(3, rows.get(1).rowNum());
        assertEquals("李四", rows.get(1).get(1));
    }

    @Test
    void nonXlsxContentIsRejectedWithReadableMessage() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> ExcelUtil.read(new ByteArrayInputStream("not-an-xlsx".getBytes())));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("Excel"));
    }
}
