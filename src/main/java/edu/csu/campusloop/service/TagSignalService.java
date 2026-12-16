package edu.csu.campusloop.service;

/**
 * API-029：物品推荐信号的进程内入口，不对外提供 HTTP 路由。
 */
public interface TagSignalService {
    void onView(Integer userId, Integer itemId);

    void onFavorite(Integer userId, Integer itemId);
}
