package com.bjzxyy.bed.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ForecastCalculator {
    private ForecastCalculator() {
    }

    public record DemandItem(long appointmentId, LocalDate plannedDate, String status, String priority, String category) {
    }

    public record BedSnap(long bedId, String status, boolean expectedDischarge, LocalDate expectedDate, Set<LocalDate> reservedDates) {
    }

    public record DayForecast(LocalDate date, int demand, int available, int gap, boolean estimate,
                              Map<String, Integer> demandByCategory, Map<String, Integer> demandByPriority,
                              Map<String, Integer> demandByStatus, Map<String, Integer> supplyByKind) {
    }

    public record Result(int days, boolean estimate, String note, int unscheduled, List<DayForecast> series) {
    }

    public static Result forecast(int days, LocalDate start, List<DemandItem> demands, List<BedSnap> beds) {
        if (days != 7 && days != 14 && days != 30) {
            throw new IllegalArgumentException("days");
        }
        int unscheduled = 0;
        List<DemandItem> scheduled = new ArrayList<>();
        for (DemandItem item : demands) {
            if (item.plannedDate() == null) {
                unscheduled++;
            } else {
                scheduled.add(item);
            }
        }
        List<DayForecast> series = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = start.plusDays(i);
            Map<String, Integer> byCategory = new LinkedHashMap<>();
            Map<String, Integer> byPriority = new LinkedHashMap<>();
            Map<String, Integer> byStatus = new LinkedHashMap<>();
            int demand = 0;
            Set<Long> seen = new HashSet<>();
            for (DemandItem item : scheduled) {
                if (!date.equals(item.plannedDate()) || !seen.add(item.appointmentId())) {
                    continue;
                }
                demand++;
                bump(byCategory, item.category());
                bump(byPriority, item.priority());
                bump(byStatus, item.status());
            }
            Map<String, Integer> supply = new LinkedHashMap<>();
            int available = 0;
            for (BedSnap bed : beds) {
                String kind = classify(bed, date);
                bump(supply, kind);
                if ("FREE".equals(kind) || "ESTIMATED_RELEASE".equals(kind) || "CLEANING".equals(kind)) {
                    available++;
                }
            }
            series.add(new DayForecast(date, demand, available, demand - available, true,
                    byCategory, byPriority, byStatus, supply));
        }
        return new Result(days, true, "估算值。每张预约按计划入院日只计一次，每张床位每天只计入一个供给分类。", unscheduled, series);
    }

    static String classify(BedSnap bed, LocalDate date) {
        if ("DISABLED".equals(bed.status())) {
            return "DISABLED";
        }
        if (bed.reservedDates() != null && bed.reservedDates().contains(date)) {
            return "RESERVED";
        }
        if ("OCCUPIED".equals(bed.status())) {
            if (bed.expectedDischarge() && bed.expectedDate() != null && bed.expectedDate().isBefore(date)) {
                return "ESTIMATED_RELEASE";
            }
            return "OCCUPIED";
        }
        if ("CLEANING".equals(bed.status())) {
            return "CLEANING";
        }
        return "FREE";
    }

    private static void bump(Map<String, Integer> map, String key) {
        String name = key == null || key.isBlank() ? "UNKNOWN" : key;
        map.merge(name, 1, Integer::sum);
    }
}
