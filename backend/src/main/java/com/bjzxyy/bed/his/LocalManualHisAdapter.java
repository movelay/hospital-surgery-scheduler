package com.bjzxyy.bed.his;

import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.service.ConfigService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
public class LocalManualHisAdapter implements HisAdapter {
    private final ConfigService configService;

    public LocalManualHisAdapter(ConfigService configService) {
        this.configService = configService;
    }

    @Override
    public Map<String, Object> status() {
        return Map.of(
                "connected", false,
                "mode", "MANUAL",
                "configured", configService.flag("his.integration.enabled", false),
                "message", "第一阶段不连接 HIS 数据库。" + Perms.HIS_MANUAL_HINT,
                "contracts", List.of("患者查询", "门诊就诊", "在院患者", "出院患者", "床位", "医生科室"));
    }

    @Override
    public List<Map<String, Object>> searchPatients(String keyword) {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> outpatientVisits(LocalDate date) {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> currentInpatients() {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> discharges(LocalDate date) {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> beds() {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> staff() {
        return List.of();
    }
}
