package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.csu.campusloop.query.PageQuery;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PageUtilsTest {
    private static PageQuery query(Integer page, Integer size) {
        PageQuery query = new PageQuery();
        query.setPage(page);
        query.setPageSize(size);
        return query;
    }

    @Test
    void defaultsAndClamps() {
        assertEquals(1, PageUtils.page(query(null, null)));
        assertEquals(12, PageUtils.pageSize(query(null, null)));
        assertEquals(1, PageUtils.page(query(0, 12)));
        assertEquals(12, PageUtils.pageSize(query(1, 0)));
        assertEquals(100, PageUtils.pageSize(query(1, 9999)));
        assertEquals(100, PageUtils.pageSize(query(1, 100)));
    }

    @Test
    void offsetFollowsEffectivePageSize() {
        assertEquals(0L, PageUtils.offset(query(1, 20)));
        assertEquals(40L, PageUtils.offset(query(3, 20)));
        assertEquals(24L, PageUtils.offset(query(3, null)));
    }

    @Test
    void loadSkipsRowQueryBeyondLastPage() {
        PageQuery query = query(3, 10);
        AtomicInteger calls = new AtomicInteger();
        Page<String> page = PageUtils.load(12, query, () -> {
            calls.incrementAndGet();
            return List.of("unexpected");
        });
        assertEquals(2, page.pages());
        assertEquals(0, calls.get());
        assertTrue(page.list().isEmpty());
    }

    @Test
    void loadComputesPagesAndFetchesWithinRange() {
        Page<String> page = PageUtils.load(21, query(2, 10), () -> List.of("row"));
        assertEquals(3, page.pages());
        assertEquals(1, page.list().size());
        assertEquals(2, page.page());
        assertEquals(10, page.pageSize());
        assertEquals(0L, PageUtils.load(0, query(1, 10), List::of).pages());
    }
}
