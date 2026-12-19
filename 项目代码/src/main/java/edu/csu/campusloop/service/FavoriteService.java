package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.FavoriteItemView;
import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.vo.FavoriteView;

public interface FavoriteService {
    Result<Page<FavoriteItemView>> mine(PageQuery query);
    Result<FavoriteView> setFavorite(FavoriteDto input);
}
