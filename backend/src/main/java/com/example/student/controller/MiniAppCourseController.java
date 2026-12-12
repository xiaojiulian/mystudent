package com.example.student.controller;

import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.MiniCourseService;
import com.example.student.vo.MyCourseVO;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序课程 / 课表接口：只读，数据范围由服务端按登录账号绑定学生档案限定。
 */
@Tag(name = "小程序")
@RestController
@RequestMapping("/api/miniapp/courses")
public class MiniAppCourseController {

    private final MiniCourseService miniCourseService;

    public MiniAppCourseController(MiniCourseService miniCourseService) {
        this.miniCourseService = miniCourseService;
    }

    @Operation(summary = "本人已选课程（含上课时间段）")
    @GetMapping("/mine")
    @RequireRole(UserContext.STUDENT)
    public Result<List<MyCourseVO>> mine() {
        return Result.ok(miniCourseService.myCourses());
    }
}
