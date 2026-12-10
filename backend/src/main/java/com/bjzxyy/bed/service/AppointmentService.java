package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.crypto.Masking;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.AppointmentPriorityLog;
import com.bjzxyy.bed.domain.AppointmentStateMachine;
import com.bjzxyy.bed.domain.AppointmentStatusLog;
import com.bjzxyy.bed.domain.Labels;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.domain.SysDict;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.dto.ClinicalModels;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.AppointmentPriorityLogMapper;
import com.bjzxyy.bed.mapper.AppointmentStatusLogMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.mapper.SysDictMapper;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import com.bjzxyy.bed.security.PermissionGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AppointmentService {
    private static final Set<String> PRIORITIES = Set.of("URGENT", "PRIORITY", "NORMAL", "ELECTIVE");
    private static final Set<String> SOURCES = Set.of("OUTPATIENT", "INPATIENT", "TRANSFER");
    private static final Set<String> ACTIVE = Set.of(
            AppointmentStateMachine.DRAFT, AppointmentStateMachine.PENDING_REVIEW, AppointmentStateMachine.PENDING_SUPPLEMENT,
            AppointmentStateMachine.PENDING_BED, AppointmentStateMachine.BED_RESERVED, AppointmentStateMachine.PENDING_NOTIFY,
            AppointmentStateMachine.NOTIFIED_STATUS, AppointmentStateMachine.PATIENT_CONFIRMED, AppointmentStateMachine.DELAYED,
            AppointmentStateMachine.OVERDUE, AppointmentStateMachine.ADMITTED);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final AdmissionAppointmentMapper appointmentMapper;
    private final AppointmentStatusLogMapper statusLogMapper;
    private final AppointmentPriorityLogMapper priorityLogMapper;
    private final PatientMapper patientMapper;
    private final SysDictMapper dictMapper;
    private final SysUserMapper userMapper;
    private final FieldCrypto crypto;
    private final ConfigService configService;
    private final StatusWriter statusWriter;
    private final BedWorkflow bedWorkflow;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final HospitalClock clock;
    private final ObjectMapper objectMapper;

    public ClinicalModels.DuplicateReport duplicateCheck(ClinicalModels.AppointmentRequest request) {
        PermissionGuard.require(Perms.APPOINTMENT_QUERY);
        return evaluate(request).report();
    }

    @Transactional
    public ClinicalModels.Created create(ClinicalModels.AppointmentRequest request) {
        PermissionGuard.require(Perms.APPOINTMENT_CREATE);
        Prepared prepared = evaluate(request);
        if (prepared.report().blocking() && !Boolean.TRUE.equals(request.acknowledgeDuplicate())) {
            throw new BusinessException(409, "DUPLICATE_APPOINTMENT", "存在未结束预约。系统不会按姓名合并，确认后才会继续。", prepared.report());
        }
        Patient patient = prepared.patient();
        if (patient == null) {
            if (request.patientName() == null || request.patientName().isBlank()) {
                throw new BusinessException(400, "VALIDATION", "请填写患者姓名");
            }
            patient = newPatient(request);
            patientMapper.insert(patient);
        } else {
            touchPatient(patient, request);
            patientMapper.updateById(patient);
        }
        AdmissionAppointment appointment = new AdmissionAppointment();
        appointment.setAppointmentNo(nextNo("BA", "seq.appointment"));
        appointment.setPatientId(patient.getId());
        fillClinical(appointment, request, true);
        appointment.setStatus(AppointmentStateMachine.DRAFT);
        appointment.setReviewRequired(configService.flag("appointment.review.enabled", true) ? 1 : 0);
        appointment.setDuplicateAck(Boolean.TRUE.equals(request.acknowledgeDuplicate()) ? 1 : 0);
        appointment.setCriticalFlag(critical(request) ? 1 : 0);
        appointmentMapper.insert(appointment);
        auditService.operation("appointment", "create", "appointment", appointment.getId(), appointment.getAppointmentNo(), true);
        return new ClinicalModels.Created(toView(appointment, patient, true), prepared.report().hints(), hint(appointment));
    }

    @Transactional
    public ClinicalModels.AppointmentView update(Long id, ClinicalModels.AppointmentRequest request) {
        PermissionGuard.require(Perms.APPOINTMENT_UPDATE);
        AdmissionAppointment appointment = lockReadable(id);
        if (AppointmentStateMachine.terminal(appointment.getStatus())) {
            throw new BusinessException(409, "ILLEGAL_STATE", "已结束的预约不能修改");
        }
        boolean early = isEarly(appointment.getStatus());
        if (!early && request.purposeCode() != null && !request.purposeCode().equals(appointment.getPurposeCode())) {
            throw new BusinessException(409, "ILLEGAL_STATE", "审核通过后不能直接修改住院目的");
        }
        if (request.priority() != null && !request.priority().equals(appointment.getPriority())) {
            throw new BusinessException(400, "PRIORITY_API", "调整优先级请使用优先级接口并填写原因");
        }
        if (!early && request.plannedAdmitDate() != null && !request.plannedAdmitDate().equals(appointment.getPlannedAdmitDate())) {
            throw new BusinessException(400, "RESCHEDULE_API", "预留后的改期请使用改期接口并填写原因");
        }
        Patient patient = patientMapper.lockById(appointment.getPatientId());
        touchPatient(patient, request);
        patientMapper.updateById(patient);
        fillClinical(appointment, request, early);
        appointmentMapper.updateById(appointment);
        auditService.operation("appointment", "update", "appointment", id, appointment.getAppointmentNo(), true);
        return toView(appointment, patient, true);
    }

    @Transactional
    public ClinicalModels.AppointmentView submit(Long id) {
        PermissionGuard.require(Perms.APPOINTMENT_SUBMIT);
        AdmissionAppointment appointment = lockReadable(id);
        if (appointment.getPlannedAdmitDate() == null) {
            throw new BusinessException(400, "VALIDATION", "请先填写计划入院日期");
        }
        boolean review = isEarly(appointment.getStatus()) && appointment.getSubmittedAt() == null
                ? configService.flag("appointment.review.enabled", true)
                : appointment.getReviewRequired() != null && appointment.getReviewRequired() == 1;
        statusWriter.change(appointment, AppointmentStateMachine.SUBMIT, null, review, false);
        appointment.setReviewRequired(review ? 1 : 0);
        appointment.setSubmittedAt(clock.now());
        appointmentMapper.updateById(appointment);
        if (AppointmentStateMachine.PENDING_REVIEW.equals(appointment.getStatus())) {
            notificationService.notifyPermission(Perms.APPOINTMENT_REVIEW, "TODO", "待审核预约",
                    "预约 " + appointment.getAppointmentNo() + " 待临床审核。", "appointment", id, true);
        }
        auditService.operation("appointment", "submit", "appointment", id, appointment.getStatus(), true);
        return toView(appointment, patientMapper.selectById(appointment.getPatientId()), true);
    }

    @Transactional
    public ClinicalModels.AppointmentView review(Long id, String action, String reason) {
        PermissionGuard.require(Perms.APPOINTMENT_REVIEW);
        String mapped = switch (action == null ? "" : action) {
            case "APPROVE" -> AppointmentStateMachine.APPROVE;
            case "REJECT" -> AppointmentStateMachine.REJECT;
            case "SUPPLEMENT" -> AppointmentStateMachine.SUPPLEMENT;
            default -> throw new BusinessException(400, "VALIDATION", "审核动作不合法");
        };
        if (!"APPROVE".equals(action) && (reason == null || reason.isBlank())) {
            throw new BusinessException(400, "REASON_REQUIRED", "请填写原因");
        }
        AdmissionAppointment appointment = lockReadable(id);
        statusWriter.change(appointment, mapped, reason, true, false);
        appointment.setReviewedAt(clock.now());
        appointment.setReviewedBy(AuthContext.require().id());
        if ("REJECT".equals(action)) {
            appointment.setRejectReason(reason);
        }
        if ("SUPPLEMENT".equals(action)) {
            appointment.setSupplementNote(reason);
        }
        appointmentMapper.updateById(appointment);
        notificationService.notifyUser(appointment.getCreatedBy(), "MESSAGE", "预约审核结果",
                "预约 " + appointment.getAppointmentNo() + " 审核结果：" + Labels.status(appointment.getStatus()),
                "appointment", id, false);
        auditService.operation("appointment", "review", "appointment", id, action, true);
        return toView(appointment, patientMapper.selectById(appointment.getPatientId()), true);
    }

    @Transactional
    public ClinicalModels.AppointmentView changePriority(Long id, String priority, String reason) {
        PermissionGuard.require(Perms.APPOINTMENT_PRIORITY);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(400, "REASON_REQUIRED", "调整优先级必须填写原因");
        }
        if (!PRIORITIES.contains(priority)) {
            throw new BusinessException(400, "VALIDATION", "优先级不合法");
        }
        AdmissionAppointment appointment = lockReadable(id);
        if (AppointmentStateMachine.terminal(appointment.getStatus())) {
            throw new BusinessException(409, "ILLEGAL_STATE", "已结束的预约不能调整优先级");
        }
        if (priority.equals(appointment.getPriority())) {
            throw new BusinessException(400, "VALIDATION", "优先级没有变化");
        }
        AppointmentPriorityLog log = new AppointmentPriorityLog();
        log.setAppointmentId(id);
        log.setFromPriority(appointment.getPriority());
        log.setToPriority(priority);
        log.setReason(reason);
        log.setCreatedAt(clock.now());
        log.setOperatorId(AuthContext.require().id());
        log.setOperatorName(AuthContext.require().realName());
        priorityLogMapper.insert(log);
        appointment.setPriority(priority);
        if ("URGENT".equals(priority)) {
            appointment.setCriticalFlag(1);
        }
        appointmentMapper.updateById(appointment);
        auditService.operation("appointment", "priority", "appointment", id, appointment.getPriority() + "->" + priority, true);
        return toView(appointment, patientMapper.selectById(appointment.getPatientId()), true);
    }

    @Transactional
    public ClinicalModels.AppointmentView cancel(Long id, String reason) {
        PermissionGuard.require(Perms.APPOINTMENT_CANCEL);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(400, "REASON_REQUIRED", "请填写撤销原因");
        }
        AdmissionAppointment appointment = lockReadable(id);
        bedWorkflow.detachReservation(id, reason);
        appointment = appointmentMapper.lockById(id);
        statusWriter.change(appointment, AppointmentStateMachine.CANCEL, reason, true, false);
        appointment.setCancelReason(reason);
        appointmentMapper.updateById(appointment);
        auditService.operation("appointment", "cancel", "appointment", id, reason, true);
        return toView(appointment, patientMapper.selectById(appointment.getPatientId()), false);
    }

    @Transactional
    public ClinicalModels.AppointmentView reschedule(Long id, LocalDate date, Integer days, String reason) {
        PermissionGuard.require(Perms.APPOINTMENT_RESCHEDULE);
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(400, "REASON_REQUIRED", "改期必须填写原因");
        }
        AdmissionAppointment appointment = lockReadable(id);
        bedWorkflow.shiftReservation(id, date, date.plusDays(Math.max((days == null ? 1 : days) - 1, 0)));
        appointment = appointmentMapper.lockById(id);
        appointment.setPlannedAdmitDate(date);
        if (days != null) {
            appointment.setPlannedDays(days);
        }
        appointment.setDelayReason(reason);
        if (AppointmentStateMachine.OVERDUE.equals(appointment.getStatus()) && !date.isBefore(clock.today())) {
            AppointmentStatusLog overdue = statusLogMapper.selectOne(Wrappers.<AppointmentStatusLog>lambdaQuery()
                    .eq(AppointmentStatusLog::getAppointmentId, id)
                    .eq(AppointmentStatusLog::getToStatus, AppointmentStateMachine.OVERDUE)
                    .orderByDesc(AppointmentStatusLog::getId)
                    .last("LIMIT 1"));
            String restore = overdue == null ? AppointmentStateMachine.PENDING_BED : overdue.getFromStatus();
            statusWriter.restore(appointment, restore, "RESCHEDULE", reason);
        }
        appointmentMapper.updateById(appointment);
        auditService.operation("appointment", "reschedule", "appointment", id, reason, true);
        return toView(appointmentMapper.selectById(id), patientMapper.selectById(appointment.getPatientId()), false);
    }

    @Transactional
    public void markOverdue(Long id) {
        AdmissionAppointment peek = appointmentMapper.selectById(id);
        if (peek == null || peek.getPlannedAdmitDate() == null || !peek.getPlannedAdmitDate().isBefore(clock.today())) {
            return;
        }
        patientMapper.lockById(peek.getPatientId());
        AdmissionAppointment appointment = appointmentMapper.lockById(id);
        try {
            statusWriter.change(appointment, AppointmentStateMachine.MARK_OVERDUE, "计划入院日已过", true, false);
        } catch (BusinessException ex) {
            return;
        }
        notificationService.notifyUser(appointment.getCreatedBy(), "ALERT", "超期未入院",
                "预约 " + appointment.getAppointmentNo() + " 已超期。系统不会自动取消住院资格。", "appointment", id, true);
        notificationService.notifyPermission(Perms.CONTACT_WORKLIST, "TODO", "超期未入院",
                "预约 " + appointment.getAppointmentNo() + " 超期未入院，请人工处理。", "appointment", id, true);
    }

    public ClinicalModels.AppointmentView detail(Long id) {
        AdmissionAppointment appointment = readable(id);
        return toView(appointment, patientMapper.selectById(appointment.getPatientId()), true);
    }

    public ClinicalModels.AppointmentPage page(long page, long size, String status, String priority, String category,
                                              LocalDate from, LocalDate to, String keyword) {
        AuthUser me = AuthContext.require();
        if (!me.has(Perms.APPOINTMENT_QUERY) && !me.has(Perms.APPOINTMENT_QUERY_ALL)) {
            throw new BusinessException(403, "FORBIDDEN", "没有权限");
        }
        long current = Math.max(page, 1);
        long limit = Math.min(Math.max(size, 1), 200);
        var query = Wrappers.<AdmissionAppointment>lambdaQuery().orderByAsc(AdmissionAppointment::getPlannedAdmitDate)
                .orderByAsc(AdmissionAppointment::getId);
        if (!me.has(Perms.APPOINTMENT_QUERY_ALL)) {
            query.and(q -> q.eq(AdmissionAppointment::getCreatedBy, me.id()).or().eq(AdmissionAppointment::getOutpatientDoctorId, me.id()));
        }
        if (status != null && !status.isBlank()) {
            query.eq(AdmissionAppointment::getStatus, status);
        }
        if (priority != null && !priority.isBlank()) {
            query.eq(AdmissionAppointment::getPriority, priority);
        }
        if (category != null && !category.isBlank()) {
            query.eq(AdmissionAppointment::getPurposeCategory, category);
        }
        if (from != null) {
            query.ge(AdmissionAppointment::getPlannedAdmitDate, from);
        }
        if (to != null) {
            query.le(AdmissionAppointment::getPlannedAdmitDate, to);
        }
        if (keyword != null && !keyword.isBlank()) {
            List<Long> patientIds = patientMapper.selectList(Wrappers.<Patient>lambdaQuery()
                    .and(q -> q.like(Patient::getName, keyword).or().like(Patient::getPatientNo, keyword))).stream().map(Patient::getId).toList();
            query.and(q -> {
                q.like(AdmissionAppointment::getAppointmentNo, keyword);
                if (!patientIds.isEmpty()) {
                    q.or().in(AdmissionAppointment::getPatientId, patientIds);
                }
            });
        }
        Page<AdmissionAppointment> result = appointmentMapper.selectPage(new Page<>(current, limit), query);
        Map<Long, Patient> patients = loadPatients(result.getRecords());
        List<ClinicalModels.AppointmentView> views = result.getRecords().stream()
                .map(item -> toView(item, patients.get(item.getPatientId()), false)).toList();
        return new ClinicalModels.AppointmentPage(result.getTotal(), current, limit, false,
                "列表默认按计划入院日排列。优先级只供查看，系统不自动决定收治顺序。", views);
    }

    public List<AppointmentStatusLog> statusLogs(Long id) {
        readable(id);
        return statusLogMapper.selectList(Wrappers.<AppointmentStatusLog>lambdaQuery()
                .eq(AppointmentStatusLog::getAppointmentId, id).orderByAsc(AppointmentStatusLog::getId));
    }

    public List<AppointmentPriorityLog> priorityLogs(Long id) {
        readable(id);
        return priorityLogMapper.selectList(Wrappers.<AppointmentPriorityLog>lambdaQuery()
                .eq(AppointmentPriorityLog::getAppointmentId, id).orderByAsc(AppointmentPriorityLog::getId));
    }

    private Prepared evaluate(ClinicalModels.AppointmentRequest request) {
        boolean idEnabled = configService.flag("patient.idCard.enabled", false);
        String idCard = FieldCrypto.idCard(request.idCard());
        if (idCard != null && !idEnabled) {
            throw new BusinessException(400, "ID_CARD_DISABLED", "未开启身份证采集");
        }
        String phone = FieldCrypto.digits(request.phone());
        List<ClinicalModels.Hint> hints = new ArrayList<>();
        Patient resolved = null;
        if (request.patientId() != null) {
            resolved = patientMapper.selectById(request.patientId());
            if (resolved == null) {
                throw new BusinessException(404, "NOT_FOUND", "患者不存在");
            }
        }
        if (idCard != null) {
            List<Patient> matches = patientMapper.findByIdCardHash(crypto.hash(idCard));
            if (resolved == null && !matches.isEmpty()) {
                resolved = matches.get(0);
                hints.add(new ClinicalModels.Hint("ID_CARD", "已按身份证匹配到既有患者，不会按姓名合并", List.of(resolved.getId()), List.of()));
            } else if (resolved != null) {
                Long id = resolved.getId();
                if (matches.stream().anyMatch(item -> !item.getId().equals(id))) {
                    throw new BusinessException(409, "ID_CARD_CONFLICT", "身份证已属于其他患者，系统不会合并");
                }
            }
        }
        if (phone != null) {
            Long resolvedId = resolved == null ? null : resolved.getId();
            List<Long> others = patientMapper.findByPhoneHash(crypto.hash(phone)).stream()
                    .map(Patient::getId).filter(item -> !item.equals(resolvedId)).toList();
            if (!others.isEmpty()) {
                hints.add(new ClinicalModels.Hint("PHONE", "存在相同电话的其他患者，系统不会因此合并", others, List.of()));
            }
        }
        if (request.patientName() != null && !request.patientName().isBlank()) {
            var nameQuery = Wrappers.<Patient>lambdaQuery().eq(Patient::getName, request.patientName().trim());
            if (resolved != null) {
                nameQuery.ne(Patient::getId, resolved.getId());
            }
            if (patientMapper.selectCount(nameQuery) > 0) {
                hints.add(new ClinicalModels.Hint("NAME_ONLY", "存在同名患者，系统不会按姓名合并", List.of(), List.of()));
            }
        }
        boolean blocking = false;
        if (resolved != null) {
            List<AdmissionAppointment> active = appointmentMapper.selectList(Wrappers.<AdmissionAppointment>lambdaQuery()
                    .eq(AdmissionAppointment::getPatientId, resolved.getId())
                    .in(AdmissionAppointment::getStatus, ACTIVE));
            if (!active.isEmpty()) {
                blocking = true;
                boolean all = AuthContext.require().has(Perms.APPOINTMENT_QUERY_ALL);
                hints.add(new ClinicalModels.Hint("ACTIVE_APPOINTMENT", "该患者已有未结束预约",
                        List.of(resolved.getId()), all ? active.stream().map(AdmissionAppointment::getAppointmentNo).toList() : List.of()));
            }
        }
        Long suggested = resolved == null ? null : resolved.getId();
        return new Prepared(resolved, new ClinicalModels.DuplicateReport(suggested, blocking, hints));
    }

    private Patient newPatient(ClinicalModels.AppointmentRequest request) {
        Patient patient = new Patient();
        patient.setPatientNo(nextNo("P", "seq.patient"));
        patient.setName(request.patientName().trim());
        patient.setGender(blank(request.gender()));
        patient.setBirthDate(request.birthDate());
        applySecrets(patient, request);
        patient.setCreatedAt(clock.now());
        return patient;
    }

    private void touchPatient(Patient patient, ClinicalModels.AppointmentRequest request) {
        if (request.patientName() != null && !request.patientName().isBlank()) {
            patient.setName(request.patientName().trim());
        }
        if (request.gender() != null) {
            patient.setGender(request.gender());
        }
        if (request.birthDate() != null) {
            patient.setBirthDate(request.birthDate());
        }
        applySecrets(patient, request);
    }

    private void applySecrets(Patient patient, ClinicalModels.AppointmentRequest request) {
        String phone = FieldCrypto.digits(request.phone());
        if (phone != null) {
            patient.setPhoneEnc(crypto.encrypt(phone));
            patient.setPhoneHash(crypto.hash(phone));
        }
        String idCard = FieldCrypto.idCard(request.idCard());
        if (idCard != null) {
            patient.setIdCardEnc(crypto.encrypt(idCard));
            patient.setIdCardHash(crypto.hash(idCard));
        }
        if (request.address() != null && !request.address().isBlank()) {
            patient.setAddressEnc(crypto.encrypt(request.address().trim()));
        }
    }

    private void fillClinical(AdmissionAppointment appointment, ClinicalModels.AppointmentRequest request, boolean early) {
        if (early && request.purposeCode() != null) {
            SysDict dict = dictMapper.selectOne(Wrappers.<SysDict>lambdaQuery()
                    .eq(SysDict::getDictType, "admission_purpose")
                    .eq(SysDict::getDictCode, request.purposeCode())
                    .eq(SysDict::getEnabled, 1));
            if (dict == null) {
                throw new BusinessException(400, "VALIDATION", "住院目的不在字典中");
            }
            appointment.setPurposeCode(dict.getDictCode());
            appointment.setPurposeCategory(categoryOf(dict));
        }
        if (appointment.getPurposeCode() == null) {
            throw new BusinessException(400, "VALIDATION", "请选择住院目的");
        }
        if (early && request.priority() != null) {
            if (!PRIORITIES.contains(request.priority())) {
                throw new BusinessException(400, "VALIDATION", "优先级不合法");
            }
            appointment.setPriority(request.priority());
        }
        if (appointment.getPriority() == null) {
            appointment.setPriority("NORMAL");
        }
        if (request.critical() != null) {
            appointment.setCriticalFlag(request.critical() || "URGENT".equals(appointment.getPriority()) ? 1 : appointment.getCriticalFlag());
        }
        if (request.source() != null) {
            if (!SOURCES.contains(request.source())) {
                throw new BusinessException(400, "VALIDATION", "来源不合法");
            }
            appointment.setSource(request.source());
        } else if (appointment.getSource() == null) {
            appointment.setSource("OUTPATIENT");
        }
        if (request.outpatientDoctorId() != null) {
            appointment.setOutpatientDoctorId(request.outpatientDoctorId());
        } else if (appointment.getOutpatientDoctorId() == null && AuthContext.get() != null) {
            appointment.setOutpatientDoctorId(AuthContext.get().id());
        }
        if (request.inpatientDoctorId() != null) {
            appointment.setInpatientDoctorId(request.inpatientDoctorId());
        }
        if (request.medicalGroupId() != null) {
            appointment.setMedicalGroupId(request.medicalGroupId());
        }
        if (request.plannedAdmitDate() != null && early) {
            appointment.setPlannedAdmitDate(request.plannedAdmitDate());
        }
        if (request.plannedDays() != null) {
            if (request.plannedDays() < 1 || request.plannedDays() > 60) {
                throw new BusinessException(400, "VALIDATION", "预计住院天数须在 1 到 60 之间");
            }
            appointment.setPlannedDays(request.plannedDays());
        }
        if (request.diagnosis() != null) {
            appointment.setDiagnosisEnc(crypto.encrypt(request.diagnosis()));
        }
        if (request.summary() != null) {
            appointment.setSummaryEnc(crypto.encrypt(request.summary()));
        }
        if (request.wardPreferenceId() != null) {
            appointment.setWardPreferenceId(request.wardPreferenceId());
        }
        String phone = FieldCrypto.digits(request.phone());
        if (phone != null) {
            appointment.setContactPhoneEnc(crypto.encrypt(phone));
            appointment.setContactPhoneHash(crypto.hash(phone));
        }
    }

    private ClinicalModels.AppointmentView toView(AdmissionAppointment appointment, Patient patient, boolean sensitiveAudit) {
        AuthUser me = AuthContext.require();
        boolean clinical = me.has(Perms.PATIENT_CLINICAL_READ);
        boolean sensitive = me.has(Perms.PATIENT_SENSITIVE_VIEW);
        boolean own = me.id().equals(appointment.getCreatedBy());
        boolean fullPhone = sensitive || own || me.has(Perms.CONTACT_RECORD);
        String phonePlain = decrypt(patient == null ? null : patient.getPhoneEnc());
        String idPlain = null;
        if (configService.flag("patient.idCard.enabled", false)) {
            idPlain = decrypt(patient == null ? null : patient.getIdCardEnc());
        }
        if (sensitiveAudit && sensitive && (phonePlain != null || idPlain != null)) {
            auditService.operation("patient", "view-sensitive", "patient", appointment.getPatientId(), "查看敏感字段", true);
        }
        String phone = phonePlain == null ? null : (fullPhone ? phonePlain : (clinical ? Masking.phone(phonePlain) : null));
        String idCard = !sensitive || idPlain == null ? null : idPlain;
        String name = patient == null ? "" : (clinical ? patient.getName() : Masking.name(patient.getName()));
        Integer age = patient == null || patient.getBirthDate() == null ? null : Period.between(patient.getBirthDate(), clock.today()).getYears();
        Map<Long, String> users = userNames(java.util.Arrays.asList(appointment.getOutpatientDoctorId(), appointment.getInpatientDoctorId()));
        return new ClinicalModels.AppointmentView(appointment.getId(), appointment.getAppointmentNo(), appointment.getPatientId(),
                patient == null ? null : patient.getPatientNo(), name, patient == null ? null : patient.getGender(),
                patient == null ? null : patient.getBirthDate(), age, phone, sensitive ? idCard : null,
                appointment.getPurposeCode(), purposeLabel(appointment.getPurposeCode()), appointment.getPurposeCategory(),
                appointment.getPriority(), appointment.getCriticalFlag() != null && appointment.getCriticalFlag() == 1,
                hint(appointment), appointment.getStatus(), Labels.status(appointment.getStatus()), appointment.getSource(),
                appointment.getOutpatientDoctorId(), users.get(appointment.getOutpatientDoctorId()),
                appointment.getInpatientDoctorId(), users.get(appointment.getInpatientDoctorId()),
                appointment.getMedicalGroupId(), appointment.getPlannedAdmitDate(), appointment.getPlannedDays(),
                clinical ? decrypt(appointment.getDiagnosisEnc()) : null, clinical ? decrypt(appointment.getSummaryEnc()) : null,
                appointment.getSupplementNote(), appointment.getRejectReason(), appointment.getCancelReason(),
                appointment.getDelayReason(), appointment.getWardPreferenceId(), appointment.getCreatedAt());
    }

    private Map<Long, Patient> loadPatients(List<AdmissionAppointment> rows) {
        List<Long> ids = rows.stream().map(AdmissionAppointment::getPatientId).filter(Objects::nonNull).distinct().toList();
        Map<Long, Patient> map = new HashMap<>();
        if (!ids.isEmpty()) {
            patientMapper.selectBatchIds(ids).forEach(item -> map.put(item.getId(), item));
        }
        return map;
    }

    private Map<Long, String> userNames(List<Long> ids) {
        Map<Long, String> map = new HashMap<>();
        List<Long> present = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (!present.isEmpty()) {
            for (SysUser user : userMapper.selectBatchIds(present)) {
                map.put(user.getId(), user.getRealName());
            }
        }
        return map;
    }

    private String purposeLabel(String code) {
        if (code == null) {
            return "";
        }
        SysDict dict = dictMapper.selectOne(Wrappers.<SysDict>lambdaQuery()
                .eq(SysDict::getDictType, "admission_purpose").eq(SysDict::getDictCode, code));
        return dict == null ? code : dict.getDictLabel();
    }

    private String categoryOf(SysDict dict) {
        if (dict.getExtraJson() == null) {
            return "普通心内科";
        }
        try {
            JsonNode node = objectMapper.readTree(dict.getExtraJson());
            return node.path("category").asText("普通心内科");
        } catch (Exception ex) {
            return "普通心内科";
        }
    }

    private String hint(AdmissionAppointment appointment) {
        boolean urgent = "URGENT".equals(appointment.getPriority())
                || (appointment.getCriticalFlag() != null && appointment.getCriticalFlag() == 1);
        return urgent ? Perms.EMERGENCY_HINT : null;
    }

    private boolean critical(ClinicalModels.AppointmentRequest request) {
        return Boolean.TRUE.equals(request.critical()) || "URGENT".equals(request.priority());
    }

    private boolean isEarly(String status) {
        return AppointmentStateMachine.DRAFT.equals(status)
                || AppointmentStateMachine.PENDING_SUPPLEMENT.equals(status)
                || AppointmentStateMachine.PENDING_REVIEW.equals(status);
    }

    private AdmissionAppointment readable(Long id) {
        AdmissionAppointment appointment = appointmentMapper.selectById(id);
        if (appointment == null) {
            throw new BusinessException(404, "NOT_FOUND", "预约不存在");
        }
        assertAccess(appointment);
        return appointment;
    }

    private AdmissionAppointment lockReadable(Long id) {
        AdmissionAppointment peek = readable(id);
        patientMapper.lockById(peek.getPatientId());
        return appointmentMapper.lockById(id);
    }

    private void assertAccess(AdmissionAppointment appointment) {
        AuthUser me = AuthContext.require();
        if (me.has(Perms.APPOINTMENT_QUERY_ALL)) {
            return;
        }
        if (me.has(Perms.APPOINTMENT_QUERY) && (me.id().equals(appointment.getCreatedBy()) || me.id().equals(appointment.getOutpatientDoctorId()))) {
            return;
        }
        throw new BusinessException(403, "FORBIDDEN", "不能查看该预约");
    }

    private String nextNo(String prefix, String seqKey) {
        long seq = configService.nextNumber(seqKey);
        return prefix + clock.today().format(DAY) + String.format("%06d", seq % 1_000_000);
    }

    private String decrypt(String value) {
        return value == null ? null : crypto.decrypt(value);
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Prepared(Patient patient, ClinicalModels.DuplicateReport report) {
    }
}
