package com.bjzxyy.bed.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class StatsModels {
    private StatsModels() {
    }

    public record Home(Map<String, Long> appointments, Map<String, Long> beds, Long pendingReview, Long recentBackupFailures, String notice) {
    }

    public record Query(LocalDate from, LocalDate to, List<String> statuses, List<String> priorities, List<String> categories,
                        Long wardId, Long medicalGroupId, Long doctorId, String keyword, Integer page, Integer size) {
    }

    public record Row(Long id, String appointmentNo, String patientNo, String patientName, String gender, Integer age,
                      String phone, String category, String priority, String status, LocalDate plannedAdmitDate) {
    }

    public record QueryResult(long total, Map<String, Long> byStatus, Map<String, Long> byCategory, Map<String, Long> byPriority,
                              boolean admissionOrderAutomatic, List<Row> records) {
    }
}
