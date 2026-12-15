package edu.csu.campusloop.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.entity.Item;
import edu.csu.campusloop.mapper.ItemMapper;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.mapper.UserMapper;
import edu.csu.campusloop.service.CreditService;
import edu.csu.campusloop.util.JsonUtil;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 规则 01：待审(0)、在售(1)、锁定(2) 均占额度，每人合计不超过 10 件。 */
@ExtendWith(MockitoExtension.class)
class ItemQuotaRuleTest {
    @Mock
    private ItemMapper items;
    @Mock
    private UserMapper users;
    @Mock
    private OwnershipGuard ownership;
    @Mock
    private CreditService credit;
    @Mock
    private SysDictMapper dictionary;
    @Mock
    private JsonUtil json;

    private ItemStateService states;

    @BeforeEach
    void setUp() {
        states = new ItemStateService(items, users, ownership, credit, dictionary, json);
    }

    private List<Integer> rows(int count) {
        return IntStream.rangeClosed(1, count).boxed().toList();
    }

    private Item owned(int status) {
        Item item = new Item();
        item.id = 99;
        item.ownerId = 2;
        item.status = status;
        return item;
    }

    @Test
    void publishBlockedWhenTenAlreadyOccupied() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(10));

        BizException error = assertThrows(BizException.class, () -> states.requirePublishQuota(2));

        assertEquals(ResultCode.ITEM_LIMIT, error.resultCode());
        verify(users).findPublisherForUpdate(2);
    }

    @Test
    void publishAllowedWhenNineOccupied() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(9));

        assertDoesNotThrow(() -> states.requirePublishQuota(2));
    }

    @Test
    void resubmittingOffShelfItemConsumesOneMoreQuota() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(10));

        BizException error = assertThrows(BizException.class, () -> states.requireResubmitQuota(owned(4)));

        assertEquals(ResultCode.ITEM_LIMIT, error.resultCode());
    }

    @Test
    void resubmittingOffShelfItemAllowedWhenNineOccupied() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(9));

        assertDoesNotThrow(() -> states.requireResubmitQuota(owned(4)));
    }

    @Test
    void resubmittingRejectedItemAllowedWhenNineOccupied() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(9));

        assertDoesNotThrow(() -> states.requireResubmitQuota(owned(5)));
    }

    @Test
    void editingPendingItemDoesNotDoubleCount() {
        when(items.occupyingIdsForShare(2, 11)).thenReturn(rows(10));

        assertDoesNotThrow(() -> states.requireResubmitQuota(owned(0)));
    }
}
