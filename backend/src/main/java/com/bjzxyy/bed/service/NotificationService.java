package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.SysNotification;
import com.bjzxyy.bed.mapper.SysNotificationMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final SysNotificationMapper notificationMapper;
    private final JdbcTemplate jdbc;
    private final HospitalClock clock;

    public List<SysNotification> mine(String category, boolean unreadOnly) {
        AuthUser me = AuthContext.require();
        var query = Wrappers.<SysNotification>lambdaQuery()
                .eq(SysNotification::getUserId, me.id())
                .orderByDesc(SysNotification::getId);
        if (category != null && !category.isBlank()) {
            query.eq(SysNotification::getCategory, category);
        }
        if (unreadOnly) {
            query.eq(SysNotification::getReadFlag, 0);
        }
        return notificationMapper.selectList(query.last("LIMIT 200"));
    }

    @Transactional
    public void markRead(Long id) {
        SysNotification row = own(id);
        if (row.getReadFlag() != null && row.getReadFlag() == 1) {
            return;
        }
        row.setReadFlag(1);
        row.setReadAt(clock.now());
        notificationMapper.updateById(row);
    }

    @Transactional
    public void markDone(Long id) {
        SysNotification row = own(id);
        row.setTodoStatus("DONE");
        row.setReadFlag(1);
        row.setReadAt(clock.now());
        notificationMapper.updateById(row);
    }

    public void notifyUser(Long userId, String category, String title, String content, String bizType, Long bizId, boolean todo) {
        if (userId == null) {
            return;
        }
        SysNotification row = new SysNotification();
        row.setUserId(userId);
        row.setCategory(category);
        row.setTitle(trim(title, 200));
        row.setContent(trim(content, 1000));
        row.setBizType(bizType);
        row.setBizId(bizId);
        row.setTodoStatus(todo ? "PENDING" : "NA");
        row.setReadFlag(0);
        row.setCreatedAt(clock.now());
        notificationMapper.insert(row);
    }

    public void notifyPermission(String permission, String category, String title, String content, String bizType, Long bizId, boolean todo) {
        List<Long> users = jdbc.queryForList("""
                SELECT DISTINCT ur.user_id
                FROM sys_user_role ur
                JOIN sys_role_permission rp ON rp.role_id = ur.role_id
                JOIN sys_permission p ON p.id = rp.permission_id
                JOIN sys_user u ON u.id = ur.user_id AND u.deleted = 0 AND u.enabled = 1
                WHERE p.code = ?
                """, Long.class, permission);
        for (Long userId : users) {
            notifyUser(userId, category, title, content, bizType, bizId, todo);
        }
    }

    private SysNotification own(Long id) {
        AuthUser me = AuthContext.require();
        SysNotification row = notificationMapper.selectById(id);
        if (row == null || !me.id().equals(row.getUserId())) {
            throw new BusinessException(404, "NOT_FOUND", "消息不存在");
        }
        return row;
    }

    private String trim(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
