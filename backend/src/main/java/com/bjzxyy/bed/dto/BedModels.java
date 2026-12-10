package com.bjzxyy.bed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public final class BedModels {
    private BedModels() {
    }

    public record ReserveRequest(@NotNull Long appointmentId, @NotNull Long bedId,
                                 @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
    }

    public record ReleaseRequest(@NotBlank(message = "不能为空") String reason) {
    }

    public record AdmitRequest(@NotNull Long appointmentId, @NotNull Long bedId) {
    }

    public record TransferRequest(@NotNull Long inpatientId, @NotNull Long toBedId,
                                  @NotBlank(message = "不能为空") String reason) {
    }

    public record DischargeRequest(@NotNull Long inpatientId, String reason) {
    }

    public record ExpectedDischargeRequest(@NotNull Long inpatientId, @NotNull LocalDate expectedDate, String note) {
    }

    public record StaffBedCard(Long id, Long wardId, String wardName, String roomName, String bedNo,
                               String baseStatus, String displayStatus, boolean expectedDischarge,
                               LocalDate expectedDate, String patientName, LocalDate reservationStart,
                               LocalDate reservationEnd, Long reservationId, Long inpatientId) {
    }

    public record PublicBedCard(Long id, Long wardId, String wardName, String roomName, String bedNo,
                                String baseStatus, String displayStatus, boolean expectedDischarge,
                                LocalDate expectedDate, boolean hasReservation) {
    }

    public record BoardSnapshot(long version, boolean publicScreen, String notice,
                                List<StaffBedCard> cards, List<PublicBedCard> publicCards) {
    }
}
