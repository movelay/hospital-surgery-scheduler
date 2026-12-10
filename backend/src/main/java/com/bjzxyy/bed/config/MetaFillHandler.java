package com.bjzxyy.bed.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class MetaFillHandler implements MetaObjectHandler {
    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now(HospitalClock.ZONE);
        strictFill(metaObject, "createdAt", now);
        strictFill(metaObject, "updatedAt", now);
        if (metaObject.hasSetter("deleted") && getFieldValByName("deleted", metaObject) == null) {
            setFieldValByName("deleted", 0, metaObject);
        }
        if (metaObject.hasSetter("version") && getFieldValByName("version", metaObject) == null) {
            setFieldValByName("version", 0, metaObject);
        }
        AuthUser user = AuthContext.get();
        if (user != null && metaObject.hasSetter("createdBy") && getFieldValByName("createdBy", metaObject) == null) {
            setFieldValByName("createdBy", user.id(), metaObject);
        }
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        strictFill(metaObject, "updatedAt", LocalDateTime.now(HospitalClock.ZONE));
        AuthUser user = AuthContext.get();
        if (user != null && metaObject.hasSetter("updatedBy")) {
            setFieldValByName("updatedBy", user.id(), metaObject);
        }
    }

    private void strictFill(MetaObject metaObject, String field, LocalDateTime value) {
        if (metaObject.hasSetter(field) && getFieldValByName(field, metaObject) == null) {
            setFieldValByName(field, value, metaObject);
        }
    }
}
