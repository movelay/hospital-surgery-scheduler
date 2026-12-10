package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.crypto.Masking;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.Bed;
import com.bjzxyy.bed.domain.BedReservation;
import com.bjzxyy.bed.domain.DischargePlan;
import com.bjzxyy.bed.domain.ForecastCalculator;
import com.bjzxyy.bed.domain.Labels;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.dto.StatsModels;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.BedMapper;
import com.bjzxyy.bed.mapper.BedReservationMapper;
import com.bjzxyy.bed.mapper.DischargePlanMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import com.bjzxyy.bed.security.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StatsService {
    private static final List<String> DEMAND_STATUSES = List.of(
            "PENDING_REVIEW", "PENDING_SUPPLEMENT", "PENDING_BED", "BED_RESERVED", "PENDING_NOTIFY",
            "NOTIFIED", "PATIENT_CONFIRMED", "DELAYED", "OVERDUE");

    private final JdbcTemplate jdbc;
    private final AdmissionAppointmentMapper appointmentMapper;
    private final BedMapper bedMapper;
    private final BedReservationMapper reservationMapper;
    private final DischargePlanMapper dischargePlanMapper;
    private final PatientMapper patientMapper;
    private final HospitalClock clock;
    private final FieldCrypto crypto;

    public StatsModels.Home home() {
        AuthUser me = AuthContext.require();
        Map<String, Long> appointments = null;
        Map<String, Long> beds = null;
        if (me.has(Perms.APPOINTMENT_QUERY) || me.has(Perms.APPOINTMENT_QUERY_ALL)) {
            String sql = "SELECT status, COUNT(*) c FROM admission_appointment WHERE deleted = 0";
            List<Object> args = new ArrayList<>();
            if (!me.has(Perms.APPOINTMENT_QUERY_ALL)) {
                sql += " AND (created_by = ? OR outpatient_doctor_id = ?)";
                args.add(me.id());
                args.add(me.id());
            }
            sql += " GROUP BY status";
            appointments = group(sql, args);
        }
        if (me.has(Perms.BED_VIEW)) {
            beds = group("""
                    SELECT CASE WHEN status = 'OCCUPIED' AND expected_discharge = 1 THEN 'EXPECTED_DISCHARGE' ELSE status END AS status,
                           COUNT(*) c
                    FROM bed WHERE deleted = 0 GROUP BY 1
                    """, List.of());
        }
        Long pendingReview = me.has(Perms.APPOINTMENT_REVIEW)
                ? jdbc.queryForObject("SELECT COUNT(*) FROM admission_appointment WHERE deleted = 0 AND status = 'PENDING_REVIEW'", Long.class) : null;
        Long backupFailed = me.has(Perms.BACKUP_VIEW)
                ? jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_backup_log WHERE status = 'FAILED' AND started_at >= DATE_SUB(NOW(), INTERVAL 2 DAY)
                """, Long.class) : null;
        return new StatsModels.Home(appointments, beds, pendingReview, backupFailed, Perms.HIS_MANUAL_HINT);
    }

    public ForecastCalculator.Result forecast(int days) {
        PermissionGuard.require(Perms.STATS_VIEW);
        if (days != 7 && days != 14 && days != 30) {
            throw new com.bjzxyy.bed.common.BusinessException(400, "VALIDATION", "预测天数只支持 7、14 或 30");
        }
        LocalDate start = clock.today();
        LocalDate end = start.plusDays(days - 1L);
        List<AdmissionAppointment> rows = appointmentMapper.selectList(Wrappers.<AdmissionAppointment>lambdaQuery()
                .in(AdmissionAppointment::getStatus, DEMAND_STATUSES)
                .and(q -> q.isNull(AdmissionAppointment::getPlannedAdmitDate)
                        .or().between(AdmissionAppointment::getPlannedAdmitDate, start, end)));
        List<ForecastCalculator.DemandItem> demands = rows.stream()
                .map(item -> new ForecastCalculator.DemandItem(item.getId(), item.getPlannedAdmitDate(), item.getStatus(),
                        item.getPriority(), item.getPurposeCategory())).toList();
        List<Bed> beds = bedMapper.selectList(Wrappers.emptyWrapper());
        Map<Long, LocalDate> expected = new HashMap<>();
        for (DischargePlan plan : dischargePlanMapper.selectList(Wrappers.<DischargePlan>lambdaQuery()
                .in(DischargePlan::getStatus, List.of("PLANNED", "CHANGED")))) {
            expected.merge(plan.getBedId(), plan.getExpectedDate(), (left, right) -> right);
        }
        Map<Long, Set<LocalDate>> reserved = new HashMap<>();
        jdbc.query("SELECT bed_id, reserve_date FROM bed_reservation_day WHERE reserve_date BETWEEN ? AND ?",
                rs -> {
                    reserved.computeIfAbsent(rs.getLong(1), key -> new HashSet<>()).add(rs.getObject(2, LocalDate.class));
                }, start, end);
        List<BedReservation> active = reservationMapper.selectList(Wrappers.<BedReservation>lambdaQuery().eq(BedReservation::getStatus, "ACTIVE"));
        for (BedReservation reservation : active) {
            for (LocalDate day = reservation.getStartDate(); !day.isAfter(reservation.getEndDate()) && !day.isAfter(end); day = day.plusDays(1)) {
                if (!day.isBefore(start)) {
                    reserved.computeIfAbsent(reservation.getBedId(), key -> new HashSet<>()).add(day);
                }
            }
        }
        List<ForecastCalculator.BedSnap> snaps = beds.stream().map(bed -> new ForecastCalculator.BedSnap(
                bed.getId(), bed.getStatus(), bed.getExpectedDischarge() != null && bed.getExpectedDischarge() == 1,
                expected.get(bed.getId()), reserved.getOrDefault(bed.getId(), Set.of()))).toList();
        return ForecastCalculator.forecast(days, start, demands, snaps);
    }

    public StatsModels.QueryResult query(StatsModels.Query query) {
        PermissionGuard.require(Perms.STATS_VIEW);
        Where where = where(query);
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM admission_appointment a JOIN patient p ON p.id = a.patient_id " + where.sql(), Long.class, where.args().toArray());
        Map<String, Long> byStatus = group("SELECT a.status, COUNT(*) c FROM admission_appointment a JOIN patient p ON p.id = a.patient_id "
                + where.sql() + " GROUP BY a.status", where.args());
        Map<String, Long> byCategory = group("SELECT a.purpose_category, COUNT(*) c FROM admission_appointment a JOIN patient p ON p.id = a.patient_id "
                + where.sql() + " GROUP BY a.purpose_category", where.args());
        Map<String, Long> byPriority = group("SELECT a.priority, COUNT(*) c FROM admission_appointment a JOIN patient p ON p.id = a.patient_id "
                + where.sql() + " GROUP BY a.priority", where.args());
        int page = query.page() == null ? 1 : Math.max(query.page(), 1);
        int size = query.size() == null ? 20 : Math.min(Math.max(query.size(), 1), 200);
        List<Object> pageArgs = new ArrayList<>(where.args());
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<StatsModels.Row> rows = jdbc.query("""
                SELECT a.id, a.appointment_no, p.patient_no, p.name, p.gender, p.birth_date, p.phone_enc,
                       a.purpose_category, a.priority, a.status, a.planned_admit_date
                FROM admission_appointment a JOIN patient p ON p.id = a.patient_id
                """ + where.sql() + " ORDER BY a.planned_admit_date, a.id LIMIT ? OFFSET ?", (rs, i) -> {
            String phone = null;
            String cipher = rs.getString("phone_enc");
            if (cipher != null) {
                phone = Masking.phone(crypto.decrypt(cipher));
            }
            java.sql.Date birth = rs.getDate("birth_date");
            Integer age = birth == null ? null : java.time.Period.between(birth.toLocalDate(), clock.today()).getYears();
            return new StatsModels.Row(rs.getLong("id"), rs.getString("appointment_no"), rs.getString("patient_no"),
                    maskName(rs.getString("name")), rs.getString("gender"), age, phone, rs.getString("purpose_category"),
                    rs.getString("priority"), rs.getString("status"), rs.getDate("planned_admit_date") == null ? null : rs.getDate("planned_admit_date").toLocalDate());
        }, pageArgs.toArray());
        return new StatsModels.QueryResult(total == null ? 0 : total, byStatus, byCategory, byPriority, false, rows);
    }

    public List<StatsModels.Row> exportRows(StatsModels.Query query, int limit) {
        PermissionGuard.require(Perms.STATS_EXPORT);
        Where where = where(query);
        List<Object> args = new ArrayList<>(where.args());
        args.add(limit);
        boolean clinical = AuthContext.require().has(Perms.PATIENT_CLINICAL_READ);
        return jdbc.query("""
                SELECT a.appointment_no, p.patient_no, p.name, p.gender, p.birth_date, a.purpose_code, a.purpose_category,
                       a.priority, a.status, a.planned_admit_date
                FROM admission_appointment a JOIN patient p ON p.id = a.patient_id
                """ + where.sql() + " ORDER BY a.planned_admit_date, a.id LIMIT ?", (rs, i) -> {
            String name = rs.getString("name");
            java.sql.Date birth = rs.getDate("birth_date");
            return new StatsModels.Row(null, rs.getString("appointment_no"), rs.getString("patient_no"),
                    clinical ? name : Masking.name(name), rs.getString("gender"),
                    birth == null ? null : java.time.Period.between(birth.toLocalDate(), clock.today()).getYears(),
                    null, rs.getString("purpose_category"), rs.getString("priority"), Labels.status(rs.getString("status")),
                    rs.getDate("planned_admit_date") == null ? null : rs.getDate("planned_admit_date").toLocalDate());
        }, args.toArray());
    }

    private Where where(StatsModels.Query query) {
        StringBuilder sql = new StringBuilder(" WHERE a.deleted = 0 AND p.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (query.from() != null) {
            sql.append(" AND a.planned_admit_date >= ?");
            args.add(query.from());
        }
        if (query.to() != null) {
            sql.append(" AND a.planned_admit_date <= ?");
            args.add(query.to());
        }
        in(sql, args, "a.status", query.statuses());
        in(sql, args, "a.priority", query.priorities());
        in(sql, args, "a.purpose_category", query.categories());
        if (query.wardId() != null) {
            sql.append("""
                     AND (a.ward_preference_id = ? OR EXISTS (
                       SELECT 1 FROM bed_reservation r JOIN bed b ON b.id = r.bed_id
                       WHERE r.appointment_id = a.id AND r.deleted = 0 AND b.ward_id = ?))
                    """);
            args.add(query.wardId());
            args.add(query.wardId());
        }
        if (query.medicalGroupId() != null) {
            sql.append(" AND a.medical_group_id = ?");
            args.add(query.medicalGroupId());
        }
        if (query.doctorId() != null) {
            sql.append(" AND (a.outpatient_doctor_id = ? OR a.inpatient_doctor_id = ?)");
            args.add(query.doctorId());
            args.add(query.doctorId());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            sql.append(" AND (a.appointment_no LIKE ? OR p.patient_no LIKE ? OR p.name LIKE ?");
            String like = "%" + query.keyword().trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            String digits = FieldCrypto.digits(query.keyword());
            if (digits != null && digits.length() >= 7) {
                sql.append(" OR p.phone_hash = ?");
                args.add(crypto.hash(digits));
            }
            sql.append(")");
        }
        return new Where(sql.toString(), args);
    }

    private void in(StringBuilder sql, List<Object> args, String column, List<String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        sql.append(" AND ").append(column).append(" IN (");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sql.append(',');
            }
            sql.append('?');
            args.add(values.get(i));
        }
        sql.append(')');
    }

    private Map<String, Long> group(String sql, List<Object> args) {
        Map<String, Long> map = new LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            map.put(rs.getString(1), rs.getLong(2));
        }, args.toArray());
        return map;
    }

    private String maskName(String name) {
        AuthUser me = AuthContext.require();
        return me.has(Perms.PATIENT_CLINICAL_READ) ? name : Masking.name(name);
    }

    private record Where(String sql, List<Object> args) {
    }
}
