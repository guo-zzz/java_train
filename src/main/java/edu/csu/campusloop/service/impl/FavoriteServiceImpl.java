package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.entity.Favorite;
import edu.csu.campusloop.mapper.FavoriteMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.FavoriteItemView;
import edu.csu.campusloop.service.FavoriteService;
import edu.csu.campusloop.service.TagSignalService;
import edu.csu.campusloop.vo.FavoriteView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class FavoriteServiceImpl implements FavoriteService {
    private static final int OFF = 0;
    private static final int ON = 1;

    private final FavoriteMapper favorites;
    private final ItemMapper items;
    private final TagSignalService tagSignals;
    private final CacheService cache;

    public FavoriteServiceImpl(FavoriteMapper favorites, ItemMapper items, TagSignalService tagSignals,
                               CacheService cache) {
        this.favorites = favorites;
        this.items = items;
        this.tagSignals = tagSignals;
        this.cache = cache;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<Page<FavoriteItemView>> mine(PageQuery query) {
        Integer userId = UserContext.require().userId();
        return Result.ok(PageUtils.load(favorites.countMine(userId), query,
                () -> favorites.findMine(userId, PageUtils.offset(query), PageUtils.pageSize(query))));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<FavoriteView> setFavorite(FavoriteDto input) {
        Integer userId = UserContext.require().userId();
        boolean wanted = Boolean.TRUE.equals(input.favorite());
        int next = wanted ? ON : OFF;
        Favorite previous = favorites.findByUserAndItem(userId, input.itemId());
        // 物品被删除后，收藏者仍有权移除自己的旧记录。
        if (wanted || previous == null) {
            BizException.isTrue(items.findById(input.itemId()) != null, ResultCode.NOT_FOUND);
        }
        boolean wasFavorite = previous != null && Integer.valueOf(ON).equals(previous.status);
        // 唯一键 uk_favorite 兜住并发：同一用户重复收藏同一物品只会留下一条记录。
        BizException.isTrue(favorites.upsert(userId, input.itemId(), next) >= 1, ResultCode.SYSTEM_ERROR);
        boolean added = !wasFavorite && next == ON;
        boolean removed = wasFavorite && next == OFF;
        if (added || removed) {
            afterCommit(() -> {
                if (added) {
                    try {
                        tagSignals.onFavorite(userId, input.itemId());
                    } catch (RuntimeException ignored) {
                        // 推荐信号允许丢弃；收藏事实已在上方事务内落库，不能反向影响收藏结果。
                    }
                }
                cache.del(RedisKeys.recommendations(userId));
            });
        }
        return Result.ok(new FavoriteView(wanted));
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
