package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.dto.FavoriteDto;
import edu.csu.campusloop.entity.Favorite;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.FavoriteMapper;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.FavoriteItemView;
import java.util.List;
import edu.csu.campusloop.service.TagSignalService;
import edu.csu.campusloop.service.impl.FavoriteServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 放在 common 包只是为了直接调用包私有的 UserContext.bind/clear，不改业务可见性。 */
@ExtendWith(MockitoExtension.class)
class FavoriteSignalRuleTest {
    @Mock
    private FavoriteMapper favorites;
    @Mock
    private ItemMapper items;
    @Mock
    private TagSignalService tagSignals;
    @Mock
    private CacheService cache;

    private FavoriteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FavoriteServiceImpl(favorites, items, tagSignals, cache);
        UserContext.bind(new UserContext.Principal(2, Role.STUDENT, "south", null, 3));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private Item liveItem() {
        Item item = new Item();
        item.id = 10;
        item.ownerId = 8;
        item.status = 1;
        return item;
    }

    private Favorite favorite(int status) {
        Favorite row = new Favorite();
        row.userId = 2;
        row.itemId = 10;
        row.status = status;
        return row;
    }

    @Test
    void missingRowToFavoritePersistsThenScoresAndEvictsUserRecommendation() {
        when(items.findById(10)).thenReturn(liveItem());
        when(favorites.findByUserAndItem(2, 10)).thenReturn(null);
        when(favorites.upsert(2, 10, 1)).thenReturn(1);

        var result = service.setFavorite(new FavoriteDto(10, true));

        assertEquals(0, result.code());
        assertEquals(true, result.data().favorite());
        InOrder order = inOrder(favorites, tagSignals, cache);
        order.verify(favorites).findByUserAndItem(2, 10);
        order.verify(favorites).upsert(2, 10, 1);
        order.verify(tagSignals).onFavorite(2, 10);
        order.verify(cache).del("rec:user:2");
    }

    @Test
    void cancelledRowToFavoriteAgainCountsAsNewTransition() {
        when(items.findById(10)).thenReturn(liveItem());
        when(favorites.findByUserAndItem(2, 10)).thenReturn(favorite(0));
        when(favorites.upsert(2, 10, 1)).thenReturn(1);

        service.setFavorite(new FavoriteDto(10, true));

        verify(tagSignals).onFavorite(2, 10);
        verify(cache).del("rec:user:2");
    }

    @Test
    void repeatedFavoriteIsNoOp() {
        when(items.findById(10)).thenReturn(liveItem());
        when(favorites.findByUserAndItem(2, 10)).thenReturn(favorite(1));
        when(favorites.upsert(2, 10, 1)).thenReturn(1);

        var result = service.setFavorite(new FavoriteDto(10, true));

        assertEquals(0, result.code());
        verifyNoInteractions(tagSignals, cache);
    }

    @Test
    void cancelOnlyEvictsRecommendationAndNeverSubtractsTags() {
        when(favorites.findByUserAndItem(2, 10)).thenReturn(favorite(1));
        when(favorites.upsert(2, 10, 0)).thenReturn(1);

        service.setFavorite(new FavoriteDto(10, false));

        verify(cache).del("rec:user:2");
        verifyNoInteractions(tagSignals, items);
    }

    @Test
    void listUsesSessionUserAndBoundsPageSize() {
        var query = new PageQuery();
        query.setPage(2);
        query.setPageSize(101);
        var unavailable = new FavoriteItemView(10, null, null);
        when(favorites.countMine(2)).thenReturn(101L);
        when(favorites.findMine(2, 100L, 100)).thenReturn(List.of(unavailable));
        var result = service.mine(query).data();
        assertEquals(2, result.pages());
        assertEquals(List.of(unavailable), result.list());
        verifyNoInteractions(items, tagSignals, cache);
    }

    @Test
    void emptyFavoritesDoNotQueryRows() {
        assertEquals(List.of(), service.mine(new PageQuery()).data().list());
        verify(favorites).countMine(2);
        org.mockito.Mockito.verifyNoMoreInteractions(favorites);
    }

    @Test
    void upsertFailurePreventsSignalAndCacheEviction() {
        when(items.findById(10)).thenReturn(liveItem());
        when(favorites.findByUserAndItem(2, 10)).thenReturn(null);
        when(favorites.upsert(2, 10, 1)).thenReturn(0);

        BizException error = assertThrows(BizException.class,
                () -> service.setFavorite(new FavoriteDto(10, true)));

        assertEquals(ResultCode.SYSTEM_ERROR, error.resultCode());
        verifyNoInteractions(tagSignals, cache);
    }
}
