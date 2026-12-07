package com.bjzxyy.bed.security;

import com.bjzxyy.bed.common.BusinessException;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class PermissionGuard {
    @Before("@annotation(rule)")
    public void check(RequirePermission rule) {
        AuthUser user = AuthContext.require();
        if (rule.any()) {
            for (String permission : rule.value()) {
                if (user.has(permission)) {
                    return;
                }
            }
            throw new BusinessException(403, "FORBIDDEN", "没有权限");
        }
        for (String permission : rule.value()) {
            if (!user.has(permission)) {
                throw new BusinessException(403, "FORBIDDEN", "没有权限");
            }
        }
    }

    public static void require(String permission) {
        if (!AuthContext.require().has(permission)) {
            throw new BusinessException(403, "FORBIDDEN", "没有权限");
        }
    }
}
