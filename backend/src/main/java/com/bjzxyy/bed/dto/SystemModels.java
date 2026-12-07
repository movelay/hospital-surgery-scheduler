package com.bjzxyy.bed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public final class SystemModels {
    private SystemModels() {
    }

    public record UserRequest(@NotBlank(message = "不能为空") String username, String password,
                              @NotBlank(message = "不能为空") String realName, String phone, String employeeNo,
                              Long medicalGroupId, @NotEmpty(message = "不能为空") List<Long> roleIds) {
    }

    public record PasswordRequest(@NotBlank(message = "不能为空") String password) {
    }

    public record RolePermissionRequest(List<Long> permissionIds) {
    }

    public record DictRequest(String dictType, String dictCode, @NotBlank(message = "不能为空") String dictLabel,
                              Integer sortNo, Boolean enabled, String extraJson) {
    }

    public record WardRequest(@NotBlank(message = "不能为空") String code, @NotBlank(message = "不能为空") String name,
                              String building, String floorNo, Integer sortNo, Boolean enabled, String remark) {
    }

    public record RoomRequest(@NotBlank(message = "不能为空") String code, @NotBlank(message = "不能为空") String name,
                              String genderLimit, Integer sortNo, Boolean enabled, String remark) {
    }

    public record BedRequest(@NotBlank(message = "不能为空") String bedNo, @NotBlank(message = "不能为空") String code, String remark) {
    }

    public record GroupRequest(@NotBlank(message = "不能为空") String code, @NotBlank(message = "不能为空") String name,
                               @NotBlank(message = "不能为空") String specialty, Long leaderUserId, Boolean enabled, String remark) {
    }

    public record ConfigRequest(@NotBlank(message = "不能为空") String value) {
    }

    public record RestoreRequest(@NotBlank(message = "不能为空") String confirmText, Boolean acknowledgeRisk) {
    }
}
