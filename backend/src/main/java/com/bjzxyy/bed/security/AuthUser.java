package com.bjzxyy.bed.security;

import java.util.Set;

public record AuthUser(Long id, String username, String realName, int sessionVersion, boolean mustChangePassword,
                       boolean enabled, Set<String> permissions, Set<String> roles, String ip) {
    public boolean has(String permission) {
        return permissions != null && permissions.contains(permission);
    }
}
