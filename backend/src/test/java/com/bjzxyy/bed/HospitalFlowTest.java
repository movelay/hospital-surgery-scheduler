package com.bjzxyy.bed;

import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.service.BedWorkflow;
import com.bjzxyy.bed.service.UserDirectory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HospitalFlowTest extends IntegrationSupport {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private BedWorkflow bedWorkflow;
    @Autowired
    private UserDirectory userDirectory;
    @Autowired
    private PatientMapper patientMapper;
    @Autowired
    private AdmissionAppointmentMapper appointmentMapper;

    @Test
    void loginLockIdleAndPasswordChange() throws Exception {
        ensure("lock_user", "锁定测试", "NURSE", false);
        jdbc.update("UPDATE sys_user SET locked_until = NULL, failed_attempts = 0 WHERE username = 'lock_user'");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login").contentType("application/json")
                            .content("{\"username\":\"lock_user\",\"password\":\"wrong-Password-1\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("{\"username\":\"lock_user\",\"password\":\"Test_Pass_2026\"}"))
                .andExpect(status().isLocked());
        jdbc.update("UPDATE sys_user SET locked_until = NULL, failed_attempts = 0 WHERE username = 'lock_user'");

        String freshName = "fresh" + System.nanoTime();
        ensure(freshName, "待改密医生", "OUTPATIENT_DOCTOR", true);
        String fresh = token(freshName);
        mockMvc.perform(get("/api/wards").header("Authorization", "Bearer " + fresh))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MUST_CHANGE_PASSWORD"));
        mockMvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + fresh)
                        .contentType("application/json")
                        .content("{\"oldPassword\":\"Test_Pass_2026\",\"newPassword\":\"Changed_Pass_2026\"}"))
                .andExpect(status().isOk());

        String nurse = token("nurse01");
        jdbc.update("UPDATE sys_user SET last_active_at = ? WHERE username = 'nurse01'", LocalDateTime.now().minusHours(2));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + nurse))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("IDLE_TIMEOUT"));
    }

    @Test
    void adminHasNoClinicalReviewAndSensitiveDataIsMasked() throws Exception {
        Integer review = jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_role_permission rp
                JOIN sys_role r ON r.id = rp.role_id
                JOIN sys_permission p ON p.id = rp.permission_id
                WHERE r.code = 'ADMIN' AND p.code = 'appointment:review'
                """, Integer.class);
        assertEquals(0, review);
        String doctor = token("opd_doc");
        String admin = token("admin");
        String body = """
                {"patientName":"同名测试甲","gender":"F","phone":"13800001001","purposeCode":"PCI","priority":"URGENT",
                 "plannedAdmitDate":"2026-12-20","plannedDays":2,"diagnosis":"测试诊断用语","critical":true}
                """;
        var created = mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + doctor)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergencyHint").value("急危重症请走急诊流程，本系统不自动决定收治顺序"))
                .andReturn();
        long id = data(created).path("appointment").path("id").asLong();
        mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + doctor)
                        .contentType("application/json")
                        .content(body.replace("同名测试甲", "同名测试甲")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hints[?(@.type=='NAME_ONLY')]").exists());
        long patients = jdbc.queryForObject("SELECT COUNT(*) FROM patient WHERE name = '同名测试甲' AND deleted = 0", Long.class);
        assertTrue(patients >= 2);
        mockMvc.perform(post("/api/appointments/" + id + "/submit").header("Authorization", "Bearer " + doctor))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/appointments/" + id + "/review").header("Authorization", "Bearer " + admin)
                        .contentType("application/json").content("{\"action\":\"APPROVE\"}"))
                .andExpect(status().isForbidden());
        String director = token("director");
        mockMvc.perform(post("/api/appointments/" + id + "/review").header("Authorization", "Bearer " + director)
                        .contentType("application/json").content("{\"action\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_BED"));
        mockMvc.perform(get("/api/appointments/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String json = result.getResponse().getContentAsString();
                    assertFalse(json.contains("13800001001"));
                    assertFalse(json.contains("测试诊断用语"));
                    assertFalse(json.contains("同名测试甲"));
                });
        mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + doctor)
                        .contentType("application/json")
                        .content(body.replace("13800001001", "13800001009").replace("\"purposeCode\":\"PCI\"", "\"purposeCode\":\"PCI\",\"idCard\":\"TEST0001\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ID_CARD_DISABLED"));
    }

    @Test
    void bedAdmissionIsExclusiveAndPublicBoardHidesIdentity() throws Exception {
        String admin = token("admin");
        String nurse = token("nurse01");
        String doctor = token("opd_doc");
        String director = token("director");
        long wardId = data(mockMvc.perform(post("/api/wards").header("Authorization", "Bearer " + admin)
                        .contentType("application/json")
                        .content("{\"code\":\"W" + System.nanoTime() + "\",\"name\":\"测试病区\",\"sortNo\":1}"))
                .andExpect(status().isOk()).andReturn()).path("id").asLong();
        long roomId = data(mockMvc.perform(post("/api/wards/" + wardId + "/rooms").header("Authorization", "Bearer " + admin)
                        .contentType("application/json")
                        .content("{\"code\":\"R1\",\"name\":\"1号房\",\"sortNo\":1}"))
                .andExpect(status().isOk()).andReturn()).path("id").asLong();
        long bedId = data(mockMvc.perform(post("/api/rooms/" + roomId + "/beds").header("Authorization", "Bearer " + admin)
                        .contentType("application/json")
                        .content("{\"bedNo\":\"01\",\"code\":\"B" + System.nanoTime() + "\"}"))
                .andExpect(status().isOk()).andReturn()).path("id").asLong();
        long bedId2 = data(mockMvc.perform(post("/api/rooms/" + roomId + "/beds").header("Authorization", "Bearer " + admin)
                        .contentType("application/json")
                        .content("{\"bedNo\":\"02\",\"code\":\"C" + System.nanoTime() + "\"}"))
                .andExpect(status().isOk()).andReturn()).path("id").asLong();

        String payload = """
                {"patientName":"看板测试甲","gender":"M","phone":"13800001008","purposeCode":"CAG","priority":"NORMAL",
                 "plannedAdmitDate":"%s","plannedDays":3,"diagnosis":"测试诊断用语"}
                """.formatted(LocalDate.now().plusDays(2));
        long appointmentId = data(mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + doctor)
                        .contentType("application/json").content(payload))
                .andExpect(status().isOk()).andReturn()).path("appointment").path("id").asLong();
        mockMvc.perform(post("/api/appointments/" + appointmentId + "/submit").header("Authorization", "Bearer " + doctor))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/appointments/" + appointmentId + "/review").header("Authorization", "Bearer " + director)
                        .contentType("application/json").content("{\"action\":\"APPROVE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/beds/reservations").header("Authorization", "Bearer " + nurse)
                        .contentType("application/json")
                        .content("{\"appointmentId\":" + appointmentId + ",\"bedId\":" + bedId
                                + ",\"startDate\":\"" + LocalDate.now().plusDays(2) + "\",\"endDate\":\"" + LocalDate.now().plusDays(4) + "\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/contacts").header("Authorization", "Bearer " + nurse)
                        .contentType("application/json")
                        .content("{\"appointmentId\":" + appointmentId + ",\"result\":\"CONFIRMED\",\"content\":\"已电话确认入院时间\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PATIENT_CONFIRMED"));
        mockMvc.perform(post("/api/beds/admissions").header("Authorization", "Bearer " + nurse)
                        .contentType("application/json")
                        .content("{\"appointmentId\":" + appointmentId + ",\"bedId\":" + bedId + "}"))
                .andExpect(status().isOk());
        Integer occupied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bed_occupancy WHERE bed_id = ? AND status = 'ACTIVE'", Integer.class, bedId);
        assertEquals(1, occupied);
        mockMvc.perform(get("/api/beds/board/public").header("Authorization", "Bearer " + nurse))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String json = result.getResponse().getContentAsString();
                    assertFalse(json.contains("看板测试甲"));
                    assertFalse(json.contains("13800001008"));
                    assertFalse(json.contains("测试诊断用语"));
                });
        mockMvc.perform(get("/api/beds/board").header("Authorization", "Bearer " + nurse))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cards[?(@.id==" + bedId + ")].patientName").value("看板测试甲"))
                .andExpect(result -> assertFalse(result.getResponse().getContentAsString().contains("13800001008")));

        long stayId = jdbc.queryForObject("SELECT id FROM inpatient_record WHERE appointment_id = ? AND status = 'IN_HOSPITAL'", Long.class, appointmentId);
        mockMvc.perform(post("/api/beds/expected-discharge").header("Authorization", "Bearer " + nurse)
                        .contentType("application/json")
                        .content("{\"inpatientId\":" + stayId + ",\"expectedDate\":\"" + LocalDate.now().plusDays(1) + "\",\"note\":\"预计明日\"}"))
                .andExpect(status().isOk());
        String display = jdbc.queryForObject("SELECT status FROM bed WHERE id = ?", String.class, bedId);
        Integer overlay = jdbc.queryForObject("SELECT expected_discharge FROM bed WHERE id = ?", Integer.class, bedId);
        assertEquals("OCCUPIED", display);
        assertEquals(1, overlay);

        var nurseUser = userDirectory.load(userMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.bjzxyy.bed.domain.SysUser>lambdaQuery()
                .eq(com.bjzxyy.bed.domain.SysUser::getUsername, "nurse01")).getId(), "127.0.0.1");
        long[] ids = twoPending(bedId, bedId2);
        assertEquals(1, successes(2, () -> {
            AuthContext.set(nurseUser);
            try {
                bedWorkflow.admit(ids[0], bedId2);
                return true;
            } catch (RuntimeException ex) {
                return false;
            } finally {
                AuthContext.clear();
            }
        }, () -> {
            AuthContext.set(nurseUser);
            try {
                bedWorkflow.admit(ids[1], bedId2);
                return true;
            } catch (RuntimeException ex) {
                return false;
            } finally {
                AuthContext.clear();
            }
        }));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM bed_occupancy WHERE bed_id = ? AND status = 'ACTIVE'", Integer.class, bedId2));
    }

    @Test
    void exportIsDesensitizedAndBackupCanBeRestored() throws Exception {
        String head = token("head_nurse");
        String doctor = token("opd_doc");
        var created = mockMvc.perform(post("/api/appointments").header("Authorization", "Bearer " + doctor)
                        .contentType("application/json")
                        .content("""
                                {"patientName":"导出测试甲","phone":"13800007777","purposeCode":"HF","priority":"ELECTIVE",
                                 "plannedAdmitDate":"2026-12-18","diagnosis":"不应出现在导出"}
                                """))
                .andExpect(status().isOk()).andReturn();
        byte[] file = mockMvc.perform(post("/api/stats/export").header("Authorization", "Bearer " + head)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            assertEquals("预约号", book.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
        }
        assertFalse(new String(file, java.nio.charset.StandardCharsets.ISO_8859_1).contains("13800007777"));
        assertFalse(new String(file, java.nio.charset.StandardCharsets.ISO_8859_1).contains("不应出现在导出"));
        Integer exports = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_operation_log WHERE action = 'export' AND detail LIKE '%默认脱敏=true%'", Integer.class);
        assertTrue(exports > 0);

        long patientId = data(created).path("appointment").path("patientId").asLong();
        String admin = token("admin");
        var backup = mockMvc.perform(post("/api/backups").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        long backupId = data(backup).path("id").asLong();
        jdbc.update("UPDATE patient SET name = '备份后甲' WHERE id = ?", patientId);
        mockMvc.perform(post("/api/backups/" + backupId + "/verify").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ok").value(true));
        mockMvc.perform(post("/api/backups/" + backupId + "/restore").header("Authorization", "Bearer " + admin)
                        .contentType("application/json")
                        .content("{\"confirmText\":\"确认恢复\",\"acknowledgeRisk\":true}"))
                .andExpect(status().isOk());
        assertEquals("导出测试甲", jdbc.queryForObject("SELECT name FROM patient WHERE id = ?", String.class, patientId));
    }

    @Test
    void auditLogRejectsUpdateAndSamePatientCannotTakeTwoBeds() throws Exception {
        jdbc.update("INSERT INTO sys_operation_log(module, action, success, created_at) VALUES ('test', 'probe', 1, NOW())");
        Long auditId = jdbc.queryForObject("SELECT MAX(id) FROM sys_operation_log", Long.class);
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataAccessException.class,
                () -> jdbc.update("UPDATE sys_operation_log SET detail = 'tamper' WHERE id = ?", auditId));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataAccessException.class,
                () -> jdbc.update("DELETE FROM sys_operation_log WHERE id = ?", auditId));
        var nurseUser = userDirectory.load(userMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.bjzxyy.bed.domain.SysUser>lambdaQuery()
                .eq(com.bjzxyy.bed.domain.SysUser::getUsername, "nurse01")).getId(), "127.0.0.1");
        long[] beds = twoBeds();
        Patient patient = new Patient();
        patient.setPatientNo("PCON" + System.nanoTime());
        patient.setName("冲突患者甲");
        patientMapper.insert(patient);
        long first = pending(patient.getId());
        long second = pending(patient.getId());
        assertEquals(1, successes(2, () -> admit(nurseUser, first, beds[0]), () -> admit(nurseUser, second, beds[1])));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM bed_occupancy WHERE patient_id = ? AND status = 'ACTIVE'", Integer.class, patient.getId()));
    }

    private boolean admit(com.bjzxyy.bed.security.AuthUser nurse, long appointmentId, long bedId) {
        AuthContext.set(nurse);
        try {
            bedWorkflow.admit(appointmentId, bedId);
            return true;
        } catch (RuntimeException ex) {
            return false;
        } finally {
            AuthContext.clear();
        }
    }

    private long[] twoBeds() {
        String suffix = Long.toString(System.nanoTime());
        jdbc.update("INSERT INTO ward(code, name, sort_no, enabled, deleted) VALUES (?,?,1,1,0)", "TW" + suffix, "并发病区");
        long wardId = jdbc.queryForObject("SELECT id FROM ward WHERE code = ?", Long.class, "TW" + suffix);
        jdbc.update("INSERT INTO room(ward_id, code, name, sort_no, enabled, deleted) VALUES (?,?,?,1,1,0)", wardId, "TR", "并发房");
        long roomId = jdbc.queryForObject("SELECT id FROM room WHERE ward_id = ? AND code = 'TR'", Long.class, wardId);
        jdbc.update("INSERT INTO bed(ward_id, room_id, bed_no, code, status, expected_discharge, version, enabled, deleted) VALUES (?,?,?,?, 'FREE',0,0,1,0)",
                wardId, roomId, "01", "TB1" + suffix);
        jdbc.update("INSERT INTO bed(ward_id, room_id, bed_no, code, status, expected_discharge, version, enabled, deleted) VALUES (?,?,?,?, 'FREE',0,0,1,0)",
                wardId, roomId, "02", "TB2" + suffix);
        long b1 = jdbc.queryForObject("SELECT id FROM bed WHERE code = ?", Long.class, "TB1" + suffix);
        long b2 = jdbc.queryForObject("SELECT id FROM bed WHERE code = ?", Long.class, "TB2" + suffix);
        return new long[]{b1, b2};
    }

    private long[] twoPending(long ignored, long bedForBoth) {
        long[] beds = twoBeds();
        Patient one = new Patient();
        one.setPatientNo("PC1" + System.nanoTime());
        one.setName("并发患者甲");
        patientMapper.insert(one);
        Patient two = new Patient();
        two.setPatientNo("PC2" + System.nanoTime());
        two.setName("并发患者乙");
        patientMapper.insert(two);
        return new long[]{pending(one.getId()), pending(two.getId()), beds[0]};
    }

    private long pending(long patientId) {
        AdmissionAppointment appointment = new AdmissionAppointment();
        appointment.setAppointmentNo("BAX" + System.nanoTime());
        appointment.setPatientId(patientId);
        appointment.setPurposeCode("CAG");
        appointment.setPurposeCategory("冠脉介入");
        appointment.setPriority("NORMAL");
        appointment.setCriticalFlag(0);
        appointment.setStatus("PENDING_BED");
        appointment.setSource("OUTPATIENT");
        appointment.setReviewRequired(0);
        appointment.setPlannedAdmitDate(LocalDate.now().plusDays(1));
        appointment.setVersion(0);
        appointmentMapper.insert(appointment);
        return appointment.getId();
    }

    private int successes(int threads, Callable<Boolean>... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (Callable<Boolean> task : tasks) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return task.call();
            }));
        }
        ready.await();
        start.countDown();
        int ok = 0;
        for (Future<Boolean> future : futures) {
            if (future.get()) {
                ok++;
            }
        }
        pool.shutdownNow();
        return ok;
    }
}
