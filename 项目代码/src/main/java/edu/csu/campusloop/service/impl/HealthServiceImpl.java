package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.mapper.HealthMapper;
import edu.csu.campusloop.service.HealthService;
import edu.csu.campusloop.vo.HealthView;
import edu.csu.campusloop.vo.HealthView.Status;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class HealthServiceImpl implements HealthService {
    private final HealthMapper healthMapper;

    public HealthServiceImpl(HealthMapper healthMapper) {
        this.healthMapper = healthMapper;
    }

    @Override
    public Result<HealthView> health() {
        try {
            if (Integer.valueOf(1).equals(healthMapper.ping())) {
                return Result.ok(new HealthView(Status.UP));
            }
        } catch (DataAccessException ignored) {
            // The public health endpoint still returns its dependency status.
        }
        return Result.failWithDetail(ResultCode.DEPENDENCY_DOWN, new HealthView(Status.DOWN));
    }
}
