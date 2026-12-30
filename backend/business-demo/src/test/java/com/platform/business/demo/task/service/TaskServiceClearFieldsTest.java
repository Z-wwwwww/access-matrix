package com.platform.business.demo.task.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.platform.business.demo.task.dto.TaskDto;
import com.platform.business.demo.task.entity.TaskEntity;
import com.platform.business.demo.task.mapper.TaskMapper;
import com.platform.core.common.context.RequestContext;
import com.platform.core.infrastructure.event.EventPublisher;
import com.platform.core.infrastructure.security.rbac.DataScopeDecision;
import com.platform.core.infrastructure.security.rbac.DataScopeResolver;
import com.platform.system.dict.service.DictQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PUT: null = unchanged; {@code ""} (assignee) and {@code clearDueDate} (due date) = clear to NULL. An outdated {@code updateTime} = refused. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TaskServiceClearFieldsTest {

    private static final String ME = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
    private static final String TASK_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAW";
    private static final String DEPT = "01ARZ3NDEKTSV4RRFFQ69G5FDD";
    private static final String ASSIGNEE = "01ARZ3NDEKTSV4RRFFQ69G5FCC";
    private static final LocalDate DUE = LocalDate.of(2026, 1, 31);

    @Mock TaskMapper taskMapper;
    @Mock DataScopeResolver dataScopeResolver;
    @Mock ApplicationEventPublisher publisher;
    @Mock DictQueryService dictQueryService;
    @Mock EventPublisher events;

    private TaskService service;
    private TaskEntity task;

    @BeforeEach
    void setUp() {
        RequestContext.set("demo", ME, "tester", Locale.JAPAN, "trace-1");
        service = new TaskService(taskMapper, dataScopeResolver, publisher, dictQueryService, events);
        when(dataScopeResolver.decisionFor(anyString())).thenReturn(DataScopeDecision.unrestricted(ME));
        when(dictQueryService.isSelectableValue(anyString(), any())).thenReturn(true);
        when(taskMapper.updateById(any(TaskEntity.class))).thenReturn(1);
        task = new TaskEntity();
        task.setId(TASK_ID);
        task.setMark(1);
        task.setDeptId(DEPT);
        task.setAssigneeUserId(ASSIGNEE);
        task.setDueDate(DUE);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
    }

    @AfterEach
    void tearDown() {
        RequestContext.clear();
    }

    private static TaskDto.UpdateRequest update(String assignee, LocalDate dueDate, Boolean clearDueDate) {
        return new TaskDto.UpdateRequest(null, null, null, null, null, assignee, dueDate, clearDueDate, null);
    }

    /** The SQL updateById really builds — a mocked mapper cannot show dropped null columns. */
    private static String updateSql(TaskEntity t) {
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.addMapper(TaskMapper.class);
        return cfg.getMappedStatement(TaskMapper.class.getName() + ".updateById")
                .getBoundSql(Map.of("et", t)).getSql();
    }

    @Test
    void blankAssignee_clearsToNull_andNotifiesNobody() {
        service.update(TASK_ID, update("", null, null));

        assertThat(task.getAssigneeUserId()).isNull();
        assertThat(task.getDueDate()).isEqualTo(DUE);
        verify(taskMapper).updateById(task);
        assertThat(updateSql(task)).contains("assignee_user_id=?");
        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void clearDueDate_clearsToNull() {
        service.update(TASK_ID, update(null, null, true));

        assertThat(task.getDueDate()).isNull();
        assertThat(task.getAssigneeUserId()).isEqualTo(ASSIGNEE);
        assertThat(updateSql(task)).contains("due_date=?");
    }

    @Test
    void absentFields_areLeftUnchanged() {
        service.update(TASK_ID, update(null, null, null));

        assertThat(task.getAssigneeUserId()).isEqualTo(ASSIGNEE);
        assertThat(task.getDueDate()).isEqualTo(DUE);
    }

    @Test
    void newDueDate_isStored() {
        service.update(TASK_ID, update(null, DUE.plusDays(1), false));

        assertThat(task.getDueDate()).isEqualTo(DUE.plusDays(1));
    }

    @Test
    void create_storesABlankAssigneeAsNull() {
        service.create(new TaskDto.CreateRequest(DEPT, "t", null, 1, 1, "", null));

        ArgumentCaptor<TaskEntity> cap = ArgumentCaptor.forClass(TaskEntity.class);
        verify(taskMapper).insert(cap.capture());
        assertThat(cap.getValue().getAssigneeUserId()).isNull();
    }

    // ─── the version the form was loaded with ───────────────────────────

    private static final OffsetDateTime STORED = OffsetDateTime.parse("2026-01-01T00:00:00.123456Z");

    private static TaskDto.UpdateRequest assignTo(String assignee, OffsetDateTime loaded) {
        return new TaskDto.UpdateRequest(null, null, null, 3, null, assignee, null, null, loaded);
    }

    @Test
    void anOutdatedForm_isRefused_andNothingHappens() {
        task.setUpdateTime(STORED);

        assertThatThrownBy(() -> service.update(TASK_ID, assignTo(ME, STORED.minusSeconds(1))))
                .hasMessage("error.common.concurrentEdit");

        verify(taskMapper, never()).updateById(any(TaskEntity.class));
        verifyNoInteractions(publisher, events);
    }

    @Test
    void theLoadedVersion_orNone_isSaved() {
        task.setUpdateTime(STORED);

        service.update(TASK_ID, assignTo(null, STORED));
        service.update(TASK_ID, assignTo(null, null));

        verify(taskMapper, times(2)).updateById(task);
    }
}
