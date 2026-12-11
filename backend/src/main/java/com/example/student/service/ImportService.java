package com.example.student.service;

import com.example.student.vo.ImportResultVO;

import java.io.InputStream;

/**
 * Excel 导入 / 模板（FR-API、D-6、Q-7）：逐行校验，正确行入库、错误行反馈。
 */
public interface ImportService {

    String[] STUDENT_HEADERS = {
            "学号*", "姓名*", "性别*", "出生日期", "班级编号", "手机号", "邮箱", "入学日期", "学籍状态", "地址"};

    String[] SCORE_HEADERS = {"学号*", "课程编号*", "学期*", "成绩*", "备注"};

    byte[] studentTemplate();

    ImportResultVO importStudents(InputStream inputStream);

    byte[] scoreTemplate();

    ImportResultVO importScores(InputStream inputStream);
}
