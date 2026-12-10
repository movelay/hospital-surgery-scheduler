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
@TableName("bed_reservation")
public class BedReservation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long bedId;
    private Long appointmentId;
    private Long patientId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private Integer overdueReminded;
    private LocalDateTime lastRemindedAt;
    private String releaseReason;
    private LocalDateTime releasedAt;
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
