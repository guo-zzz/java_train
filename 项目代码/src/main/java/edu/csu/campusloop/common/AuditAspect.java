package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.OperLog;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@Order(200)
public class AuditAspect {
    private final OperLogService logs;

    public AuditAspect(OperLogService logs) {
        this.logs = logs;
    }

    @Around("@annotation(operation)")
    public Object audit(ProceedingJoinPoint point, AuditLog operation) throws Throwable {
        boolean inTransaction = TransactionSynchronizationManager.isActualTransactionActive();
        if (operation.critical() && !inTransaction) {
            throw new IllegalStateException("Critical audit requires a business transaction");
        }
        var previous = AuditContext.take();
        long start = System.nanoTime();
        try {
            Object response = point.proceed();
            var details = AuditContext.take();
            int code = response instanceof Result<?> result ? result.code() : 0;
            var log = log(operation, details, code, start);
            if (operation.critical() && code == 0) {
                logs.critical(log);
            }
            if (!operation.critical()) {
                publishOrdinary(log);
            }
            return response;
        } catch (Throwable failure) {
            if (!operation.critical()) {
                int code = failure instanceof BizException business ? business.resultCode().code() : ResultCode.SYSTEM_ERROR.code();
                publishOrdinary(log(operation, null, code, start));
            }
            throw failure;
        } finally {
            AuditContext.take();
            AuditContext.restore(previous);
        }
    }

    private void publishOrdinary(OperLog log) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED && log.resultCode == 0) {
                        log.resultCode = ResultCode.SYSTEM_ERROR.code();
                    }
                    submit(log);
                }
            });
        } else {
            submit(log);
        }
    }

    private void submit(OperLog log) {
        try {
            logs.ordinary(log);
        } catch (org.springframework.core.task.TaskRejectedException unavailable) {
            // The async audit queue is not part of the business transaction.
        }
    }

    private OperLog log(AuditLog operation, AuditContext.Change details, int code, long start) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation.operation();
        log.bizType = operation.bizType();
        log.bizId = details == null ? null : details.bizId();
        log.summary = details == null ? "result=" + code : details.summary();
        log.resultCode = code;
        log.elapsedMs = (int) Math.min(Integer.MAX_VALUE, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null ? UUID.randomUUID().toString() : requestId;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        return log;
    }
}
