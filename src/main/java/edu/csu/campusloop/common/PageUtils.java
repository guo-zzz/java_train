package edu.csu.campusloop.common;

import edu.csu.campusloop.query.PageQuery;
import java.util.List;
import java.util.function.Supplier;

public final class PageUtils {
    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 100;

    private PageUtils() {
    }

    public static int page(PageQuery query) {
        return query.getPage() == null ? 1 : Math.max(1, query.getPage());
    }

    public static int pageSize(PageQuery query) {
        Integer requested = query.getPageSize();
        return requested == null || requested < 1 ? DEFAULT_PAGE_SIZE : Math.min(MAX_PAGE_SIZE, requested);
    }

    public static long offset(PageQuery query) {
        return (page(query) - 1L) * pageSize(query);
    }

    public static <T> Page<T> of(long total, List<T> list, PageQuery query) {
        return load(total, query, () -> list);
    }

    public static <T> Page<T> load(long total, PageQuery query, Supplier<List<T>> rows) {
        int page = page(query);
        int size = pageSize(query);
        long pages = total == 0 ? 0 : 1 + (total - 1) / size;
        return new Page<>(total, page > pages ? List.of() : rows.get(),
                (int) Math.min(pages, Integer.MAX_VALUE), page, size);
    }
}
