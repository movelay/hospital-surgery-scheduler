package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.dto.AuthModels;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import com.bjzxyy.bed.security.JwtService;
import com.bjzxyy.bed.security.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserDirectory userDirectory;
    private final ConfigService configService;
    private final AuditService auditService;
    private final HospitalClock clock;

    @Transactional(noRollbackFor = BusinessException.class)
    public AuthModels.LoginResult login(String username, String password, String ip) {
        String name = username == null ? "" : username.trim();
        SysUser user = userMapper.lockByUsername(name);
        if (user == null) {
            auditService.login(name, null, false, ip, "用户名或密码错误");
            throw new BusinessException(401, "BAD_CREDENTIALS", "用户名或密码错误");
        }
        if (user.getEnabled() == null || user.getEnabled() == 0) {
            auditService.login(name, user.getId(), false, ip, "账号已停用");
            throw new BusinessException(403, "DISABLED", "账号已停用");
        }
        LocalDateTime now = clock.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.login(name, user.getId(), false, ip, "账号锁定");
            throw new BusinessException(423, "LOCKED", "账号已临时锁定，请稍后再试");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int fails = (user.getFailedAttempts() == null ? 0 : user.getFailedAttempts()) + 1;
            int max = configService.number("security.login.maxFailures", 5);
            if (fails >= max) {
                userMapper.update(null, Wrappers.<SysUser>lambdaUpdate()
                        .eq(SysUser::getId, user.getId())
                        .set(SysUser::getFailedAttempts, 0)
                        .set(SysUser::getLockedUntil, now.plusMinutes(configService.number("security.login.lockMinutes", 15))));
            } else {
                userMapper.update(null, Wrappers.<SysUser>lambdaUpdate()
                        .eq(SysUser::getId, user.getId())
                        .set(SysUser::getFailedAttempts, fails));
            }
            auditService.login(name, user.getId(), false, ip, "用户名或密码错误");
            throw new BusinessException(401, "BAD_CREDENTIALS", "用户名或密码错误");
        }
        userMapper.update(null, Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getId, user.getId())
                .set(SysUser::getFailedAttempts, 0)
                .set(SysUser::getLastLoginAt, now)
                .set(SysUser::getLastActiveAt, now)
                .setSql("locked_until = NULL"));
        auditService.login(name, user.getId(), true, ip, "登录成功");
        AuthUser auth = userDirectory.toAuth(user, ip);
        return tokenOf(auth);
    }

    @Transactional
    public AuthModels.LoginResult changePassword(String oldPassword, String newPassword, String ip) {
        AuthUser me = AuthContext.require();
        SysUser user = userMapper.lockById(me.id());
        if (user == null || !passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BusinessException(400, "BAD_PASSWORD", "原密码不正确");
        }
        PasswordPolicy.check(newPassword, configService.number("security.password.minLength", 8));
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessException(400, "WEAK_PASSWORD", "新密码不能与原密码相同");
        }
        int version = (user.getSessionVersion() == null ? 0 : user.getSessionVersion()) + 1;
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(0);
        user.setPasswordChangedAt(clock.now());
        user.setSessionVersion(version);
        user.setFailedAttempts(0);
        userMapper.updateById(user);
        auditService.operation("auth", "change-password", "user", user.getId(), "修改密码", true);
        AuthUser auth = userDirectory.toAuth(userMapper.selectById(user.getId()), ip);
        return tokenOf(auth);
    }

    @Transactional
    public void logout(String ip) {
        AuthUser me = AuthContext.require();
        userMapper.update(null, Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getId, me.id())
                .setSql("session_version = session_version + 1"));
        auditService.login(me.username(), me.id(), true, ip, "退出");
    }

    public AuthModels.MeResult me() {
        AuthUser me = AuthContext.require();
        return new AuthModels.MeResult(me.id(), me.username(), me.realName(), me.mustChangePassword(),
                me.roles().stream().sorted().toList(), me.permissions().stream().sorted(Comparator.naturalOrder()).toList());
    }

    public AuthModels.SessionPolicy policy() {
        return new AuthModels.SessionPolicy(
                configService.number("security.session.idleMinutes", 30),
                configService.number("security.session.absoluteHours", 12));
    }

    private AuthModels.LoginResult tokenOf(AuthUser auth) {
        int hours = configService.number("security.session.absoluteHours", 12);
        String token = jwtService.issue(auth.id(), auth.username(), auth.sessionVersion(), hours);
        return new AuthModels.LoginResult(token, auth.mustChangePassword(), auth.realName(), auth.username(),
                auth.roles().stream().sorted().toList(), auth.permissions().stream().sorted().toList());
    }
}
