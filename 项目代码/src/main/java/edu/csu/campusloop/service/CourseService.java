package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.CourseSaveDto;
import edu.csu.campusloop.query.CatalogListQuery;
import edu.csu.campusloop.query.CourseQuery;
import edu.csu.campusloop.vo.CourseView;
import java.util.List;

/** F12 课程目录维护：API-083（公开列表）、API-084（保存）。 */
public interface CourseService {
    Result<java.util.List<CourseView>> list(CatalogListQuery query);

    Result<CourseView> save(CourseSaveDto input);

    Result<List<CourseView>> list(CourseQuery query);
}
