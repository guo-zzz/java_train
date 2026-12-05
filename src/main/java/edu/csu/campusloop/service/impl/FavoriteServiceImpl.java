package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.mapper.FavoriteMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.service.FavoriteService;
import edu.csu.campusloop.vo.FavoriteView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteServiceImpl implements FavoriteService {
    private static final int OFF = 0;
    private static final int ON = 1;

    private final FavoriteMapper favorites;
    private final ItemMapper items;

    public FavoriteServiceImpl(FavoriteMapper favorites, ItemMapper items) {
        this.favorites = favorites;
        this.items = items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<FavoriteView> setFavorite(FavoriteDto input) {
        Integer userId = UserContext.require().userId();
        BizException.isTrue(items.findById(input.itemId()) != null, ResultCode.NOT_FOUND);
        boolean wanted = Boolean.TRUE.equals(input.favorite());
        int next = wanted ? ON : OFF;
        // 唯一键 uk_favorite 兜住并发：同一用户重复收藏同一物品只会留下一条记录。
        BizException.isTrue(favorites.upsert(userId, input.itemId(), next) >= 1, ResultCode.SYSTEM_ERROR);
        // DDD 要求「仅由未收藏变为收藏时产生信号」，信号走 API-029 /api/tag/touch 投递推荐。
        // 推荐模块当前未实现；接入时在 upsert 之前读一次 findByUserAndItem 判断前值即可。
        return Result.ok(new FavoriteView(wanted));
    }
}
