package com.bjzxyy.bed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ClinicalModels {
    private ClinicalModels() {
    }

    public record AppointmentRequest(Long patientId, String patientName, String gender, LocalDate birthDate,
                                     String phone, String idCard, String address, String purposeCode, String priority,
                                     Boolean critical, String source, Long outpatientDoctorId, Long inpatientDoctorId,
                                     Long medicalGroupId, LocalDate plannedAdmitDate, Integer plannedDays,
                                     String diagnosis, String summary, Long wardPreferenceId, Boolean acknowledgeDuplicate) {
    }

    public record ReasonRequest(@NotBlank(message = "不能为空") String reason) {
    }

    public record ReviewRequest(@NotBlank(message = "不能为空") String action, String reason) {
    }

    public record PriorityRequest(@NotBlank(message = "不能为空") String priority,
                                  @NotBlank(message = "不能为空") String reason) {
    }

    public record RescheduleRequest(@NotNull LocalDate plannedAdmitDate, Integer plannedDays,
                                    @NotBlank(message = "不能为空") String reason) {
    }

    public record ContactRequest(@NotNull Long appointmentId, @NotBlank(message = "不能为空") String result,
                                 String content, LocalDate delayDate, String delayReason) {
    }

    public record SurgeryRequest(Long appointmentId, @NotNull Long patientId, @NotNull LocalDate planDate,
                                 String procedureCode, @NotBlank(message = "不能为空") String procedureName,
                                 String category, String note) {
    }

    public record Hint(String type, String message, List<Long> patientIds, List<String> appointmentNos) {
    }

    public record DuplicateReport(Long suggestedPatientId, boolean blocking, List<Hint> hints) {
    }

    public record AppointmentView(Long id, String appointmentNo, Long patientId, String patientNo, String patientName,
                                  String gender, LocalDate birthDate, Integer age, String phone, String idCard,
                                  String purposeCode, String purposeLabel, String purposeCategory, String priority,
                                  boolean critical, String emergencyHint, String status, String statusLabel,
                                  String source, Long outpatientDoctorId, String outpatientDoctorName,
                                  Long inpatientDoctorId, String inpatientDoctorName, Long medicalGroupId,
                                  LocalDate plannedAdmitDate, Integer plannedDays, String diagnosis, String summary,
                                  String supplementNote, String rejectReason, String cancelReason, String delayReason,
                                  Long wardPreferenceId, LocalDateTime createdAt) {
    }

    public record AppointmentPage(long total, long page, long size, boolean admissionOrderAutomatic, String notice,
                                  List<AppointmentView> records) {
    }

    public record Created(AppointmentView appointment, List<Hint> hints, String emergencyHint) {
    }
}
