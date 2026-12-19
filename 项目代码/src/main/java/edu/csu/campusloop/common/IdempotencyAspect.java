package edu.csu.campusloop.common;

import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

@Aspect
@Component
@Order(10)
public class IdempotencyAspect {
    private static final Logger LOG = LoggerFactory.getLogger(IdempotencyAspect.class);
    private final IdempotencyService idempotency;
    private final RequestFingerprint fingerprint;
    private final ObjectMapper mapper;
    private final TransactionTemplate business;
    private final TransactionTemplate currentReads;

    public IdempotencyAspect(IdempotencyService idempotency, RequestFingerprint fingerprint, ObjectMapper mapper,
                             PlatformTransactionManager transactions) {
        this.idempotency = idempotency;
        this.fingerprint = fingerprint;
        this.mapper = mapper;
        // 按参与人行锁串行化后，冲突查询必须看到前一事务刚提交的预约和记分。
        currentReads = new TransactionTemplate(transactions);
        currentReads.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        currentReads.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.business = new TransactionTemplate(transactions);
        this.business.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Around("@annotation(operation)")
    public Object execute(ProceedingJoinPoint invocation, Idempotent operation) throws Throwable {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Idempotent operation must be entered before starting the business transaction");
        }
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        var entry = idempotency.tryAcquire(operation.api(), request.getHeader("Idempotency-Key"),
                fingerprint.hash(invocation.getArgs()));
        if (entry.decision() == IdempotencyService.Decision.CONFLICT) {
            throw new BizException(ResultCode.IDEMPOTENCY_CONFLICT);
        }
        if (entry.decision() == IdempotencyService.Decision.REPLAY) {
            var method = AopUtils.getMostSpecificMethod(((MethodSignature) invocation.getSignature()).getMethod(),
                    invocation.getTarget().getClass());
            return idempotency.replay(entry.responseJson(), mapper.getTypeFactory().constructType(method.getGenericReturnType()));
        }

        try {
            Result<?> reply = (operation.readCommitted() ? currentReads : business).execute(status -> {
                Result<?> result;
                try {
                    result = (Result<?>) invocation.proceed();
                } catch (RuntimeException | Error failure) {
                    throw failure;
                } catch (Throwable failure) {
                    throw new CheckedFailure(failure);
                }
                if (result.successful()) {
                    idempotency.markSuccess(entry.recordId(), result);
                } else {
                    status.setRollbackOnly();
                }
                return result;
            });
            if (reply != null && !reply.successful()) {
                markFailure(entry.recordId());
            }
            return reply;
        } catch (CheckedFailure failure) {
            markFailure(entry.recordId());
            throw failure.getCause();
        } catch (RuntimeException | Error failure) {
            markFailure(entry.recordId());
            throw failure;
        }
    }

    private void markFailure(Integer recordId) {
        try {
            idempotency.markFail(recordId);
        } catch (RuntimeException unavailable) {
            LOG.error("Could not mark idempotency record {} unsuccessful: {}", recordId,
                    unavailable.getClass().getSimpleName());
        }
    }

    private static class CheckedFailure extends RuntimeException {
        CheckedFailure(Throwable cause) {
            super(cause);
        }
    }
}
