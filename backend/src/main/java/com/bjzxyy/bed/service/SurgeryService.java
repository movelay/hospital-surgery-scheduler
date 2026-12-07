package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.domain.SurgeryPlan;
import com.bjzxyy.bed.dto.ClinicalModels;
import com.bjzxyy.bed.mapper.SurgeryPlanMapper;
import com.bjzxyy.bed.security.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SurgeryService {
    private final SurgeryPlanMapper surgeryPlanMapper;
    private final AuditService auditService;

    public List<SurgeryPlan> list(LocalDate from, LocalDate to) {
        PermissionGuard.require(Perms.SURGERY_VIEW);
        var query = Wrappers.<SurgeryPlan>lambdaQuery().orderByAsc(SurgeryPlan::getPlanDate).orderByAsc(SurgeryPlan::getId);
        if (from != null) {
            query.ge(SurgeryPlan::getPlanDate, from);
        }
        if (to != null) {
            query.le(SurgeryPlan::getPlanDate, to);
        }
        return surgeryPlanMapper.selectList(query);
    }

    @Transactional
    public SurgeryPlan create(ClinicalModels.SurgeryRequest request) {
        PermissionGuard.require(Perms.SURGERY_EDIT);
        SurgeryPlan plan = new SurgeryPlan();
        fill(plan, request);
        plan.setCoordinationOnly(1);
        plan.setStatus("PLANNED");
        surgeryPlanMapper.insert(plan);
        auditService.operation("surgery", "create", "surgery", plan.getId(), "择期协调，不是正式手术排程", true);
        return plan;
    }

    @Transactional
    public SurgeryPlan update(Long id, ClinicalModels.SurgeryRequest request) {
        PermissionGuard.require(Perms.SURGERY_EDIT);
        SurgeryPlan plan = require(id);
        fill(plan, request);
        plan.setCoordinationOnly(1);
        surgeryPlanMapper.updateById(plan);
        return plan;
    }

    @Transactional
    public SurgeryPlan cancel(Long id, String reason) {
        PermissionGuard.require(Perms.SURGERY_EDIT);
        SurgeryPlan plan = require(id);
        plan.setStatus("CANCELLED");
        plan.setNote(reason);
        surgeryPlanMapper.updateById(plan);
        auditService.operation("surgery", "cancel", "surgery", id, reason, true);
        return plan;
    }

    private void fill(SurgeryPlan plan, ClinicalModels.SurgeryRequest request) {
        plan.setAppointmentId(request.appointmentId());
        plan.setPatientId(request.patientId());
        plan.setPlanDate(request.planDate());
        plan.setProcedureCode(request.procedureCode());
        plan.setProcedureName(request.procedureName());
        plan.setCategory(request.category());
        plan.setNote(request.note());
        plan.setCoordinationOnly(1);
    }

    private SurgeryPlan require(Long id) {
        SurgeryPlan plan = surgeryPlanMapper.selectById(id);
        if (plan == null) {
            throw new BusinessException(404, "NOT_FOUND", "择期安排不存在");
        }
        return plan;
    }
}
