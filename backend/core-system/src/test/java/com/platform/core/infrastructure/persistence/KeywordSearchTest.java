package com.platform.core.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.platform.core.infrastructure.event.mapper.DomainEventMapper;
import com.platform.core.infrastructure.scheduling.mapper.CoreJobMapper;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.job.service.JobAdminService;
import com.platform.system.platform.mapper.TenantMapper;
import com.platform.system.platform.service.EventAdminService;
import com.platform.system.platform.service.TenantAdminService;
import com.platform.system.rbac.mapper.PermissionMapper;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.service.PermissionAdminService;
import com.platform.system.rbac.service.RoleAdminService;
import com.platform.system.rbac.service.UserAdminService;
import net.sf.jsqlparser.expression.StringValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The keyword box of every list page: "contains", ignoring case, wildcards taken literally. */
class KeywordSearchTest {

    @Test
    void wildcardsInTheKeywordAreEscaped() {
        assertThat(KeywordSearch.pattern("tanaka")).isEqualTo("%tanaka%");
        assertThat(KeywordSearch.pattern("50%_a\\b")).isEqualTo("%50\\%\\_a\\\\b%");
    }

    @Test
    void aBlankKeywordAddsNothing() {
        QueryWrapper<Object> w = new QueryWrapper<>();
        KeywordSearch.apply(w, null, "name");
        KeywordSearch.apply(w, "  ", "name");
        assertThat(w.getSqlSegment()).isEmpty();
    }

    private static <S> Arguments listOf(Class<S> service, Class<? extends BaseMapper<?>> mapper,
                                        Consumer<S> list, String condition) {
        return arguments(service, mapper, list, condition);
    }

    static Stream<Arguments> lists() {
        return Stream.of(
                listOf(UserAdminService.class, UserMapper.class, s -> s.list(1, 20, "a_b", "dept-1", null),
                        "(username ILIKE ? OR email ILIKE ? OR display_name ILIKE ?)"),
                listOf(RoleAdminService.class, RoleMapper.class, s -> s.list(1, 20, "a_b"),
                        "(name ILIKE ? OR description ILIKE ?)"),
                listOf(PermissionAdminService.class, PermissionMapper.class, s -> s.list(1, 20, "a_b", "user"),
                        "(code ILIKE ? OR name ILIKE ?)"),
                listOf(TenantAdminService.class, TenantMapper.class, s -> s.list(1, 20, "a_b", 1),
                        "(tenant_code ILIKE ? OR display_name ILIKE ?)"),
                listOf(JobAdminService.class, CoreJobMapper.class, s -> s.list(1, 20, "a_b"),
                        "(job_code ILIKE ? OR name ILIKE ?)"),
                listOf(EventAdminService.class, DomainEventMapper.class, s -> s.list(1, 20, 2, "task.created", null, "a_b"),
                        "(aggregate_id ILIKE ? OR event_type ILIKE ? OR trace_id ILIKE ?)"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lists")
    @SuppressWarnings("unchecked")
    <S> void theColumnsAreOneOrGroupInsideTheOtherConditions(Class<S> service, Class<? extends BaseMapper<Object>> mapperType,
                                                             Consumer<S> list, String condition) throws Exception {
        BaseMapper<Object> mapper = mock(mapperType);
        when(mapper.selectPage(any(), any())).thenReturn(new Page<>(1, 20));
        list.accept(withMocks(service, mapper));

        ArgumentCaptor<QueryWrapper<Object>> cap = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectPage(any(), cap.capture());
        String where = cap.getValue().getSqlSegment().replaceAll("#\\{[^}]+}", "?");
        assertThat(cap.getValue().getParamNameValuePairs().values()).contains("%a\\_b%");

        String sql = tenantScoped("SELECT * FROM t WHERE " + where);
        assertThat(sql).contains(condition).contains("AND tenant_id = 'acme'");
        String others = sql.replace(condition, "").replaceAll("ORDER BY.*", "");
        assertThat(others).as("no OR may escape the group").doesNotContain(" OR ");
    }

    /** What the tenant interceptor makes of it; it also proves its parser accepts the statement. */
    private static String tenantScoped(String sql) {
        return new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public StringValue getTenantId() {
                return new StringValue("acme");
            }
        }).parserSingle(sql, null);
    }

    /** The service with {@code mapper} in its slot and a mock for every other dependency. */
    private static <S> S withMocks(Class<S> service, BaseMapper<?> mapper) throws Exception {
        var constructor = service.getConstructors()[0];
        Object[] args = Arrays.stream(constructor.getParameterTypes())
                .map(t -> t.isInstance(mapper) ? mapper : mock(t))
                .toArray();
        return service.cast(constructor.newInstance(args));
    }
}
