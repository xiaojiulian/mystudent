package com.example.student.integration;

import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.CourseSchedule;
import com.example.student.entity.Student;
import com.example.student.entity.SysUser;
import com.example.student.entity.Teacher;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.CourseScheduleMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.SysUserMapper;
import com.example.student.mapper.TeacherMapper;
import com.example.student.support.InMemoryRedis;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 集成测试基类：H2（MySQL 兼容模式）+ 内存 Redis 替身，覆盖真实 HTTP 链路。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
abstract class AbstractApiTest {

    static final String ADMIN = "admin";
    static final String TEACHER = "teacher01";
    static final String STUDENT = "student01";
    static final String STUDENT2 = "student02";

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected SysUserMapper sysUserMapper;

    @Autowired
    protected TeacherMapper teacherMapper;

    @Autowired
    protected ClazzMapper clazzMapper;

    @Autowired
    protected StudentMapper studentMapper;

    @Autowired
    protected CourseMapper courseMapper;

    @Autowired
    protected CourseScheduleMapper courseScheduleMapper;

    @Autowired
    protected EnrollmentMapper enrollmentMapper;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @MockBean
    protected StringRedisTemplate redisTemplate;

    protected Long teacherId;
    protected Long clazzId;
    protected Long studentId;
    protected Long student2Id;
    protected Long courseId;

    protected String adminToken;
    protected String teacherToken;
    protected String studentToken;
    protected String student2Token;

    @BeforeEach
    void baseSetUp() {
        InMemoryRedis.configure(redisTemplate);
        clearDatabase();
    }

    /** 标准夹具：1 教师 / 1 班级 / 2 学生 / 1 课程 / 3 账号与令牌。 */
    protected void seedBase() throws Exception {
        teacherId = insertTeacher("T001", "张老师");

        clazzId = insertClazz("C001", "计算机2401班", 2024, teacherId);

        studentId = insertStudent("20240001", "王浩然", clazzId);
        student2Id = insertStudent("20240002", "李思远", clazzId);

        courseId = insertCourse("CS101", "程序设计基础", teacherId, 40, null);

        insertUser(ADMIN, "Admin@12345", "系统管理员", "ADMIN", null, null);
        insertUser(TEACHER, "Teacher@12345", "张老师", "TEACHER", teacherId, null);
        insertUser(STUDENT, "Student@12345", "王浩然", "STUDENT", null, studentId);
        insertUser(STUDENT2, "Student@12345", "李思远", "STUDENT", null, student2Id);

        adminToken = login(ADMIN, "Admin@12345");
        teacherToken = login(TEACHER, "Teacher@12345");
        studentToken = login(STUDENT, "Student@12345");
        student2Token = login(STUDENT2, "Student@12345");
    }

    // ------------------------------------------------------------- fixtures

    protected Long insertTeacher(String no, String name) {
        Teacher teacher = new Teacher();
        teacher.setTeacherNo(no);
        teacher.setName(name);
        teacher.setGender(1);
        teacher.setDepartment("计算机学院");
        teacherMapper.insert(teacher);
        return teacher.getId();
    }

    protected Long insertClazz(String no, String name, int grade, Long headTeacherId) {
        Clazz clazz = new Clazz();
        clazz.setClassNo(no);
        clazz.setClassName(name);
        clazz.setMajor("计算机科学与技术");
        clazz.setGrade(grade);
        clazz.setHeadTeacherId(headTeacherId);
        clazzMapper.insert(clazz);
        return clazz.getId();
    }

    protected Long insertStudent(String no, String name, Long inClazzId) {
        Student student = new Student();
        student.setStudentNo(no);
        student.setName(name);
        student.setGender(1);
        student.setClazzId(inClazzId);
        student.setStatus(1);
        studentMapper.insert(student);
        return student.getId();
    }

    /**
     * 插入课程：capacity 0 表示不限；openGrades 为空表示全部年级；
     * enrollStart/End 为 null 表示窗口不限制。
     */
    protected Long insertCourse(String no, String name, Long courseTeacherId, int capacity,
                               String openGrades) {
        return insertCourse(no, name, courseTeacherId, capacity, openGrades, null, null);
    }

    protected Long insertCourse(String no, String name, Long courseTeacherId, int capacity,
                                String openGrades, LocalDateTime enrollStart, LocalDateTime enrollEnd) {
        Course course = new Course();
        course.setCourseNo(no);
        course.setCourseName(name);
        course.setCredit(new BigDecimal("3.0"));
        course.setHours(48);
        course.setTeacherId(courseTeacherId);
        course.setSemester("2024-2025-1");
        course.setCourseType(2);
        course.setCapacity(capacity);
        course.setOpenGrades(openGrades);
        course.setEnrollStart(enrollStart);
        course.setEnrollEnd(enrollEnd);
        courseMapper.insert(course);
        return course.getId();
    }

    protected void insertSchedule(Long targetCourseId, int weekday, int startSection, int endSection) {
        CourseSchedule schedule = new CourseSchedule();
        schedule.setCourseId(targetCourseId);
        schedule.setWeekday(weekday);
        schedule.setStartSection(startSection);
        schedule.setEndSection(endSection);
        courseScheduleMapper.insert(schedule);
    }

    protected void insertUser(String username, String rawPassword, String realName, String role,
                              Long teacherRef, Long studentRef) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRealName(realName);
        user.setRole(role);
        user.setStatus(1);
        user.setTeacherId(teacherRef);
        user.setStudentId(studentRef);
        sysUserMapper.insert(user);
    }

    protected void clearDatabase() {
        for (String table : new String[]{"score_log", "score", "attendance", "enrollment", "leave_request",
                "announcement_read", "announcement", "course_schedule", "course",
                "dorm_transfer_request", "dorm_assignment", "dorm_bed", "dorm_room", "dorm_building",
                "student", "clazz", "teacher", "sys_user"}) {
            jdbcTemplate.execute("DELETE FROM " + table);
        }
    }

    // ------------------------------------------------------------- requests

    protected String login(String username, String password) throws Exception {
        ResponseEntity<String> response = rest.postForEntity("/api/auth/login",
                new HttpEntity<>(Map.of("username", username, "password", password,
                        "captchaId", "captcha-" + username, "captchaCode", InMemoryRedis.CAPTCHA_CODE),
                        jsonHeaders()),
                String.class);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertEquals(0, body.get("code").asInt(), "login failed: " + body);
        return data(response).get("token").asText();
    }

    protected ResponseEntity<String> exchange(String url, HttpMethod method, String token) {
        return rest.exchange(url, method, new HttpEntity<>(bearer(token)), String.class);
    }

    protected ResponseEntity<String> postJson(String url, String token, Object body) throws Exception {
        return rest.exchange(url, HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), bearer(token)), String.class);
    }

    protected ResponseEntity<String> putJson(String url, String token, Object body) throws Exception {
        return rest.exchange(url, HttpMethod.PUT,
                new HttpEntity<>(objectMapper.writeValueAsString(body), bearer(token)), String.class);
    }

    protected JsonNode data(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("data");
    }

    protected int code(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("code").asInt();
    }

    protected HttpHeaders bearer(String token) {
        HttpHeaders headers = jsonHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    protected HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
