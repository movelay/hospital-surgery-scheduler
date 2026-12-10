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
@TableName("sys_backup_log")
public class SysBackupLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String backupType;
    private String action;
    private String fileName;
    private String filePath;
    private String checksum;
    private Integer encrypted;
    private String status;
    private String message;
    private Long operatorId;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long sizeBytes;
    private Integer confirmTextOk;
}
