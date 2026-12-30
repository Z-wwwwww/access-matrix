package com.platform.business.demo.task.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.platform.business.demo.task.entity.TaskEntity;
import com.platform.business.demo.task.mapper.TaskMapper;
import com.platform.core.infrastructure.event.EventPublisher;
import com.platform.core.infrastructure.security.rbac.DataScopeDecision;
import com.platform.core.infrastructure.security.rbac.DataScopeResolver;
import com.platform.system.dict.service.DictQueryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskServiceKeywordSearchTest {

    @Test
    @SuppressWarnings("unchecked")
    void theTitleSearchIgnoresCaseAndStaysInsideTheDataScope() {
        new MybatisConfiguration().addMapper(TaskMapper.class);   // column names for the lambda wrapper
        TaskMapper mapper = mock(TaskMapper.class);
        DataScopeResolver scope = mock(DataScopeResolver.class);
        when(scope.decisionFor(anyString())).thenReturn(new DataScopeDecision(false, Set.of("dept-1"), true, "me"));
        when(mapper.selectPage(any(), any())).thenReturn(new Page<>(1, 20));
        TaskService service = new TaskService(mapper, scope, mock(ApplicationEventPublisher.class),
                mock(DictQueryService.class), mock(EventPublisher.class));

        service.list(1, 20, "100%", 1);

        ArgumentCaptor<LambdaQueryWrapper<TaskEntity>> cap = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(), cap.capture());
        assertThat(cap.getValue().getSqlSegment().replaceAll("#\\{[^}]+}", "?")).startsWith(
                "(mark = ? AND (title ILIKE ?) AND status = ? AND (dept_id IN (?) OR create_user = ?))");
        assertThat(cap.getValue().getParamNameValuePairs().values()).contains("%100\\%%");
    }
}
