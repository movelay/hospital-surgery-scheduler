package com.bjzxyy.bed.his;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface HisAdapter {
    Map<String, Object> status();

    List<Map<String, Object>> searchPatients(String keyword);

    List<Map<String, Object>> outpatientVisits(LocalDate date);

    List<Map<String, Object>> currentInpatients();

    List<Map<String, Object>> discharges(LocalDate date);

    List<Map<String, Object>> beds();

    List<Map<String, Object>> staff();
}
