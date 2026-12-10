package com.bjzxyy.bed.service;

import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserDirectory {
    private final SysUserMapper userMapper;
    private final JdbcTemplate jdbc;

    public AuthUser load(Long userId, String ip) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return toAuth(user, ip);
    }

    public AuthUser toAuth(SysUser user, String ip) {
        Set<String> permissions = new LinkedHashSet<>(jdbc.queryForList("""
                SELECT p.code
                FROM sys_permission p
                JOIN sys_role_permission rp ON rp.permission_id = p.id
                JOIN sys_user_role ur ON ur.role_id = rp.role_id
                WHERE ur.user_id = ?
                """, String.class, user.getId()));
        Set<String> roles = new LinkedHashSet<>(jdbc.queryForList("""
                SELECT r.code
                FROM sys_role r
                JOIN sys_user_role ur ON ur.role_id = r.id
                WHERE ur.user_id = ? AND r.deleted = 0
                """, String.class, user.getId()));
        return new AuthUser(user.getId(), user.getUsername(), user.getRealName(),
                user.getSessionVersion() == null ? 0 : user.getSessionVersion(),
                user.getMustChangePassword() != null && user.getMustChangePassword() == 1,
                user.getEnabled() != null && user.getEnabled() == 1,
                permissions, roles, ip);
    }
}
