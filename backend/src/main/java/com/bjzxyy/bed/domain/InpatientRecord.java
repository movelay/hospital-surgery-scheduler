package com.bjzxyy.bed.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;


@Data
@TableName("inpatient_record")
public class InpatientRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long patientId;
    private Long appointmentId;
    private Long occupancyId;
    private Long bedId;
    private Long wardId;
    private LocalDateTime admitAt;
    private LocalDateTime dischargeAt;
    private Long attendingDoctorId;
    private Long nurseId;
    private Long medicalGroupId;
    private String status;
    private String diagnosisEnc;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
    @TableLogic
    private Integer deleted;
}
