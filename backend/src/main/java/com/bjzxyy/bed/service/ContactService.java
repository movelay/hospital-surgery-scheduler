package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.AppointmentStateMachine;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.domain.PatientContactLog;
import com.bjzxyy.bed.dto.ClinicalModels;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.PatientContactLogMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.security.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ContactService {
    private static final Set<String> RESULTS = Set.of("CONNECTED", "NO_ANSWER", "CONFIRMED", "DELAYED", "REFUSED", "WRONG_NUMBER");
    private static final Set<String> WORK = Set.of(
            AppointmentStateMachine.PENDING_NOTIFY, AppointmentStateMachine.NOTIFIED_STATUS,
            AppointmentStateMachine.OVERDUE, AppointmentStateMachine.DELAYED);

    private final AdmissionAppointmentMapper appointmentMapper;
    private final PatientMapper patientMapper;
    private final PatientContactLogMapper contactLogMapper;
    private final AppointmentService appointmentService;
    private final StatusWriter statusWriter;
    private final BedWorkflow bedWorkflow;
    private final FieldCrypto crypto;
    private final HospitalClock clock;
    private final AuditService auditService;

    public List<ClinicalModels.AppointmentView> worklist() {
        PermissionGuard.require(Perms.CONTACT_WORKLIST);
        return appointmentMapper.selectList(Wrappers.<AdmissionAppointment>lambdaQuery()
                        .in(AdmissionAppointment::getStatus, WORK)
                        .orderByAsc(AdmissionAppointment::getPlannedAdmitDate)
                        .orderByAsc(AdmissionAppointment::getId))
                .stream().map(item -> appointmentService.detail(item.getId())).toList();
    }

    @Transactional
    public ClinicalModels.AppointmentView record(ClinicalModels.ContactRequest request) {
        PermissionGuard.require(Perms.CONTACT_RECORD);
        if (!RESULTS.contains(request.result())) {
            throw new BusinessException(400, "VALIDATION", "通知结果不合法");
        }
        AdmissionAppointment appointment = appointmentMapper.lockById(request.appointmentId());
        if (appointment == null) {
            throw new BusinessException(404, "NOT_FOUND", "预约不存在");
        }
        Patient patient = patientMapper.selectById(appointment.getPatientId());
        PatientContactLog log = new PatientContactLog();
        log.setAppointmentId(appointment.getId());
        log.setPatientId(appointment.getPatientId());
        log.setContactAt(clock.now());
        log.setMethod("PHONE");
        log.setResult(request.result());
        log.setContentEnc(crypto.encrypt(request.content()));
        log.setCreatedAt(clock.now());
        contactLogMapper.insert(log);
        boolean review = true;
        boolean confirm = false;
        if ("CONNECTED".equals(request.result()) && AppointmentStateMachine.PENDING_NOTIFY.equals(appointment.getStatus())) {
            statusWriter.change(appointment, AppointmentStateMachine.NOTIFIED, null, review, confirm);
        }
        if ("CONFIRMED".equals(request.result())) {
            if (AppointmentStateMachine.PENDING_NOTIFY.equals(appointment.getStatus())) {
                statusWriter.change(appointment, AppointmentStateMachine.NOTIFIED, null, review, confirm);
            }
            if (AppointmentStateMachine.NOTIFIED_STATUS.equals(appointment.getStatus())) {
                statusWriter.change(appointment, AppointmentStateMachine.CONFIRM, null, review, confirm);
            }
        }
        if ("DELAYED".equals(request.result())) {
            if (request.delayDate() == null || request.delayReason() == null || request.delayReason().isBlank()) {
                throw new BusinessException(400, "REASON_REQUIRED", "延期需要新的入院日期和原因");
            }
            int days = appointment.getPlannedDays() == null ? 1 : appointment.getPlannedDays();
            bedWorkflow.shiftReservation(appointment.getId(), request.delayDate(), request.delayDate().plusDays(Math.max(days - 1, 0)));
            appointment = appointmentMapper.lockById(appointment.getId());
            if (!AppointmentStateMachine.DELAYED.equals(appointment.getStatus())) {
                statusWriter.change(appointment, AppointmentStateMachine.DELAY, request.delayReason(), review, confirm);
            }
            appointment.setPlannedAdmitDate(request.delayDate());
            appointment.setDelayReason(request.delayReason());
            appointmentMapper.updateById(appointment);
        }
        auditService.operation("contact", "phone", "appointment", appointment.getId(), request.result(), true);
        return appointmentService.detail(appointment.getId());
    }
}
