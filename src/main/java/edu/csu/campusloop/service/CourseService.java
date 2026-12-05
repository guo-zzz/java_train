package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.CourseSaveDto;
import edu.csu.campusloop.vo.CourseView;

/** F12 课程目录维护：API-084。 */
public interface CourseService {
    Result<CourseView> save(CourseSaveDto input);
}
