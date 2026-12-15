package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.vo.FavoriteView;

public interface FavoriteService {
    Result<FavoriteView> setFavorite(FavoriteDto input);
}
