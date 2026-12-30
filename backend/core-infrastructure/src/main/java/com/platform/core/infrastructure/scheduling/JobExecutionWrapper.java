package com.platform.core.infrastructure.scheduling;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.id.IdGenerator;
import com.platform.core.common.scheduling.JobContext;
import com.platform.core.common.scheduling.ScheduledJob;
import com.platform.core.common.scheduling.TriggerType;
import com.platform.core.infrastructure.scheduling.entity.CoreJobEntity;
import com.platform.core.infrastructure.scheduling.entity.CoreJobLogEntity;
import com.platform.core.infrastructure.scheduling.mapper.CoreJobLogMapper;
import com.platform.core.infrastructure.scheduling.mapper.CoreJobMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * 1 回の実行の唯一の収口。cron 発火 / 即時実行 / どのノードでも、ここを通る。
 *
 * <p>{@link #claim} で「始められるか」を確かめてロックを取り、{@link #run} で実行する。
 * cron は両方を {@link #execute} で続けて行い、始められなければ黙ってスキップする。即時実行は
 * {@code claim} をリクエストスレッドで行うので、始められない理由が操作者に返る。
 *
 * <p>流れ（{@code OutboxDispatcher} の「絶対に落ちない」形を踏襲）：
 * <ol>
 *   <li>cron のみ：設定行を DB から読む（system 租户で横断読み）。無ければ return。</li>
 *   <li>{@code claim}：ジョブ bean を取得（無ければ孤児設定行）。{@code concurrent=0} なら
 *       分布式ロックも取得する。</li>
 *   <li>実行租户コンテキストを張る（PLATFORM=system / TENANT=実租户）。</li>
 *   <li>RUNNING ログを挿入（独立コミット → 他ノードから即可視）。</li>
 *   <li>業務実行。例外は捕捉し FAIL を記録するだけ — スケジューラスレッドは殺さない。</li>
 *   <li>finally：ログ確定 + core_job.last_* 更新 + ロック解放 + コンテキスト掃除。</li>
 * </ol>
 *
 * <p>事務境界：各 DB 書き込みは {@code @Transactional} を付けず個別コミット
 * （RUNNING 行を即可視にし、業務実行を包装器の事務に閉じ込めない）。
 */
@Component
public class JobExecutionWrapper {

    private static final Logger log = LoggerFactory.getLogger(JobExecutionWrapper.class);

    private static final String SYSTEM_TENANT = "system";
    private static final int ERROR_MAX = 4000;

    private static final int STATUS_RUNNING = 1;
    private static final int STATUS_SUCCESS = 2;
    private static final int STATUS_FAIL = 3;

    private final ScheduledJobRegistry registry;
    private final JobLockService lockService;
    private final CoreJobMapper jobMapper;
    private final CoreJobLogMapper logMapper;

    public JobExecutionWrapper(ScheduledJobRegistry registry, JobLockService lockService,
                               CoreJobMapper jobMapper, CoreJobLogMapper logMapper) {
        this.registry = registry;
        this.lockService = lockService;
        this.jobMapper = jobMapper;
        this.logMapper = logMapper;
    }

    /**
     * 現在のスレッドで 1 回の実行を行う。始められないときは黙ってスキップする。
     * {@code tenantId} は設定行の租户（PLATFORM は "system"）。
     *
     * @param triggeredBy 即時実行の場合の操作ユーザ id（cron は null）
     */
    public void execute(String jobCode, String tenantId, TriggerType triggerType, String triggeredBy) {
        CoreJobEntity config = loadConfig(jobCode, tenantId);
        if (config == null) {
            log.warn("[scheduler] no enabled config row for '{}' tenant '{}' — skipping", jobCode, tenantId);
            return;
        }
        ScheduledJob job;
        try {
            job = claim(config);
        } catch (BusinessException e) {
            // 他ノード/前回実行が保持中なら静黙スキップ（クラスタの落選ノードがログを汚さない）。
            return;
        }
        run(job, config, triggerType, triggeredBy);
    }

    /**
     * この実行を始められるか確かめ、{@code concurrent=0} ならロックを取る。成功したら、同じ
     * {@code config} で {@link #run} か {@link #release} のどちらかを必ず呼ぶこと。
     *
     * @throws BusinessException 始められない理由（i18n キー）
     */
    public ScheduledJob claim(CoreJobEntity config) {
        ScheduledJob job = registry.find(config.getJobCode()).orElse(null);
        if (job == null) {
            log.warn("[scheduler] no ScheduledJob bean for code '{}' (orphan config row?)", config.getJobCode());
            throw new BusinessException(ErrorCode.BUSINESS_ERROR, "error.job.noImplementation");
        }
        int maxRun = config.getMaxRunSeconds() == null ? 300 : config.getMaxRunSeconds();
        if (needsLock(config) && !lockService.tryAcquire(lockName(config), maxRun)) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR, "error.job.alreadyRunning");
        }
        return job;
    }

    /** {@link #claim} したが実行しない場合にロックを返す。 */
    public void release(CoreJobEntity config) {
        if (needsLock(config)) {
            lockService.release(lockName(config));   // already swallows its own errors
        }
    }

    private static boolean needsLock(CoreJobEntity config) {
        return !Integer.valueOf(1).equals(config.getConcurrent());
    }

    private static String lockName(CoreJobEntity config) {
        return config.getJobCode() + "::" + config.getTenantId();
    }

    /** {@link #claim} 済みのジョブを現在のスレッドで実行し、最後にロックを返す。 */
    public void run(ScheduledJob job, CoreJobEntity config, TriggerType triggerType, String triggeredBy) {
        String jobCode = config.getJobCode();
        String tenantId = config.getTenantId();
        // 全ジョブはシステムレベル。実行コンテキストは system 租户（横断バイパス、
        // OutboxDispatcher と同じ）。tenantId は設定行の租户(='system')。
        RequestContext.set(SYSTEM_TENANT, triggeredBy, "job:" + jobCode, Locale.ROOT, "job-" + IdGenerator.ulid());

        OffsetDateTime start = OffsetDateTime.now();
        // The RUNNING insert is INSIDE the try on purpose. It is a DB write, so it
        // can fail for the same reasons the job body can — and if it threw from
        // outside, the finally never ran: the distributed lock stayed held until its
        // lock_until lease expired (max_run_seconds, 300s default), silently skipping
        // the job on every node meanwhile, and the system-tenant RequestContext — the
        // scoping-BYPASS signal MybatisPlusConfig.ignoreTable keys off — leaked onto a
        // pooled scheduler thread that runNow() also borrows. A null logId simply means
        // "no RUNNING row to finalize"; core_job.last_status still records the failure.
        String logId = null;
        int finalStatus = STATUS_SUCCESS;
        String error = null;
        try {
            logId = insertRunning(jobCode, triggerType, start, triggeredBy);
            job.execute(new JobContext(jobCode, tenantId, triggerType, start));
        } catch (Throwable t) {
            finalStatus = STATUS_FAIL;
            error = stringify(t);
            log.warn("[scheduler] job '{}' (tenant {}) failed: {}", jobCode, tenantId, t.toString());
        } finally {
            OffsetDateTime end = OffsetDateTime.now();
            long durationMs = Duration.between(start, end).toMillis();
            String runLogId = logId;
            int status = finalStatus;
            String err = error;
            // Each bookkeeping write is guarded separately: whatever broke the run is
            // usually still broken here, and a throw out of the finally would take the
            // lock release and the context cleanup down with it.
            if (runLogId != null) {
                safely("finalize log", () -> finalizeLog(runLogId, status, end, durationMs, err));
            }
            safely("update last result", () -> updateLastResult(jobCode, tenantId, end, status, durationMs));
            release(config);
            RequestContext.clear();
        }
    }

    /** Run one bookkeeping write, logging (never propagating) its failure. */
    private void safely(String what, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            log.warn("[scheduler] could not {}: {}", what, e.toString());
        }
    }

    /** 設定行を system 租户で横断読みする（呼び出し元コンテキストに依存しない）。 */
    private CoreJobEntity loadConfig(String jobCode, String tenantId) {
        RequestContext.set(SYSTEM_TENANT, "system", "job-config-load", Locale.ROOT, null);
        try {
            return jobMapper.selectOne(new QueryWrapper<CoreJobEntity>()
                    .eq("job_code", jobCode)
                    .eq("tenant_id", tenantId)
                    .eq("mark", 1)
                    .last("LIMIT 1"));
        } finally {
            RequestContext.clear();
        }
    }

    private String insertRunning(String jobCode, TriggerType triggerType,
                                 OffsetDateTime start, String triggeredBy) {
        CoreJobLogEntity row = new CoreJobLogEntity();
        row.setId(IdGenerator.ulid());
        row.setJobCode(jobCode);
        row.setTriggerType(triggerType.code());
        row.setStatus(STATUS_RUNNING);
        row.setNodeId(lockService.nodeId());
        row.setStartTime(start);
        row.setTriggeredBy(triggeredBy);
        // tenant_id / mark / 監査列は AuditMetaObjectHandler が現在のコンテキストから補填。
        logMapper.insert(row);
        return row.getId();
    }

    private void finalizeLog(String logId, int status, OffsetDateTime end, long durationMs, String error) {
        // @Version (update_time) を踏まないよう UpdateWrapper で明示更新。id は PK 一意。
        logMapper.update(null, new UpdateWrapper<CoreJobLogEntity>()
                .eq("id", logId)
                .set("status", status)
                .set("end_time", end)
                .set("duration_ms", durationMs)
                .set("error", error)
                .set("update_time", end));
    }

    /** Leaves {@code update_time} alone: it is the version an open edit form is checked against, and a run is no edit. */
    private void updateLastResult(String jobCode, String tenantId, OffsetDateTime end,
                                  int status, long durationMs) {
        jobMapper.update(null, new UpdateWrapper<CoreJobEntity>()
                .eq("job_code", jobCode)
                .eq("tenant_id", tenantId)
                .eq("mark", 1)
                .set("last_fire_time", end)
                .set("last_status", status)
                .set("last_duration_ms", durationMs));
    }

    private static String stringify(Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.getClass().getName()).append(": ").append(t.getMessage());
        for (StackTraceElement el : t.getStackTrace()) {
            sb.append("\n    at ").append(el);
            if (sb.length() > ERROR_MAX) break;
        }
        return sb.length() > ERROR_MAX ? sb.substring(0, ERROR_MAX) : sb.toString();
    }
}
