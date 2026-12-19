package edu.csu.campusloop.common;

import edu.csu.campusloop.mapper.SchedulerMapper;
import java.util.List;
import java.util.function.Consumer;
import org.apache.ibatis.session.SqlSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SchedulerGate {
    private static final Logger LOG = LoggerFactory.getLogger(SchedulerGate.class);
    private final SqlSessionFactory sql;

    public SchedulerGate(SqlSessionFactory sql) {
        this.sql = sql;
    }

    public boolean run(String job, Runnable work) {
        try (var connection = sql.openSession(true)) {
            var gate = connection.getMapper(SchedulerMapper.class);
            String name = "campus_loop:" + job;
            if (!Integer.valueOf(1).equals(gate.tryLock(name))) {
                return false;
            }
            try {
                work.run();
                return true;
            } finally {
                gate.release(name);
            }
        } catch (RuntimeException failure) {
            LOG.warn("Scheduled job {} failed: {}", job, failure.getClass().getSimpleName(), failure);
            return false;
        }
    }

    public <T> void each(String job, List<T> batch, Consumer<T> operation) {
        int processed = 0;
        for (T id : batch) {
            try {
                operation.accept(id);
                processed++;
            } catch (RuntimeException failure) {
                LOG.warn("Scheduled job {} row {} failed: {}", job, id, failure.getClass().getSimpleName());
            }
        }
        if (!batch.isEmpty()) {
            LOG.info("Scheduled job {} processed {}/{} rows", job, processed, batch.size());
        }
    }
}
