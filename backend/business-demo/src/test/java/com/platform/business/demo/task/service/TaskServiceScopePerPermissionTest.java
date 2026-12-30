package com.platform.business.demo.task.service;

import com.platform.business.demo.security.DemoPermissions;
import com.platform.business.demo.task.dto.TaskDto;
import com.platform.business.demo.task.entity.TaskEntity;
import com.platform.business.demo.task.mapper.TaskMapper;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.infrastructure.event.EventPublisher;
import com.platform.core.infrastructure.security.rbac.DataScopeGrants;
import com.platform.core.infrastructure.security.rbac.DataScopeResolver;
import com.platform.core.infrastructure.security.rbac.DataScopeGrants.Grant;
import com.platform.system.dict.service.DictQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Each by-id endpoint must apply the scope of ITS OWN permission. The caller here
 * reads every task (one role) but may change only store A's (another role).
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceScopePerPermissionTest {

    private static final DataScopeGrants GRANTS = new DataScopeGrants("me", List.of(
            new Grant(Set.of(DemoPermissions.TASK_READ), true, Set.of(), false),
            new Grant(Set.of(DemoPermissions.TASK_UPDATE, DemoPermissions.TASK_DELETE), false, Set.of("storeA"), false)));

    @Mock TaskMapper taskMapper;
    @Mock DataScopeResolver dataScopeResolver;
    @Mock ApplicationEventPublisher publisher;
    @Mock DictQueryService dictQueryService;
    @Mock EventPublisher events;

    private TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService(taskMapper, dataScopeResolver, publisher, dictQueryService, events);
        when(dataScopeResolver.decisionFor(anyString()))
                .thenAnswer(inv -> GRANTS.decisionFor(inv.getArgument(0)));
    }

    private void taskIn(String deptId) {
        TaskEntity t = new TaskEntity();
        t.setId("t1");
        t.setMark(1);
        t.setDeptId(deptId);
        t.setCreateUser("someone-else");
        when(taskMapper.selectById("t1")).thenReturn(t);
    }

    @Test
    void aRowReadableButOutsideTheWriteScope_canBeReadButNotChanged() {
        taskIn("storeB");

        assertThat(service.get("t1").id()).isEqualTo("t1");
        // FORBIDDEN, not NOT_FOUND: the row is on their screen already.
        assertThatThrownBy(() -> service.delete("t1"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> service.update("t1",
                new TaskDto.UpdateRequest(null, "x", null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo(ErrorCode.FORBIDDEN));

        verify(taskMapper, never()).update(any(), any());
        verify(taskMapper, never()).updateById(any(TaskEntity.class));
    }

    @Test
    void aRowInsideTheWriteScope_canBeDeleted() {
        taskIn("storeA");

        service.delete("t1");

        verify(taskMapper).update(any(), any());
    }
}
