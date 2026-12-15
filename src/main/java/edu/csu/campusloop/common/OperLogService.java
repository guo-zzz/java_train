package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.OperLogMapper;
import edu.csu.campusloop.query.LogQuery;
import edu.csu.campusloop.vo.OperLogView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperLogService {
    private static final Logger LOG = LoggerFactory.getLogger(OperLogService.class);
    private final OperLogMapper mapper;

    public OperLogService(OperLogMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void critical(OperLog log) {
        BizException.isTrue(mapper.insert(log) == 1, ResultCode.SYSTEM_ERROR);
    }

    @Async
    public void ordinary(OperLog log) {
        try {
            mapper.insert(log);
        } catch (RuntimeException failure) {
            LOG.warn("Access audit {} failed: {}", log.requestId, failure.getClass().getSimpleName());
        }
    }

    /** F14：按人 / 操作 / 业务 / 时间查审计。只读，审计不提供修改与删除入口。 */
    @Transactional(readOnly = true)
    public Result<Page<OperLogView>> query(LogQuery query) {
        // 时间区间反了就返回空页，对排查没有意义，直接判为参数错误。
        BizException.isTrue(query.getFrom() == null || query.getTo() == null
                || !query.getFrom().isAfter(query.getTo()), ResultCode.PARAM_ERROR);
        return Result.ok(PageUtils.load(mapper.countPage(query), query,
                () -> mapper.findPage(query, PageUtils.offset(query), PageUtils.pageSize(query))));
    }
}
