package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.entity.Category;
import edu.csu.campusloop.entity.Course;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.entity.ItemImage;
import edu.csu.campusloop.entity.SysDict;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.RecommendMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.query.ItemHotQuery;
import edu.csu.campusloop.query.RecommendQuery;
import edu.csu.campusloop.service.impl.RecommendServiceImpl;
import edu.csu.campusloop.vo.ItemSummary;
import edu.csu.campusloop.vo.RecommendedItem;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 放在 common 包只是为了直接调用包私有的 UserContext.bind/clear，不改业务可见性。 */
@ExtendWith(MockitoExtension.class)
class RecommendationFlowTest {
    @Mock
    private CacheService cache;
    @Mock
    private RecommendMapper recommendations;
    @Mock
    private ItemMapper items;
    @Mock
    private ItemImageMapper images;
    @Mock
    private SysDictMapper dictionary;
    @Mock
    private CategoryMapper categories;
    @Mock
    private CourseMapper courses;

    private RecommendServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RecommendServiceImpl(cache, recommendations, items, images, dictionary, categories, courses);
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "south", null, 3));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private static LocalDateTime time(int minute) {
        return LocalDateTime.of(2026, 1, 1, 12, 0).plusMinutes(minute);
    }

    private static Item item(int id, int ownerId, int status, int views, int categoryId, Integer courseId,
                             String spec, String campus, LocalDateTime createdAt) {
        Item item = new Item();
        item.id = id;
        item.ownerId = ownerId;
        item.status = status;
        item.viewCount = views;
        item.categoryId = categoryId;
        item.courseId = courseId;
        item.specKey = spec;
        item.campus = campus;
        item.createdAt = createdAt;
        item.title = "物品" + id;
        item.isDeleted = 0;
        item.conditionLevel = "good";
        item.tradeMode = "consign";
        return item;
    }

    private static RecommendedItem cached(int id) {
        return new RecommendedItem(id, "缓存" + id, "/cover/" + id + ".jpg", "缓存理由");
    }

    @Test
    void cacheHitRevalidatesRowsKeepsOrderAndSlicesWithoutRewrite() {
        RecommendedItem first = cached(1);
        RecommendedItem own = cached(2);
        RecommendedItem locked = cached(3);
        RecommendedItem otherCampus = cached(4);
        RecommendedItem second = cached(5);
        when(cache.getJson("rec:user:2", RecommendedItem[].class))
                .thenReturn(new RecommendedItem[]{first, own, locked, otherCampus, second});
        when(items.findByIds(anyList())).thenReturn(List.of(
                item(1, 8, 1, 10, 3, null, "第七版", "south", time(1)),
                item(2, 2, 1, 10, 3, null, "第七版", "south", time(1)),
                item(3, 8, 2, 10, 3, null, "第七版", "south", time(1)),
                item(4, 8, 1, 10, 3, null, "第七版", "rail", time(1)),
                item(5, 8, 1, 10, 3, null, "第七版", "south", time(1))));

        RecommendQuery query = new RecommendQuery();
        query.setPage(1);
        query.setPageSize(1);
        var result = service.recommend(query);

        assertEquals(0, result.code());
        assertEquals(2, result.data().total());
        assertEquals(2, result.data().pages());
        assertEquals(List.of(first), result.data().list());
        verify(cache, never()).del(anyString());
        verify(cache, never()).setJson(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verifyNoInteractions(recommendations, images);
    }

    @Test
    void cacheHitThatBecomesEmptyDeletesCacheAndUsesDatabaseHotFallback() {
        when(cache.getJson("rec:user:2", RecommendedItem[].class))
                .thenReturn(new RecommendedItem[]{cached(1)});
        when(items.findByIds(anyList())).thenReturn(List.of(
                item(1, 2, 1, 10, 3, null, "第七版", "south", time(1))));
        when(recommendations.findHot("south", 2, 12)).thenReturn(List.of(
                item(9, 8, 1, 99, 3, null, "第七版", "south", time(2))));
        when(images.findCovers(anyList())).thenReturn(List.of());

        var result = service.recommend(new RecommendQuery());

        assertEquals(1, result.data().list().size());
        assertEquals(9, result.data().list().get(0).itemId());
        assertEquals("校区热门", result.data().list().get(0).reason());
        verify(cache).del("rec:user:2");
        verify(cache, never()).zTopN(anyString(), org.mockito.ArgumentMatchers.anyInt());
        verify(cache, never()).setJson(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void tagRecallCombinesTagsSortsByViewsAndWritesWholePoolBeforePaging() {
        when(cache.getJson("rec:user:2", RecommendedItem[].class)).thenReturn(null);
        when(cache.zTopN("tag:user:2", 5))
                .thenReturn(Set.of("cat:1", "course:2", "spec:第七版"));
        Category category = new Category();
        category.name = "教材";
        when(categories.findById(1)).thenReturn(category);
        Course course = new Course();
        course.name = "高等数学";
        when(courses.findById(2)).thenReturn(course);

        Item allThree = item(101, 8, 1, 15, 1, 2, "第七版", "south", time(10));
        Item categoryAndSpec = item(102, 8, 1, 10, 1, null, "第七版", "south", time(20));
        Item courseOnly = item(103, 8, 1, 20, 1, 2, "其他", "south", time(5));
        Item categoryOnly = item(104, 8, 1, 5, 1, null, "第七版", "south", time(30));
        when(recommendations.findByCategory(1, "south", 2, 12))
                .thenReturn(List.of(categoryAndSpec, courseOnly, allThree, categoryOnly));
        when(recommendations.findByCourse(2, "south", 2, 12)).thenReturn(List.of(courseOnly, allThree));
        when(recommendations.findBySpec("第七版", "south", 2, 12))
                .thenReturn(List.of(categoryAndSpec, allThree, categoryOnly));
        ItemImage image = new ItemImage();
        image.itemId = 101;
        image.filePath = "/cover/101.jpg";
        when(images.findCovers(anyList())).thenReturn(List.of(image));

        RecommendQuery query = new RecommendQuery();
        query.setPage(1);
        query.setPageSize(2);
        var result = service.recommend(query);

        assertEquals(0, result.code());
        assertEquals(4, result.data().total());
        assertEquals(2, result.data().pages());
        assertEquals(List.of(103, 101), result.data().list().stream().map(RecommendedItem::itemId).toList());
        assertEquals(List.of("你关注过「高等数学」相关物品", "你关注过「高等数学」相关物品"),
                result.data().list().stream().map(RecommendedItem::reason).toList());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RecommendedItem>> pool = ArgumentCaptor.forClass(List.class);
        verify(cache).setJson(eq("rec:user:2"), pool.capture(), eq(RedisKeys.RECOMMENDATIONS_TTL));
        assertEquals(List.of(103, 101, 102, 104),
                pool.getValue().stream().map(RecommendedItem::itemId).toList());
        assertEquals("你关注过「教材」分类的闲置", pool.getValue().get(2).reason());
        assertEquals("/cover/101.jpg", pool.getValue().get(1).cover());
        assertNull(pool.getValue().get(0).cover());
        verify(recommendations, never()).findHot(anyString(), org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void missWithoutTagsFallsBackToHotWithoutWritingRecommendationCache() {
        when(cache.getJson("rec:user:2", RecommendedItem[].class)).thenReturn(null);
        when(cache.zTopN("tag:user:2", 5)).thenReturn(Set.of());
        when(recommendations.findHot("south", 2, 12)).thenReturn(List.of(
                item(9, 8, 1, 99, 3, null, "第七版", "south", time(2))));
        when(images.findCovers(anyList())).thenReturn(List.of());

        var result = service.recommend(new RecommendQuery());

        assertEquals(1, result.data().total());
        assertEquals("校区热门", result.data().list().get(0).reason());
        verify(cache, never()).setJson(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void blankUserCampusReturnsEmptyPageWithoutTouchingRedisOrDatabase() {
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "  ", null, 3));

        var result = service.recommend(new RecommendQuery());

        assertEquals(0, result.code());
        assertEquals(0, result.data().total());
        assertEquals(0, result.data().pages());
        assertTrue(result.data().list().isEmpty());
        verifyNoInteractions(cache, recommendations, items, images, dictionary, categories, courses);
    }

    @Test
    void hotMapsCoversAndConditionLabelsWithDefaultLimitAndTrimmedCampus() {
        SysDict campus = new SysDict();
        when(dictionary.findEnabled("campus", "south")).thenReturn(campus);
        SysDict condition = new SysDict();
        condition.dictCode = "good";
        condition.label = "九成新";
        when(dictionary.listByType("condition")).thenReturn(List.of(condition));
        Item hot = item(201, 9, 1, 50, 1, 2, "第七版", "south", time(1));
        hot.tradeMode = "consign";
        hot.price = new BigDecimal("12.30");
        hot.conditionLevel = "good";
        when(recommendations.findHot("south", null, 10)).thenReturn(List.of(hot));
        ItemImage image = new ItemImage();
        image.itemId = 201;
        image.filePath = "/cover/201.jpg";
        when(images.findCovers(anyList())).thenReturn(List.of(image));

        var result = service.hot(new ItemHotQuery(" south ", null));

        assertEquals(0, result.code());
        assertEquals(1, result.data().size());
        ItemSummary summary = result.data().get(0);
        assertEquals(201, summary.itemId());
        assertEquals("物品201", summary.title());
        assertEquals("/cover/201.jpg", summary.cover());
        assertEquals("good", summary.conditionLevel());
        assertEquals("九成新", summary.conditionLabel());
        assertEquals("consign", summary.tradeMode());
        assertEquals(new BigDecimal("12.30"), summary.price());
        assertNull(summary.expectItem());
        assertEquals("south", summary.campus());
        assertEquals(1, summary.status());
        assertEquals(time(1), summary.createdAt());
        verify(recommendations).findHot(eq("south"), isNull(), eq(10));
    }

    @Test
    void hotRejectsUnknownCampus() {
        when(dictionary.findEnabled("campus", "nope")).thenReturn(null);

        BizException error = assertThrows(BizException.class,
                () -> service.hot(new ItemHotQuery("nope", null)));

        assertEquals(ResultCode.PARAM_ERROR, error.resultCode());
        verifyNoInteractions(recommendations, images);
    }
}
