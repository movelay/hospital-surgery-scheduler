package com.bjzxyy.bed.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.config.AppProperties;
import com.bjzxyy.bed.domain.SysRole;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.domain.SysUserRole;
import com.bjzxyy.bed.mapper.SysRoleMapper;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.mapper.SysUserRoleMapper;
import com.bjzxyy.bed.security.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {
    private final AppProperties properties;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        String username = properties.getAdminUsername() == null ? "" : properties.getAdminUsername().trim();
        String password = properties.getAdminPassword() == null ? "" : properties.getAdminPassword();
        if (username.isBlank() || password.isBlank()) {
            log.warn("未设置 ADMIN_USERNAME 或 ADMIN_PASSWORD，跳过初始管理员。已有账号不受影响。");
            return;
        }
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username)) > 0) {
            log.info("初始管理员 {} 已存在，不重置密码", username);
            return;
        }
        PasswordPolicy.check(password, 8);
        SysRole admin = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getCode, "ADMIN"));
        if (admin == null) {
            throw new IllegalStateException("缺少 ADMIN 角色，数据库种子未执行");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRealName("系统管理员");
        user.setDeptName("心血管内科");
        user.setEnabled(1);
        user.setMustChangePassword(1);
        user.setFailedAttempts(0);
        user.setSessionVersion(0);
        userMapper.insert(user);
        SysUserRole link = new SysUserRole();
        link.setUserId(user.getId());
        link.setRoleId(admin.getId());
        userRoleMapper.insert(link);
        log.info("已创建初始管理员 {}，首次登录必须修改密码", username);
    }
}
