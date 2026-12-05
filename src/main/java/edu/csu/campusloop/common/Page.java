package edu.csu.campusloop.common;

import java.util.List;

public record Page<T>(long total, List<T> list, int pages, int page, int pageSize) {
    public Page {
        list = List.copyOf(list);
    }
}
