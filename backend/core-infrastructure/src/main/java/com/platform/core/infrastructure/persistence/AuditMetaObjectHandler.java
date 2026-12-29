package com.platform.core.infrastructure.persistence;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.id.IdGenerator;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    private static final String SYSTEM = "system";

    @Override
    public void insertFill(MetaObject metaObject) {
        OffsetDateTime now = OffsetDateTime.now();
        String user = currentUser();
        String tenantId = RequestContext.tenantId();

        if (getFieldValByName("id", metaObject) == null) {
            strictInsertFill(metaObject, "id", String.class, IdGenerator.ulid());
        }
        strictInsertFill(metaObject, "tenantId", String.class, tenantId == null ? "default" : tenantId);
        strictInsertFill(metaObject, "mark", Integer.class, 1);
        strictInsertFill(metaObject, "createUser", String.class, user);
        strictInsertFill(metaObject, "updateUser", String.class, user);
        strictInsertFill(metaObject, "createTime", OffsetDateTime.class, now);
        strictInsertFill(metaObject, "updateTime", OffsetDateTime.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        // Overwrite, not strictUpdateFill: a loaded entity still carries the previous
        // edit's values. updateTime is also the @Version, which MyBatis-Plus cannot
        // advance itself for OffsetDateTime; it has already taken the loaded value for
        // the WHERE clause when this runs.
        setFieldValByName("updateUser", currentUser(), metaObject);
        setFieldValByName("updateTime", OffsetDateTime.now(), metaObject);
    }

    private String currentUser() {
        String userId = RequestContext.userId();
        return userId == null ? SYSTEM : userId;
    }
}
