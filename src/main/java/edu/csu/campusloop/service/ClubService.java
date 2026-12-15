package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ClubSaveDto;
import edu.csu.campusloop.query.CatalogListQuery;
import edu.csu.campusloop.query.ClubQuery;
import edu.csu.campusloop.vo.AdminClubView;
import edu.csu.campusloop.vo.ClubPublicView;
import java.util.List;

/** F12 社团接收范围维护：API-117（公开列表）、API-118（保存）。 */
public interface ClubService {
    Result<java.util.List<AdminClubView>> list(CatalogListQuery query);

    Result<ClubPublicView> save(ClubSaveDto input);

    Result<List<ClubPublicView>> list(ClubQuery query);
}
