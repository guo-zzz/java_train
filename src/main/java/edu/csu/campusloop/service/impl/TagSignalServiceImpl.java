package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.service.TagSignalService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public class TagSignalServiceImpl implements TagSignalService {
    private static final double VIEW_DELTA = 1.0;
    private static final double FAVORITE_DELTA = 3.0;
    private final ItemMapper items;
    private final CacheService cache;

    public TagSignalServiceImpl(ItemMapper items, CacheService cache) {
        this.items = items;
        this.cache = cache;
    }

    @Override
    public void onView(Integer userId, Integer itemId) {
        if (userId == null || itemId == null) {
            return;
        }
        Item item = liveOtherItem(userId, itemId);
        if (item == null || !cache.tryLock(RedisKeys.itemViewSeen(userId, itemId),
                RedisKeys.ITEM_VIEW_DEDUPE_TTL)) {
            return;
        }
        addScores(userId, item, VIEW_DELTA);
    }

    @Override
    public void onFavorite(Integer userId, Integer itemId) {
        if (userId == null || itemId == null) {
            return;
        }
        Item item = liveOtherItem(userId, itemId);
        if (item == null) {
            return;
        }
        addScores(userId, item, FAVORITE_DELTA);
    }

    private Item liveOtherItem(Integer userId, Integer itemId) {
        Item item = items.findById(itemId);
        if (item == null
                || !Objects.equals(item.status, Statuses.Item.LIVE.code())
                || Objects.equals(item.ownerId, userId)) {
            return null;
        }
        return item;
    }

    private void addScores(Integer userId, Item item, double delta) {
        List<String> tags = tagsFor(item);
        if (tags.isEmpty()) {
            return;
        }
        String key = RedisKeys.userTags(userId);
        for (String tag : tags) {
            cache.zAddScore(key, tag, delta);
        }
        cache.expire(key, RedisKeys.USER_TAGS_TTL);
    }

    /**
     * 标签直接由物品的公开事实派生：分类、课程、规范化规格；不采集标题关键词或聊天内容。
     */
    static List<String> tagsFor(Item item) {
        List<String> tags = new ArrayList<>(3);
        if (item.categoryId != null) {
            tags.add("cat:" + item.categoryId);
        }
        if (item.courseId != null) {
            tags.add("course:" + item.courseId);
        }
        String spec = normalizeSpec(item.specKey);
        if (spec != null) {
            tags.add("spec:" + spec);
        }
        return tags;
    }

    static String normalizeSpec(String specKey) {
        if (specKey == null) {
            return null;
        }
        String normalized = specKey.strip().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }
}
