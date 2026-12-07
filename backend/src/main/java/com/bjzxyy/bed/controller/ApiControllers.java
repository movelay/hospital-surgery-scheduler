package com.bjzxyy.bed.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bjzxyy.bed.common.ApiResponse;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.SysBackupLog;
import com.bjzxyy.bed.domain.SysConfig;
import com.bjzxyy.bed.domain.SysLoginLog;
import com.bjzxyy.bed.domain.SysOperationLog;
import com.bjzxyy.bed.dto.AuthModels;
import com.bjzxyy.bed.dto.BedModels;
import com.bjzxyy.bed.dto.ClinicalModels;
import com.bjzxyy.bed.dto.StatsModels;
import com.bjzxyy.bed.dto.SystemModels;
import com.bjzxyy.bed.his.HisAdapter;
import com.bjzxyy.bed.mapper.SysLoginLogMapper;
import com.bjzxyy.bed.mapper.SysOperationLogMapper;
import com.bjzxyy.bed.security.PermissionGuard;
import com.bjzxyy.bed.service.AppointmentService;
import com.bjzxyy.bed.service.AuthService;
import com.bjzxyy.bed.service.BackupService;
import com.bjzxyy.bed.service.BedWorkflow;
import com.bjzxyy.bed.service.ConfigService;
import com.bjzxyy.bed.service.ContactService;
import com.bjzxyy.bed.service.ExportService;
import com.bjzxyy.bed.service.NotificationService;
import com.bjzxyy.bed.service.StatsService;
import com.bjzxyy.bed.service.SurgeryService;
import com.bjzxyy.bed.service.SystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

final class Controllers {
    private Controllers() {
    }
}

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
class HealthController {
    private final JdbcTemplate jdbc;
    private final HospitalClock clock;

    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        jdbc.queryForObject("SELECT 1", Integer.class);
        return ApiResponse.ok(Map.of("status", "UP", "zone", "Asia/Shanghai", "database", "UP", "time", clock.now().toString()));
    }
}

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "认证")
class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "登录")
    public ApiResponse<AuthModels.LoginResult> login(@Valid @RequestBody AuthModels.LoginRequest request, HttpServletRequest http) {
        return ApiResponse.ok(authService.login(request.username(), request.password(), http.getRemoteAddr()));
    }

    @PostMapping("/change-password")
    public ApiResponse<AuthModels.LoginResult> change(@Valid @RequestBody AuthModels.ChangePasswordRequest request, HttpServletRequest http) {
        return ApiResponse.ok(authService.changePassword(request.oldPassword(), request.newPassword(), http.getRemoteAddr()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest http) {
        authService.logout(http.getRemoteAddr());
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthModels.MeResult> me() {
        return ApiResponse.ok(authService.me());
    }

    @GetMapping("/session-policy")
    public ApiResponse<AuthModels.SessionPolicy> policy() {
        return ApiResponse.ok(authService.policy());
    }
}

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
@Tag(name = "住院预约")
class AppointmentController {
    private final AppointmentService appointmentService;

    @GetMapping
    public ApiResponse<ClinicalModels.AppointmentPage> page(@RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "20") long size,
                                                           @RequestParam(required = false) String status,
                                                           @RequestParam(required = false) String priority,
                                                           @RequestParam(required = false) String category,
                                                           @RequestParam(required = false) LocalDate from,
                                                           @RequestParam(required = false) LocalDate to,
                                                           @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(appointmentService.page(page, size, status, priority, category, from, to, keyword));
    }

    @GetMapping("/{id}")
    public ApiResponse<ClinicalModels.AppointmentView> detail(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.detail(id));
    }

    @PostMapping("/duplicate-check")
    public ApiResponse<ClinicalModels.DuplicateReport> duplicate(@RequestBody ClinicalModels.AppointmentRequest request) {
        return ApiResponse.ok(appointmentService.duplicateCheck(request));
    }

    @PostMapping
    public ApiResponse<ClinicalModels.Created> create(@RequestBody ClinicalModels.AppointmentRequest request) {
        return ApiResponse.ok(appointmentService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<ClinicalModels.AppointmentView> update(@PathVariable Long id, @RequestBody ClinicalModels.AppointmentRequest request) {
        return ApiResponse.ok(appointmentService.update(id, request));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<ClinicalModels.AppointmentView> submit(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.submit(id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<ClinicalModels.AppointmentView> cancel(@PathVariable Long id, @Valid @RequestBody ClinicalModels.ReasonRequest request) {
        return ApiResponse.ok(appointmentService.cancel(id, request.reason()));
    }

    @PostMapping("/{id}/review")
    public ApiResponse<ClinicalModels.AppointmentView> review(@PathVariable Long id, @Valid @RequestBody ClinicalModels.ReviewRequest request) {
        return ApiResponse.ok(appointmentService.review(id, request.action(), request.reason()));
    }

    @PostMapping("/{id}/priority")
    public ApiResponse<ClinicalModels.AppointmentView> priority(@PathVariable Long id, @Valid @RequestBody ClinicalModels.PriorityRequest request) {
        return ApiResponse.ok(appointmentService.changePriority(id, request.priority(), request.reason()));
    }

    @PostMapping("/{id}/reschedule")
    public ApiResponse<ClinicalModels.AppointmentView> reschedule(@PathVariable Long id, @Valid @RequestBody ClinicalModels.RescheduleRequest request) {
        return ApiResponse.ok(appointmentService.reschedule(id, request.plannedAdmitDate(), request.plannedDays(), request.reason()));
    }

    @GetMapping("/{id}/status-logs")
    public ApiResponse<?> statusLogs(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.statusLogs(id));
    }

    @GetMapping("/{id}/priority-logs")
    public ApiResponse<?> priorityLogs(@PathVariable Long id) {
        return ApiResponse.ok(appointmentService.priorityLogs(id));
    }
}

@RestController
@RequestMapping("/api/beds")
@RequiredArgsConstructor
@Tag(name = "床位")
class BedController {
    private final BedWorkflow bedWorkflow;

    @GetMapping("/board")
    public ApiResponse<BedModels.BoardSnapshot> board(@RequestParam(required = false) Long wardId) {
        return ApiResponse.ok(bedWorkflow.staffBoard(wardId));
    }

    @GetMapping("/board/public")
    public ApiResponse<BedModels.BoardSnapshot> publicBoard(@RequestParam(required = false) Long wardId) {
        return ApiResponse.ok(bedWorkflow.publicBoard(wardId));
    }

    @GetMapping("/board/version")
    public ApiResponse<Map<String, Long>> version() {
        PermissionGuard.require(Perms.BED_VIEW);
        return ApiResponse.ok(Map.of("version", bedWorkflow.version()));
    }

    @PostMapping("/reservations")
    public ApiResponse<Void> reserve(@Valid @RequestBody BedModels.ReserveRequest request) {
        bedWorkflow.reserve(request.appointmentId(), request.bedId(), request.startDate(), request.endDate());
        return ApiResponse.ok(null);
    }

    @PostMapping("/reservations/{id}/release")
    public ApiResponse<Void> release(@PathVariable Long id, @Valid @RequestBody BedModels.ReleaseRequest request) {
        bedWorkflow.release(id, request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/admissions")
    public ApiResponse<Void> admit(@Valid @RequestBody BedModels.AdmitRequest request) {
        bedWorkflow.admit(request.appointmentId(), request.bedId());
        return ApiResponse.ok(null);
    }

    @PostMapping("/transfers")
    public ApiResponse<Void> transfer(@Valid @RequestBody BedModels.TransferRequest request) {
        bedWorkflow.transfer(request.inpatientId(), request.toBedId(), request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/discharges")
    public ApiResponse<Void> discharge(@Valid @RequestBody BedModels.DischargeRequest request) {
        bedWorkflow.discharge(request.inpatientId(), request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/clean-complete")
    public ApiResponse<Void> clean(@PathVariable Long id) {
        bedWorkflow.clean(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/disable")
    public ApiResponse<Void> disable(@PathVariable Long id, @Valid @RequestBody ClinicalModels.ReasonRequest request) {
        bedWorkflow.disable(id, request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/enable")
    public ApiResponse<Void> enable(@PathVariable Long id, @Valid @RequestBody ClinicalModels.ReasonRequest request) {
        bedWorkflow.enable(id, request.reason());
        return ApiResponse.ok(null);
    }

    @PostMapping("/expected-discharge")
    public ApiResponse<Void> expected(@Valid @RequestBody BedModels.ExpectedDischargeRequest request) {
        bedWorkflow.expectedDischarge(request.inpatientId(), request.expectedDate(), request.note());
        return ApiResponse.ok(null);
    }
}

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "通知、手术与统计")
class WorkController {
    private final ContactService contactService;
    private final SurgeryService surgeryService;
    private final NotificationService notificationService;
    private final StatsService statsService;
    private final ExportService exportService;

    @GetMapping("/contacts/worklist")
    public ApiResponse<?> worklist() {
        return ApiResponse.ok(contactService.worklist());
    }

    @PostMapping("/contacts")
    public ApiResponse<?> contact(@Valid @RequestBody ClinicalModels.ContactRequest request) {
        return ApiResponse.ok(contactService.record(request));
    }

    @GetMapping("/surgeries")
    public ApiResponse<?> surgeries(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return ApiResponse.ok(surgeryService.list(from, to));
    }

    @PostMapping("/surgeries")
    public ApiResponse<?> createSurgery(@Valid @RequestBody ClinicalModels.SurgeryRequest request) {
        return ApiResponse.ok(surgeryService.create(request));
    }

    @PutMapping("/surgeries/{id}")
    public ApiResponse<?> updateSurgery(@PathVariable Long id, @Valid @RequestBody ClinicalModels.SurgeryRequest request) {
        return ApiResponse.ok(surgeryService.update(id, request));
    }

    @PostMapping("/surgeries/{id}/cancel")
    public ApiResponse<?> cancelSurgery(@PathVariable Long id, @Valid @RequestBody ClinicalModels.ReasonRequest request) {
        return ApiResponse.ok(surgeryService.cancel(id, request.reason()));
    }

    @GetMapping("/notifications")
    public ApiResponse<?> notifications(@RequestParam(required = false) String category,
                                        @RequestParam(defaultValue = "false") boolean unread) {
        PermissionGuard.require(Perms.NOTIFY_VIEW);
        return ApiResponse.ok(notificationService.mine(category, unread));
    }

    @PostMapping("/notifications/{id}/read")
    public ApiResponse<Void> read(@PathVariable Long id) {
        notificationService.markRead(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/notifications/{id}/done")
    public ApiResponse<Void> done(@PathVariable Long id) {
        notificationService.markDone(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/stats/home")
    public ApiResponse<StatsModels.Home> home() {
        return ApiResponse.ok(statsService.home());
    }

    @GetMapping("/stats/forecast")
    public ApiResponse<?> forecast(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(statsService.forecast(days));
    }

    @PostMapping("/stats/query")
    public ApiResponse<StatsModels.QueryResult> query(@RequestBody StatsModels.Query query) {
        return ApiResponse.ok(statsService.query(query));
    }

    @PostMapping("/stats/export")
    public ResponseEntity<byte[]> export(@RequestBody StatsModels.Query query) {
        byte[] body = exportService.export(query);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=cardiology-appointments.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }
}

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "系统管理")
class SystemController {
    private final SystemService systemService;
    private final ConfigService configService;
    private final BackupService backupService;
    private final HisAdapter hisAdapter;
    private final SysOperationLogMapper operationLogMapper;
    private final SysLoginLogMapper loginLogMapper;

    @GetMapping("/users")
    public ApiResponse<?> users() {
        return ApiResponse.ok(systemService.users());
    }

    @PostMapping("/users")
    public ApiResponse<?> createUser(@Valid @RequestBody SystemModels.UserRequest request) {
        return ApiResponse.ok(systemService.createUser(request));
    }

    @PutMapping("/users/{id}")
    public ApiResponse<?> updateUser(@PathVariable Long id, @Valid @RequestBody SystemModels.UserRequest request) {
        return ApiResponse.ok(systemService.updateUser(id, request));
    }

    @PostMapping("/users/{id}/disable")
    public ApiResponse<Void> disable(@PathVariable Long id) {
        systemService.setEnabled(id, false);
        return ApiResponse.ok(null);
    }

    @PostMapping("/users/{id}/enable")
    public ApiResponse<Void> enable(@PathVariable Long id) {
        systemService.setEnabled(id, true);
        return ApiResponse.ok(null);
    }

    @PostMapping("/users/{id}/reset-password")
    public ApiResponse<Void> reset(@PathVariable Long id, @Valid @RequestBody SystemModels.PasswordRequest request) {
        systemService.resetPassword(id, request.password());
        return ApiResponse.ok(null);
    }

    @GetMapping("/roles")
    public ApiResponse<?> roles() {
        return ApiResponse.ok(systemService.roles());
    }

    @GetMapping("/permissions")
    public ApiResponse<?> permissions() {
        return ApiResponse.ok(systemService.permissions());
    }

    @GetMapping("/roles/{id}/permissions")
    public ApiResponse<?> rolePermissions(@PathVariable Long id) {
        return ApiResponse.ok(systemService.rolePermissionCodes(id));
    }

    @PutMapping("/roles/{id}/permissions")
    public ApiResponse<Void> updateRole(@PathVariable Long id, @RequestBody SystemModels.RolePermissionRequest request) {
        systemService.updateRolePermissions(id, request.permissionIds());
        return ApiResponse.ok(null);
    }

    @GetMapping("/dicts")
    public ApiResponse<?> dicts(@RequestParam(required = false) String type) {
        return ApiResponse.ok(systemService.dicts(type));
    }

    @PostMapping("/dicts")
    public ApiResponse<?> createDict(@Valid @RequestBody SystemModels.DictRequest request) {
        return ApiResponse.ok(systemService.saveDict(request, null));
    }

    @PutMapping("/dicts/{id}")
    public ApiResponse<?> updateDict(@PathVariable Long id, @Valid @RequestBody SystemModels.DictRequest request) {
        return ApiResponse.ok(systemService.saveDict(request, id));
    }

    @GetMapping("/wards")
    public ApiResponse<?> wards() {
        PermissionGuard.require(Perms.BED_VIEW);
        return ApiResponse.ok(systemService.wards());
    }

    @PostMapping("/wards")
    public ApiResponse<?> createWard(@Valid @RequestBody SystemModels.WardRequest request) {
        return ApiResponse.ok(systemService.saveWard(request, null));
    }

    @PutMapping("/wards/{id}")
    public ApiResponse<?> updateWard(@PathVariable Long id, @Valid @RequestBody SystemModels.WardRequest request) {
        return ApiResponse.ok(systemService.saveWard(request, id));
    }

    @GetMapping("/wards/{id}/rooms")
    public ApiResponse<?> rooms(@PathVariable Long id) {
        PermissionGuard.require(Perms.BED_VIEW);
        return ApiResponse.ok(systemService.rooms(id));
    }

    @PostMapping("/wards/{id}/rooms")
    public ApiResponse<?> createRoom(@PathVariable Long id, @Valid @RequestBody SystemModels.RoomRequest request) {
        return ApiResponse.ok(systemService.saveRoom(id, request, null));
    }

    @GetMapping("/rooms/{id}/beds")
    public ApiResponse<?> beds(@PathVariable Long id) {
        PermissionGuard.require(Perms.BED_VIEW);
        return ApiResponse.ok(systemService.beds(id));
    }

    @PostMapping("/rooms/{id}/beds")
    public ApiResponse<?> createBed(@PathVariable Long id, @Valid @RequestBody SystemModels.BedRequest request) {
        return ApiResponse.ok(systemService.saveBed(id, request, null));
    }

    @PutMapping("/rooms/{id}/beds/{bedId}")
    public ApiResponse<?> updateBed(@PathVariable Long id, @PathVariable Long bedId, @Valid @RequestBody SystemModels.BedRequest request) {
        return ApiResponse.ok(systemService.saveBed(id, request, bedId));
    }

    @GetMapping("/medical-groups")
    public ApiResponse<?> groups() {
        return ApiResponse.ok(systemService.groups());
    }

    @PostMapping("/medical-groups")
    public ApiResponse<?> createGroup(@Valid @RequestBody SystemModels.GroupRequest request) {
        return ApiResponse.ok(systemService.saveGroup(request, null));
    }

    @PutMapping("/medical-groups/{id}")
    public ApiResponse<?> updateGroup(@PathVariable Long id, @Valid @RequestBody SystemModels.GroupRequest request) {
        return ApiResponse.ok(systemService.saveGroup(request, id));
    }

    @GetMapping("/configs/public")
    public ApiResponse<Map<String, Object>> publicConfig() {
        return ApiResponse.ok(Map.of(
                "reviewEnabled", configService.flag("appointment.review.enabled", true),
                "idCardEnabled", configService.flag("patient.idCard.enabled", false),
                "idleMinutes", configService.number("security.session.idleMinutes", 30),
                "hisNotice", Perms.HIS_MANUAL_HINT));
    }

    @GetMapping("/configs")
    public ApiResponse<?> configs() {
        PermissionGuard.require(Perms.CONFIG_MANAGE);
        return ApiResponse.ok(configService.list().stream().map(this::safe).toList());
    }

    @PutMapping("/configs/{key}")
    public ApiResponse<Void> updateConfig(@PathVariable String key, @Valid @RequestBody SystemModels.ConfigRequest request) {
        PermissionGuard.require(Perms.CONFIG_MANAGE);
        configService.update(key, request.value(), com.bjzxyy.bed.security.AuthContext.require().id());
        return ApiResponse.ok(null);
    }

    @GetMapping("/audit/operations")
    public ApiResponse<?> operations(@RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "20") long size) {
        PermissionGuard.require(Perms.AUDIT_VIEW);
        return ApiResponse.ok(operationLogMapper.selectPage(new Page<>(page, size),
                Wrappers.<SysOperationLog>lambdaQuery().orderByDesc(SysOperationLog::getId)));
    }

    @GetMapping("/audit/logins")
    public ApiResponse<?> logins(@RequestParam(defaultValue = "1") long page, @RequestParam(defaultValue = "20") long size) {
        PermissionGuard.require(Perms.AUDIT_VIEW);
        return ApiResponse.ok(loginLogMapper.selectPage(new Page<>(page, size),
                Wrappers.<SysLoginLog>lambdaQuery().orderByDesc(SysLoginLog::getId)));
    }

    @GetMapping("/backups")
    public ApiResponse<?> backups() {
        return ApiResponse.ok(backupService.list());
    }

    @PostMapping("/backups")
    public ApiResponse<SysBackupLog> backup() {
        return ApiResponse.ok(backupService.backup("MANUAL"));
    }

    @PostMapping("/backups/{id}/verify")
    public ApiResponse<Map<String, Boolean>> verify(@PathVariable Long id) {
        return ApiResponse.ok(Map.of("ok", backupService.verify(id)));
    }

    @PostMapping("/backups/{id}/restore")
    public ApiResponse<Void> restore(@PathVariable Long id, @Valid @RequestBody SystemModels.RestoreRequest request) {
        backupService.restore(id, request.confirmText(), Boolean.TRUE.equals(request.acknowledgeRisk()));
        return ApiResponse.ok(null);
    }

    @GetMapping("/his/status")
    public ApiResponse<?> hisStatus() {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.status());
    }

    @GetMapping("/his/patients")
    public ApiResponse<?> hisPatients(@RequestParam(required = false) String keyword) {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.searchPatients(keyword));
    }

    @GetMapping("/his/outpatients")
    public ApiResponse<?> hisOutpatients(@RequestParam(required = false) LocalDate date) {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.outpatientVisits(date == null ? LocalDate.now(HospitalClock.ZONE) : date));
    }

    @GetMapping("/his/inpatients")
    public ApiResponse<?> hisInpatients() {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.currentInpatients());
    }

    @GetMapping("/his/discharges")
    public ApiResponse<?> hisDischarges(@RequestParam(required = false) LocalDate date) {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.discharges(date == null ? LocalDate.now(HospitalClock.ZONE) : date));
    }

    @GetMapping("/his/beds")
    public ApiResponse<?> hisBeds() {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.beds());
    }

    @GetMapping("/his/staff")
    public ApiResponse<?> hisStaff() {
        PermissionGuard.require(Perms.HIS_VIEW);
        return ApiResponse.ok(hisAdapter.staff());
    }

    private SysConfig safe(SysConfig config) {
        return config;
    }
}
