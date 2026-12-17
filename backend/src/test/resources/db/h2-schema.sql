-- H2（MySQL 兼容模式）测试库结构：与 db/schema.sql 等价，去掉 MySQL 专属的条件式 DDL。
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(100) NOT NULL,
    real_name   VARCHAR(50)  NOT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'ADMIN',
    status      TINYINT      NOT NULL DEFAULT 1,
    teacher_id  BIGINT       NULL,
    student_id  BIGINT       NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username)
);

CREATE TABLE IF NOT EXISTS clazz (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    class_no        VARCHAR(30) NOT NULL,
    class_name      VARCHAR(50) NOT NULL,
    major           VARCHAR(50) NOT NULL,
    grade           INT         NOT NULL,
    head_teacher_id BIGINT      NULL,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT     NOT NULL DEFAULT 0,
    active_class_no VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN class_no ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_clazz_class_no_active (active_class_no)
);

CREATE TABLE IF NOT EXISTS teacher (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    teacher_no  VARCHAR(30) NOT NULL,
    name        VARCHAR(50) NOT NULL,
    gender      TINYINT     NOT NULL DEFAULT 1,
    title       VARCHAR(30) NULL,
    department  VARCHAR(50) NULL,
    phone       VARCHAR(20) NULL,
    email       VARCHAR(80) NULL,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    active_teacher_no VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN teacher_no ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_no_active (active_teacher_no)
);

CREATE TABLE IF NOT EXISTS student (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    student_no      VARCHAR(30) NOT NULL,
    name            VARCHAR(50) NOT NULL,
    gender          TINYINT     NOT NULL DEFAULT 1,
    birthday        DATE        NULL,
    clazz_id        BIGINT      NULL,
    phone           VARCHAR(20) NULL,
    email           VARCHAR(80) NULL,
    enrollment_date DATE        NULL,
    status          TINYINT     NOT NULL DEFAULT 1,
    address         VARCHAR(200) NULL,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT     NOT NULL DEFAULT 0,
    active_student_no VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN student_no ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_no_active (active_student_no)
);

CREATE TABLE IF NOT EXISTS course (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    course_no    VARCHAR(30)   NOT NULL,
    course_name  VARCHAR(80)   NOT NULL,
    credit       DECIMAL(4,1)  NOT NULL DEFAULT 0,
    hours        INT           NOT NULL DEFAULT 0,
    teacher_id   BIGINT        NULL,
    semester     VARCHAR(30)   NOT NULL,
    course_type  TINYINT       NOT NULL DEFAULT 1,
    capacity     INT           NOT NULL DEFAULT 0,
    enroll_start DATETIME      NULL,
    enroll_end   DATETIME      NULL,
    open_grades  VARCHAR(200)  NULL,
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    active_course_no VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN course_no ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_no_active (active_course_no)
);

CREATE TABLE IF NOT EXISTS course_schedule (
    id            BIGINT  NOT NULL AUTO_INCREMENT,
    course_id     BIGINT  NOT NULL,
    weekday       TINYINT NOT NULL,
    start_section TINYINT NOT NULL,
    end_section   TINYINT NOT NULL,
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS enrollment (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    student_id  BIGINT   NOT NULL,
    course_id   BIGINT   NOT NULL,
    enroll_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status      TINYINT  NOT NULL DEFAULT 1,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT  NOT NULL DEFAULT 0,
    active_enrollment_key VARCHAR(64) GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN CONCAT(student_id, '#', course_id) ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_enrollment_active (active_enrollment_key)
);

CREATE TABLE IF NOT EXISTS score (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    student_id       BIGINT       NOT NULL,
    course_id        BIGINT       NOT NULL,
    score            DECIMAL(5,2) NOT NULL DEFAULT 0,
    exam_term        VARCHAR(30)  NOT NULL,
    remark           VARCHAR(200) NULL,
    updated_by       BIGINT       NULL,
    updated_by_name  VARCHAR(50)  NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted          TINYINT      NOT NULL DEFAULT 0,
    active_score_key VARCHAR(160) GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN CONCAT(student_id, '#', course_id, '#', exam_term) ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_score_active (active_score_key)
);

CREATE TABLE IF NOT EXISTS score_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    score_id      BIGINT       NOT NULL,
    before_value  DECIMAL(5,2) NULL,
    after_value   DECIMAL(5,2) NULL,
    operator_id   BIGINT       NULL,
    operator_name VARCHAR(50)  NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS attendance (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    student_id      BIGINT       NOT NULL,
    course_id       BIGINT       NOT NULL,
    attendance_date DATE         NOT NULL,
    status          TINYINT      NOT NULL,
    recorder_id     BIGINT       NULL,
    remark          VARCHAR(200) NULL,
    leave_id        BIGINT       NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0,
    active_attendance_key VARCHAR(96) GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN CONCAT(student_id, '#', course_id, '#', attendance_date) ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_attendance_active (active_attendance_key)
);

CREATE TABLE IF NOT EXISTS leave_request (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    student_id    BIGINT       NOT NULL,
    course_id     BIGINT       NULL,
    start_time    DATETIME     NOT NULL,
    end_time      DATETIME     NOT NULL,
    reason        VARCHAR(200) NOT NULL,
    status        TINYINT      NOT NULL DEFAULT 0,
    approver_id   BIGINT       NULL,
    approver_name VARCHAR(50)  NULL,
    approve_remark VARCHAR(200) NULL,
    approved_at   DATETIME     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS announcement (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    title          VARCHAR(100) NOT NULL,
    content        TEXT         NOT NULL,
    publisher_id   BIGINT       NULL,
    publisher_name VARCHAR(50)  NULL,
    published_at   DATETIME     NULL,
    status         TINYINT      NOT NULL DEFAULT 1,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS announcement_read (
    id              BIGINT   NOT NULL AUTO_INCREMENT,
    announcement_id BIGINT   NOT NULL,
    user_id         BIGINT   NOT NULL,
    read_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ann_read (announcement_id, user_id)
);

CREATE TABLE IF NOT EXISTS dorm_building (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    building_no        VARCHAR(30)  NOT NULL,
    name               VARCHAR(50)  NOT NULL,
    gender             TINYINT      NOT NULL,
    floors             INT          NOT NULL,
    status             TINYINT      NOT NULL DEFAULT 1,
    remark             VARCHAR(200) NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0,
    active_building_no VARCHAR(30)  GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN building_no ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_building_no_active (active_building_no)
);

CREATE TABLE IF NOT EXISTS dorm_room (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    building_id     BIGINT       NOT NULL,
    room_no         VARCHAR(20)  NOT NULL,
    floor           INT          NOT NULL,
    capacity        INT          NOT NULL,
    gender          TINYINT      NOT NULL,
    status          TINYINT      NOT NULL DEFAULT 1,
    remark          VARCHAR(200) NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0,
    active_room_key VARCHAR(64)  GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN CONCAT(building_id, '#', room_no) ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_room_active (active_room_key)
);

CREATE TABLE IF NOT EXISTS dorm_bed (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    room_id        BIGINT      NOT NULL,
    bed_no         VARCHAR(10) NOT NULL,
    status         TINYINT     NOT NULL DEFAULT 0,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted        TINYINT     NOT NULL DEFAULT 0,
    active_bed_key VARCHAR(64) GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 THEN CONCAT(room_id, '#', bed_no) ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_bed_active (active_bed_key)
);

CREATE TABLE IF NOT EXISTS dorm_assignment (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    student_id         BIGINT      NOT NULL,
    bed_id             BIGINT      NOT NULL,
    room_id            BIGINT      NOT NULL,
    building_id        BIGINT      NOT NULL,
    check_in_at        DATETIME    NOT NULL,
    check_out_at       DATETIME    NULL,
    status             TINYINT     NOT NULL DEFAULT 1,
    operator_id        BIGINT      NOT NULL,
    operator_name      VARCHAR(50) NOT NULL,
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted            TINYINT     NOT NULL DEFAULT 0,
    active_student_key BIGINT      GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 AND status = 1 THEN student_id ELSE NULL END),
    active_bed_key     BIGINT      GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 AND status = 1 THEN bed_id ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_assignment_student_active (active_student_key),
    UNIQUE KEY uk_dorm_assignment_bed_active (active_bed_key)
);

CREATE TABLE IF NOT EXISTS dorm_transfer_request (
    id                         BIGINT       NOT NULL AUTO_INCREMENT,
    student_id                 BIGINT       NOT NULL,
    from_bed_id                BIGINT       NOT NULL,
    to_bed_id                  BIGINT       NOT NULL,
    reason                     VARCHAR(200) NOT NULL,
    status                     TINYINT      NOT NULL DEFAULT 0,
    applicant_id               BIGINT       NOT NULL,
    applicant_name             VARCHAR(50)  NOT NULL,
    approver_id                BIGINT       NULL,
    approver_name              VARCHAR(50)  NULL,
    approve_remark             VARCHAR(200) NULL,
    approved_at                DATETIME     NULL,
    created_at                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted                    TINYINT      NOT NULL DEFAULT 0,
    active_pending_student_key BIGINT       GENERATED ALWAYS AS
        (CASE WHEN deleted = 0 AND status = 0 THEN student_id ELSE NULL END),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_transfer_pending_student (active_pending_student_key)
);
