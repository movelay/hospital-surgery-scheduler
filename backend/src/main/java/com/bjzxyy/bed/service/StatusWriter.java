package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.AppointmentStateMachine;
import com.bjzxyy.bed.domain.AppointmentStatusLog;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.AppointmentStatusLogMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatusWriter {
    private final AdmissionAppointmentMapper appointmentMapper;
    private final AppointmentStatusLogMapper statusLogMapper;
    private final HospitalClock clock;

    public void change(AdmissionAppointment appointment, String action, String reason,
                       boolean reviewEnabled, boolean requireConfirm) {
        String from = appointment.getStatus();
        String to = AppointmentStateMachine.next(from, action, reviewEnabled, requireConfirm);
        write(appointment, from, to, action, reason);
    }

    public void restore(AdmissionAppointment appointment, String to, String action, String reason) {
        write(appointment, appointment.getStatus(), to, action, reason);
    }

    private void write(AdmissionAppointment appointment, String from, String to, String action, String reason) {
        int version = appointment.getVersion() == null ? 0 : appointment.getVersion();
        int rows = appointmentMapper.update(null, Wrappers.<AdmissionAppointment>lambdaUpdate()
                .eq(AdmissionAppointment::getId, appointment.getId())
                .eq(AdmissionAppointment::getVersion, version)
                .set(AdmissionAppointment::getStatus, to)
                .setSql("version = version + 1"));
        if (rows != 1) {
            throw new BusinessException(409, "CONFLICT", "预约已被其他人更新，请刷新");
        }
        appointment.setStatus(to);
        appointment.setVersion(version + 1);
        AuthUser user = AuthContext.get();
        AppointmentStatusLog log = new AppointmentStatusLog();
        log.setAppointmentId(appointment.getId());
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setAction(action);
        log.setReason(reason);
        log.setCreatedAt(clock.now());
        if (user != null) {
            log.setOperatorId(user.id());
            log.setOperatorName(user.realName());
        }
        statusLogMapper.insert(log);
    }
}
