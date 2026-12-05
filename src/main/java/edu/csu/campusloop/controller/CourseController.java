package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.CourseQuery;
import edu.csu.campusloop.service.CourseService;
import edu.csu.campusloop.vo.CourseView;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-083 课程公开列表：免登录（白名单已配置），只出启用课程。 */
@RestController
@RequestMapping("/api/course")
public class CourseController {
    private final CourseService courses;

    public CourseController(CourseService courses) {
        this.courses = courses;
    }

    @GetMapping("/list")
    public Result<List<CourseView>> list(CourseQuery query) {
        return courses.list(query);
    }
}
