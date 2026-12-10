package com.bjzxyy.bed.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public final class AuthModels {
    private AuthModels() {
    }

    public record LoginRequest(@NotBlank(message = "不能为空") String username,
                               @NotBlank(message = "不能为空") String password) {
    }

    public record ChangePasswordRequest(@NotBlank(message = "不能为空") String oldPassword,
                                        @NotBlank(message = "不能为空") String newPassword) {
    }

    public record LoginResult(String token, boolean mustChangePassword, String realName, String username,
                              List<String> roles, List<String> permissions) {
    }

    public record MeResult(Long id, String username, String realName, boolean mustChangePassword,
                           List<String> roles, List<String> permissions) {
    }

    public record SessionPolicy(int idleMinutes, int absoluteHours) {
    }
}
