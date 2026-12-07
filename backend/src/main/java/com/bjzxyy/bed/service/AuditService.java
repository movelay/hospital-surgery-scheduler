package com.bjzxyy.bed.service;

import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.SysLoginLog;
import com.bjzxyy.bed.domain.SysOperationLog;
import com.bjzxyy.bed.mapper.SysLoginLogMapper;
import com.bjzxyy.bed.mapper.SysOperationLogMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final SysOperationLogMapper operationLogMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final HospitalClock clock;

    public void operation(String module, String action, String bizType, Long bizId, String detail, boolean success) {
        AuthUser user = AuthContext.get();
        SysOperationLog row = new SysOperationLog();
        if (user != null) {
            row.setUserId(user.id());
            row.setUsername(user.username());
            row.setIp(user.ip());
        }
        row.setModule(module);
        row.setAction(action);
        row.setBizType(bizType);
        row.setBizId(bizId);
        row.setDetail(trim(detail, 1000));
        row.setSuccess(success ? 1 : 0);
        row.setCreatedAt(clock.now());
        operationLogMapper.insert(row);
    }

    public void login(String username, Long userId, boolean success, String ip, String message) {
        SysLoginLog row = new SysLoginLog();
        row.setUsername(username == null ? "" : username);
        row.setUserId(userId);
        row.setSuccess(success ? 1 : 0);
        row.setIp(ip);
        row.setMessage(trim(message, 200));
        row.setCreatedAt(clock.now());
        loginLogMapper.insert(row);
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
