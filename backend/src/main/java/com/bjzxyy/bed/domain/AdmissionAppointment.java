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
@TableName("admission_appointment")
public class AdmissionAppointment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String appointmentNo;
    private Long patientId;
    private String purposeCode;
    private String purposeCategory;
    private String priority;
    private Integer criticalFlag;
    private String status;
    private String source;
    private Long outpatientDoctorId;
    private Long inpatientDoctorId;
    private Long medicalGroupId;
    private LocalDate plannedAdmitDate;
    private Integer plannedDays;
    private String diagnosisEnc;
    private String summaryEnc;
    private String supplementNote;
    private String rejectReason;
    private String cancelReason;
    private String delayReason;
    private Long wardPreferenceId;
    private String contactPhoneEnc;
    private String contactPhoneHash;
    private Integer reviewRequired;
    private Integer duplicateAck;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private Long reviewedBy;
    private Integer version;
    private String hisVisitId;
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
