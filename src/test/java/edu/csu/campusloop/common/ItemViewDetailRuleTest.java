package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.dto.ItemIdDto;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.entity.User;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.mapper.CourseMapper;
import edu.csu.campusloop.mapper.FavoriteMapper;
import edu.csu.campusloop.mapper.ItemImageMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.ItemTemplateMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.TagSignalService;
import edu.csu.campusloop.service.impl.ItemImageService;
import edu.csu.campusloop.service.impl.ItemServiceImpl;
import edu.csu.campusloop.service.impl.ItemStateService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 放在 common 包只是为了直接调用包私有的 UserContext.bind/clear，不改业务可见性。 */
@ExtendWith(MockitoExtension.class)
class ItemViewDetailRuleTest {
    @Mock
    private ItemMapper items;
    @Mock
    private ItemImageMapper images;
    @Mock
    private ItemImageService itemImages;
    @Mock
    private ItemStateService states;
    @Mock
    private ImageValidator validator;
    @Mock
    private OwnershipGuard ownership;
    @Mock
    private UserMapper users;
    @Mock
    private CategoryMapper categories;
    @Mock
    private CourseMapper courses;
    @Mock
    private ItemTemplateMapper templates;
    @Mock
    private SysDictMapper dictionary;
    @Mock
    private FavoriteMapper favorites;
    @Mock
    private TagSignalService tagSignals;

    private ItemServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ItemServiceImpl(items, images, itemImages, states, validator, ownership, users,
                categories, courses, templates, dictionary, favorites, tagSignals);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private Item liveItem(int ownerId) {
        Item item = new Item();
        item.id = 10;
        item.ownerId = ownerId;
        item.categoryId = 3;
        item.courseId = 4;
        item.templateId = null;
        item.title = "高等数学教材";
        item.specKey = "第七版";
        item.conditionLevel = "good";
        item.tradeMode = "consign";
        item.expectItem = null;
        item.price = new BigDecimal("12.30");
        item.campus = "south";
        item.tradePlace = null;
        item.description = null;
        item.status = 1;
        item.auditRemark = null;
        return item;
    }

    private User owner(int id) {
        User user = new User();
        user.id = id;
        user.publicAlias = "发布者";
        user.creditScore = 100;
        return user;
    }

    private void commonDetailStubs(Item item) {
        when(items.findById(10)).thenReturn(item);
        when(users.findById(item.ownerId)).thenReturn(owner(item.ownerId));
        when(images.findActive(10)).thenReturn(List.of());
        when(dictionary.listByType("condition")).thenReturn(List.of());
    }

    @Test
    void anonymousViewIncrementsViewCountButProducesNoUserSignal() {
        commonDetailStubs(liveItem(8));
        when(items.incrementViewCount(10)).thenReturn(1);

        var result = service.viewDetail(new ItemIdDto(10));

        assertEquals(0, result.code());
        verify(items).incrementViewCount(10);
        verifyNoInteractions(tagSignals);
    }

    @Test
    void loggedInNonOwnerViewIncrementsThenSignalsTheSameViewer() {
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "south", null, 3));
        commonDetailStubs(liveItem(8));
        when(favorites.findByUserAndItem(2, 10)).thenReturn(null);
        when(items.incrementViewCount(10)).thenReturn(1);

        service.viewDetail(new ItemIdDto(10));

        verify(items).incrementViewCount(10);
        verify(tagSignals).onView(2, 10);
    }

    @Test
    void ownViewNeverIncrementsOrSignals() {
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "south", null, 3));
        commonDetailStubs(liveItem(2));
        when(favorites.findByUserAndItem(2, 10)).thenReturn(null);

        service.viewDetail(new ItemIdDto(10));

        verify(items, never()).incrementViewCount(anyInt());
        verifyNoInteractions(tagSignals);
    }
}
