-- Student management system schema (MySQL 8.0, utf8mb4)
-- 幂等脚本：可重复执行；新库直接建全量结构，旧库的字段/索引升级由脚本末尾的条件式 DDL 补齐。

CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录名',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
    real_name   VARCHAR(50)  NOT NULL COMMENT '姓名',
    role        VARCHAR(20)  NOT NULL DEFAULT 'ADMIN' COMMENT '角色：ADMIN/TEACHER/STUDENT',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    teacher_id  BIGINT       NULL COMMENT '绑定教师档案',
    student_id  BIGINT       NULL COMMENT '绑定学生档案',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    KEY idx_sys_user_teacher (teacher_id),
    KEY idx_sys_user_student (student_id)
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
    -- 生效记录唯一：逻辑删除后班级编号可复用
    active_class_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, class_no, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_clazz_class_no_active (active_class_no),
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
    active_teacher_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, teacher_no, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_no_active (active_teacher_no)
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
    status          TINYINT     NOT NULL DEFAULT 1 COMMENT '1在读 2休学 3毕业 4退学',
    address         VARCHAR(200) NULL,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT     NOT NULL DEFAULT 0,
    active_student_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, student_no, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no_active (active_student_no),
    KEY idx_student_clazz (clazz_id),
    KEY idx_student_name (name),
    KEY idx_student_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '学生';

CREATE TABLE IF NOT EXISTS course (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    course_no    VARCHAR(30)   NOT NULL COMMENT '课程编号',
    course_name  VARCHAR(80)   NOT NULL COMMENT '课程名称',
    credit       DECIMAL(4,1)  NOT NULL DEFAULT 0 COMMENT '学分',
    hours        INT           NOT NULL DEFAULT 0 COMMENT '学时',
    teacher_id   BIGINT        NULL COMMENT '授课教师',
    semester     VARCHAR(30)   NOT NULL COMMENT '学期，如 2024-2025-1',
    course_type  TINYINT       NOT NULL DEFAULT 1 COMMENT '1必修 2选修',
    capacity     INT           NOT NULL DEFAULT 0 COMMENT '选课容量，0 表示不限',
    enroll_start DATETIME      NULL COMMENT '选课开始时间',
    enroll_end   DATETIME      NULL COMMENT '选课结束时间',
    open_grades  VARCHAR(200)  NULL COMMENT '开放年级（入学年份逗号分隔），空表示全部',
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    active_course_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, course_no, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_no_active (active_course_no),
    KEY idx_course_teacher (teacher_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '课程';

CREATE TABLE IF NOT EXISTS course_schedule (
    id            BIGINT  NOT NULL AUTO_INCREMENT,
    course_id     BIGINT  NOT NULL COMMENT '课程',
    weekday       TINYINT NOT NULL COMMENT '星期 1-7',
    start_section TINYINT NOT NULL COMMENT '起始节',
    end_section   TINYINT NOT NULL COMMENT '结束节',
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_cs_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '课程上课时间';

CREATE TABLE IF NOT EXISTS enrollment (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    student_id  BIGINT   NOT NULL,
    course_id   BIGINT   NOT NULL,
    enroll_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '选课时间',
    status      TINYINT  NOT NULL DEFAULT 1 COMMENT '1已选 2已退',
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT  NOT NULL DEFAULT 0,
    active_enrollment_key VARCHAR(64) GENERATED ALWAYS AS
        (IF(deleted = 0, CONCAT(student_id, '#', course_id), NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_enrollment_active (active_enrollment_key),
    KEY idx_enr_course (course_id),
    KEY idx_enr_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '选课记录';

CREATE TABLE IF NOT EXISTS score (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    student_id       BIGINT       NOT NULL,
    course_id        BIGINT       NOT NULL,
    score            DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT '成绩',
    exam_term        VARCHAR(30)  NOT NULL COMMENT '考试学期',
    remark           VARCHAR(200) NULL,
    updated_by       BIGINT       NULL COMMENT '最近修改人（sys_user.id）',
    updated_by_name  VARCHAR(50)  NULL COMMENT '最近修改人姓名',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted          TINYINT      NOT NULL DEFAULT 0,
    active_score_key VARCHAR(160) GENERATED ALWAYS AS
        (IF(deleted = 0, CONCAT(student_id, '#', course_id, '#', exam_term), NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_score_active (active_score_key),
    KEY idx_score_student (student_id),
    KEY idx_score_course (course_id),
    KEY idx_score_term (exam_term)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '成绩';

CREATE TABLE IF NOT EXISTS score_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    score_id      BIGINT       NOT NULL COMMENT '成绩记录',
    before_value  DECIMAL(5,2) NULL COMMENT '修改前',
    after_value   DECIMAL(5,2) NULL COMMENT '修改后',
    operator_id   BIGINT       NULL COMMENT '操作人（sys_user.id）',
    operator_name VARCHAR(50)  NULL COMMENT '操作人姓名',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_sl_score (score_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '成绩变更留痕';

CREATE TABLE IF NOT EXISTS attendance (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    student_id      BIGINT       NOT NULL,
    course_id       BIGINT       NOT NULL,
    attendance_date DATE         NOT NULL,
    status          TINYINT      NOT NULL COMMENT '1出勤 2迟到 3请假 4缺勤',
    recorder_id     BIGINT       NULL COMMENT '记录人（sys_user.id）',
    remark          VARCHAR(200) NULL,
    leave_id        BIGINT       NULL COMMENT '来源请假申请（审批通过写入，用于精确回滚）',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0,
    active_attendance_key VARCHAR(96) GENERATED ALWAYS AS
        (IF(deleted = 0, CONCAT(student_id, '#', course_id, '#', attendance_date), NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attendance_active (active_attendance_key),
    KEY idx_att_course_date (course_id, attendance_date),
    KEY idx_att_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '考勤';

CREATE TABLE IF NOT EXISTS leave_request (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    student_id    BIGINT       NOT NULL,
    course_id     BIGINT       NULL COMMENT '空表示全部课程',
    start_time    DATETIME     NOT NULL,
    end_time      DATETIME     NOT NULL,
    reason        VARCHAR(200) NOT NULL,
    status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审批 1已通过 2已驳回 3已撤销',
    approver_id   BIGINT       NULL,
    approver_name VARCHAR(50)  NULL,
    approve_remark VARCHAR(200) NULL,
    approved_at   DATETIME     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_lr_student (student_id, start_time, end_time),
    KEY idx_lr_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '请假申请';

CREATE TABLE IF NOT EXISTS announcement (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    title          VARCHAR(100) NOT NULL,
    content        TEXT         NOT NULL,
    publisher_id   BIGINT       NULL COMMENT '发布人（sys_user.id）',
    publisher_name VARCHAR(50)  NULL,
    published_at   DATETIME     NULL,
    status         TINYINT      NOT NULL DEFAULT 1 COMMENT '1已发布 0已撤回',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_ann_published (published_at),
    KEY idx_ann_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '公告';

CREATE TABLE IF NOT EXISTS announcement_read (
    id              BIGINT   NOT NULL AUTO_INCREMENT,
    announcement_id BIGINT   NOT NULL,
    user_id         BIGINT   NOT NULL,
    read_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ann_read (announcement_id, user_id),
    KEY idx_ann_read_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '公告已读';

-- ---------------------------------------------------------------------------
-- 旧库升级（条件式 DDL，可重复执行；新库执行时条件不成立，语句为空操作）
-- MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，故用 information_schema 判断后动态执行。
-- ---------------------------------------------------------------------------
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_user ADD COLUMN teacher_id BIGINT NULL COMMENT ''绑定教师档案''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'teacher_id');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_user ADD COLUMN student_id BIGINT NULL COMMENT ''绑定学生档案''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'student_id');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD COLUMN capacity INT NOT NULL DEFAULT 0 COMMENT ''选课容量，0 表示不限''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'capacity');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD COLUMN enroll_start DATETIME NULL COMMENT ''选课开始时间''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'enroll_start');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD COLUMN enroll_end DATETIME NULL COMMENT ''选课结束时间''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'enroll_end');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD COLUMN open_grades VARCHAR(200) NULL COMMENT ''开放年级，空表示全部''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'open_grades');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE score ADD COLUMN updated_by BIGINT NULL COMMENT ''最近修改人''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'score' AND COLUMN_NAME = 'updated_by');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE score ADD COLUMN updated_by_name VARCHAR(50) NULL COMMENT ''最近修改人姓名''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'score' AND COLUMN_NAME = 'updated_by_name');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 学生：失效物理唯一索引 -> 生效记录唯一索引
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE student ADD COLUMN active_student_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, student_no, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student' AND COLUMN_NAME = 'active_student_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE student ADD UNIQUE KEY uk_student_no_active (active_student_no)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student' AND INDEX_NAME = 'uk_student_no_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE student DROP INDEX uk_student_no',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'student' AND INDEX_NAME = 'uk_student_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 班级 / 教师 / 课程同理
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE clazz ADD COLUMN active_class_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, class_no, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'clazz' AND COLUMN_NAME = 'active_class_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE clazz ADD UNIQUE KEY uk_clazz_class_no_active (active_class_no)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'clazz' AND INDEX_NAME = 'uk_clazz_class_no_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE clazz DROP INDEX uk_clazz_class_no',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'clazz' AND INDEX_NAME = 'uk_clazz_class_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE teacher ADD COLUMN active_teacher_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, teacher_no, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'teacher' AND COLUMN_NAME = 'active_teacher_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE teacher ADD UNIQUE KEY uk_teacher_no_active (active_teacher_no)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'teacher' AND INDEX_NAME = 'uk_teacher_no_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE teacher DROP INDEX uk_teacher_no',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'teacher' AND INDEX_NAME = 'uk_teacher_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD COLUMN active_course_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, course_no, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND COLUMN_NAME = 'active_course_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE course ADD UNIQUE KEY uk_course_no_active (active_course_no)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND INDEX_NAME = 'uk_course_no_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE course DROP INDEX uk_course_no',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'course' AND INDEX_NAME = 'uk_course_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 成绩：生效记录唯一（student_id + course_id + exam_term）
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE score ADD COLUMN active_score_key VARCHAR(160) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(student_id, ''#'', course_id, ''#'', exam_term), NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'score' AND COLUMN_NAME = 'active_score_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE score ADD UNIQUE KEY uk_score_active (active_score_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'score' AND INDEX_NAME = 'uk_score_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 考勤：来源请假申请（F-4 精确回滚；仅审批写入，可为空）
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE attendance ADD COLUMN leave_id BIGINT NULL COMMENT ''来源请假申请（审批通过写入）''',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'attendance' AND COLUMN_NAME = 'leave_id');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 宿舍管理（ADR-0004：逻辑删除 + 生成列唯一索引）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS dorm_building (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    building_no        VARCHAR(30)  NOT NULL COMMENT '楼栋编号',
    name               VARCHAR(50)  NOT NULL COMMENT '楼栋名称',
    gender             TINYINT      NOT NULL COMMENT '1男 2女（楼栋性别）',
    floors             INT          NOT NULL COMMENT '层数，>=1',
    status             TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    remark             VARCHAR(200) NULL COMMENT '备注',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0,
    active_building_no VARCHAR(30)  GENERATED ALWAYS AS
        (IF(deleted = 0, building_no, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_building_no_active (active_building_no),
    KEY idx_dorm_building_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '宿舍楼栋';

CREATE TABLE IF NOT EXISTS dorm_room (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    building_id     BIGINT       NOT NULL COMMENT '所属楼栋',
    room_no         VARCHAR(20)  NOT NULL COMMENT '房号',
    floor           INT          NOT NULL COMMENT '楼层，>=1 且 <= 楼栋层数',
    capacity        INT          NOT NULL COMMENT '床位容量上限，>=1',
    gender          TINYINT      NOT NULL COMMENT '1男 2女（继承楼栋并锁定）',
    status          TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用 2维修',
    remark          VARCHAR(200) NULL COMMENT '备注',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0,
    active_room_key VARCHAR(64)  GENERATED ALWAYS AS
        (IF(deleted = 0, CONCAT(building_id, '#', room_no), NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_room_active (active_room_key),
    KEY idx_dorm_room_building (building_id, floor),
    KEY idx_dorm_room_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '宿舍房间';

CREATE TABLE IF NOT EXISTS dorm_bed (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    room_id        BIGINT      NOT NULL COMMENT '所属房间',
    bed_no         VARCHAR(10) NOT NULL COMMENT '床位号（同房间内唯一，如 1/2/3/4）',
    status         TINYINT     NOT NULL DEFAULT 0 COMMENT '0空闲 1已占用 2维修停用',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT     NOT NULL DEFAULT 0,
    active_bed_key VARCHAR(64) GENERATED ALWAYS AS
        (IF(deleted = 0, CONCAT(room_id, '#', bed_no), NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_bed_active (active_bed_key),
    KEY idx_dorm_bed_room (room_id, bed_no),
    KEY idx_dorm_bed_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '宿舍床位';

CREATE TABLE IF NOT EXISTS dorm_assignment (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    student_id         BIGINT       NOT NULL COMMENT '学生',
    bed_id             BIGINT       NOT NULL COMMENT '床位',
    room_id            BIGINT       NOT NULL COMMENT '房间（服务端按床推导）',
    building_id        BIGINT       NOT NULL COMMENT '楼栋（服务端按床推导）',
    check_in_at        DATETIME     NOT NULL COMMENT '入住时间（服务端当前时间）',
    check_out_at       DATETIME     NULL COMMENT '退宿/调出时间',
    status             TINYINT      NOT NULL DEFAULT 1 COMMENT '1在住 2已退宿 3已调出',
    operator_id        BIGINT       NOT NULL COMMENT '操作管理员',
    operator_name      VARCHAR(50)  NOT NULL COMMENT '操作管理员姓名快照',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0,
    active_student_key BIGINT       GENERATED ALWAYS AS
        (IF(deleted = 0 AND status = 1, student_id, NULL)) STORED,
    active_bed_key     BIGINT       GENERATED ALWAYS AS
        (IF(deleted = 0 AND status = 1, bed_id, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_assignment_student_active (active_student_key),
    UNIQUE KEY uk_dorm_assignment_bed_active (active_bed_key),
    KEY idx_dorm_assignment_student (student_id, check_in_at),
    KEY idx_dorm_assignment_status (status),
    KEY idx_dorm_assignment_bed (bed_id),
    KEY idx_dorm_assignment_room (room_id),
    KEY idx_dorm_assignment_building (building_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '宿舍住宿记录';

CREATE TABLE IF NOT EXISTS dorm_transfer_request (
    id                         BIGINT       NOT NULL AUTO_INCREMENT,
    student_id                 BIGINT       NOT NULL,
    from_bed_id                BIGINT       NOT NULL COMMENT '提交时的当前床位快照',
    to_bed_id                  BIGINT       NOT NULL COMMENT '目标床位',
    reason                     VARCHAR(200) NOT NULL COMMENT '调宿原因，必填 <=200',
    status                     TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审批 1已通过 2已驳回 3已撤销',
    applicant_id               BIGINT       NOT NULL COMMENT '申请人（管理员）',
    applicant_name             VARCHAR(50)  NOT NULL COMMENT '申请人姓名快照',
    approver_id                BIGINT       NULL COMMENT '审批/驳回/撤销操作人',
    approver_name              VARCHAR(50)  NULL COMMENT '审批/驳回/撤销操作人姓名快照',
    approve_remark             VARCHAR(200) NULL COMMENT '审批/驳回/撤销意见',
    approved_at                DATETIME     NULL COMMENT '审批/驳回/撤销时间（服务端）',
    created_at                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted                    TINYINT      NOT NULL DEFAULT 0,
    active_pending_student_key BIGINT       GENERATED ALWAYS AS
        (IF(deleted = 0 AND status = 0, student_id, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_transfer_pending_student (active_pending_student_key),
    KEY idx_dorm_transfer_status (status),
    KEY idx_dorm_transfer_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '宿舍调宿申请';

-- ---------------------------------------------------------------------------
-- 旧库升级：宿舍表为新增域，CREATE TABLE IF NOT EXISTS 已是幂等条件式升级；
-- 下面再补齐「表存在但缺生成列 / 唯一索引」的中间态（可重复执行）。
-- ---------------------------------------------------------------------------
SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_assignment ADD COLUMN active_student_key BIGINT GENERATED ALWAYS AS (IF(deleted = 0 AND status = 1, student_id, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_assignment' AND COLUMN_NAME = 'active_student_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_assignment ADD UNIQUE KEY uk_dorm_assignment_student_active (active_student_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_assignment' AND INDEX_NAME = 'uk_dorm_assignment_student_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_assignment ADD COLUMN active_bed_key BIGINT GENERATED ALWAYS AS (IF(deleted = 0 AND status = 1, bed_id, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_assignment' AND COLUMN_NAME = 'active_bed_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_assignment ADD UNIQUE KEY uk_dorm_assignment_bed_active (active_bed_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_assignment' AND INDEX_NAME = 'uk_dorm_assignment_bed_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_transfer_request ADD COLUMN active_pending_student_key BIGINT GENERATED ALWAYS AS (IF(deleted = 0 AND status = 0, student_id, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_transfer_request' AND COLUMN_NAME = 'active_pending_student_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_transfer_request ADD UNIQUE KEY uk_dorm_transfer_pending_student (active_pending_student_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_transfer_request' AND INDEX_NAME = 'uk_dorm_transfer_pending_student');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_building ADD COLUMN active_building_no VARCHAR(30) GENERATED ALWAYS AS (IF(deleted = 0, building_no, NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_building' AND COLUMN_NAME = 'active_building_no');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_building ADD UNIQUE KEY uk_dorm_building_no_active (active_building_no)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_building' AND INDEX_NAME = 'uk_dorm_building_no_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_room ADD COLUMN active_room_key VARCHAR(64) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(building_id, ''#'', room_no), NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_room' AND COLUMN_NAME = 'active_room_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_room ADD UNIQUE KEY uk_dorm_room_active (active_room_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_room' AND INDEX_NAME = 'uk_dorm_room_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_bed ADD COLUMN active_bed_key VARCHAR(64) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(room_id, ''#'', bed_no), NULL)) STORED',
    'SELECT 1') FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_bed' AND COLUMN_NAME = 'active_bed_key');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE dorm_bed ADD UNIQUE KEY uk_dorm_bed_active (active_bed_key)',
    'SELECT 1') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dorm_bed' AND INDEX_NAME = 'uk_dorm_bed_active');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
