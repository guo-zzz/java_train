package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.NotifyReadAllDto;
import edu.csu.campusloop.dto.NotifyIdDto;
import edu.csu.campusloop.query.NotifyQuery;
import edu.csu.campusloop.vo.NotifyView;

public interface NotificationService {
    Result<Page<NotifyView>> list(NotifyQuery query);
    Result<Boolean> read(NotifyIdDto input);
    Result<Integer> readAll(NotifyReadAllDto input);
    Result<Integer> unreadCount();
}
