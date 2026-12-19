package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.PageUtils;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.entity.Category;
import edu.csu.campusloop.entity.Course;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.entity.SysDict;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.RecommendMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.ItemHotQuery;
import edu.csu.campusloop.query.ItemSearchQuery;
import edu.csu.campusloop.query.RecommendQuery;
import edu.csu.campusloop.service.RecommendService;
import edu.csu.campusloop.vo.ItemSummary;
import edu.csu.campusloop.vo.RecommendedItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class RecommendServiceImpl implements RecommendService {
    private static final int RECOMMEND_LIMIT = 12;
    private static final int TAG_LIMIT = 5;
    private static final int DEFAULT_HOT_LIMIT = 10;
    private static final Comparator<Item> RECALL_ORDER = Comparator
            .comparing((Item item) -> item.viewCount == null ? 0 : item.viewCount, Comparator.reverseOrder())
            .thenComparing(item -> item.createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(item -> item.id, Comparator.nullsLast(Comparator.reverseOrder()));

    private final CacheService cache;
    private final RecommendMapper recommendations;
    private final ItemMapper items;
    private final ItemImageMapper images;
    private final SysDictMapper dictionary;
    private final CategoryMapper categories;
    private final CourseMapper courses;

    public RecommendServiceImpl(CacheService cache, RecommendMapper recommendations, ItemMapper items,
                                ItemImageMapper images, SysDictMapper dictionary,
                                CategoryMapper categories, CourseMapper courses) {
        this.cache = cache;
        this.recommendations = recommendations;
        this.items = items;
        this.images = images;
        this.dictionary = dictionary;
        this.categories = categories;
        this.courses = courses;
    }

    @Override
    public Result<Page<RecommendedItem>> recommend(RecommendQuery query) {
        var caller = UserContext.require();
        String campus = campus(caller);
        List<RecommendedItem> pool = campus == null
                ? List.of()
                : recommendationPool(caller.userId(), campus);
        return Result.ok(slice(pool, query == null ? new RecommendQuery() : query));
    }

    @Override
    public Result<List<ItemSummary>> hot(ItemHotQuery query) {
        BizException.isTrue(query != null, ResultCode.PARAM_ERROR);
        BizException.isTrue(query.campus() != null && !query.campus().isBlank(), ResultCode.PARAM_ERROR);
        BizException.isTrue(query.limit() == null || query.limit() >= 1 && query.limit() <= 50,
                ResultCode.PARAM_ERROR);
        String campus = query.campus().strip();
        BizException.isTrue(dictionary.findEnabled("campus", campus) != null, ResultCode.PARAM_ERROR);
        int limit = query.limit() == null ? DEFAULT_HOT_LIMIT : query.limit();
        return Result.ok(summaries(recommendations.findHot(campus, null, limit)));
    }

    @Override
    public List<Integer> recall(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        String campus = campus(UserContext.require());
        if (campus == null) {
            return List.of();
        }
        return recalled(userId, campus).stream().map(RecommendedItem::itemId).toList();
    }

    @Override
    public List<ItemSummary> similar(Integer itemId) {
        if (itemId == null || itemId <= 0) {
            return List.of();
        }
        Item current = items.findById(itemId);
        if (current == null || current.id == null || current.categoryId == null) {
            return List.of();
        }
        ItemSearchQuery query = new ItemSearchQuery();
        query.setCategoryId(current.categoryId);
        List<Item> candidates = items.findPublic(query, 0, 100);
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        Map<Integer, Item> unique = new LinkedHashMap<>();
        for (Item candidate : candidates) {
            if (candidate == null || candidate.id == null || Objects.equals(candidate.id, current.id)
                    || Objects.equals(candidate.ownerId, current.ownerId)
                    || !Objects.equals(candidate.status, Statuses.Item.LIVE.code())) {
                continue;
            }
            unique.putIfAbsent(candidate.id, candidate);
        }
        List<Scored> ranked = new ArrayList<>();
        for (Item candidate : unique.values()) {
            ranked.add(new Scored(candidate, similarityScore(current, candidate)));
        }
        ranked.sort(Comparator.comparingInt(Scored::score).reversed()
                .thenComparing(scored -> scored.item().viewCount == null ? 0 : scored.item().viewCount, Comparator.reverseOrder())
                .thenComparing(scored -> scored.item().id, Comparator.nullsLast(Comparator.reverseOrder())));
        return summaries(ranked.stream().limit(4).map(Scored::item).toList());
    }

    private static int similarityScore(Item current, Item candidate) {
        int score = 1;
        if (current.courseId != null && Objects.equals(current.courseId, candidate.courseId)) {
            score += 60;
        }
        String currentSpec = TagSignalServiceImpl.normalizeSpec(current.specKey);
        String candidateSpec = TagSignalServiceImpl.normalizeSpec(candidate.specKey);
        if (currentSpec != null && !currentSpec.isBlank() && currentSpec.equals(candidateSpec)) {
            score += 35;
        }
        if (current.campus != null && Objects.equals(current.campus, candidate.campus)) {
            score += 10;
        }
        if (current.tradeMode != null && Objects.equals(current.tradeMode, candidate.tradeMode)) {
            score += 6;
        }
        if (current.conditionLevel != null && Objects.equals(current.conditionLevel, candidate.conditionLevel)) {
            score += 3;
        }
        score += Math.min(30, commonTitleTokens(current.title, candidate.title) * 10);
        if (titleMentions(candidate.title, current.expectItem)) {
            score += 25;
        }
        if (titleMentions(current.title, candidate.expectItem)) {
            score += 15;
        }
        return score;
    }

    private static int commonTitleTokens(String left, String right) {
        if (left == null || right == null) {
            return 0;
        }
        String first = left.replaceAll("[^\\p{IsHan}A-Za-z0-9]", "");
        String second = right.replaceAll("[^\\p{IsHan}A-Za-z0-9]", "");
        if (first.length() < 2 || second.length() < 2) {
            return 0;
        }
        Set<String> tokens = new HashSet<>();
        for (int index = 0; index + 1 < first.length(); index++) {
            tokens.add(first.substring(index, index + 2));
        }
        Set<String> shared = new HashSet<>();
        for (int index = 0; index + 1 < second.length(); index++) {
            String token = second.substring(index, index + 2);
            if (tokens.contains(token)) {
                shared.add(token);
            }
        }
        return shared.size();
    }

    private static boolean titleMentions(String title, String wish) {
        if (title == null || wish == null || wish.isBlank()) {
            return false;
        }
        String wanted = TagSignalServiceImpl.normalizeSpec(wish);
        String haystack = TagSignalServiceImpl.normalizeSpec(title);
        return haystack != null && wanted != null && haystack.contains(wanted);
    }

    private List<RecommendedItem> recommendationPool(Integer userId, String campus) {
        String key = RedisKeys.recommendations(userId);
        RecommendedItem[] cached = cache.getJson(key, RecommendedItem[].class);
        if (cached != null) {
            List<RecommendedItem> filtered = revalidate(cached, userId, campus);
            if (!filtered.isEmpty()) {
                return filtered;
            }
            cache.del(key);
            return hotFallback(userId, campus);
        }
        List<RecommendedItem> recalled = recalled(userId, campus);
        if (recalled.isEmpty()) {
            return hotFallback(userId, campus);
        }
        cache.setJson(key, recalled, RedisKeys.RECOMMENDATIONS_TTL);
        return recalled;
    }

    private List<RecommendedItem> revalidate(RecommendedItem[] cached, Integer userId, String campus) {
        Set<Integer> requested = new HashSet<>();
        for (RecommendedItem item : cached) {
            if (item == null || item.itemId() == null || !requested.add(item.itemId())) {
                continue;
            }
            if (requested.size() >= RECOMMEND_LIMIT) {
                break;
            }
        }
        if (requested.isEmpty()) {
            return List.of();
        }
        List<Item> rows = items.findByIds(new ArrayList<>(requested));
        Map<Integer, Item> current = rows == null ? Map.of() : rows.stream()
                .filter(row -> row != null && row.id != null)
                .collect(Collectors.toMap(row -> row.id, row -> row, (left, right) -> left));
        List<RecommendedItem> result = new ArrayList<>();
        Set<Integer> added = new HashSet<>();
        for (RecommendedItem item : cached) {
            if (item == null || item.itemId() == null || !added.add(item.itemId())) {
                continue;
            }
            Item row = current.get(item.itemId());
            if (row != null && isRecommendable(row, userId, campus)) {
                result.add(item);
                if (result.size() >= RECOMMEND_LIMIT) {
                    break;
                }
            }
        }
        return result;
    }

    private List<RecommendedItem> recalled(Integer userId, String campus) {
        Set<String> top = cache.zTopN(RedisKeys.userTags(userId), TAG_LIMIT);
        if (top == null || top.isEmpty()) {
            return List.of();
        }
        List<TagRef> tags = new ArrayList<>();
        for (String raw : top) {
            TagRef tag = parseTag(raw);
            if (tag != null) {
                tags.add(tag);
            }
        }
        if (tags.isEmpty()) {
            return List.of();
        }
        Map<Integer, Item> byId = new LinkedHashMap<>();
        for (TagRef tag : tags) {
            List<Item> found = switch (tag.kind()) {
                case "cat" -> recommendations.findByCategory(tag.id(), campus, userId, RECOMMEND_LIMIT);
                case "course" -> recommendations.findByCourse(tag.id(), campus, userId, RECOMMEND_LIMIT);
                case "spec" -> recommendations.findBySpec(tag.value(), campus, userId, RECOMMEND_LIMIT);
                default -> List.of();
            };
            if (found == null) {
                continue;
            }
            for (Item item : found) {
                if (item != null && item.id != null) {
                    byId.putIfAbsent(item.id, item);
                }
            }
        }
        if (byId.isEmpty()) {
            return List.of();
        }
        List<Item> ordered = new ArrayList<>(byId.values());
        ordered.sort(RECALL_ORDER);
        if (ordered.size() > RECOMMEND_LIMIT) {
            ordered = new ArrayList<>(ordered.subList(0, RECOMMEND_LIMIT));
        }
        Map<Integer, String> covers = covers(ordered.stream().map(item -> item.id).toList());
        List<RecommendedItem> result = new ArrayList<>();
        for (Item item : ordered) {
            String reason = reasonFor(item, tags);
            if (reason == null) {
                continue;
            }
            result.add(new RecommendedItem(item.id, item.title, covers.get(item.id), reason));
        }
        return result;
    }

    private TagRef parseTag(String raw) {
        if (raw == null) {
            return null;
        }
        int separator = raw.indexOf(':');
        if (separator <= 0) {
            return null;
        }
        String kind = raw.substring(0, separator);
        String value = raw.substring(separator + 1);
        if ("cat".equals(kind)) {
            Integer id = parsePositiveId(value);
            if (id == null) {
                return null;
            }
            Category category = categories.findById(id);
            if (category == null || category.name == null || category.name.isBlank()) {
                return null;
            }
            return new TagRef(kind, id, null, category.name.strip());
        }
        if ("course".equals(kind)) {
            Integer id = parsePositiveId(value);
            if (id == null) {
                return null;
            }
            Course course = courses.findById(id);
            if (course == null || course.name == null || course.name.isBlank()) {
                return null;
            }
            return new TagRef(kind, id, null, course.name.strip());
        }
        if ("spec".equals(kind)) {
            String spec = TagSignalServiceImpl.normalizeSpec(value);
            return spec == null ? null : new TagRef(kind, null, spec, null);
        }
        return null;
    }

    private static Integer parsePositiveId(String raw) {
        try {
            int id = Integer.parseInt(raw);
            return id > 0 ? id : null;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    private static String reasonFor(Item item, List<TagRef> tags) {
        for (TagRef tag : tags) {
            if ("course".equals(tag.kind()) && Objects.equals(tag.id(), item.courseId)) {
                return "你关注过「" + tag.name() + "」相关物品";
            }
        }
        for (TagRef tag : tags) {
            if ("cat".equals(tag.kind()) && Objects.equals(tag.id(), item.categoryId)) {
                return "你关注过「" + tag.name() + "」分类的闲置";
            }
        }
        String spec = TagSignalServiceImpl.normalizeSpec(item.specKey);
        if (spec != null) {
            for (TagRef tag : tags) {
                if ("spec".equals(tag.kind()) && spec.equals(tag.value())) {
                    return "你关注过「" + item.specKey + "」规格的物品";
                }
            }
        }
        return null;
    }

    private List<RecommendedItem> hotFallback(Integer userId, String campus) {
        List<Item> rows = recommendations.findHot(campus, userId, RECOMMEND_LIMIT);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Map<Integer, String> covers = covers(rows.stream()
                .filter(row -> row != null && row.id != null).map(row -> row.id).toList());
        List<RecommendedItem> result = new ArrayList<>();
        for (Item row : rows) {
            if (row == null || row.id == null) {
                continue;
            }
            result.add(new RecommendedItem(row.id, row.title, covers.get(row.id), "校区热门"));
            if (result.size() >= RECOMMEND_LIMIT) {
                break;
            }
        }
        return result;
    }

    private List<ItemSummary> summaries(List<Item> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Item> present = rows.stream().filter(Objects::nonNull).toList();
        if (present.isEmpty()) {
            return List.of();
        }
        Map<Integer, String> covers = covers(present.stream().map(row -> row.id).toList());
        Map<String, String> labels = conditionLabels();
        return present.stream().map(row -> {
            String label = labels.get(row.conditionLevel);
            return new ItemSummary(row.id, row.title, covers.get(row.id), row.conditionLevel,
                    label == null ? row.conditionLevel : label, row.tradeMode, row.price, row.expectItem,
                    row.campus, row.status, row.createdAt);
        }).toList();
    }

    private Map<String, String> conditionLabels() {
        Map<String, String> labels = new HashMap<>();
        for (SysDict row : dictionary.listByType("condition")) {
            labels.put(row.dictCode, row.label == null || row.label.isBlank() ? row.dictCode : row.label);
        }
        return labels;
    }

    private Map<Integer, String> covers(List<Integer> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<edu.csu.campusloop.entity.ItemImage> rows = images.findCovers(ids);
        if (rows == null) {
            return Map.of();
        }
        Map<Integer, String> covers = new HashMap<>();
        for (var image : rows) {
            if (image != null && image.itemId != null && image.filePath != null) {
                covers.putIfAbsent(image.itemId, image.filePath);
            }
        }
        return covers;
    }

    private static boolean isRecommendable(Item item, Integer userId, String campus) {
        return Objects.equals(item.status, Statuses.Item.LIVE.code())
                && Integer.valueOf(0).equals(item.isDeleted == null ? 0 : item.isDeleted)
                && !Objects.equals(item.ownerId, userId)
                && item.lockType == null && item.lockRefId == null
                && Objects.equals(item.campus, campus);
    }

    private static String campus(UserContext.Principal caller) {
        return caller.campus() == null || caller.campus().isBlank() ? null : caller.campus().strip();
    }

    private static Page<RecommendedItem> slice(List<RecommendedItem> pool, RecommendQuery query) {
        int page = PageUtils.page(query);
        int size = PageUtils.pageSize(query);
        long total = pool.size();
        long pages = total == 0 ? 0 : 1 + (total - 1) / size;
        long from = (long) (page - 1) * size;
        List<RecommendedItem> list = page > pages || from >= total
                ? List.of()
                : pool.subList((int) from, (int) Math.min(total, from + size));
        return new Page<>(total, list, (int) Math.min(pages, Integer.MAX_VALUE), page, size);
    }

    private record TagRef(String kind, Integer id, String value, String name) {
    }

    private record Scored(Item item, int score) {
    }
}
