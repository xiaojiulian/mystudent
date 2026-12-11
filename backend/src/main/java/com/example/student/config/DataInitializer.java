package com.example.student.config;

import com.example.student.entity.Clazz;
import com.example.student.entity.Course;
import com.example.student.entity.CourseSchedule;
import com.example.student.entity.Enrollment;
import com.example.student.entity.Score;
import com.example.student.entity.Student;
import com.example.student.entity.SysUser;
import com.example.student.entity.Teacher;
import com.example.student.mapper.ClazzMapper;
import com.example.student.mapper.CourseMapper;
import com.example.student.mapper.CourseScheduleMapper;
import com.example.student.mapper.EnrollmentMapper;
import com.example.student.mapper.ScoreMapper;
import com.example.student.mapper.StudentMapper;
import com.example.student.mapper.SysUserMapper;
import com.example.student.mapper.TeacherMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * 首次启动时写入演示账号与基础数据，便于直接体验系统。
 * 通过 INIT_DATA_ENABLED=false 可关闭。
 * 口令一律经 BCrypt 存储；日志不打印任何明文口令（BR-10 / AC-B15）。
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final boolean enabled;
    private final String adminPassword;
    private final String teacherPassword;
    private final String studentPassword;
    private final SysUserMapper sysUserMapper;
    private final TeacherMapper teacherMapper;
    private final ClazzMapper clazzMapper;
    private final StudentMapper studentMapper;
    private final CourseMapper courseMapper;
    private final CourseScheduleMapper courseScheduleMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final ScoreMapper scoreMapper;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(@Value("${app.init-data.enabled:true}") boolean enabled,
                           @Value("${app.init-data.admin-password:Admin@12345}") String adminPassword,
                           @Value("${app.init-data.teacher-password:Teacher@12345}") String teacherPassword,
                           @Value("${app.init-data.student-password:Student@12345}") String studentPassword,
                           SysUserMapper sysUserMapper,
                           TeacherMapper teacherMapper,
                           ClazzMapper clazzMapper,
                           StudentMapper studentMapper,
                           CourseMapper courseMapper,
                           CourseScheduleMapper courseScheduleMapper,
                           EnrollmentMapper enrollmentMapper,
                           ScoreMapper scoreMapper,
                           PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.adminPassword = adminPassword;
        this.teacherPassword = teacherPassword;
        this.studentPassword = studentPassword;
        this.sysUserMapper = sysUserMapper;
        this.teacherMapper = teacherMapper;
        this.clazzMapper = clazzMapper;
        this.studentMapper = studentMapper;
        this.courseMapper = courseMapper;
        this.courseScheduleMapper = courseScheduleMapper;
        this.enrollmentMapper = enrollmentMapper;
        this.scoreMapper = scoreMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        seedTeachers();
        seedClazzes();
        seedStudents();
        seedCourses();
        seedSchedules();
        seedUsers();
        seedScores();
        seedEnrollments();
    }

    private void seedUsers() {
        if (sysUserMapper.selectCount(null) > 0) {
            return;
        }
        List<Teacher> teachers = teacherMapper.selectList(null);
        List<Student> students = studentMapper.selectList(null);
        sysUserMapper.insert(buildUser("admin", adminPassword, "系统管理员", "ADMIN", null, null));
        sysUserMapper.insert(buildUser("teacher01", teacherPassword, "张伟", "TEACHER",
                teachers.isEmpty() ? null : teachers.get(0).getId(), null));
        sysUserMapper.insert(buildUser("student01", studentPassword,
                students.isEmpty() ? "演示学生" : students.get(0).getName(), "STUDENT", null,
                students.isEmpty() ? null : students.get(0).getId()));
        // 不打印任何明文口令（凭据经安全渠道交付，见 docs/DEPLOY-MACOS.md）
        log.info("已初始化演示账号 admin / teacher01 / student01（口令经环境变量配置，未写入日志）");
    }

    private SysUser buildUser(String username, String rawPassword, String realName, String role,
                              Long teacherId, Long studentId) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRealName(realName);
        user.setRole(role);
        user.setStatus(1);
        user.setTeacherId(teacherId);
        user.setStudentId(studentId);
        return user;
    }

    private void seedTeachers() {
        if (teacherMapper.selectCount(null) > 0) {
            return;
        }
        String[][] data = {
                {"T2024001", "张伟", "1", "教授", "计算机学院"},
                {"T2024002", "李娜", "2", "副教授", "计算机学院"},
                {"T2024003", "王强", "1", "讲师", "软件学院"},
                {"T2024004", "刘敏", "2", "教授", "数学学院"},
                {"T2024005", "陈杰", "1", "副教授", "大数据学院"},
                {"T2024006", "赵丽", "2", "讲师", "人工智能学院"}
        };
        for (int i = 0; i < data.length; i++) {
            Teacher teacher = new Teacher();
            teacher.setTeacherNo(data[i][0]);
            teacher.setName(data[i][1]);
            teacher.setGender(Integer.parseInt(data[i][2]));
            teacher.setTitle(data[i][3]);
            teacher.setDepartment(data[i][4]);
            teacher.setPhone("1380000" + String.format("%04d", i + 1));
            teacher.setEmail(data[i][0].toLowerCase() + "@school.edu.cn");
            teacherMapper.insert(teacher);
        }
    }

    private void seedClazzes() {
        if (clazzMapper.selectCount(null) > 0) {
            return;
        }
        String[][] data = {
                {"C2401", "计算机2401班", "计算机科学与技术", "2024"},
                {"C2402", "计算机2402班", "计算机科学与技术", "2024"},
                {"C2403", "软件2401班", "软件工程", "2024"},
                {"C2404", "数学2401班", "数学与应用数学", "2024"},
                {"C2405", "大数据2401班", "数据科学与大数据技术", "2024"},
                {"C2406", "人工智能2301班", "人工智能", "2023"}
        };
        List<Teacher> teachers = teacherMapper.selectList(null);
        for (int i = 0; i < data.length; i++) {
            Clazz clazz = new Clazz();
            clazz.setClassNo(data[i][0]);
            clazz.setClassName(data[i][1]);
            clazz.setMajor(data[i][2]);
            clazz.setGrade(Integer.parseInt(data[i][3]));
            if (!teachers.isEmpty()) {
                clazz.setHeadTeacherId(teachers.get(i % teachers.size()).getId());
            }
            clazzMapper.insert(clazz);
        }
    }

    private void seedStudents() {
        if (studentMapper.selectCount(null) > 0) {
            return;
        }
        String[] names = {
                "王浩然", "李思远", "张雨欣", "刘子涵", "陈晨", "杨帆", "赵一鸣", "黄晓彤", "周子轩", "吴佳怡",
                "徐磊", "孙悦", "马超", "朱琳", "胡俊", "郭静", "何鑫", "高远", "林雪", "罗浩",
                "郑爽", "梁宇", "谢婷", "宋佳", "唐磊", "许晴", "韩雪", "冯博", "邓超", "曹颖"
        };
        List<Clazz> clazzes = clazzMapper.selectList(null);
        Random random = new Random(2024);
        for (int i = 0; i < names.length; i++) {
            Clazz clazz = clazzes.isEmpty() ? null : clazzes.get(i % clazzes.size());
            Student student = new Student();
            int year = clazz == null ? 2024 : clazz.getGrade();
            student.setStudentNo(year + String.format("%04d", i + 1));
            student.setName(names[i]);
            student.setGender(i % 2 == 0 ? 1 : 2);
            student.setBirthday(LocalDate.of(year - 18, 1 + random.nextInt(12), 1 + random.nextInt(28)));
            student.setClazzId(clazz == null ? null : clazz.getId());
            student.setPhone("139" + String.format("%08d", 10000000 + i * 137));
            student.setEmail("student" + (i + 1) + "@school.edu.cn");
            student.setEnrollmentDate(LocalDate.of(year, 9, 1));
            student.setStatus(1);
            student.setAddress("北京市海淀区学院路 " + (i + 1) + " 号");
            studentMapper.insert(student);
        }
    }

    private void seedCourses() {
        if (courseMapper.selectCount(null) > 0) {
            return;
        }
        // courseNo, name, credit, hours, teacherIdx, semester, type, capacity, openGrades
        Object[][] data = {
                {"CS101", "程序设计基础", "4.0", 64, 0, "2024-2025-1", 1, 40, "2024"},
                {"CS102", "数据结构", "4.0", 64, 0, "2024-2025-1", 1, 30, null},
                {"CS103", "数据库原理", "3.5", 56, 1, "2024-2025-2", 1, 2, null},
                {"CS104", "操作系统", "4.0", 64, 1, "2024-2025-2", 1, 0, null},
                {"SE201", "软件工程导论", "3.0", 48, 2, "2024-2025-1", 1, 0, null},
                {"MA101", "高等数学", "5.0", 80, 3, "2024-2025-1", 1, 0, null},
                {"MA102", "线性代数", "3.0", 48, 3, "2024-2025-2", 1, 0, null},
                {"BD201", "大数据技术基础", "3.5", 56, 4, "2024-2025-1", 2, 0, null},
                {"AI201", "机器学习导论", "3.5", 56, 5, "2024-2025-2", 2, 0, null},
                {"CS105", "计算机网络", "3.5", 56, 1, "2024-2025-2", 1, 0, null}
        };
        List<Teacher> teachers = teacherMapper.selectList(null);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusDays(7);
        LocalDateTime end = now.plusMonths(3);
        for (Object[] row : data) {
            Course course = new Course();
            course.setCourseNo((String) row[0]);
            course.setCourseName((String) row[1]);
            course.setCredit(new BigDecimal((String) row[2]));
            course.setHours((Integer) row[3]);
            if (!teachers.isEmpty()) {
                course.setTeacherId(teachers.get(((Integer) row[4]) % teachers.size()).getId());
            }
            course.setSemester((String) row[5]);
            course.setCourseType((Integer) row[6]);
            course.setCapacity((Integer) row[7]);
            course.setOpenGrades((String) row[8]);
            course.setEnrollStart(start);
            course.setEnrollEnd(end);
            courseMapper.insert(course);
        }
    }

    private void seedSchedules() {
        if (courseScheduleMapper.selectCount(null) > 0) {
            return;
        }
        List<Course> courses = courseMapper.selectList(null);
        // 两门课程安排在同一时段，便于演示「时间冲突」校验
        for (int i = 0; i < courses.size(); i++) {
            CourseSchedule schedule = new CourseSchedule();
            schedule.setCourseId(courses.get(i).getId());
            schedule.setWeekday(1 + (i % 5));
            schedule.setStartSection(1 + (i % 2) * 2);
            schedule.setEndSection(schedule.getStartSection() + 1);
            courseScheduleMapper.insert(schedule);
        }
    }

    private void seedScores() {
        if (scoreMapper.selectCount(null) > 0) {
            return;
        }
        List<Student> students = studentMapper.selectList(null);
        List<Course> courses = courseMapper.selectList(null);
        if (students.isEmpty() || courses.isEmpty()) {
            return;
        }
        Random random = new Random(42);
        for (int i = 0; i < students.size(); i++) {
            Student student = students.get(i);
            for (int k = 0; k < 4; k++) {
                Course course = courses.get((i + k * 2) % courses.size());
                Score score = new Score();
                score.setStudentId(student.getId());
                score.setCourseId(course.getId());
                score.setScore(BigDecimal.valueOf(55 + random.nextInt(45)));
                score.setExamTerm(course.getSemester());
                score.setRemark(null);
                scoreMapper.insert(score);
            }
        }
    }

    private void seedEnrollments() {
        if (enrollmentMapper.selectCount(null) > 0) {
            return;
        }
        List<Student> students = studentMapper.selectList(null);
        List<Course> courses = courseMapper.selectList(null);
        if (students.isEmpty() || courses.isEmpty()) {
            return;
        }
        Course target = courses.get(0);
        int limit = Math.min(students.size(), target.getCapacity() == null || target.getCapacity() <= 0
                ? students.size() : target.getCapacity());
        for (int i = 0; i < limit; i++) {
            Enrollment enrollment = new Enrollment();
            enrollment.setStudentId(students.get(i).getId());
            enrollment.setCourseId(target.getId());
            enrollment.setEnrollTime(LocalDateTime.now());
            enrollment.setStatus(1);
            enrollmentMapper.insert(enrollment);
        }
    }
}
