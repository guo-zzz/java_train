package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ClubSaveDto;
import edu.csu.campusloop.vo.ClubPublicView;

/** F12 社团接收范围维护：API-118。 */
public interface ClubService {
    Result<ClubPublicView> save(ClubSaveDto input);
}
