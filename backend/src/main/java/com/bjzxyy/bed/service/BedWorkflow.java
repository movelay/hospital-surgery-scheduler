package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.AfterCommit;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.AppointmentStateMachine;
import com.bjzxyy.bed.domain.Bed;
import com.bjzxyy.bed.domain.BedOccupancy;
import com.bjzxyy.bed.domain.BedReservation;
import com.bjzxyy.bed.domain.BedStatusLog;
import com.bjzxyy.bed.domain.DischargePlan;
import com.bjzxyy.bed.domain.InpatientRecord;
import com.bjzxyy.bed.domain.Labels;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.domain.Room;
import com.bjzxyy.bed.domain.Ward;
import com.bjzxyy.bed.dto.BedModels;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.BedMapper;
import com.bjzxyy.bed.mapper.BedOccupancyMapper;
import com.bjzxyy.bed.mapper.BedReservationMapper;
import com.bjzxyy.bed.mapper.BedStatusLogMapper;
import com.bjzxyy.bed.mapper.DischargePlanMapper;
import com.bjzxyy.bed.mapper.InpatientRecordMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.mapper.RoomMapper;
import com.bjzxyy.bed.mapper.WardMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import com.bjzxyy.bed.security.PermissionGuard;
import com.bjzxyy.bed.websocket.BedBoardHub;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BedWorkflow {
    private final BedMapper bedMapper;
    private final RoomMapper roomMapper;
    private final WardMapper wardMapper;
    private final PatientMapper patientMapper;
    private final AdmissionAppointmentMapper appointmentMapper;
    private final BedReservationMapper reservationMapper;
    private final BedOccupancyMapper occupancyMapper;
    private final BedStatusLogMapper bedStatusLogMapper;
    private final InpatientRecordMapper inpatientMapper;
    private final DischargePlanMapper dischargePlanMapper;
    private final StatusWriter statusWriter;
    private final ConfigService configService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final HospitalClock clock;
    private final JdbcTemplate jdbc;
    private final BedBoardHub bedBoardHub;

    public BedModels.BoardSnapshot staffBoard(Long wardId) {
        PermissionGuard.require(Perms.BED_VIEW);
        boolean clinical = AuthContext.require().has(Perms.PATIENT_CLINICAL_READ);
        return snapshot(wardId, clinical);
    }

    public BedModels.BoardSnapshot publicBoard(Long wardId) {
        PermissionGuard.require(Perms.BED_BOARD_PUBLIC);
        BedModels.BoardSnapshot full = snapshot(wardId, false);
        List<BedModels.PublicBedCard> cards = full.cards().stream().map(card -> new BedModels.PublicBedCard(
                card.id(), card.wardId(), card.wardName(), card.roomName(), card.bedNo(),
                card.baseStatus(), card.displayStatus(), card.expectedDischarge(), card.expectedDate(),
                card.reservationStart() != null)).toList();
        return new BedModels.BoardSnapshot(full.version(), true, Perms.HIS_MANUAL_HINT, List.of(), cards);
    }

    public long version() {
        return configService.number("bed.board.version", 0);
    }

    @Transactional
    public void reserve(Long appointmentId, Long bedId, LocalDate start, LocalDate end) {
        PermissionGuard.require(Perms.BED_ASSIGN);
        validateRange(start, end);
        AdmissionAppointment peek = requireAppointment(appointmentId);
        lockPatient(peek.getPatientId());
        Bed bed = lockBed(bedId);
        AdmissionAppointment appointment = lockAppointment(appointmentId);
        Patient patient = patientMapper.selectById(appointment.getPatientId());
        assertBedUsable(bed);
        if ("DISABLED".equals(bed.getStatus()) || "CLEANING".equals(bed.getStatus())) {
            throw new BusinessException(409, "BED_UNAVAILABLE", "停用或待清洁床位不能预留");
        }
        assertStayAllows(bed.getId(), start, "该床仍有在院患者，且预计出院日不早于预留开始日");
        assertPatientAllows(patient.getId(), bed.getId(), start);
        if (activeReservation(patient.getId()) != null) {
            throw new BusinessException(409, "PATIENT_CONFLICT", "该患者已有未结束的床位预留");
        }
        BedReservation reservation = new BedReservation();
        reservation.setBedId(bedId);
        reservation.setAppointmentId(appointmentId);
        reservation.setPatientId(patient.getId());
        reservation.setStartDate(start);
        reservation.setEndDate(end);
        reservation.setStatus("ACTIVE");
        reservation.setOverdueReminded(0);
        reservation.setCreatedAt(clock.now());
        reservationMapper.insert(reservation);
        insertDays(bedId, reservation.getId(), start, end);
        boolean review = configService.flag("appointment.review.enabled", true);
        boolean confirm = configService.flag("admission.requireConfirm", false);
        statusWriter.change(appointment, AppointmentStateMachine.RESERVE, null, review, confirm);
        if (configService.flag("appointment.autoPendingNotify", true)) {
            statusWriter.change(appointment, AppointmentStateMachine.TO_NOTIFY, null, review, confirm);
            notificationService.notifyPermission(Perms.CONTACT_WORKLIST, "TODO", "待电话通知",
                    "预约 " + appointment.getAppointmentNo() + " 已预留床位，待电话联系。系统不自动决定收治顺序。",
                    "appointment", appointmentId, true);
        }
        if ("OCCUPIED".equals(bed.getStatus())) {
            apply(bed, "OCCUPIED", bed.getExpectedDischarge(), bed.getCurrentPatientId(), bed.getCurrentOccupancyId(),
                    reservation.getId(), "后续预留", "reservation", reservation.getId());
        } else {
            apply(bed, "RESERVED", 0, null, null, reservation.getId(), "预留床位", "reservation", reservation.getId());
        }
        auditService.operation("bed", "reserve", "bed", bedId, "预约 " + appointment.getAppointmentNo(), true);
    }

    @Transactional
    public void release(Long reservationId, String reason) {
        PermissionGuard.require(Perms.BED_RELEASE);
        requireReason(reason);
        BedReservation peek = reservationMapper.selectById(reservationId);
        if (peek == null) {
            throw new BusinessException(404, "NOT_FOUND", "预留不存在");
        }
        lockPatient(peek.getPatientId());
        Bed bed = lockBed(peek.getBedId());
        BedReservation reservation = reservationMapper.lockById(reservationId);
        if (reservation == null || !"ACTIVE".equals(reservation.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "预留已结束");
        }
        AdmissionAppointment appointment = lockAppointment(reservation.getAppointmentId());
        clearDays(reservation.getId());
        reservation.setStatus("RELEASED");
        reservation.setReleaseReason(reason);
        reservation.setReleasedAt(clock.now());
        reservationMapper.updateById(reservation);
        if (!AppointmentStateMachine.ADMITTED.equals(appointment.getStatus())
                && !AppointmentStateMachine.terminal(appointment.getStatus())) {
            statusWriter.change(appointment, AppointmentStateMachine.RELEASE_BED, reason,
                    configService.flag("appointment.review.enabled", true),
                    configService.flag("admission.requireConfirm", false));
        }
        refreshVacant(bed, "解除预留");
        auditService.operation("bed", "release", "reservation", reservationId, reason, true);
    }

    @Transactional
    public void detachReservation(Long appointmentId, String reason) {
        BedReservation reservation = reservationMapper.selectOne(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getAppointmentId, appointmentId)
                .eq(BedReservation::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (reservation == null) {
            return;
        }
        lockPatient(reservation.getPatientId());
        Bed bed = lockBed(reservation.getBedId());
        BedReservation locked = reservationMapper.lockById(reservation.getId());
        if (locked == null || !"ACTIVE".equals(locked.getStatus())) {
            return;
        }
        clearDays(locked.getId());
        locked.setStatus("RELEASED");
        locked.setReleaseReason(reason);
        locked.setReleasedAt(clock.now());
        reservationMapper.updateById(locked);
        refreshVacant(bed, reason);
    }

    @Transactional
    public void admit(Long appointmentId, Long bedId) {
        PermissionGuard.require(Perms.BED_ASSIGN);
        AdmissionAppointment peek = requireAppointment(appointmentId);
        lockPatient(peek.getPatientId());
        Bed bed = lockBed(bedId);
        AdmissionAppointment appointment = lockAppointment(appointmentId);
        boolean confirm = configService.flag("admission.requireConfirm", false);
        statusWriter.change(appointment, AppointmentStateMachine.ADMIT, null,
                configService.flag("appointment.review.enabled", true), confirm);
        assertBedUsable(bed);
        if ("DISABLED".equals(bed.getStatus()) || "CLEANING".equals(bed.getStatus())) {
            throw new BusinessException(409, "BED_UNAVAILABLE", "停用或待清洁床位不能收治");
        }
        if (occupancyMapper.lockActiveByBed(bedId) != null) {
            throw new BusinessException(409, "DOUBLE_OCCUPANCY", "该床位已有在院患者");
        }
        if (occupancyMapper.lockActiveByPatient(appointment.getPatientId()) != null) {
            throw new BusinessException(409, "PATIENT_CONFLICT", "该患者已在其他床位");
        }
        Integer others = jdbc.queryForObject("""
                SELECT COUNT(*) FROM bed_reservation_day d
                JOIN bed_reservation r ON r.id = d.reservation_id
                WHERE d.bed_id = ? AND d.reserve_date = ? AND r.status = 'ACTIVE' AND r.deleted = 0 AND r.patient_id <> ?
                """, Integer.class, bedId, clock.today(), appointment.getPatientId());
        if (others != null && others > 0) {
            throw new BusinessException(409, "BED_CONFLICT", "该床位当日已预留给其他患者");
        }
        BedReservation own = activeReservation(appointment.getPatientId());
        if (own != null && !own.getBedId().equals(bedId)) {
            throw new BusinessException(409, "PATIENT_CONFLICT", "患者的预留在其他床位，请先解除");
        }
        if (own != null) {
            clearDays(own.getId());
            own.setStatus("CONVERTED");
            reservationMapper.updateById(own);
        }
        BedOccupancy occupancy = new BedOccupancy();
        occupancy.setBedId(bedId);
        occupancy.setPatientId(appointment.getPatientId());
        occupancy.setAppointmentId(appointmentId);
        occupancy.setStartAt(clock.now());
        occupancy.setStatus("ACTIVE");
        occupancy.setCreatedAt(clock.now());
        try {
            occupancyMapper.insert(occupancy);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "DOUBLE_OCCUPANCY", "床位或患者已有在院记录");
        }
        InpatientRecord stay = new InpatientRecord();
        stay.setPatientId(appointment.getPatientId());
        stay.setAppointmentId(appointmentId);
        stay.setOccupancyId(occupancy.getId());
        stay.setBedId(bedId);
        stay.setWardId(bed.getWardId());
        stay.setAdmitAt(clock.now());
        stay.setAttendingDoctorId(appointment.getInpatientDoctorId());
        stay.setMedicalGroupId(appointment.getMedicalGroupId());
        stay.setStatus("IN_HOSPITAL");
        stay.setDiagnosisEnc(appointment.getDiagnosisEnc());
        stay.setNurseId(AuthContext.require().id());
        inpatientMapper.insert(stay);
        apply(bed, "OCCUPIED", 0, appointment.getPatientId(), occupancy.getId(), null, "办理入院", "occupancy", occupancy.getId());
        auditService.operation("bed", "admit", "appointment", appointmentId, "入院", true);
    }

    @Transactional
    public void transfer(Long inpatientId, Long toBedId, String reason) {
        PermissionGuard.require(Perms.BED_TRANSFER);
        requireReason(reason);
        InpatientRecord peek = requireStay(inpatientId);
        lockPatient(peek.getPatientId());
        lockBeds(peek.getBedId(), toBedId);
        InpatientRecord stay = inpatientMapper.selectById(inpatientId);
        if (stay == null || !"IN_HOSPITAL".equals(stay.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "患者不在院");
        }
        if (stay.getBedId().equals(toBedId)) {
            throw new BusinessException(400, "VALIDATION", "目标床位与当前床位相同");
        }
        Bed from = bedMapper.lockById(stay.getBedId());
        Bed to = bedMapper.lockById(toBedId);
        assertBedUsable(to);
        if ("DISABLED".equals(to.getStatus()) || "CLEANING".equals(to.getStatus())) {
            throw new BusinessException(409, "BED_UNAVAILABLE", "目标床位不可用");
        }
        if (occupancyMapper.lockActiveByBed(toBedId) != null) {
            throw new BusinessException(409, "DOUBLE_OCCUPANCY", "目标床位已有在院患者");
        }
        Integer others = jdbc.queryForObject("""
                SELECT COUNT(*) FROM bed_reservation_day d
                JOIN bed_reservation r ON r.id = d.reservation_id
                WHERE d.bed_id = ? AND d.reserve_date = ? AND r.status = 'ACTIVE' AND r.deleted = 0 AND r.patient_id <> ?
                """, Integer.class, toBedId, clock.today(), stay.getPatientId());
        if (others != null && others > 0) {
            throw new BusinessException(409, "BED_CONFLICT", "目标床位当日已预留给其他患者");
        }
        BedOccupancy current = occupancyMapper.lockActiveByPatient(stay.getPatientId());
        if (current == null || !current.getBedId().equals(from.getId())) {
            throw new BusinessException(409, "BED_CONFLICT", "未找到当前在院记录");
        }
        endOccupancy(current);
        apply(from, "CLEANING", 0, null, null, null, "调出：" + reason, "transfer", stay.getId());
        BedReservation own = reservationMapper.selectOne(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getBedId, toBedId)
                .eq(BedReservation::getPatientId, stay.getPatientId())
                .eq(BedReservation::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (own != null) {
            clearDays(own.getId());
            own.setStatus("CONVERTED");
            reservationMapper.updateById(own);
        }
        BedOccupancy next = new BedOccupancy();
        next.setBedId(toBedId);
        next.setPatientId(stay.getPatientId());
        next.setAppointmentId(stay.getAppointmentId());
        next.setStartAt(clock.now());
        next.setStatus("ACTIVE");
        next.setCreatedAt(clock.now());
        try {
            occupancyMapper.insert(next);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "DOUBLE_OCCUPANCY", "调床冲突");
        }
        stay.setBedId(toBedId);
        stay.setWardId(to.getWardId());
        stay.setOccupancyId(next.getId());
        inpatientMapper.updateById(stay);
        apply(to, "OCCUPIED", 0, stay.getPatientId(), next.getId(), null, "调入：" + reason, "transfer", stay.getId());
        auditService.operation("bed", "transfer", "inpatient", inpatientId, reason, true);
    }

    @Transactional
    public void discharge(Long inpatientId, String reason) {
        PermissionGuard.require(Perms.BED_DISCHARGE);
        InpatientRecord peek = requireStay(inpatientId);
        lockPatient(peek.getPatientId());
        Bed bed = lockBed(peek.getBedId());
        InpatientRecord stay = inpatientMapper.selectById(inpatientId);
        if (stay == null || !"IN_HOSPITAL".equals(stay.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "患者不在院");
        }
        BedOccupancy occupancy = occupancyMapper.lockActiveByPatient(stay.getPatientId());
        if (occupancy != null) {
            endOccupancy(occupancy);
        }
        stay.setStatus("DISCHARGED");
        stay.setDischargeAt(clock.now());
        inpatientMapper.updateById(stay);
        dischargePlanMapper.update(null, Wrappers.<DischargePlan>lambdaUpdate()
                .eq(DischargePlan::getInpatientRecordId, stay.getId())
                .in(DischargePlan::getStatus, List.of("PLANNED", "CHANGED"))
                .set(DischargePlan::getStatus, "COMPLETED"));
        apply(bed, "CLEANING", 0, null, null, bed.getCurrentReservationId(), "出院：" + blank(reason), "discharge", stay.getId());
        notificationService.notifyPermission(Perms.BED_ASSIGN, "MESSAGE", "床位待清洁",
                "床位 " + bed.getCode() + " 已出院，进入待清洁。后续预留不会自动取消。", "bed", bed.getId(), false);
        auditService.operation("bed", "discharge", "inpatient", inpatientId, blank(reason), true);
    }

    @Transactional
    public void clean(Long bedId) {
        PermissionGuard.require(Perms.BED_CLEAN);
        Bed bed = lockBed(bedId);
        if (!"CLEANING".equals(bed.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "床位不是待清洁状态");
        }
        if (occupancyMapper.lockActiveByBed(bedId) != null) {
            throw new BusinessException(409, "BED_CONFLICT", "床位仍有在院患者");
        }
        bed.setStatus("FREE");
        refreshVacant(bed, "清洁完成");
        auditService.operation("bed", "clean", "bed", bedId, "清洁完成", true);
    }

    @Transactional
    public void disable(Long bedId, String reason) {
        PermissionGuard.require(Perms.BED_DISABLE);
        requireReason(reason);
        Bed bed = lockBed(bedId);
        if (!"FREE".equals(bed.getStatus()) || occupancyMapper.lockActiveByBed(bedId) != null || activeReservationOnBed(bedId) != null) {
            throw new BusinessException(409, "BED_UNAVAILABLE", "只有空闲且无预留的床位可以停用");
        }
        apply(bed, "DISABLED", 0, null, null, null, reason, "disable", bedId);
    }

    @Transactional
    public void enable(Long bedId, String reason) {
        PermissionGuard.require(Perms.BED_DISABLE);
        requireReason(reason);
        Bed bed = lockBed(bedId);
        if (!"DISABLED".equals(bed.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "床位不是停用状态");
        }
        bed.setStatus("FREE");
        refreshVacant(bed, reason);
    }

    @Transactional
    public void expectedDischarge(Long inpatientId, LocalDate expectedDate, String note) {
        PermissionGuard.require(Perms.BED_DISCHARGE);
        InpatientRecord peek = requireStay(inpatientId);
        lockPatient(peek.getPatientId());
        Bed bed = lockBed(peek.getBedId());
        InpatientRecord stay = inpatientMapper.selectById(inpatientId);
        if (stay == null || !"IN_HOSPITAL".equals(stay.getStatus())) {
            throw new BusinessException(409, "BED_CONFLICT", "患者不在院");
        }
        DischargePlan current = dischargePlanMapper.selectOne(Wrappers.<DischargePlan>lambdaQuery()
                .eq(DischargePlan::getInpatientRecordId, stay.getId())
                .in(DischargePlan::getStatus, List.of("PLANNED", "CHANGED"))
                .orderByDesc(DischargePlan::getId)
                .last("LIMIT 1"));
        LocalDate previous = current == null ? null : current.getExpectedDate();
        if (current == null) {
            current = new DischargePlan();
            current.setInpatientRecordId(stay.getId());
            current.setBedId(bed.getId());
            current.setPatientId(stay.getPatientId());
            current.setStatus("PLANNED");
            current.setCreatedAt(clock.now());
        } else {
            current.setStatus("CHANGED");
            current.setPreviousDate(previous);
        }
        current.setExpectedDate(expectedDate);
        current.setNote(note);
        if (current.getId() == null) {
            dischargePlanMapper.insert(current);
        } else {
            dischargePlanMapper.updateById(current);
        }
        apply(bed, "OCCUPIED", 1, stay.getPatientId(), stay.getOccupancyId(), bed.getCurrentReservationId(),
                "预计出院 " + expectedDate, "discharge_plan", current.getId());
        List<Long> users = jdbc.queryForList("""
                SELECT DISTINCT r.created_by FROM bed_reservation r
                WHERE r.bed_id = ? AND r.status = 'ACTIVE' AND r.deleted = 0 AND r.start_date <= ?
                """, Long.class, bed.getId(), expectedDate);
        for (Long userId : users) {
            notificationService.notifyUser(userId, "ALERT", "预计出院变更",
                    "床位 " + bed.getCode() + " 的预计出院日变为 " + expectedDate + "。后续预留未自动取消，请人工核对。",
                    "bed", bed.getId(), true);
        }
        auditService.operation("bed", "expected-discharge", "inpatient", inpatientId, String.valueOf(expectedDate), true);
    }

    @Transactional
    public void shiftReservation(Long appointmentId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        BedReservation reservation = reservationMapper.selectOne(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getAppointmentId, appointmentId)
                .eq(BedReservation::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (reservation == null) {
            return;
        }
        lockPatient(reservation.getPatientId());
        Bed bed = lockBed(reservation.getBedId());
        BedReservation locked = reservationMapper.lockById(reservation.getId());
        assertStayAllows(bed.getId(), start, "改期后的预留与在院时间冲突");
        clearDays(locked.getId());
        locked.setStartDate(start);
        locked.setEndDate(end);
        reservationMapper.updateById(locked);
        insertDays(bed.getId(), locked.getId(), start, end);
    }

    @Transactional
    public void remindOverdueReservations() {
        List<BedReservation> rows = reservationMapper.selectList(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getStatus, "ACTIVE")
                .lt(BedReservation::getEndDate, clock.today())
                .and(q -> q.eq(BedReservation::getOverdueReminded, 0).or().lt(BedReservation::getLastRemindedAt, clock.today().atStartOfDay())));
        for (BedReservation row : rows) {
            notificationService.notifyPermission(Perms.BED_ASSIGN, "ALERT", "预留超期提醒",
                    "预留 #" + row.getId() + " 已超过截止日期，系统只提醒，不自动取消住院资格。",
                    "reservation", row.getId(), true);
            reservationMapper.update(null, Wrappers.<BedReservation>lambdaUpdate()
                    .eq(BedReservation::getId, row.getId())
                    .set(BedReservation::getOverdueReminded, 1)
                    .set(BedReservation::getLastRemindedAt, clock.now()));
        }
    }

    private BedModels.BoardSnapshot snapshot(Long wardId, boolean withName) {
        var query = Wrappers.<Bed>lambdaQuery().orderByAsc(Bed::getWardId).orderByAsc(Bed::getRoomId).orderByAsc(Bed::getBedNo);
        if (wardId != null) {
            query.eq(Bed::getWardId, wardId);
        }
        List<Bed> beds = bedMapper.selectList(query);
        Map<Long, Ward> wards = new HashMap<>();
        Map<Long, Room> rooms = new HashMap<>();
        Map<Long, Patient> patients = new HashMap<>();
        if (withName) {
            List<Long> patientIds = beds.stream().map(Bed::getCurrentPatientId).filter(Objects::nonNull).distinct().toList();
            if (!patientIds.isEmpty()) {
                patientMapper.selectBatchIds(patientIds).forEach(item -> patients.put(item.getId(), item));
            }
        }
        List<BedModels.StaffBedCard> cards = new ArrayList<>();
        for (Bed bed : beds) {
            Ward ward = wards.computeIfAbsent(bed.getWardId(), wardMapper::selectById);
            Room room = rooms.computeIfAbsent(bed.getRoomId(), roomMapper::selectById);
            BedReservation reservation = bed.getCurrentReservationId() == null ? null : reservationMapper.selectById(bed.getCurrentReservationId());
            LocalDate expected = null;
            if (bed.getExpectedDischarge() != null && bed.getExpectedDischarge() == 1) {
                DischargePlan plan = dischargePlanMapper.selectOne(Wrappers.<DischargePlan>lambdaQuery()
                        .eq(DischargePlan::getBedId, bed.getId())
                        .in(DischargePlan::getStatus, List.of("PLANNED", "CHANGED"))
                        .orderByDesc(DischargePlan::getId).last("LIMIT 1"));
                expected = plan == null ? null : plan.getExpectedDate();
            }
            String name = null;
            Long namedPatientId = bed.getCurrentPatientId();
            if (namedPatientId == null && reservation != null) {
                namedPatientId = reservation.getPatientId();
            }
            if (withName && namedPatientId != null) {
                Patient named = patients.computeIfAbsent(namedPatientId, patientMapper::selectById);
                if (named != null) {
                    name = named.getName();
                }
            }
            Long inpatientId = null;
            if (bed.getCurrentOccupancyId() != null) {
                InpatientRecord stay = inpatientMapper.selectOne(Wrappers.<InpatientRecord>lambdaQuery()
                        .eq(InpatientRecord::getOccupancyId, bed.getCurrentOccupancyId())
                        .eq(InpatientRecord::getStatus, "IN_HOSPITAL")
                        .last("LIMIT 1"));
                inpatientId = stay == null ? null : stay.getId();
            }
            cards.add(new BedModels.StaffBedCard(bed.getId(), bed.getWardId(), ward == null ? "" : ward.getName(),
                    room == null ? "" : room.getName(), bed.getBedNo(), bed.getStatus(),
                    Labels.displayStatus(bed.getStatus(), bed.getExpectedDischarge()),
                    bed.getExpectedDischarge() != null && bed.getExpectedDischarge() == 1, expected,
                    name, reservation == null ? null : reservation.getStartDate(),
                    reservation == null ? null : reservation.getEndDate(),
                    reservation == null ? null : reservation.getId(), inpatientId));
        }
        return new BedModels.BoardSnapshot(version(), false, Perms.HIS_MANUAL_HINT, cards, List.of());
    }

    private void insertDays(Long bedId, Long reservationId, LocalDate start, LocalDate end) {
        try {
            for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
                jdbc.update("INSERT INTO bed_reservation_day(bed_id, reserve_date, reservation_id) VALUES (?,?,?)",
                        bedId, day, reservationId);
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "BED_CONFLICT", "该床位在所选日期已有预留");
        }
    }

    private void clearDays(Long reservationId) {
        jdbc.update("DELETE FROM bed_reservation_day WHERE reservation_id = ?", reservationId);
    }

    private void assertStayAllows(Long bedId, LocalDate start, String message) {
        BedOccupancy occupancy = occupancyMapper.lockActiveByBed(bedId);
        if (occupancy == null) {
            return;
        }
        DischargePlan plan = openPlanByBed(bedId);
        if (plan == null || !start.isAfter(plan.getExpectedDate())) {
            throw new BusinessException(409, "BED_CONFLICT", message + "。预计出院当日仍视为在院，预留须从次日开始。");
        }
    }

    private void assertPatientAllows(Long patientId, Long bedId, LocalDate start) {
        BedOccupancy occupancy = occupancyMapper.lockActiveByPatient(patientId);
        if (occupancy == null) {
            return;
        }
        if (occupancy.getBedId().equals(bedId)) {
            throw new BusinessException(409, "PATIENT_CONFLICT", "患者已在该床，不能再预留同一床");
        }
        DischargePlan plan = openPlanByBed(occupancy.getBedId());
        if (plan == null || !start.isAfter(plan.getExpectedDate())) {
            throw new BusinessException(409, "PATIENT_CONFLICT", "患者仍在院，不能在出院前分到另一张床");
        }
    }

    private DischargePlan openPlanByBed(Long bedId) {
        return dischargePlanMapper.selectOne(Wrappers.<DischargePlan>lambdaQuery()
                .eq(DischargePlan::getBedId, bedId)
                .in(DischargePlan::getStatus, List.of("PLANNED", "CHANGED"))
                .orderByDesc(DischargePlan::getId)
                .last("LIMIT 1"));
    }

    private BedReservation activeReservation(Long patientId) {
        return reservationMapper.selectOne(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getPatientId, patientId)
                .eq(BedReservation::getStatus, "ACTIVE")
                .last("LIMIT 1"));
    }

    private BedReservation activeReservationOnBed(Long bedId) {
        return reservationMapper.selectOne(Wrappers.<BedReservation>lambdaQuery()
                .eq(BedReservation::getBedId, bedId)
                .eq(BedReservation::getStatus, "ACTIVE")
                .orderByAsc(BedReservation::getStartDate)
                .last("LIMIT 1"));
    }

    private void refreshVacant(Bed bed, String reason) {
        if (occupancyMapper.lockActiveByBed(bed.getId()) != null) {
            return;
        }
        if ("DISABLED".equals(bed.getStatus())) {
            return;
        }
        BedReservation reservation = activeReservationOnBed(bed.getId());
        if (reservation != null) {
            apply(bed, "RESERVED", 0, null, null, reservation.getId(), reason, "reservation", reservation.getId());
        } else {
            apply(bed, "FREE", 0, null, null, null, reason, "bed", bed.getId());
        }
    }

    private void endOccupancy(BedOccupancy occupancy) {
        occupancyMapper.update(null, Wrappers.<BedOccupancy>lambdaUpdate()
                .eq(BedOccupancy::getId, occupancy.getId())
                .set(BedOccupancy::getStatus, "ENDED")
                .set(BedOccupancy::getEndAt, clock.now()));
    }

    private void apply(Bed bed, String status, Integer overlay, Long patientId, Long occupancyId, Long reservationId,
                       String reason, String refType, Long refId) {
        String from = Labels.displayStatus(bed.getStatus(), bed.getExpectedDischarge());
        int version = bed.getVersion() == null ? 0 : bed.getVersion();
        int overlayValue = overlay == null ? 0 : overlay;
        int rows = bedMapper.update(null, Wrappers.<Bed>lambdaUpdate()
                .eq(Bed::getId, bed.getId())
                .eq(Bed::getVersion, version)
                .set(Bed::getStatus, status)
                .set(Bed::getExpectedDischarge, overlayValue)
                .setSql("current_patient_id = " + sqlId(patientId)
                        + ", current_occupancy_id = " + sqlId(occupancyId)
                        + ", current_reservation_id = " + sqlId(reservationId)
                        + ", version = version + 1"));
        if (rows != 1) {
            throw new BusinessException(409, "BED_CONFLICT", "床位状态已变化，请重试");
        }
        bed.setStatus(status);
        bed.setExpectedDischarge(overlayValue);
        bed.setCurrentPatientId(patientId);
        bed.setCurrentOccupancyId(occupancyId);
        bed.setCurrentReservationId(reservationId);
        bed.setVersion(version + 1);
        BedStatusLog log = new BedStatusLog();
        log.setBedId(bed.getId());
        log.setFromStatus(from);
        log.setToStatus(Labels.displayStatus(status, overlayValue));
        log.setOverlayFlag(overlayValue);
        log.setReason(reason);
        log.setRefType(refType);
        log.setRefId(refId);
        log.setCreatedAt(clock.now());
        AuthUser user = AuthContext.get();
        if (user != null) {
            log.setOperatorId(user.id());
        }
        bedStatusLogMapper.insert(log);
        long boardVersion = configService.nextNumber("bed.board.version");
        String display = Labels.displayStatus(status, overlayValue);
        AfterCommit.run(() -> bedBoardHub.publish(boardVersion, bed.getId(), status, display, overlayValue));
    }

    private void lockPatient(Long patientId) {
        Patient patient = patientMapper.lockById(patientId);
        if (patient == null) {
            throw new BusinessException(404, "NOT_FOUND", "患者不存在");
        }
    }

    private Bed lockBed(Long bedId) {
        Bed bed = bedMapper.lockById(bedId);
        if (bed == null) {
            throw new BusinessException(404, "NOT_FOUND", "床位不存在");
        }
        return bed;
    }

    private void lockBeds(Long first, Long second) {
        List<Long> ids = new ArrayList<>(List.of(first, second));
        ids.sort(Comparator.naturalOrder());
        for (Long id : ids) {
            lockBed(id);
        }
    }

    private AdmissionAppointment lockAppointment(Long id) {
        AdmissionAppointment appointment = appointmentMapper.lockById(id);
        if (appointment == null) {
            throw new BusinessException(404, "NOT_FOUND", "预约不存在");
        }
        return appointment;
    }

    private AdmissionAppointment requireAppointment(Long id) {
        AdmissionAppointment appointment = appointmentMapper.selectById(id);
        if (appointment == null) {
            throw new BusinessException(404, "NOT_FOUND", "预约不存在");
        }
        return appointment;
    }

    private InpatientRecord requireStay(Long id) {
        InpatientRecord stay = inpatientMapper.selectById(id);
        if (stay == null) {
            throw new BusinessException(404, "NOT_FOUND", "住院记录不存在");
        }
        return stay;
    }

    private void assertBedUsable(Bed bed) {
        if (bed.getEnabled() != null && bed.getEnabled() == 0) {
            throw new BusinessException(409, "BED_UNAVAILABLE", "床位已停用");
        }
    }

    private void validateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new BusinessException(400, "VALIDATION", "预留日期不合法");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        int max = configService.number("bed.reservation.maxDays", 30);
        if (days > max) {
            throw new BusinessException(400, "VALIDATION", "单次预留不能超过 " + max + " 天");
        }
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(400, "REASON_REQUIRED", "请填写原因");
        }
    }

    private String blank(String value) {
        return value == null ? "" : value;
    }

    private String sqlId(Long id) {
        return id == null ? "NULL" : Long.toString(id);
    }
}
