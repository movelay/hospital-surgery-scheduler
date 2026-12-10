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
@TableName("bed_status_log")
public class BedStatusLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long bedId;
    private String fromStatus;
    private String toStatus;
    private Integer overlayFlag;
    private String reason;
    private Long operatorId;
    private String refType;
    private Long refId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
