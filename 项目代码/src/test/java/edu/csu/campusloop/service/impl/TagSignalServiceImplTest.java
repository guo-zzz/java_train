package edu.csu.campusloop.service.impl;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.common.CacheService;
import edu.csu.campusloop.common.RedisKeys;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TagSignalServiceImplTest {
    @Mock
    private ItemMapper items;
    @Mock
    private CacheService cache;

    private TagSignalServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TagSignalServiceImpl(items, cache);
    }

    private Item liveItem() {
        Item item = new Item();
        item.id = 10;
        item.ownerId = 8;
        item.categoryId = 3;
        item.courseId = 4;
        item.specKey = " 第七版 ";
        item.status = 1;
        return item;
    }

    @Test
    void firstViewInWindowAddsOneToEveryDerivedTagAndRefreshesTtl() {
        when(items.findById(10)).thenReturn(liveItem());
        when(cache.tryLock("view:item:2:10", RedisKeys.ITEM_VIEW_DEDUPE_TTL)).thenReturn(true);

        service.onView(2, 10);

        verify(cache).zAddScore("tag:user:2", "cat:3", 1.0);
        verify(cache).zAddScore("tag:user:2", "course:4", 1.0);
        verify(cache).zAddScore("tag:user:2", "spec:第七版", 1.0);
        verify(cache).expire("tag:user:2", RedisKeys.USER_TAGS_TTL);
    }

    @Test
    void duplicateViewInsideWindowIsDroppedBeforeScoring() {
        when(items.findById(10)).thenReturn(liveItem());
        when(cache.tryLock("view:item:2:10", RedisKeys.ITEM_VIEW_DEDUPE_TTL)).thenReturn(false);

        service.onView(2, 10);

        verify(cache, never()).zAddScore(anyString(), anyString(), anyDouble());
        verify(cache, never()).expire(anyString(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ownViewDoesNotCreateDedupeKeyOrTouchScores() {
        Item own = liveItem();
        own.ownerId = 2;
        when(items.findById(10)).thenReturn(own);

        service.onView(2, 10);

        verifyNoInteractions(cache);
    }

    @Test
    void nonLiveOrMissingItemIsIgnored() {
        Item pending = liveItem();
        pending.status = 0;
        when(items.findById(10)).thenReturn(pending);
        when(items.findById(11)).thenReturn(null);

        service.onView(2, 10);
        service.onFavorite(2, 11);

        verifyNoInteractions(cache);
    }

    @Test
    void favoriteTransitionAddsThreePerTagWithoutViewWindow() {
        when(items.findById(10)).thenReturn(liveItem());

        service.onFavorite(2, 10);

        verify(cache).zAddScore("tag:user:2", "cat:3", 3.0);
        verify(cache).zAddScore("tag:user:2", "course:4", 3.0);
        verify(cache).zAddScore("tag:user:2", "spec:第七版", 3.0);
        verify(cache).expire("tag:user:2", RedisKeys.USER_TAGS_TTL);
        verify(cache, never()).tryLock(anyString(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void optionalCourseAndBlankSpecAreNotTurnedIntoTags() {
        Item bare = liveItem();
        bare.courseId = null;
        bare.specKey = "   ";
        when(items.findById(10)).thenReturn(bare);

        service.onFavorite(2, 10);

        verify(cache).zAddScore("tag:user:2", "cat:3", 3.0);
        verify(cache, never()).zAddScore(org.mockito.ArgumentMatchers.eq("tag:user:2"),
                org.mockito.ArgumentMatchers.startsWith("course:"), anyDouble());
        verify(cache, never()).zAddScore(org.mockito.ArgumentMatchers.eq("tag:user:2"),
                org.mockito.ArgumentMatchers.startsWith("spec:"), anyDouble());
    }
}
