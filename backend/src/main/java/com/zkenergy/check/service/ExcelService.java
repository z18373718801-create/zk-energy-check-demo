package com.zkenergy.check.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ExcelService {
    private final JdbcTemplate jdbcTemplate;
    private final MapService mapService;

    public ExcelService(JdbcTemplate jdbcTemplate, MapService mapService) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapService = mapService;
    }

    public byte[] template(String type) {
        Map<String, List<String>> templates = new LinkedHashMap<>();
        templates.put("customer", Arrays.asList("客户名称", "客户类型", "所在地区", "联系人", "联系电话", "服务阶段", "合作模式"));
        templates.put("building", Arrays.asList("所属客户", "建筑名称", "建筑类型", "建筑面积(m2)", "楼层数", "使用人数", "开放时间", "空调类型", "照明类型", "分项计量", "水表"));
        templates.put("enterprise", Arrays.asList("所属客户", "企业名称", "行业类别", "主要产品", "年产值(万元)", "年产量", "产量单位", "建筑面积(m2)", "员工人数", "主要能源", "重点设备"));
        templates.put("device", Arrays.asList("设备编号", "设备名称", "设备类型", "对象类型", "所属对象", "安装位置", "通讯方式", "在线状态"));
        templates.put("measure_point", Arrays.asList("测点编码", "测点名称", "设备编码", "数据类型", "单位", "能源类型", "参与分析", "参与体检", "采集频率"));
        templates.put("energy_data", Arrays.asList("测点编码", "数据时间", "数据值", "单位", "能源类型", "粒度"));
        List<String> headers = templates.getOrDefault(type, templates.get("energy_data"));
        return workbook("导入模板", headers, List.of());
    }

    public byte[] exportTable(String name, List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return workbook(name, List.of("提示"), List.of(List.of("暂无数据")));
        }
        List<String> headers = rows.get(0).keySet().stream().filter(key -> !"sections".equals(key)).collect(Collectors.toList());
        List<List<Object>> data = rows.stream()
                .map(row -> headers.stream().map(row::get).collect(Collectors.toList()))
                .collect(Collectors.toList());
        return workbook(name, headers, data);
    }

    public byte[] importRecords() {
        return exportTable("导入记录", mapService.list("import_record", "id"));
    }

    public byte[] qualityIssues() {
        return exportTable("质检问题", mapService.list("data_quality_issue", "id"));
    }

    public byte[] rectificationList() {
        List<Map<String, Object>> rows = mapService.list("diagnosis_alert", "id").stream()
                .filter(row -> !"已确认".equals(String.valueOf(row.get("status"))))
                .collect(Collectors.toList());
        return exportTable("整改清单", rows);
    }

    public byte[] qualityReport() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT q.check_no AS checkNo, r.batch_no AS batchNo, q.score, q.grade_code AS grade, q.status_code AS status, q.checked_at AS checkedAt, COUNT(i.id) AS issueCount " +
                        "FROM data_quality_check q LEFT JOIN import_record r ON r.id = q.import_record_id " +
                        "LEFT JOIN data_quality_issue i ON i.quality_check_id = q.id AND i.deleted = 0 " +
                        "WHERE q.deleted = 0 GROUP BY q.id ORDER BY q.checked_at DESC");
        return exportTable("数据质量报告", rows);
    }

    private byte[] workbook(String sheetName, List<String> headers, List<List<Object>> rows) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(sheetName);
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                headerRow.createCell(i).setCellValue(headers.get(i));
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<Object> values = rows.get(r);
                for (int c = 0; c < headers.size(); c++) {
                    Cell cell = row.createCell(c);
                    Object value = c < values.size() ? values.get(c) : "";
                    if (value instanceof Number) {
                        cell.setCellValue(((Number) value).doubleValue());
                    } else {
                        cell.setCellValue(value == null ? "" : String.valueOf(value));
                    }
                }
            }
            for (int i = 0; i < headers.size(); i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("生成Excel失败：" + ex.getMessage(), ex);
        }
    }
}
