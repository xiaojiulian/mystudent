-- Student management system schema (MySQL 8.0, utf8mb4)
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录名',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    real_name   VARCHAR(50)  NOT NULL COMMENT '姓名',
    role        VARCHAR(20)  NOT NULL DEFAULT 'ADMIN' COMMENT '角色：ADMIN/TEACHER',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '系统用户';

CREATE TABLE IF NOT EXISTS clazz (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    class_no        VARCHAR(30) NOT NULL COMMENT '班级编号',
    class_name      VARCHAR(50) NOT NULL COMMENT '班级名称',
    major           VARCHAR(50) NOT NULL COMMENT '专业',
    grade           INT         NOT NULL COMMENT '入学年份',
    head_teacher_id BIGINT      NULL COMMENT '班主任',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_clazz_class_no (class_no),
    KEY idx_clazz_head_teacher (head_teacher_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '班级';

CREATE TABLE IF NOT EXISTS teacher (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    teacher_no  VARCHAR(30) NOT NULL COMMENT '工号',
    name        VARCHAR(50) NOT NULL COMMENT '姓名',
    gender      TINYINT     NOT NULL DEFAULT 1 COMMENT '1男 2女',
    title       VARCHAR(30) NULL COMMENT '职称',
    department  VARCHAR(50) NULL COMMENT '院系',
    phone       VARCHAR(20) NULL,
    email       VARCHAR(80) NULL,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_no (teacher_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '教师';

CREATE TABLE IF NOT EXISTS student (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    student_no      VARCHAR(30) NOT NULL COMMENT '学号',
    name            VARCHAR(50) NOT NULL COMMENT '姓名',
    gender          TINYINT     NOT NULL DEFAULT 1 COMMENT '1男 2女',
    birthday        DATE        NULL,
    clazz_id        BIGINT      NULL COMMENT '班级',
    phone           VARCHAR(20) NULL,
    email           VARCHAR(80) NULL,
    enrollment_date DATE        NULL COMMENT '入学日期',
    status          TINYINT     NOT NULL DEFAULT 1 COMMENT '1在读 2休学 3毕业',
    address         VARCHAR(200) NULL,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no (student_no),
    KEY idx_student_clazz (clazz_id),
    KEY idx_student_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '学生';

CREATE TABLE IF NOT EXISTS course (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    course_no   VARCHAR(30)  NOT NULL COMMENT '课程编号',
    course_name VARCHAR(80)  NOT NULL COMMENT '课程名称',
    credit      DECIMAL(4,1) NOT NULL DEFAULT 0 COMMENT '学分',
    hours       INT          NOT NULL DEFAULT 0 COMMENT '学时',
    teacher_id  BIGINT       NULL COMMENT '授课教师',
    semester    VARCHAR(30)  NOT NULL COMMENT '学期，如 2024-2025-1',
    course_type TINYINT      NOT NULL DEFAULT 1 COMMENT '1必修 2选修',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_no (course_no),
    KEY idx_course_teacher (teacher_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '课程';

CREATE TABLE IF NOT EXISTS score (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    student_id  BIGINT        NOT NULL,
    course_id   BIGINT        NOT NULL,
    score       DECIMAL(5,2)  NOT NULL DEFAULT 0 COMMENT '成绩',
    exam_term   VARCHAR(30)   NOT NULL COMMENT '考试学期',
    remark      VARCHAR(200)  NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_score_student (student_id),
    KEY idx_score_course (course_id),
    KEY idx_score_term (exam_term)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '成绩';
