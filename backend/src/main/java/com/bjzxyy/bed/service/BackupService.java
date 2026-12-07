package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.AppProperties;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.domain.SysBackupLog;
import com.bjzxyy.bed.mapper.SysBackupLogMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import com.bjzxyy.bed.security.PermissionGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BackupService {
    static final List<String> TABLES = List.of(
            "sys_role", "sys_permission", "medical_group", "sys_user", "sys_user_role", "sys_role_permission",
            "sys_config", "sys_dict", "ward", "room", "bed", "patient", "admission_appointment",
            "bed_reservation", "bed_reservation_day", "bed_occupancy", "inpatient_record", "discharge_plan",
            "patient_contact_log", "surgery_plan", "sys_notification");
    private static final Set<String> SKIP_COLUMNS = Set.of(
            "active_code", "active_room_bed", "active_key", "active_bed_key", "active_patient_key");
    private static final String CONFIRM = "确认恢复";

    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;
    private final SysBackupLogMapper backupLogMapper;
    private final FieldCrypto crypto;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final HospitalClock clock;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final ConfigService configService;

    public List<SysBackupLog> list() {
        PermissionGuard.require(Perms.BACKUP_VIEW);
        return backupLogMapper.selectList(Wrappers.<SysBackupLog>lambdaQuery().orderByDesc(SysBackupLog::getId).last("LIMIT 100"));
    }

    public SysBackupLog backup(String type) {
        if ("MANUAL".equals(type)) {
            PermissionGuard.require(Perms.BACKUP_CREATE);
        }
        LocalDateTime started = clock.now();
        Path dir = Path.of(properties.getBackupDir());
        String name = "bed-" + started.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "-" + type.toLowerCase() + ".cbk";
        try {
            Files.createDirectories(dir);
            byte[] plain = dump();
            byte[] sealed = crypto.sealBackup(plain);
            Path file = dir.resolve(name);
            Files.write(file, sealed);
            String checksum = FieldCrypto.sha256(sealed);
            Files.writeString(dir.resolve(name + ".sha256"), checksum);
            SysBackupLog row = writeLog(type, "BACKUP", name, file.toString(), checksum, "SUCCESS", "备份完成", started, sealed.length, 0);
            try {
                retain();
            } catch (Exception ignored) {
                // 保留期清理失败不影响已经完成的备份。
            }
            return row;
        } catch (Exception ex) {
            SysBackupLog row = writeLog(type, "BACKUP", name, null, null, "FAILED", "备份失败", started, 0, 0);
            notificationService.notifyPermission(Perms.BACKUP_VIEW, "ALERT", "备份失败",
                    "备份未完成，请查看备份日志。系统没有外传数据。", "backup", row.getId(), true);
            if ("MANUAL".equals(type)) {
                throw new BusinessException(500, "BACKUP_FAILED", "备份失败");
            }
            return row;
        }
    }

    public boolean verify(Long id) {
        PermissionGuard.require(Perms.BACKUP_VIEW);
        SysBackupLog row = require(id);
        try {
            boolean ok = verifyFile(Path.of(row.getFilePath()), row.getChecksum());
            writeLog(row.getBackupType(), "VERIFY", row.getFileName(), row.getFilePath(), row.getChecksum(),
                    ok ? "SUCCESS" : "FAILED", ok ? "校验通过" : "校验失败", clock.now(), 0, 0);
            return ok;
        } catch (Exception ex) {
            writeLog(row.getBackupType(), "VERIFY", row.getFileName(), row.getFilePath(), row.getChecksum(),
                    "FAILED", "校验失败", clock.now(), 0, 0);
            return false;
        }
    }

    public void restore(Long id, String confirmText, boolean acknowledgeRisk) {
        PermissionGuard.require(Perms.BACKUP_RESTORE);
        if (!configService.flag("backup.restore.enabled", true)) {
            throw new BusinessException(403, "RESTORE_DISABLED", "恢复功能已关闭");
        }
        if (!CONFIRM.equals(confirmText) || !acknowledgeRisk) {
            throw new BusinessException(400, "CONFIRM_REQUIRED", "恢复需要勾选确认并精确输入“确认恢复”");
        }
        SysBackupLog row = require(id);
        LocalDateTime started = clock.now();
        try {
            if (!verifyFile(Path.of(row.getFilePath()), row.getChecksum())) {
                throw new BusinessException(409, "CHECKSUM", "备份校验失败，已拒绝恢复");
            }
            JsonNode root = readRoot(Path.of(row.getFilePath()));
            JsonNode tables = objectMapper.readTree(root.path("tablesJson").asText());
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.executeWithoutResult(status -> replace(tables));
            writeLog("MANUAL", "RESTORE", row.getFileName(), row.getFilePath(), row.getChecksum(), "SUCCESS",
                    "已恢复业务数据。审计日志保持追加，不随恢复删除。", started, 0, 1);
            auditService.operation("backup", "restore", "backup", id, "确认恢复", true);
        } catch (BusinessException ex) {
            writeLog("MANUAL", "RESTORE", row.getFileName(), row.getFilePath(), row.getChecksum(), "FAILED", ex.getMessage(), started, 0, 1);
            throw ex;
        } catch (Exception ex) {
            writeLog("MANUAL", "RESTORE", row.getFileName(), row.getFilePath(), row.getChecksum(), "FAILED", "恢复失败", started, 0, 0);
            throw new BusinessException(500, "RESTORE_FAILED", "恢复失败");
        }
    }

    public boolean alreadyBackedUpToday() {
        LocalDate today = clock.today();
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_backup_log
                WHERE backup_type = 'SCHEDULED' AND action = 'BACKUP' AND status = 'SUCCESS' AND started_at >= ? AND started_at < ?
                """, Long.class, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        return count != null && count > 0;
    }

    private byte[] dump() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setReadOnly(true);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        Map<String, List<Map<String, Object>>> tables = tx.execute(status -> {
            Map<String, List<Map<String, Object>>> data = new LinkedHashMap<>();
            for (String table : TABLES) {
                String order = "bed_reservation_day".equals(table) ? " ORDER BY bed_id, reserve_date" : " ORDER BY id";
                List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM " + table + order);
                List<Map<String, Object>> normalized = new ArrayList<>();
                for (Map<String, Object> row : rows) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    row.forEach((key, value) -> {
                        if (!SKIP_COLUMNS.contains(key)) {
                            copy.put(key, normalize(value));
                        }
                    });
                    normalized.add(copy);
                }
                data.put(table, normalized);
            }
            return data;
        });
        ObjectMapper mapper = objectMapper.copy().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        byte[] canonical = mapper.writeValueAsBytes(tables);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("format", "cardiology-bed-backup-v1");
        envelope.put("createdAt", clock.now().toString());
        envelope.put("contentSha256", FieldCrypto.sha256(canonical));
        envelope.put("tablesJson", new String(canonical, java.nio.charset.StandardCharsets.UTF_8));
        return mapper.writeValueAsBytes(envelope);
    }

    private boolean verifyFile(Path file, String expectedChecksum) throws Exception {
        byte[] sealed = Files.readAllBytes(file);
        String checksum = FieldCrypto.sha256(sealed);
        if (expectedChecksum != null && !expectedChecksum.equalsIgnoreCase(checksum)) {
            return false;
        }
        JsonNode root = objectMapper.readTree(crypto.openBackup(sealed));
        String tablesJson = root.path("tablesJson").asText();
        String actual = FieldCrypto.sha256(tablesJson.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return actual.equalsIgnoreCase(root.path("contentSha256").asText());
    }

    private JsonNode readRoot(Path file) throws Exception {
        return objectMapper.readTree(crypto.openBackup(Files.readAllBytes(file)));
    }

    private void replace(JsonNode tables) {
        jdbc.execute("SET FOREIGN_KEY_CHECKS = 0");
        try {
            for (int i = TABLES.size() - 1; i >= 0; i--) {
                jdbc.update("DELETE FROM " + TABLES.get(i));
            }
            for (String table : TABLES) {
                JsonNode rows = tables.get(table);
                if (rows == null || !rows.isArray() || rows.isEmpty()) {
                    continue;
                }
                for (JsonNode row : rows) {
                    List<String> columns = new ArrayList<>();
                    List<Object> values = new ArrayList<>();
                    row.fieldNames().forEachRemaining(name -> {
                        if (!SKIP_COLUMNS.contains(name)) {
                            columns.add(name);
                            JsonNode value = row.get(name);
                            values.add(value == null || value.isNull() ? null : value.isNumber() ? value.numberValue() : value.asText());
                        }
                    });
                    String sql = "INSERT INTO " + table + " (" + String.join(",", columns) + ") VALUES ("
                            + String.join(",", columns.stream().map(c -> "?").toList()) + ")";
                    jdbc.update(sql, values.toArray());
                }
                if (!"bed_reservation_day".equals(table)) {
                    Long next = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table, Long.class);
                    jdbc.execute("ALTER TABLE " + table + " AUTO_INCREMENT = " + next);
                }
            }
        } finally {
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
    }

    private void retain() throws Exception {
        int days = configService.number("backup.retentionDays", 30);
        Path dir = Path.of(properties.getBackupDir());
        if (!Files.isDirectory(dir)) {
            return;
        }
        LocalDateTime cutoff = clock.now().minusDays(days);
        try (var stream = Files.list(dir)) {
            for (Path file : stream.filter(path -> path.getFileName().toString().endsWith(".cbk")).toList()) {
                if (Files.getLastModifiedTime(file).toInstant().isBefore(cutoff.atZone(HospitalClock.ZONE).toInstant())) {
                    Files.deleteIfExists(file);
                    Files.deleteIfExists(Path.of(file + ".sha256"));
                }
            }
        }
    }

    private SysBackupLog writeLog(String type, String action, String name, String path, String checksum, String status,
                                  String message, LocalDateTime started, long size, int confirmed) {
        AuthUser user = AuthContext.get();
        SysBackupLog row = new SysBackupLog();
        row.setBackupType(type);
        row.setAction(action);
        row.setFileName(name);
        row.setFilePath(path);
        row.setChecksum(checksum);
        row.setEncrypted(1);
        row.setStatus(status);
        row.setMessage(message);
        row.setOperatorId(user == null ? null : user.id());
        row.setStartedAt(started);
        row.setFinishedAt(clock.now());
        row.setSizeBytes(size);
        row.setConfirmTextOk(confirmed);
        backupLogMapper.insert(row);
        return row;
    }

    private SysBackupLog require(Long id) {
        SysBackupLog row = backupLogMapper.selectById(id);
        if (row == null || row.getFilePath() == null) {
            throw new BusinessException(404, "NOT_FOUND", "备份不存在");
        }
        return row;
    }

    private Object normalize(Object value) {
        if (value instanceof Boolean flag) {
            return flag ? 1 : 0;
        }
        if (value instanceof LocalDateTime time) {
            return time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof byte[] bytes) {
            return java.util.Base64.getEncoder().encodeToString(bytes);
        }
        return value;
    }
}
