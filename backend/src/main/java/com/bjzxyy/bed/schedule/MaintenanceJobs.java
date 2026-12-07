package com.bjzxyy.bed.schedule;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.AppointmentStateMachine;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.service.AppointmentService;
import com.bjzxyy.bed.service.BackupService;
import com.bjzxyy.bed.service.BedWorkflow;
import com.bjzxyy.bed.service.ConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class MaintenanceJobs {
    private final Object lock = new Object();
    private final AppointmentService appointmentService;
    private final BedWorkflow bedWorkflow;
    private final BackupService backupService;
    private final ConfigService configService;
    private final AdmissionAppointmentMapper appointmentMapper;
    private final HospitalClock clock;

    @Scheduled(fixedDelay = 600_000, initialDelay = 60_000)
    public void overdue() {
        List<AdmissionAppointment> rows = appointmentMapper.selectList(Wrappers.<AdmissionAppointment>lambdaQuery()
                .in(AdmissionAppointment::getStatus, List.of(
                        AppointmentStateMachine.BED_RESERVED, AppointmentStateMachine.PENDING_NOTIFY,
                        AppointmentStateMachine.NOTIFIED_STATUS, AppointmentStateMachine.PATIENT_CONFIRMED,
                        AppointmentStateMachine.DELAYED))
                .lt(AdmissionAppointment::getPlannedAdmitDate, clock.today()));
        for (AdmissionAppointment row : rows) {
            try {
                appointmentService.markOverdue(row.getId());
            } catch (Exception ex) {
                log.warn("overdue check failed for {}", row.getId());
            }
        }
        try {
            bedWorkflow.remindOverdueReservations();
        } catch (Exception ex) {
            log.warn("reservation reminder failed");
        }
    }

    @Scheduled(cron = "0 * * * * *", zone = "Asia/Shanghai")
    public void backup() {
        synchronized (lock) {
            if (!configService.flag("backup.schedule.enabled", true)) {
                return;
            }
            String time = configService.get("backup.daily.time", "02:00");
            LocalDateTime now = clock.now();
            if (!now.format(DateTimeFormatter.ofPattern("HH:mm")).equals(time)) {
                return;
            }
            if (backupService.alreadyBackedUpToday()) {
                return;
            }
            backupService.backup("SCHEDULED");
        }
    }
}
