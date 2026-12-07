package com.bjzxyy.bed.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.config.AppProperties;
import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import com.bjzxyy.bed.domain.Bed;
import com.bjzxyy.bed.domain.Patient;
import com.bjzxyy.bed.domain.Room;
import com.bjzxyy.bed.domain.Ward;
import com.bjzxyy.bed.mapper.AdmissionAppointmentMapper;
import com.bjzxyy.bed.mapper.BedMapper;
import com.bjzxyy.bed.mapper.PatientMapper;
import com.bjzxyy.bed.mapper.RoomMapper;
import com.bjzxyy.bed.mapper.WardMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 仅在 DEMO_ENABLED=true 且病区为空时写入虚构演示结构。不覆盖已有业务数据。
 */
@Slf4j
@Component
@Profile("!test")
@Order(20)
@RequiredArgsConstructor
public class DemoDataLoader implements ApplicationRunner {
    private final AppProperties properties;
    private final WardMapper wardMapper;
    private final RoomMapper roomMapper;
    private final BedMapper bedMapper;
    private final PatientMapper patientMapper;
    private final AdmissionAppointmentMapper appointmentMapper;
    private final FieldCrypto crypto;
    private final HospitalClock clock;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isDemoEnabled() || wardMapper.selectCount(null) > 0) {
            return;
        }
        Ward ward = new Ward();
        ward.setCode("DEMO");
        ward.setName("演示病区");
        ward.setBuilding("住院楼");
        ward.setFloorNo("6");
        ward.setSortNo(1);
        ward.setEnabled(1);
        ward.setRemark("虚构演示数据，床位数不是系统上限");
        wardMapper.insert(ward);
        Room room = new Room();
        room.setWardId(ward.getId());
        room.setCode("DEMO-1");
        room.setName("演示病房1");
        room.setSortNo(1);
        room.setEnabled(1);
        roomMapper.insert(room);
        for (String no : new String[]{"01", "02", "03", "04"}) {
            Bed bed = new Bed();
            bed.setWardId(ward.getId());
            bed.setRoomId(room.getId());
            bed.setBedNo(no);
            bed.setCode("DEMO-" + no);
            bed.setStatus("FREE");
            bed.setExpectedDischarge(0);
            bed.setEnabled(1);
            bed.setVersion(0);
            bedMapper.insert(bed);
        }
        if (patientMapper.selectCount(Wrappers.<Patient>lambdaQuery().eq(Patient::getPatientNo, "P-DEMO-001")) == 0) {
            Patient patient = new Patient();
            patient.setPatientNo("P-DEMO-001");
            patient.setName("演示患者甲");
            patient.setGender("F");
            patient.setBirthDate(clock.today().minusYears(60));
            patient.setPhoneEnc(crypto.encrypt("13800000001"));
            patient.setPhoneHash(crypto.hash("13800000001"));
            patient.setRemark("虚构演示，非真实患者");
            patient.setCreatedAt(clock.now());
            patientMapper.insert(patient);
            AdmissionAppointment appointment = new AdmissionAppointment();
            appointment.setAppointmentNo("BA-DEMO-001");
            appointment.setPatientId(patient.getId());
            appointment.setPurposeCode("PCI");
            appointment.setPurposeCategory("冠脉介入");
            appointment.setPriority("NORMAL");
            appointment.setCriticalFlag(0);
            appointment.setStatus("DRAFT");
            appointment.setSource("OUTPATIENT");
            appointment.setPlannedAdmitDate(clock.today().plusDays(3));
            appointment.setPlannedDays(3);
            appointment.setDiagnosisEnc(crypto.encrypt("虚构诊断，仅供演示"));
            appointment.setReviewRequired(1);
            appointment.setDuplicateAck(0);
            appointment.setVersion(0);
            appointment.setCreatedAt(clock.now());
            appointmentMapper.insert(appointment);
        }
        log.info("已写入虚构演示病区和一条草稿预约。生产环境请保持 DEMO_ENABLED=false。");
    }
}
