package com.platform.system;

import com.baomidou.mybatisplus.core.MybatisConfiguration;

import java.util.Map;

/**
 * The SQL {@code updateById} really builds for an entity. A mocked mapper cannot show
 * that MyBatis-Plus drops null properties from the SET clause; this can.
 */
public final class UpdateByIdSql {

    private UpdateByIdSql() {}

    public static String of(Class<?> mapper, Object entity) {
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.addMapper(mapper);
        return cfg.getMappedStatement(mapper.getName() + ".updateById")
                .getBoundSql(Map.of("et", entity)).getSql();
    }
}
