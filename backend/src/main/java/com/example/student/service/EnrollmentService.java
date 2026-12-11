package com.example.student.service;

import com.example.student.vo.EnrollmentVO;
import com.example.student.vo.EnrollableCourseVO;

import java.util.List;

public interface EnrollmentService {

    /** 学生可选课程（含是否可选与原因）。 */
    List<EnrollableCourseVO> available();

    /** 选课（仅 STUDENT）。 */
    EnrollmentVO enroll(Long courseId);

    /** 退课（仅 STUDENT，仅本人）。 */
    void drop(Long enrollmentId);

    /** 课程选课名单（ADMIN 或所授 TEACHER）。 */
    List<EnrollmentVO> courseEnrollments(Long courseId);
}
