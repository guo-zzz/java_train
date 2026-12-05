package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.ClubSaveDto;
import edu.csu.campusloop.dto.CourseSaveDto;
import edu.csu.campusloop.service.ClubService;
import edu.csu.campusloop.service.CourseService;
import edu.csu.campusloop.vo.ClubPublicView;
import edu.csu.campusloop.vo.CourseView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** F12 基础目录维护：课程（API-084）与社团接收范围（API-118）。 */
@RestController
@RequireRole(Role.ADMIN)
public class AdminCatalogController {
    private final CourseService courses;
    private final ClubService clubs;

    public AdminCatalogController(CourseService courses, ClubService clubs) {
        this.courses = courses;
        this.clubs = clubs;
    }

    @PostMapping("/api/admin/course/save")
    public Result<CourseView> saveCourse(@Valid @RequestBody CourseSaveDto input) {
        return courses.save(input);
    }

    @PostMapping("/api/admin/club/save")
    public Result<ClubPublicView> saveClub(@Valid @RequestBody ClubSaveDto input) {
        return clubs.save(input);
    }
}
