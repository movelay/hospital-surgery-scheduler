package com.bjzxyy.bed.config;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Component
public class HospitalClock {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    public LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
