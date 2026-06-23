package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;

public class V6__seed_p0_import_quality_analysis extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        seedP0ImportRecords(context);
        seedAdditionalEnergy(context);
        seedDailyStats(context);
        seedP0QualityChecks(context);
        seedAdditionalCarbonFactors(context);
    }

    private void seedP0ImportRecords(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO import_record (batch_no, file_name, import_type_code, object_type, building_id, enterprise_id, total_rows, success_rows, failed_rows, status_code, started_at, finished_at, operator_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 3)")) {
            insertImport(ps, "IMP202506180001", "客户建筑企业基础档案.csv", "customer", null, null, null, 11, 11, 0, "success", 9);
            insertImport(ps, "IMP202506180002", "设备与测点配置.csv", "measure_point", null, null, null, 70, 67, 3, "quality_pending", 10);
            insertImport(ps, "IMP202506180003", "机械制造企业小时能耗.csv", "energy_data", "enterprise", null, 1L, 720, 716, 4, "quality_pending", 11);
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO import_error (import_record_id, row_no, field_name, raw_value, error_type_code, error_message) VALUES ((SELECT id FROM import_record WHERE batch_no = ?), ?, ?, ?, ?, ?)")) {
            insertError(ps, "IMP202506180002", 18, "设备编码", "DEV-404", "point_not_found", "设备编码不存在，测点无法绑定");
            insertError(ps, "IMP202506180002", 39, "测点编码", "", "missing_value", "测点编码不能为空");
            insertError(ps, "IMP202506180002", 52, "单位", "吨", "unit_mismatch", "单位与能源类型不匹配");
            insertError(ps, "IMP202506180003", 126, "测点编码", "UNKNOWN-POINT", "point_not_found", "测点编码不存在");
            insertError(ps, "IMP202506180003", 188, "数据值", "", "missing_value", "能耗数据不能为空");
            insertError(ps, "IMP202506180003", 301, "数据时间", "2025/02/31 10:00", "parse_error", "数据时间格式错误");
            insertError(ps, "IMP202506180003", 455, "数据时间", "2025-02-10 08:00", "duplicate", "同一测点同一小时重复");
            ps.executeBatch();
        }
    }

    private void insertImport(PreparedStatement ps, String batchNo, String fileName, String type, String objectType, Long buildingId, Long enterpriseId, int total, int success, int failed, String status, int hour) throws Exception {
        ps.setString(1, batchNo);
        ps.setString(2, fileName);
        ps.setString(3, type);
        ps.setString(4, objectType);
        if (buildingId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, buildingId);
        if (enterpriseId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, enterpriseId);
        ps.setInt(7, total);
        ps.setInt(8, success);
        ps.setInt(9, failed);
        ps.setString(10, status);
        ps.setTimestamp(11, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, hour, 0)));
        ps.setTimestamp(12, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, hour, 25)));
        ps.addBatch();
    }

    private void insertError(PreparedStatement ps, String batchNo, int rowNo, String field, String rawValue, String type, String message) throws Exception {
        ps.setString(1, batchNo);
        ps.setInt(2, rowNo);
        ps.setString(3, field);
        ps.setString(4, rawValue);
        ps.setString(5, type);
        ps.setString(6, message);
        ps.addBatch();
    }

    private void seedAdditionalEnergy(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO energy_data (measure_point_id, object_type, building_id, enterprise_id, data_time, data_value, unit, energy_type_code, granularity_code, source_code, import_record_id) VALUES (?, 'enterprise', NULL, 1, ?, ?, ?, ?, 'hour', 'excel', (SELECT id FROM import_record WHERE batch_no = 'IMP202506180003'))")) {
            LocalDateTime start = LocalDateTime.of(2025, 2, 1, 0, 0);
            for (int i = 0; i < 24 * 14; i++) {
                LocalDateTime time = start.plusHours(i);
                int hour = time.getHour();
                double electricity = 145 + (hour >= 8 && hour <= 20 ? 118 : 42) + Math.sin(i / 5.0) * 22;
                if (i == 120) electricity = 980;
                if (i == 260) electricity = -35;
                ps.setLong(1, 13L);
                ps.setTimestamp(2, Timestamp.valueOf(time));
                ps.setDouble(3, Math.round(electricity * 10) / 10.0);
                ps.setString(4, i == 80 ? "m3" : "kWh");
                ps.setString(5, "electricity");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedDailyStats(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO energy_daily_stat (object_type, building_id, enterprise_id, stat_date, electricity, water, gas, carbon, energy_cost) " +
                        "SELECT object_type, building_id, enterprise_id, DATE(data_time), " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'gas' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value * 0.0005703 WHEN energy_type_code = 'water' THEN data_value * 0.000168 WHEN energy_type_code = 'gas' THEN data_value * 0.0021622 ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value * 0.82 WHEN energy_type_code = 'water' THEN data_value * 4.2 WHEN energy_type_code = 'gas' THEN data_value * 3.4 ELSE 0 END) " +
                        "FROM energy_data WHERE deleted = 0 GROUP BY object_type, building_id, enterprise_id, DATE(data_time)")) {
            ps.executeUpdate();
        }
    }

    private void seedP0QualityChecks(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO data_quality_check (id, check_no, import_record_id, object_type, building_id, enterprise_id, score, grade_code, status_code, checked_at) VALUES (?, ?, (SELECT id FROM import_record WHERE batch_no = ?), ?, ?, ?, ?, ?, 'completed', ?)")) {
            insertCheck(ps, 2L, "DQ202506180002", "IMP202506180002", null, null, null, 78, "C", 12);
            insertCheck(ps, 3L, "DQ202506180003", "IMP202506180003", "enterprise", null, 1L, 71, "C", 13);
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO data_quality_issue (quality_check_id, issue_code, issue_type_code, measure_point_id, data_time, severity_code, basis, suggestion, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'pending')")) {
            insertIssue(ps, 2L, "DQI-P0-001", "point_not_found", null, null, "serious", "设备 DEV-404 不存在，测点无法绑定", "先补建设备台账后重新导入测点");
            insertIssue(ps, 2L, "DQI-P0-002", "missing_value", null, null, "medium", "测点编码为空", "补齐测点编码并保持唯一");
            insertIssue(ps, 3L, "DQI-P0-003", "spike", 13L, LocalDateTime.of(2025, 2, 6, 0, 0), "medium", "当前小时用电较上一小时突增超过2.5倍", "核查生产排班、倍率或采集异常");
            insertIssue(ps, 3L, "DQI-P0-004", "negative_value", 13L, LocalDateTime.of(2025, 2, 11, 20, 0), "serious", "小时用电出现负值 -35kWh", "核查表计方向和源文件");
            insertIssue(ps, 3L, "DQI-P0-005", "unit_mismatch", 13L, LocalDateTime.of(2025, 2, 4, 8, 0), "medium", "电能测点单位被导入为 m3", "修正模板单位为 kWh");
            insertIssue(ps, 3L, "DQI-P0-006", "duplicate", 13L, LocalDateTime.of(2025, 2, 10, 8, 0), "medium", "同一测点同一小时重复", "删除重复行或确认覆盖策略");
            ps.executeBatch();
        }
    }

    private void insertCheck(PreparedStatement ps, Long id, String checkNo, String batchNo, String objectType, Long buildingId, Long enterpriseId, int score, String grade, int hour) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, checkNo);
        ps.setString(3, batchNo);
        ps.setString(4, objectType);
        if (buildingId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, buildingId);
        if (enterpriseId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, enterpriseId);
        ps.setInt(7, score);
        ps.setString(8, grade);
        ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, hour, 0)));
        ps.addBatch();
    }

    private void insertIssue(PreparedStatement ps, Long checkId, String code, String type, Long pointId, LocalDateTime time, String severity, String basis, String suggestion) throws Exception {
        ps.setLong(1, checkId);
        ps.setString(2, code);
        ps.setString(3, type);
        if (pointId == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, pointId);
        if (time == null) ps.setNull(5, java.sql.Types.TIMESTAMP); else ps.setTimestamp(5, Timestamp.valueOf(time));
        ps.setString(6, severity);
        ps.setString(7, basis);
        ps.setString(8, suggestion);
        ps.addBatch();
    }

    private void seedAdditionalCarbonFactors(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement(
                "INSERT INTO carbon_factor (energy_type_code, factor_value, factor_unit, region_code, source, effective_date, expiry_date, status_code) VALUES (?, ?, ?, ?, ?, '2025-01-01', '2025-12-31', 'enabled')")) {
            Object[][] rows = {
                    {"steam", 0.110000, "kgCO2/kg", "national", "默认估算因子"},
                    {"compressed_air", 0.090000, "kgCO2/m3", "national", "默认估算因子"},
                    {"heat", 0.034120, "kgCO2/MJ", "national", "默认估算因子"}
            };
            for (Object[] row : rows) {
                ps.setString(1, (String) row[0]);
                ps.setDouble(2, (Double) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setString(5, (String) row[4]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
