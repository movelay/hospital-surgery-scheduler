package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.domain.SysConfig;
import com.bjzxyy.bed.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConfigService {
    private final SysConfigMapper configMapper;
    private final JdbcTemplate jdbc;

    public List<SysConfig> list() {
        return configMapper.selectList(Wrappers.<SysConfig>lambdaQuery().orderByAsc(SysConfig::getConfigKey));
    }

    public String get(String key, String fallback) {
        SysConfig row = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        return row == null || row.getConfigValue() == null ? fallback : row.getConfigValue();
    }

    public boolean flag(String key, boolean fallback) {
        String value = get(key, null);
        if (value == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    public int number(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, Integer.toString(fallback)).trim());
        } catch (Exception ex) {
            return fallback;
        }
    }

    @Transactional
    public void update(String key, String value, Long userId) {
        if (key.startsWith("seq.") || "bed.board.version".equals(key)) {
            throw new BusinessException(400, "CONFIG_LOCKED", "该配置由系统维护");
        }
        SysConfig row = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        if (row == null) {
            throw new BusinessException(404, "NOT_FOUND", "配置不存在");
        }
        validate(row, value);
        row.setConfigValue(value.trim());
        row.setUpdatedBy(userId);
        configMapper.updateById(row);
    }

    @Transactional
    public long nextNumber(String key) {
        int updated = jdbc.update(
                "UPDATE sys_config SET config_value = LAST_INSERT_ID(CAST(config_value AS UNSIGNED) + 1) WHERE config_key = ?",
                key);
        if (updated != 1) {
            throw new BusinessException(500, "SEQUENCE", "编号序列不存在");
        }
        Long value = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return value == null ? 0L : value;
    }

    private void validate(SysConfig row, String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "CONFIG", "配置值不能为空");
        }
        if ("bool".equals(row.getValueType()) && !"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new BusinessException(400, "CONFIG", "布尔配置只能是 true 或 false");
        }
        if ("int".equals(row.getValueType())) {
            try {
                Integer.parseInt(value.trim());
            } catch (NumberFormatException ex) {
                throw new BusinessException(400, "CONFIG", "数字配置不合法");
            }
        }
        if ("backup.daily.time".equals(row.getConfigKey()) && !value.trim().matches("([01]\\d|2[0-3]):[0-5]\\d")) {
            throw new BusinessException(400, "CONFIG", "备份时点格式为 HH:mm");
        }
    }
}
