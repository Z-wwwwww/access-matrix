package com.platform.system.job.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.scheduling.ScheduledJob;
import com.platform.core.infrastructure.scheduling.DynamicJobScheduler;
import com.platform.core.infrastructure.scheduling.JobExecutionWrapper;
import com.platform.core.infrastructure.scheduling.JobLockService;
import com.platform.core.infrastructure.scheduling.ScheduledJobRegistry;
import com.platform.core.infrastructure.scheduling.entity.CoreJobEntity;
import com.platform.core.infrastructure.scheduling.entity.CoreJobLogEntity;
import com.platform.core.infrastructure.scheduling.mapper.CoreJobLogMapper;
import com.platform.core.infrastructure.scheduling.mapper.CoreJobMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * "Run now" answers on the request thread whether the run starts: the lock is taken there,
 * and only the run itself is handed to the scheduler, which is a mock here so that nothing
 * runs before the test says so.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class JobRunNowTest {

    private static final String LOCK = "demo:heartbeat::system";

    @Mock ThreadPoolTaskScheduler taskScheduler;
    @Mock ScheduledJobRegistry registry;
    @Mock JobLockService lockService;
    @Mock CoreJobMapper jobMapper;
    @Mock CoreJobLogMapper logMapper;
    @Mock ScheduledJob job;
    @Mock ObjectProvider<DynamicJobScheduler> schedulerProvider;

    private CoreJobEntity config;
    private JobAdminService service;

    @BeforeEach
    void setUp() {
        config = new CoreJobEntity();
        config.setId("job-1");
        config.setJobCode("demo:heartbeat");
        config.setTenantId("system");
        config.setConcurrent(0);
        config.setMaxRunSeconds(60);
        config.setMark(1);
        when(jobMapper.selectById("job-1")).thenReturn(config);
        when(registry.find("demo:heartbeat")).thenReturn(Optional.of(job));
        when(lockService.tryAcquire(LOCK, 60)).thenReturn(true);
        when(schedulerProvider.getIfAvailable()).thenReturn(new DynamicJobScheduler(taskScheduler, jobMapper,
                new JobExecutionWrapper(registry, lockService, jobMapper, logMapper)));
        service = new JobAdminService(jobMapper, logMapper, schedulerProvider);
        RequestContext.set("system", "ops-1", "ops", Locale.JAPAN, "trace-1");
    }

    @AfterEach
    void clear() {
        RequestContext.clear();
    }

    private void assertRefused(String messageKey) {
        assertThatThrownBy(() -> service.runNow("job-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(messageKey);
    }

    @Test
    void theLockIsHeldFromTheRequestUntilTheRunHasEnded() throws Exception {
        RequestContext caller = RequestContext.current();

        service.runNow("job-1");

        assertThat(RequestContext.current()).as("OpLogAspect reads the actor afterwards").isSameAs(caller);
        verify(lockService).tryAcquire(LOCK, 60);
        verify(lockService, never()).release(anyString());
        verify(job, never()).execute(any());

        ArgumentCaptor<Runnable> run = ArgumentCaptor.forClass(Runnable.class);
        verify(taskScheduler).execute(run.capture());
        run.getValue().run();

        verify(job).execute(any());
        verify(lockService).tryAcquire(LOCK, 60);   // not a second time
        verify(lockService).release(LOCK);
        ArgumentCaptor<CoreJobLogEntity> log = ArgumentCaptor.forClass(CoreJobLogEntity.class);
        verify(logMapper).insert(log.capture());
        assertThat(log.getValue().getTriggeredBy()).isEqualTo("ops-1");
    }

    @Test
    void aJobAlreadyRunningIsRefused() {
        when(lockService.tryAcquire(LOCK, 60)).thenReturn(false);

        assertRefused("error.job.alreadyRunning");

        verify(taskScheduler, never()).execute(any());
        verify(lockService, never()).release(anyString());
    }

    @Test
    void aJobThatMayOverlapNeedsNoLock() {
        config.setConcurrent(1);

        service.runNow("job-1");

        verify(lockService, never()).tryAcquire(anyString(), anyInt());
        verify(taskScheduler).execute(any());
    }

    @Test
    void aJobWithoutImplementationIsRefused() {
        when(registry.find("demo:heartbeat")).thenReturn(Optional.empty());

        assertRefused("error.job.noImplementation");

        verify(lockService, never()).tryAcquire(anyString(), anyInt());
    }

    @Test
    void aJobWhoseRowIsGoneIsRefused() {
        when(jobMapper.selectById("job-1")).thenReturn(null);

        assertRefused("error.job.notFound");
    }

    @Test
    void theLockIsReleasedWhenTheSchedulerRejectsTheRun() {
        doThrow(new TaskRejectedException("shut down")).when(taskScheduler).execute(any());

        assertRefused("error.job.schedulerUnavailable");

        verify(lockService).release(LOCK);
    }

    @Test
    void aDisabledSchedulerIsReported() {
        when(schedulerProvider.getIfAvailable()).thenReturn(null);

        assertRefused("error.job.schedulerUnavailable");
    }
}
