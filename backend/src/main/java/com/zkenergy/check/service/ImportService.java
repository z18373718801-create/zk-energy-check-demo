package com.zkenergy.check.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ImportService {
    private final JdbcTemplate jdbcTemplate;
    private final AnalysisService analysisService;
    private final RealtimeAlertService realtimeAlertService;

    public ImportService(JdbcTemplate jdbcTemplate, AnalysisService analysisService, RealtimeAlertService realtimeAlertService) {
        this.jdbcTemplate = jdbcTemplate;
        this.analysisService = analysisService;
        this.realtimeAlertService = realtimeAlertService;
    }

    @Transactional
    public Map<String, Object> upload(MultipartFile file, String importType, String objectType, Long buildingId, Long enterpriseId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择需要导入的文件");
        }
        String type = normalizeImportType(importType);
        String batchNo = "IMP" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        long importId = createImportRecord(batchNo, file.getOriginalFilename(), type, objectType, buildingId, enterpriseId);
        int total = 0;
        int success = 0;
        int failed = 0;
        List<RowError> errors = new ArrayList<>();
        Set<String> energyKeysInFile = new HashSet<>();

        try {
            List<Map<String, String>> rows = parseRows(file);
            total = rows.size();
            for (int i = 0; i < rows.size(); i++) {
                int rowNo = i + 2;
                try {
                    if (importOneRow(importId, type, rows.get(i), objectType, buildingId, enterpriseId, energyKeysInFile, rowNo)) {
                        success++;
                    } else {
                        failed++;
                    }
                } catch (RowImportException ex) {
                    failed++;
                    errors.add(new RowError(rowNo, ex.fieldName, ex.rawValue, ex.errorType, ex.getMessage()));
                } catch (Exception ex) {
                    failed++;
                    errors.add(new RowError(rowNo, "", "", "parse_error", ex.getMessage()));
                }
            }
        } catch (Exception ex) {
            errors.add(new RowError(1, "file", file.getOriginalFilename(), "parse_error", ex.getMessage()));
            failed = Math.max(failed, 1);
        }

        batchInsertErrors(importId, errors);
        String status = success == 0 ? "failed" : failed > 0 ? "quality_pending" : "success";
        jdbcTemplate.update(
                "UPDATE import_record SET total_rows = ?, success_rows = ?, failed_rows = ?, status_code = ?, finished_at = CURRENT_TIMESTAMP WHERE id = ?",
                total, success, failed, status, importId);
        if ("energy_data".equals(type) && success > 0) {
            analysisService.rebuildStats(null, null);
            realtimeAlertService.detectLatestData();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", importId);
        result.put("batchNo", batchNo);
        result.put("fileName", file.getOriginalFilename());
        result.put("importType", type);
        result.put("totalRows", total);
        result.put("successRows", success);
        result.put("failedRows", failed);
        result.put("status", status);
        result.put("errors", errors);
        return result;
    }

    public List<Map<String, Object>> errors(long importId) {
        return jdbcTemplate.queryForList(
                "SELECT id, import_record_id AS importRecordId, row_no AS rowNo, field_name AS fieldName, raw_value AS rawValue, error_type_code AS errorType, error_message AS message " +
                        "FROM import_error WHERE import_record_id = ? AND deleted = 0 ORDER BY row_no, id",
                importId);
    }

    private long createImportRecord(String batchNo, String fileName, String importType, String objectType, Long buildingId, Long enterpriseId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO import_record (batch_no, file_name, import_type_code, object_type, building_id, enterprise_id, total_rows, success_rows, failed_rows, status_code, started_at, operator_id) " +
                            "VALUES (?, ?, ?, ?, ?, ?, 0, 0, 0, 'running', CURRENT_TIMESTAMP, 3)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, batchNo);
            ps.setString(2, StringUtils.hasText(fileName) ? fileName : "未命名导入文件");
            ps.setString(3, importType);
            ps.setString(4, StringUtils.hasText(objectType) ? objectType : null);
            if (buildingId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, buildingId);
            if (enterpriseId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, enterpriseId);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    private boolean importOneRow(long importId, String type, Map<String, String> row, String objectType, Long buildingId, Long enterpriseId, Set<String> energyKeysInFile, int rowNo) {
        switch (type) {
            case "customer":
                upsertCustomer(row);
                return true;
            case "building":
                upsertBuilding(row);
                return true;
            case "enterprise":
                upsertEnterprise(row);
                return true;
            case "device":
                upsertDevice(row);
                return true;
            case "measure_point":
                upsertMeasurePoint(row);
                return true;
            case "energy_data":
                upsertEnergy(importId, row, objectType, buildingId, enterpriseId, energyKeysInFile, rowNo);
                return true;
            default:
                throw new RowImportException("importType", type, "unsupported_type", "不支持的导入类型：" + type);
        }
    }

    private void upsertCustomer(Map<String, String> row) {
        String name = required(row, "name", "客户名称");
        Long id = findId("SELECT id FROM customer WHERE name = ? AND deleted = 0 LIMIT 1", name);
        String type = normalizeCode(value(row, "type"), "school");
        String region = value(row, "region");
        String contact = value(row, "contact");
        String phone = value(row, "phone");
        String stage = normalizeCode(value(row, "stage"), "first_visit");
        String mode = normalizeCode(value(row, "mode"), "check");
        if (id == null) {
            jdbcTemplate.update("INSERT INTO customer (name, type_code, region_province, region_city, contact_name, contact_phone, service_stage_code, cooperation_mode_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    name, type, "浙江省", StringUtils.hasText(region) ? region : "宁波市", contact, phone, stage, mode);
        } else {
            jdbcTemplate.update("UPDATE customer SET type_code = ?, region_city = ?, contact_name = ?, contact_phone = ?, service_stage_code = ?, cooperation_mode_code = ? WHERE id = ?",
                    type, StringUtils.hasText(region) ? region : "宁波市", contact, phone, stage, mode, id);
        }
    }

    private void upsertBuilding(Map<String, String> row) {
        String name = required(row, "name", "建筑名称");
        Long customerId = resolveCustomer(row);
        Long id = findId("SELECT id FROM building WHERE customer_id = ? AND name = ? AND deleted = 0 LIMIT 1", customerId, name);
        Object[] args = {
                normalizeCode(value(row, "type"), "office"),
                decimal(row, "area", BigDecimal.ZERO),
                integer(row, "floors", 1),
                integer(row, "users", 0),
                defaultString(value(row, "openTime"), "08:00-18:00"),
                normalizeCode(value(row, "acType"), "vrf"),
                normalizeCode(value(row, "lightingType"), "smart"),
                booleanValue(row, "metering"),
                booleanValue(row, "waterMeter")
        };
        if (id == null) {
            jdbcTemplate.update("INSERT INTO building (customer_id, name, type_code, area, floors, user_count, open_time, ac_type_code, lighting_type_code, has_sub_metering, has_water_meter) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    customerId, name, args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], args[8]);
        } else {
            jdbcTemplate.update("UPDATE building SET type_code = ?, area = ?, floors = ?, user_count = ?, open_time = ?, ac_type_code = ?, lighting_type_code = ?, has_sub_metering = ?, has_water_meter = ? WHERE id = ?",
                    args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], args[8], id);
        }
    }

    private void upsertEnterprise(Map<String, String> row) {
        String name = required(row, "name", "企业名称");
        Long customerId = resolveCustomer(row);
        Long id = findId("SELECT id FROM enterprise WHERE customer_id = ? AND name = ? AND deleted = 0 LIMIT 1", customerId, name);
        Object[] args = {
                normalizeCode(value(row, "industry"), "other"),
                value(row, "product"),
                decimal(row, "outputValue", BigDecimal.ZERO),
                decimal(row, "outputAmount", BigDecimal.ZERO),
                defaultString(value(row, "outputUnit"), "万件"),
                decimal(row, "area", BigDecimal.ZERO),
                integer(row, "employees", 0),
                defaultString(value(row, "energyTypes"), "电、水"),
                value(row, "keyDevices")
        };
        if (id == null) {
            jdbcTemplate.update("INSERT INTO enterprise (customer_id, name, industry_code, product, output_value, output_amount, output_unit, area, employee_count, energy_types, key_devices) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    customerId, name, args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], args[8]);
        } else {
            jdbcTemplate.update("UPDATE enterprise SET industry_code = ?, product = ?, output_value = ?, output_amount = ?, output_unit = ?, area = ?, employee_count = ?, energy_types = ?, key_devices = ? WHERE id = ?",
                    args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], args[8], id);
        }
    }

    private void upsertDevice(Map<String, String> row) {
        String code = required(row, "code", "设备编号");
        String name = required(row, "name", "设备名称");
        String rawObjectType = defaultString(value(row, "objectType"), "building");
        String objectType = rawObjectType.contains("企业") || "enterprise".equalsIgnoreCase(rawObjectType) ? "enterprise" : "building";
        Long buildingId = null;
        Long enterpriseId = null;
        if ("enterprise".equals(objectType)) {
            enterpriseId = resolveEnterprise(value(row, "objectName"), longValue(row, "enterpriseId"));
        } else {
            buildingId = resolveBuilding(value(row, "objectName"), longValue(row, "buildingId"));
        }
        Long id = findId("SELECT id FROM device WHERE code = ? AND deleted = 0 LIMIT 1", code);
        Object[] args = {
                name,
                normalizeCode(value(row, "type"), "electric_meter"),
                objectType,
                buildingId,
                enterpriseId,
                defaultString(value(row, "location"), "配电间"),
                normalizeCode(value(row, "communication"), "excel"),
                normalizeCode(value(row, "status"), "online")
        };
        if (id == null) {
            jdbcTemplate.update("INSERT INTO device (code, name, type_code, object_type, building_id, enterprise_id, location, communication_code, online_status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    code, args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7]);
        } else {
            jdbcTemplate.update("UPDATE device SET name = ?, type_code = ?, object_type = ?, building_id = ?, enterprise_id = ?, location = ?, communication_code = ?, online_status_code = ? WHERE id = ?",
                    args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], id);
        }
    }

    private void upsertMeasurePoint(Map<String, String> row) {
        String code = required(row, "code", "测点编码");
        String name = required(row, "name", "测点名称");
        Long deviceId = resolveDevice(value(row, "deviceCode"), longValue(row, "deviceId"));
        Long id = findId("SELECT id FROM measure_point WHERE code = ? AND deleted = 0 LIMIT 1", code);
        Object[] args = {
                name,
                deviceId,
                normalizeCode(value(row, "dataType"), "numeric"),
                defaultString(value(row, "unit"), "kWh"),
                normalizeCode(value(row, "energyType"), "electricity"),
                booleanValue(row, "analysis"),
                booleanValue(row, "check"),
                defaultString(value(row, "collectFrequency"), "hour")
        };
        if (id == null) {
            jdbcTemplate.update("INSERT INTO measure_point (code, name, device_id, data_type_code, unit, energy_type_code, is_analysis_enabled, is_check_enabled, collect_frequency) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    code, args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7]);
        } else {
            jdbcTemplate.update("UPDATE measure_point SET name = ?, device_id = ?, data_type_code = ?, unit = ?, energy_type_code = ?, is_analysis_enabled = ?, is_check_enabled = ?, collect_frequency = ? WHERE id = ?",
                    args[0], args[1], args[2], args[3], args[4], args[5], args[6], args[7], id);
        }
    }

    private void upsertEnergy(long importId, Map<String, String> row, String objectTypeParam, Long buildingIdParam, Long enterpriseIdParam, Set<String> energyKeysInFile, int rowNo) {
        String pointCode = required(row, "pointCode", "测点编码");
        Long pointId = findId("SELECT id FROM measure_point WHERE code = ? AND deleted = 0 LIMIT 1", pointCode);
        if (pointId == null) {
            throw new RowImportException("pointCode", pointCode, "point_not_found", "测点编码不存在");
        }
        LocalDateTime dataTime = parseTime(required(row, "dataTime", "数据时间"));
        BigDecimal value = decimal(row, "value", null);
        if (value == null) {
            throw new RowImportException("value", value(row, "value"), "missing_value", "数据值不能为空或非数字");
        }
        String granularity = normalizeCode(defaultString(value(row, "granularity"), "hour"), "hour");
        String dedupeKey = pointId + "|" + dataTime + "|" + granularity;
        if (!energyKeysInFile.add(dedupeKey)) {
            throw new RowImportException("dataTime", String.valueOf(dataTime), "duplicate", "同一文件内存在重复测点时间数据");
        }
        Map<String, Object> point = jdbcTemplate.queryForMap(
                "SELECT mp.unit, mp.energy_type_code, d.object_type, d.building_id, d.enterprise_id FROM measure_point mp JOIN device d ON d.id = mp.device_id WHERE mp.id = ?",
                pointId);
        String objectType = StringUtils.hasText(objectTypeParam) ? objectTypeParam : String.valueOf(point.get("object_type"));
        Long buildingId = buildingIdParam != null ? buildingIdParam : numberToLong(point.get("building_id"));
        Long enterpriseId = enterpriseIdParam != null ? enterpriseIdParam : numberToLong(point.get("enterprise_id"));
        String unit = defaultString(value(row, "unit"), String.valueOf(point.get("unit")));
        String energyType = normalizeCode(defaultString(value(row, "energyType"), String.valueOf(point.get("energy_type_code"))), "electricity");
        jdbcTemplate.update(
                "INSERT INTO energy_data (measure_point_id, object_type, building_id, enterprise_id, data_time, data_value, unit, energy_type_code, granularity_code, source_code, import_record_id) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'excel', ?) " +
                        "ON DUPLICATE KEY UPDATE data_value = VALUES(data_value), unit = VALUES(unit), energy_type_code = VALUES(energy_type_code), source_code = 'excel', import_record_id = VALUES(import_record_id), updated_at = CURRENT_TIMESTAMP",
                pointId, objectType, buildingId, enterpriseId, Timestamp.valueOf(dataTime), value, unit, energyType, granularity, importId);
    }

    private List<Map<String, String>> parseRows(MultipartFile file) throws Exception {
        String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            return parseWorkbook(file);
        }
        return parseCsv(file);
    }

    private List<Map<String, String>> parseWorkbook(MultipartFile file) throws Exception {
        List<Map<String, String>> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) return rows;
            List<String> headers = new ArrayList<>();
            for (Cell cell : header) headers.add(canonicalHeader(formatter.formatCellValue(cell)));
            for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Map<String, String> item = new LinkedHashMap<>();
                boolean hasValue = false;
                for (int c = 0; c < headers.size(); c++) {
                    String value = formatter.formatCellValue(row.getCell(c)).trim();
                    if (StringUtils.hasText(value)) hasValue = true;
                    item.put(headers.get(c), value);
                }
                if (hasValue) rows.add(item);
            }
        }
        return rows;
    }

    private List<Map<String, String>> parseCsv(MultipartFile file) throws Exception {
        List<Map<String, String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String first = reader.readLine();
            if (first == null) return rows;
            List<String> headers = new ArrayList<>();
            for (String header : splitCsv(first)) headers.add(canonicalHeader(header));
            String line;
            while ((line = reader.readLine()) != null) {
                List<String> values = splitCsv(line);
                Map<String, String> row = new LinkedHashMap<>();
                boolean hasValue = false;
                for (int i = 0; i < headers.size(); i++) {
                    String value = i < values.size() ? values.get(i).trim() : "";
                    if (StringUtils.hasText(value)) hasValue = true;
                    row.put(headers.get(i), value);
                }
                if (hasValue) rows.add(row);
            }
        }
        return rows;
    }

    private List<String> splitCsv(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                result.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        result.add(current.toString());
        return result;
    }

    private String canonicalHeader(String header) {
        String key = header == null ? "" : header.trim().replace("\uFEFF", "");
        Map<String, String> aliases = new HashMap<>();
        putAliases(aliases, "name", "名称", "客户名称", "建筑名称", "企业名称", "设备名称", "测点名称", "name");
        putAliases(aliases, "code", "编号", "编码", "设备编号", "测点编号", "code");
        putAliases(aliases, "pointCode", "测点编码", "pointCode", "measurePointCode");
        putAliases(aliases, "deviceCode", "设备编码", "deviceCode");
        putAliases(aliases, "dataTime", "数据时间", "采集时间", "时间", "dataTime");
        putAliases(aliases, "value", "数据值", "能耗值", "读数", "value", "dataValue");
        putAliases(aliases, "unit", "单位", "unit");
        putAliases(aliases, "energyType", "能源类型", "energyType");
        putAliases(aliases, "granularity", "粒度", "数据粒度", "granularity");
        putAliases(aliases, "type", "类型", "客户类型", "建筑类型", "设备类型", "type");
        putAliases(aliases, "customerName", "客户", "所属客户", "客户名称");
        putAliases(aliases, "objectName", "对象名称", "所属对象", "建筑/企业", "导入对象");
        putAliases(aliases, "objectType", "对象类型", "所属对象类型");
        putAliases(aliases, "area", "面积", "建筑面积", "建筑面积(m2)");
        putAliases(aliases, "floors", "楼层数", "层数");
        putAliases(aliases, "users", "使用人数", "人数");
        putAliases(aliases, "openTime", "开放时间", "运行时间");
        putAliases(aliases, "acType", "空调类型");
        putAliases(aliases, "lightingType", "照明类型");
        putAliases(aliases, "metering", "分项计量");
        putAliases(aliases, "waterMeter", "水表");
        putAliases(aliases, "industry", "行业", "行业类别");
        putAliases(aliases, "product", "产品", "主要产品");
        putAliases(aliases, "outputValue", "产值", "年产值", "年产值(万元)");
        putAliases(aliases, "outputAmount", "产量", "年产量");
        putAliases(aliases, "outputUnit", "产量单位");
        putAliases(aliases, "employees", "员工数", "员工人数");
        putAliases(aliases, "energyTypes", "主要能源");
        putAliases(aliases, "keyDevices", "重点设备");
        putAliases(aliases, "location", "安装位置", "位置");
        putAliases(aliases, "communication", "通讯方式", "通信方式");
        putAliases(aliases, "status", "状态", "在线状态");
        putAliases(aliases, "dataType", "数据类型");
        putAliases(aliases, "analysis", "参与分析");
        putAliases(aliases, "check", "参与体检");
        putAliases(aliases, "collectFrequency", "采集频率");
        putAliases(aliases, "contact", "联系人");
        putAliases(aliases, "phone", "联系电话", "电话");
        putAliases(aliases, "region", "地区", "所在地区");
        putAliases(aliases, "stage", "服务阶段");
        putAliases(aliases, "mode", "合作模式");
        return aliases.getOrDefault(key, aliases.getOrDefault(key.toLowerCase(Locale.ROOT), key));
    }

    private void putAliases(Map<String, String> aliases, String canonical, String... keys) {
        for (String key : keys) {
            aliases.put(key, canonical);
            aliases.put(key.toLowerCase(Locale.ROOT), canonical);
        }
    }

    private void batchInsertErrors(long importId, List<RowError> errors) {
        if (errors.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO import_error (import_record_id, row_no, field_name, raw_value, error_type_code, error_message) VALUES (?, ?, ?, ?, ?, ?)",
                errors,
                100,
                (ps, error) -> {
                    ps.setLong(1, importId);
                    ps.setInt(2, error.rowNo);
                    ps.setString(3, error.fieldName);
                    ps.setString(4, error.rawValue);
                    ps.setString(5, error.errorType);
                    ps.setString(6, error.message);
                });
    }

    private Long resolveCustomer(Map<String, String> row) {
        String name = value(row, "customerName");
        Long id = StringUtils.hasText(name) ? findId("SELECT id FROM customer WHERE name = ? AND deleted = 0 LIMIT 1", name) : null;
        if (id != null) return id;
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM customer WHERE deleted = 0 ORDER BY id LIMIT 1", Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long resolveBuilding(String name, Long fallback) {
        if (fallback != null) return fallback;
        Long id = StringUtils.hasText(name) ? findId("SELECT id FROM building WHERE name = ? AND deleted = 0 LIMIT 1", name) : null;
        if (id != null) return id;
        return firstId("building");
    }

    private Long resolveEnterprise(String name, Long fallback) {
        if (fallback != null) return fallback;
        Long id = StringUtils.hasText(name) ? findId("SELECT id FROM enterprise WHERE name = ? AND deleted = 0 LIMIT 1", name) : null;
        if (id != null) return id;
        return firstId("enterprise");
    }

    private Long resolveDevice(String code, Long fallback) {
        if (fallback != null) return fallback;
        Long id = StringUtils.hasText(code) ? findId("SELECT id FROM device WHERE code = ? AND deleted = 0 LIMIT 1", code) : null;
        if (id != null) return id;
        return firstId("device");
    }

    private Long firstId(String table) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM " + table + " WHERE deleted = 0 ORDER BY id LIMIT 1", Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findId(String sql, Object... args) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class, args);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String required(Map<String, String> row, String key, String label) {
        String value = value(row, key);
        if (!StringUtils.hasText(value)) {
            throw new RowImportException(key, "", "missing_value", label + "不能为空");
        }
        return value;
    }

    private String value(Map<String, String> row, String key) {
        return row.getOrDefault(key, "").trim();
    }

    private String defaultString(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String normalizeCode(String value, String fallback) {
        if (!StringUtils.hasText(value)) return fallback;
        String raw = value.trim();
        Map<String, String> dict = new HashMap<>();
        dict.put("学校", "school");
        dict.put("医院", "hospital");
        dict.put("园区", "park");
        dict.put("企业", "enterprise");
        dict.put("学校教学楼", "school_teaching");
        dict.put("公共建筑", "public");
        dict.put("办公", "office");
        dict.put("机械制造", "machinery");
        dict.put("电子", "electronics");
        dict.put("食品", "food");
        dict.put("电", "electricity");
        dict.put("水", "water");
        dict.put("气", "gas");
        dict.put("智能电表", "electric_meter");
        dict.put("智能水表", "water_meter");
        dict.put("气表", "gas_meter");
        dict.put("空调回路", "ac_loop");
        dict.put("照明回路", "lighting_loop");
        dict.put("空压机", "air_compressor");
        dict.put("水泵", "pump");
        dict.put("网关设备", "gateway");
        dict.put("环境传感器", "environment_sensor");
        dict.put("分体空调", "split");
        dict.put("多联机", "vrf");
        dict.put("中央空调", "central");
        dict.put("普通照明", "normal");
        dict.put("智能照明", "smart");
        dict.put("混合", "mixed");
        dict.put("在线", "online");
        dict.put("离线", "offline");
        dict.put("未知", "unknown");
        dict.put("小时", "hour");
        dict.put("日", "day");
        dict.put("月", "month");
        dict.put("数值", "numeric");
        dict.put("状态", "status");
        dict.put("初访", "first_visit");
        dict.put("体检", "checking");
        dict.put("方案", "proposal");
        dict.put("改造", "retrofit");
        return dict.getOrDefault(raw, raw.toLowerCase(Locale.ROOT));
    }

    private BigDecimal decimal(Map<String, String> row, String key, BigDecimal fallback) {
        String value = value(row, key);
        if (!StringUtils.hasText(value)) return fallback;
        try {
            return new BigDecimal(value.replace(",", ""));
        } catch (NumberFormatException ex) {
            if (fallback == null) return null;
            throw new RowImportException(key, value, "parse_error", key + "不是有效数字");
        }
    }

    private Integer integer(Map<String, String> row, String key, Integer fallback) {
        BigDecimal value = decimal(row, key, null);
        return value == null ? fallback : value.intValue();
    }

    private Long longValue(Map<String, String> row, String key) {
        BigDecimal value = decimal(row, key, null);
        return value == null ? null : value.longValue();
    }

    private boolean booleanValue(Map<String, String> row, String key) {
        String value = value(row, key);
        return Arrays.asList("1", "true", "yes", "是", "有", "启用", "参与").contains(value.toLowerCase(Locale.ROOT));
    }

    private LocalDateTime parseTime(String value) {
        List<DateTimeFormatter> formatters = Arrays.asList(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
                DateTimeFormatter.ofPattern("yyyy/M/d H:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy/M/d H:mm"));
        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDateTime.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
            }
        }
        try {
            return LocalDate.parse(value).atTime(LocalTime.MIN);
        } catch (DateTimeParseException ex) {
            throw new RowImportException("dataTime", value, "parse_error", "数据时间格式不正确");
        }
    }

    private Long numberToLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private String normalizeImportType(String importType) {
        if (!StringUtils.hasText(importType)) return "energy_data";
        String raw = importType.trim();
        Map<String, String> map = new HashMap<>();
        map.put("客户档案", "customer");
        map.put("建筑档案", "building");
        map.put("企业档案", "enterprise");
        map.put("设备台账", "device");
        map.put("测点配置", "measure_point");
        map.put("能耗数据", "energy_data");
        return map.getOrDefault(raw, raw);
    }

    public static class RowError {
        public final int rowNo;
        public final String fieldName;
        public final String rawValue;
        public final String errorType;
        public final String message;

        RowError(int rowNo, String fieldName, String rawValue, String errorType, String message) {
            this.rowNo = rowNo;
            this.fieldName = fieldName;
            this.rawValue = rawValue;
            this.errorType = errorType;
            this.message = message;
        }
    }

    private static class RowImportException extends RuntimeException {
        final String fieldName;
        final String rawValue;
        final String errorType;

        RowImportException(String fieldName, String rawValue, String errorType, String message) {
            super(message);
            this.fieldName = fieldName;
            this.rawValue = rawValue;
            this.errorType = errorType;
        }
    }
}
