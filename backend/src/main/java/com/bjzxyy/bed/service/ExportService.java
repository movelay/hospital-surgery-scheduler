package com.bjzxyy.bed.service;

import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.domain.Labels;
import com.bjzxyy.bed.dto.StatsModels;
import com.bjzxyy.bed.security.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExportService {
    private final StatsService statsService;
    private final AuditService auditService;

    public byte[] export(StatsModels.Query query) {
        PermissionGuard.require(Perms.STATS_EXPORT);
        List<StatsModels.Row> rows = statsService.exportRows(query, 5000);
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = book.createSheet("预约统计");
            String[] headers = {"预约号", "患者编号", "姓名", "性别", "年龄", "分类", "优先级", "状态", "计划入院日"};
            Row head = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                head.createCell(i).setCellValue(headers[i]);
            }
            int index = 1;
            for (StatsModels.Row item : rows) {
                Row row = sheet.createRow(index++);
                row.createCell(0).setCellValue(n(item.appointmentNo()));
                row.createCell(1).setCellValue(n(item.patientNo()));
                row.createCell(2).setCellValue(n(item.patientName()));
                row.createCell(3).setCellValue(n(item.gender()));
                row.createCell(4).setCellValue(item.age() == null ? "" : item.age().toString());
                row.createCell(5).setCellValue(n(item.category()));
                row.createCell(6).setCellValue(Labels.priority(item.priority()));
                row.createCell(7).setCellValue(n(item.status()));
                row.createCell(8).setCellValue(item.plannedAdmitDate() == null ? "" : item.plannedAdmitDate().toString());
            }
            book.write(out);
            auditService.operation("stats", "export", "export", null,
                    "导出行数=" + rows.size() + "，默认脱敏=true，不含电话、身份证、地址和诊断", true);
            return out.toByteArray();
        } catch (java.io.IOException ex) {
            auditService.operation("stats", "export", "export", null, "导出失败", false);
            throw new com.bjzxyy.bed.common.BusinessException(500, "EXPORT", "导出失败");
        }
    }

    private String n(String value) {
        return value == null ? "" : value;
    }
}
