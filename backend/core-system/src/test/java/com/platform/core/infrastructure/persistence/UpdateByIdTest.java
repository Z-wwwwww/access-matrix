package com.platform.core.infrastructure.persistence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.platform.core.common.context.RequestContext;
import com.platform.core.infrastructure.config.MybatisPlusConfig;
import com.platform.core.infrastructure.config.properties.AppMybatisProperties;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code updateById} through the real MyBatis-Plus stack (the app's interceptors,
 * fill handler and entity mapping) down to a JDBC statement that behaves like one
 * table row: the UPDATE applies only when its {@code WHERE update_time = ?} equals
 * the stored version.
 */
class UpdateByIdTest {

    private static final OffsetDateTime LOADED = OffsetDateTime.parse("2026-01-01T09:00:00+09:00");
    private static final Pattern BINDING = Pattern.compile("(\\w+)\\s*=\\s*\\?");

    private OffsetDateTime storedVersion = LOADED;
    /** Column → bound value of the last statement. */
    private final Map<String, Object> set = new HashMap<>();
    private final Map<String, Object> where = new HashMap<>();

    private SqlSession session;
    private UserMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement(anyString())).thenAnswer(inv -> statement(inv.getArgument(0)));
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);

        MybatisConfiguration cfg = new MybatisConfiguration(
                new Environment("test", new JdbcTransactionFactory(), dataSource));
        cfg.addInterceptor(new MybatisPlusConfig(new AppMybatisProperties(null)).mybatisPlusInterceptor());
        GlobalConfig global = GlobalConfigUtils.defaults();
        global.setMetaObjectHandler(new AuditMetaObjectHandler());
        GlobalConfigUtils.setGlobalConfig(cfg, global);
        cfg.addMapper(UserMapper.class);
        session = new MybatisSqlSessionFactoryBuilder().build(cfg).openSession(true);
        mapper = session.getMapper(UserMapper.class);
        RequestContext.set("acme", "editor", "editor", Locale.JAPAN, "trace-1");
    }

    @AfterEach
    void tearDown() {
        session.close();
        RequestContext.clear();
    }

    @Test
    void ofTwoOverlappingSavesOnlyTheFirstApplies() {
        UserEntity first = loaded();
        UserEntity second = loaded();

        assertThat(mapper.updateById(first)).isEqualTo(1);
        assertThat(mapper.updateById(second)).isZero();
    }

    @Test
    void writesTheCurrentUserAndTimeOverTheLoadedOnes() {
        OffsetDateTime before = OffsetDateTime.now();

        mapper.updateById(loaded());

        assertThat(where).containsEntry("update_time", LOADED);
        assertThat(set).containsEntry("update_user", "editor");
        assertThat((OffsetDateTime) set.get("update_time")).isBetween(before, OffsetDateTime.now());
    }

    @Test
    void theSavedEntityCarriesTheNewVersion_soItCanBeSavedAgain() {
        UserEntity u = loaded();

        assertThat(mapper.updateById(u)).isEqualTo(1);
        assertThat(u.getUpdateTime()).isEqualTo(storedVersion).isAfter(LOADED);
        assertThat(mapper.updateById(u)).isEqualTo(1);
    }

    @Test
    void aClearedEmailAndDepartmentAreWrittenAsNull() {
        UserEntity u = loaded();
        u.setEmail(null);
        u.setDeptId(null);

        mapper.updateById(u);

        assertThat(set).containsEntry("email", null).containsEntry("dept_id", null);
    }

    private static UserEntity loaded() {
        UserEntity u = new UserEntity();
        u.setId("01JUSER0000000000000000000");
        u.setTenantId("acme");
        u.setMark(1);
        u.setUsername("alice");
        u.setEmail("alice@example.com");
        u.setDeptId("01JDEPT0000000000000000000");
        u.setUpdateUser("previous-editor");
        u.setUpdateTime(LOADED);
        return u;
    }

    private PreparedStatement statement(String sql) throws Exception {
        Map<Integer, Object> bound = new HashMap<>();
        PreparedStatement ps = mock(PreparedStatement.class, inv -> {
            if (inv.getMethod().getName().startsWith("set") && inv.getArguments().length >= 2) {
                bound.put(inv.getArgument(0), inv.getMethod().getName().equals("setNull") ? null : inv.getArgument(1));
            }
            return org.mockito.Answers.RETURNS_DEFAULTS.answer(inv);
        });
        doAnswer(inv -> {
            readBindings(sql, bound);
            if (!storedVersion.equals(where.get("update_time"))) return 0;
            storedVersion = (OffsetDateTime) set.get("update_time");
            return 1;
        }).when(ps).getUpdateCount();
        return ps;
    }

    private void readBindings(String sql, Map<Integer, Object> bound) {
        set.clear();
        where.clear();
        int whereAt = sql.indexOf("WHERE");
        Matcher m = BINDING.matcher(sql);
        for (int i = 1; m.find(); i++) {
            (m.start() < whereAt ? set : where).put(m.group(1), bound.get(i));
        }
    }
}
