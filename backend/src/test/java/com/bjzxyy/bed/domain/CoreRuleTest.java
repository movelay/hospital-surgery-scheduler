package com.bjzxyy.bed.domain;

import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.crypto.Masking;
import com.bjzxyy.bed.security.PasswordPolicy;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreRuleTest {
    @Test
    void stateMachineFollowsReviewSwitchAndDoesNotAutoCancel() {
        assertEquals("PENDING_REVIEW", AppointmentStateMachine.next("DRAFT", "SUBMIT", true, false));
        assertEquals("PENDING_BED", AppointmentStateMachine.next("DRAFT", "SUBMIT", false, false));
        assertEquals("PENDING_SUPPLEMENT", AppointmentStateMachine.next("PENDING_REVIEW", "SUPPLEMENT", true, false));
        assertEquals("PENDING_BED", AppointmentStateMachine.next("PENDING_REVIEW", "APPROVE", true, false));
        assertEquals("REJECTED", AppointmentStateMachine.next("PENDING_REVIEW", "REJECT", true, false));
        assertEquals("BED_RESERVED", AppointmentStateMachine.next("PENDING_BED", "RESERVE", true, false));
        assertEquals("PENDING_NOTIFY", AppointmentStateMachine.next("BED_RESERVED", "TO_NOTIFY", true, false));
        assertEquals("NOTIFIED", AppointmentStateMachine.next("PENDING_NOTIFY", "NOTIFIED", true, false));
        assertEquals("PATIENT_CONFIRMED", AppointmentStateMachine.next("NOTIFIED", "CONFIRM", true, false));
        assertEquals("ADMITTED", AppointmentStateMachine.next("PATIENT_CONFIRMED", "ADMIT", true, false));
        assertEquals("ADMITTED", AppointmentStateMachine.next("NOTIFIED", "ADMIT", true, false));
        assertThrows(BusinessException.class, () -> AppointmentStateMachine.next("NOTIFIED", "ADMIT", true, true));
        assertEquals("OVERDUE", AppointmentStateMachine.next("NOTIFIED", "MARK_OVERDUE", true, false));
        assertEquals("DELAYED", AppointmentStateMachine.next("OVERDUE", "DELAY", true, false));
        assertThrows(BusinessException.class, () -> AppointmentStateMachine.next("OVERDUE", "CANCELLED", true, false));
        assertEquals("CANCELLED", AppointmentStateMachine.next("OVERDUE", "CANCEL", true, false));
        assertThrows(BusinessException.class, () -> AppointmentStateMachine.next("ADMITTED", "CANCEL", true, false));
    }

    @Test
    void passwordAndMaskingRules() {
        assertThrows(BusinessException.class, () -> PasswordPolicy.check("short1", 8));
        assertThrows(BusinessException.class, () -> PasswordPolicy.check("alllowercase1", 8));
        PasswordPolicy.check("Nurse_Test_2026", 8);
        assertEquals("张**", Masking.name("张小明"));
        assertEquals("138****1001", Masking.phone("13800001001"));
        assertFalse(Masking.idCard("TEST0001").contains("TEST0001"));
    }

    @Test
    void fieldCipherDoesNotStorePlaintext() {
        FieldCrypto crypto = new FieldCrypto(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "test-hash-key-not-production",
                "ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=");
        String plain = "13800001001";
        String cipher = crypto.encrypt(plain);
        assertFalse(cipher.contains(plain));
        assertEquals(plain, crypto.decrypt(cipher));
        assertEquals(crypto.hash(plain), crypto.hash(plain));
        byte[] sealed = crypto.sealBackup(plain.getBytes());
        assertEquals(plain, new String(crypto.openBackup(sealed)));
    }

    @Test
    void forecastCountsEachAppointmentAndBedOnce() {
        LocalDate day = LocalDate.of(2026, 12, 8);
        var demands = List.of(
                new ForecastCalculator.DemandItem(1, day, "PENDING_BED", "NORMAL", "冠脉介入"),
                new ForecastCalculator.DemandItem(1, day, "PENDING_BED", "NORMAL", "冠脉介入"),
                new ForecastCalculator.DemandItem(2, day, "NOTIFIED", "ELECTIVE", "电生理"));
        var beds = List.of(
                new ForecastCalculator.BedSnap(1, "FREE", false, null, Set.of()),
                new ForecastCalculator.BedSnap(2, "OCCUPIED", true, day.minusDays(1), Set.of(day)),
                new ForecastCalculator.BedSnap(3, "DISABLED", false, null, Set.of()));
        ForecastCalculator.Result result = ForecastCalculator.forecast(7, day, demands, beds);
        ForecastCalculator.DayForecast first = result.series().get(0);
        assertTrue(result.estimate());
        assertEquals(2, first.demand());
        assertEquals(1, first.demandByCategory().get("冠脉介入"));
        assertEquals(1, first.demandByCategory().get("电生理"));
        assertEquals(1, first.supplyByKind().get("FREE"));
        assertEquals(1, first.supplyByKind().get("RESERVED"));
        assertEquals(1, first.supplyByKind().get("DISABLED"));
        assertEquals(3, first.supplyByKind().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(1, first.available());
        assertEquals("ESTIMATED_RELEASE", ForecastCalculator.classify(
                new ForecastCalculator.BedSnap(9, "OCCUPIED", true, day.minusDays(1), Set.of()), day));
    }
}
