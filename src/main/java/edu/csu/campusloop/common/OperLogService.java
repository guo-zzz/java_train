package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.mapper.OperLogMapper;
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
}
