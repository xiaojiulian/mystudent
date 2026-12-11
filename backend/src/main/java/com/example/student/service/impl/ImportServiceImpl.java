package com.example.student.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.Score;
import com.example.student.entity.ScoreLog;
import com.example.student.entity.Student;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.ScoreLogMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.security.DataScope;
import com.example.student.security.UserContext;
import com.example.student.service.ImportService;
import com.example.student.util.ExcelUtil;
import com.example.student.vo.ImportResultVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class ImportServiceImpl implements ImportService {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final StudentMapper studentMapper;
    private final ClazzMapper clazzMapper;
    private final CourseMapper courseMapper;
    private final ScoreMapper scoreMapper;
    private final ScoreLogMapper scoreLogMapper;
    private final DataScope dataScope;

    public ImportServiceImpl(StudentMapper studentMapper,
                             ClazzMapper clazzMapper,
                             CourseMapper courseMapper,
                             ScoreMapper scoreMapper,
                             ScoreLogMapper scoreLogMapper,
                             DataScope dataScope) {
        this.studentMapper = studentMapper;
        this.clazzMapper = clazzMapper;
        this.courseMapper = courseMapper;
        this.scoreMapper = scoreMapper;
        this.scoreLogMapper = scoreLogMapper;
        this.dataScope = dataScope;
    }

    @Override
    public byte[] studentTemplate() {
        return ExcelUtil.template(STUDENT_HEADERS,
                new String[]{"20240001", "张三", "男", "2006-05-01", "C2401", "13800000000",
                        "zhangsan@school.edu.cn", "2024-09-01", "在读", "北京市海淀区学院路 1 号"});
    }

    @Override
    @Transactional
    public ImportResultVO importStudents(InputStream inputStream) {
        UserContext.requireAnyOf(UserContext.ADMIN, UserContext.TEACHER);
        List<ExcelUtil.RowData> rows = ExcelUtil.read(inputStream);
        List<ImportResultVO.ErrorItem> errors = new ArrayList<>();
        List<Student> toInsert = new ArrayList<>();
        Map<String, Long> clazzByNo = loadClazzNos();
        Set<String> seenNos = new HashSet<>();

        for (ExcelUtil.RowData row : rows) {
            String studentNo = trim(row.get(0));
            String name = trim(row.get(1));
            String gender = trim(row.get(2));
            String birthday = trim(row.get(3));
            String clazzNo = trim(row.get(4));
            String phone = trim(row.get(5));
            String email = trim(row.get(6));
            String enrollmentDate = trim(row.get(7));
            String statusText = trim(row.get(8));
            String address = trim(row.get(9));

            boolean ok = true;
            if (!StringUtils.hasText(studentNo)) {
                errors.add(error(row.rowNum(), "学号", studentNo, "学号不能为空"));
                ok = false;
            } else if (!seenNos.add(studentNo)) {
                errors.add(error(row.rowNum(), "学号", studentNo, "文件内学号重复"));
                ok = false;
            } else if (studentExists(studentNo)) {
                errors.add(error(row.rowNum(), "学号", studentNo, "学号已存在"));
                ok = false;
            }
            if (!StringUtils.hasText(name)) {
                errors.add(error(row.rowNum(), "姓名", name, "姓名不能为空"));
                ok = false;
            }
            Integer genderValue = genderValue(gender);
            if (genderValue == null) {
                errors.add(error(row.rowNum(), "性别", gender, "性别须为「男」或「女」"));
                ok = false;
            }
            Long clazzId = null;
            if (StringUtils.hasText(clazzNo)) {
                clazzId = clazzByNo.get(clazzNo);
                if (clazzId == null) {
                    errors.add(error(row.rowNum(), "班级编号", clazzNo, "班级不存在"));
                    ok = false;
                }
            }
            if (StringUtils.hasText(phone) && !PHONE.matcher(phone).matches()) {
                errors.add(error(row.rowNum(), "手机号", phone, "手机号格式不正确"));
                ok = false;
            }
            if (StringUtils.hasText(email) && !EMAIL.matcher(email).matches()) {
                errors.add(error(row.rowNum(), "邮箱", email, "邮箱格式不正确"));
                ok = false;
            }
            LocalDate birthdayDate = parseDate(row.rowNum(), "出生日期", birthday, errors);
            if (StringUtils.hasText(birthday) && birthdayDate == null) {
                ok = false;
            }
            LocalDate enrollDate = parseDate(row.rowNum(), "入学日期", enrollmentDate, errors);
            if (StringUtils.hasText(enrollmentDate) && enrollDate == null) {
                ok = false;
            }
            Integer statusValue = statusValue(statusText);
            if (StringUtils.hasText(statusText) && statusValue == null) {
                errors.add(error(row.rowNum(), "学籍状态", statusText, "状态须为 在读/休学/毕业/退学"));
                ok = false;
            }
            if (!ok) {
                continue;
            }
            Student student = new Student();
            student.setStudentNo(studentNo);
            student.setName(name);
            student.setGender(genderValue);
            student.setBirthday(birthdayDate);
            student.setClazzId(clazzId);
            student.setPhone(StringUtils.hasText(phone) ? phone : null);
            student.setEmail(StringUtils.hasText(email) ? email : null);
            student.setEnrollmentDate(enrollDate);
            student.setStatus(statusValue == null ? 1 : statusValue);
            student.setAddress(StringUtils.hasText(address) ? address : null);
            toInsert.add(student);
        }

        for (Student student : toInsert) {
            studentMapper.insert(student);
        }
        return new ImportResultVO(rows.size(), toInsert.size(), errors.size(), errors);
    }

    @Override
    public byte[] scoreTemplate() {
        return ExcelUtil.template(SCORE_HEADERS,
                new String[]{"20240001", "CS101", "2024-2025-1", "87.5", ""});
    }

    @Override
    @Transactional
    public ImportResultVO importScores(InputStream inputStream) {
        UserContext.requireAnyOf(UserContext.ADMIN, UserContext.TEACHER);
        Set<Long> teacherCourses = UserContext.isTeacher()
                ? dataScope.teacherCourseIds(dataScope.currentTeacherId()) : null;
        List<ExcelUtil.RowData> rows = ExcelUtil.read(inputStream);
        List<ImportResultVO.ErrorItem> errors = new ArrayList<>();
        List<Score> toInsert = new ArrayList<>();
        List<ScoreLog> logs = new ArrayList<>();
        Map<String, Student> studentByNo = loadStudentsByNo();
        Map<String, Course> courseByNo = loadCoursesByNo();
        Set<String> seenKeys = new HashSet<>();

        for (ExcelUtil.RowData row : rows) {
            String studentNo = trim(row.get(0));
            String courseNo = trim(row.get(1));
            String term = trim(row.get(2));
            String scoreText = trim(row.get(3));
            String remark = trim(row.get(4));

            boolean ok = true;
            Student student = studentNo == null ? null : studentByNo.get(studentNo);
            if (!StringUtils.hasText(studentNo) || student == null) {
                errors.add(error(row.rowNum(), "学号", studentNo, "学生不存在"));
                ok = false;
            }
            Course course = courseNo == null ? null : courseByNo.get(courseNo);
            if (!StringUtils.hasText(courseNo) || course == null) {
                errors.add(error(row.rowNum(), "课程编号", courseNo, "课程不存在"));
                ok = false;
            } else if (teacherCourses != null && !teacherCourses.contains(course.getId())) {
                errors.add(error(row.rowNum(), "课程编号", courseNo, "仅能导入本人所授课程"));
                ok = false;
            }
            if (!StringUtils.hasText(term)) {
                errors.add(error(row.rowNum(), "学期", term, "学期不能为空"));
                ok = false;
            }
            BigDecimal score = parseScore(row.rowNum(), scoreText, errors);
            if (score == null) {
                ok = false;
            }
            if (!ok) {
                continue;
            }
            String key = student.getId() + "#" + course.getId() + "#" + term;
            if (!seenKeys.add(key)) {
                errors.add(error(row.rowNum(), "学号", studentNo, "文件内该学生课程学期重复"));
                continue;
            }
            Score entity = scoreMapper.selectOne(Wrappers.<Score>lambdaQuery()
                    .eq(Score::getStudentId, student.getId())
                    .eq(Score::getCourseId, course.getId())
                    .eq(Score::getExamTerm, term));
            if (entity == null) {
                entity = new Score();
                entity.setStudentId(student.getId());
                entity.setCourseId(course.getId());
                entity.setExamTerm(term);
                entity.setScore(score);
                entity.setRemark(StringUtils.hasText(remark) ? remark : null);
                entity.setUpdatedBy(UserContext.getUserId());
                entity.setUpdatedByName(currentUserName());
                toInsert.add(entity);
            } else {
                BigDecimal before = entity.getScore();
                entity.setScore(score);
                entity.setRemark(StringUtils.hasText(remark) ? remark : entity.getRemark());
                entity.setUpdatedBy(UserContext.getUserId());
                entity.setUpdatedByName(currentUserName());
                scoreMapper.updateById(entity);
                if (before == null || before.compareTo(score) != 0) {
                    ScoreLog log = new ScoreLog();
                    log.setScoreId(entity.getId());
                    log.setBeforeValue(before);
                    log.setAfterValue(score);
                    log.setOperatorId(UserContext.getUserId());
                    log.setOperatorName(currentUserName());
                    logs.add(log);
                }
                errors.add(error(row.rowNum(), "学号", studentNo, "该成绩已存在，已更新"));
            }
        }

        for (Score score : toInsert) {
            scoreMapper.insert(score);
        }
        for (ScoreLog log : logs) {
            scoreLogMapper.insert(log);
        }
        // 「已存在，已更新」只作为提示，不计入失败行
        List<ImportResultVO.ErrorItem> blocking = errors.stream()
                .filter(item -> !item.reason().contains("已更新"))
                .toList();
        int failedRows = (int) errors.stream()
                .filter(item -> !item.reason().contains("已更新"))
                .map(ImportResultVO.ErrorItem::row)
                .distinct().count();
        return new ImportResultVO(rows.size(), rows.size() - failedRows, failedRows, blocking);
    }

    private BigDecimal parseScore(int row, String text, List<ImportResultVO.ErrorItem> errors) {
        if (!StringUtils.hasText(text)) {
            errors.add(error(row, "成绩", text, "成绩不能为空"));
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.valueOf(100)) > 0) {
                errors.add(error(row, "成绩", text, "成绩必须在 0-100 之间"));
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.add(error(row, "成绩", text, "成绩必须为数字"));
            return null;
        }
    }

    private Map<String, Long> loadClazzNos() {
        Map<String, Long> map = new HashMap<>();
        for (Clazz clazz : clazzMapper.selectList(null)) {
            map.put(clazz.getClassNo(), clazz.getId());
        }
        return map;
    }

    private Map<String, Student> loadStudentsByNo() {
        Map<String, Student> map = new HashMap<>();
        for (Student student : studentMapper.selectList(null)) {
            map.put(student.getStudentNo(), student);
        }
        return map;
    }

    private Map<String, Course> loadCoursesByNo() {
        Map<String, Course> map = new HashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            map.put(course.getCourseNo(), course);
        }
        return map;
    }

    private boolean studentExists(String studentNo) {
        return studentMapper.selectCount(Wrappers.<Student>lambdaQuery()
                .eq(Student::getStudentNo, studentNo)) > 0;
    }

    private LocalDate parseDate(int row, String field, String text, List<ImportResultVO.ErrorItem> errors) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ex) {
            errors.add(error(row, field, text, "日期格式须为 yyyy-MM-dd"));
            return null;
        }
    }

    private Integer genderValue(String text) {
        if ("男".equals(text) || "1".equals(text)) {
            return 1;
        }
        if ("女".equals(text) || "2".equals(text)) {
            return 2;
        }
        return null;
    }

    private Integer statusValue(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        return switch (text) {
            case "在读", "1" -> 1;
            case "休学", "2" -> 2;
            case "毕业", "3" -> 3;
            case "退学", "4" -> 4;
            default -> null;
        };
    }

    private String currentUserName() {
        return UserContext.get() == null ? null : UserContext.get().realName();
    }

    private static ImportResultVO.ErrorItem error(int row, String field, String value, String reason) {
        return new ImportResultVO.ErrorItem(row, field, value, reason);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    /** 显式拒绝非 .xlsx 之外的类型由控制器处理；此处仅防御性校验。 */
    public static void requireXlsx(String filename) {
        if (filename == null || !filename.toLowerCase().endsWith(".xlsx")) {
            throw new BusinessException(400, "仅支持 .xlsx 文件");
        }
    }
}
