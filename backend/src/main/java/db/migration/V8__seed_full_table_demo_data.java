package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class V8__seed_full_table_demo_data extends BaseJavaMigration {
    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> roleIds = new ArrayList<>();
    private final List<Long> menuIds = new ArrayList<>();
    private final List<Long> fileIds = new ArrayList<>();
    private final List<Long> customerIds = new ArrayList<>();
    private final List<Long> buildingIds = new ArrayList<>();
    private final List<Long> enterpriseIds = new ArrayList<>();
    private final List<Long> deviceIds = new ArrayList<>();
    private final List<Long> pointIds = new ArrayList<>();
    private final List<Long> importIds = new ArrayList<>();
    private final List<Long> qualityIds = new ArrayList<>();
    private final List<Long> ruleIds = new ArrayList<>();
    private final List<Long> taskIds = new ArrayList<>();
    private final List<Long> alertIds = new ArrayList<>();
    private final List<Long> profileIds = new ArrayList<>();
    private final List<Long> reportIds = new ArrayList<>();
    private final List<Long> projectIds = new ArrayList<>();
    private final Map<Long, String> pointEnergyType = new HashMap<>();
    private final Map<Long, String> pointUnit = new HashMap<>();
    private final Map<Long, String> pointObjectType = new HashMap<>();
    private final Map<Long, Long> pointBuilding = new HashMap<>();
    private final Map<Long, Long> pointEnterprise = new HashMap<>();

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        seedDictionaries(connection);
        seedUsersRolesMenus(connection);
        seedArchives(connection);
        seedDevicesAndPoints(connection);
        seedFiles(connection);
        seedImportsAndErrors(connection);
        seedEnergy(connection);
        seedProduction(connection);
        seedQuality(connection);
        seedRules(connection);
        seedChecksAlertsProfilesReportsProjects(connection);
        seedCarbonFactors(connection);
        seedOperationLogs(connection);
    }

    private void seedDictionaries(Connection c) throws Exception {
        String[] typeCodes = {"demo8_import_source", "demo8_benchmark_level", "demo8_service_package", "demo8_audit_status", "demo8_project_stage"};
        String[] typeNames = {"演示导入来源", "演示对标等级", "演示服务包", "演示审核状态", "演示项目阶段"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO dict_type (code, name, status_code, remark) VALUES (?, ?, 'enabled', 'V8演示扩展字典')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < typeCodes.length; i++) {
                ps.setString(1, typeCodes[i]);
                ps.setString(2, typeNames[i]);
                ps.executeUpdate();
                long dictTypeId = generatedId(ps);
                insertDictItems(c, dictTypeId, i);
            }
        }
    }

    private void insertDictItems(Connection c, long dictTypeId, int group) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO dict_item (dict_type_id, code, name, sort_order, status_code, remark) VALUES (?, ?, ?, ?, 'enabled', 'V8演示字典项')")) {
            for (int i = 1; i <= 20; i++) {
                ps.setLong(1, dictTypeId);
                ps.setString(2, "demo8_" + group + "_" + i);
                ps.setString(3, "演示字典项" + (group + 1) + "-" + i);
                ps.setInt(4, i);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedUsersRolesMenus(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_role (code, name, status_code, remark) VALUES (?, ?, 'enabled', ?)", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 12; i++) {
                ps.setString(1, "demo8_role_" + i);
                ps.setString(2, "演示角色" + i);
                ps.setString(3, "V8新增角色，用于权限和操作日志演示");
                ps.executeUpdate();
                roleIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_user (username, password_hash, real_name, phone, email, status_code, last_login_at, remark) VALUES (?, '123456', ?, ?, ?, 'enabled', ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 120; i++) {
                ps.setString(1, "demo8_user_" + i);
                ps.setString(2, "演示用户" + i);
                ps.setString(3, "1398" + String.format("%07d", i));
                ps.setString(4, "demo8_user_" + i + "@zkenergy.local");
                ps.setTimestamp(5, ts(2026, 6, (i % 18) + 1, 8 + (i % 10), 0));
                ps.setString(6, "V8新增用户");
                ps.executeUpdate();
                userIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_user_role (user_id, role_id, remark) VALUES (?, ?, 'V8用户角色关联')")) {
            for (int i = 0; i < userIds.size(); i++) {
                ps.setLong(1, userIds.get(i));
                ps.setLong(2, roleIds.get(i % roleIds.size()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        long parentId;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_menu (code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark) VALUES ('demo8_hidden_root', '演示隐藏菜单', NULL, '/demo8', '', 'Folder', 99, 0, 'enabled', 'V8隐藏菜单根节点')", Statement.RETURN_GENERATED_KEYS)) {
            ps.executeUpdate();
            parentId = generatedId(ps);
            menuIds.add(parentId);
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_menu (code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code, remark) VALUES (?, ?, ?, ?, ?, ?, ?, 0, 'enabled', 'V8隐藏菜单')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 40; i++) {
                ps.setString(1, "demo8_hidden_" + i);
                ps.setString(2, "演示隐藏菜单" + i);
                ps.setLong(3, parentId);
                ps.setString(4, "/demo8/hidden-" + i);
                ps.setString(5, "Demo8Hidden" + i);
                ps.setString(6, i % 2 == 0 ? "Document" : "Setting");
                ps.setInt(7, i);
                ps.executeUpdate();
                menuIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO sys_role_menu (role_id, menu_id, remark) VALUES (?, ?, 'V8角色菜单关联')")) {
            for (Long roleId : roleIds) {
                for (Long menuId : menuIds) {
                    ps.setLong(1, roleId);
                    ps.setLong(2, menuId);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void seedArchives(Connection c) throws Exception {
        String[] customerTypes = {"school", "hospital", "park", "enterprise", "government", "commercial"};
        String[] stages = {"first_visit", "checking", "proposal", "implementation", "hosting"};
        String[] modes = {"check", "retrofit", "emc", "hosting", "service"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO customer (name, type_code, region_province, region_city, region_district, address, contact_name, contact_phone, contact_email, service_stage_code, cooperation_mode_code, remark) VALUES (?, ?, '浙江省', ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量客户')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 120; i++) {
                ps.setString(1, "DEMO8客户" + String.format("%03d", i));
                ps.setString(2, customerTypes[i % customerTypes.length]);
                ps.setString(3, i % 3 == 0 ? "杭州市" : i % 3 == 1 ? "宁波市" : "绍兴市");
                ps.setString(4, "演示区" + (i % 12 + 1));
                ps.setString(5, "演示路" + i + "号");
                ps.setString(6, "联系人" + i);
                ps.setString(7, "1388" + String.format("%07d", i));
                ps.setString(8, "customer" + i + "@demo8.local");
                ps.setString(9, stages[i % stages.length]);
                ps.setString(10, modes[i % modes.length]);
                ps.executeUpdate();
                customerIds.add(generatedId(ps));
            }
        }
        String[] buildingTypes = {"school_teaching", "public", "hospital", "office", "commercial", "venue"};
        String[] acTypes = {"split", "vrf", "central"};
        String[] lightingTypes = {"normal", "smart", "mixed"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO building (customer_id, name, type_code, area, floors, user_count, open_time, ac_type_code, lighting_type_code, has_sub_metering, has_water_meter, longitude, latitude, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量建筑')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 160; i++) {
                ps.setLong(1, customerIds.get(i % customerIds.size()));
                ps.setString(2, "DEMO8建筑" + String.format("%03d", i));
                ps.setString(3, buildingTypes[i % buildingTypes.length]);
                ps.setBigDecimal(4, bd(6000 + i * 95));
                ps.setInt(5, 3 + i % 22);
                ps.setInt(6, 120 + i * 8);
                ps.setString(7, i % 5 == 0 ? "全天" : "08:00-20:00");
                ps.setString(8, acTypes[i % acTypes.length]);
                ps.setString(9, lightingTypes[i % lightingTypes.length]);
                ps.setBoolean(10, i % 3 != 0);
                ps.setBoolean(11, i % 4 != 0);
                ps.setBigDecimal(12, bd(121.10 + i * 0.001));
                ps.setBigDecimal(13, bd(29.10 + i * 0.001));
                ps.executeUpdate();
                buildingIds.add(generatedId(ps));
            }
        }
        String[] industries = {"machinery", "electronics", "food", "textile", "chemical", "other"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO enterprise (customer_id, name, industry_code, product, output_value, output_amount, output_unit, area, employee_count, energy_types, key_devices, is_key_energy_user, has_carbon_service_demand, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量企业')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 120; i++) {
                ps.setLong(1, customerIds.get((i * 2) % customerIds.size()));
                ps.setString(2, "DEMO8企业" + String.format("%03d", i));
                ps.setString(3, industries[i % industries.length]);
                ps.setString(4, i % 3 == 0 ? "精密零部件" : i % 3 == 1 ? "控制板" : "食品包装");
                ps.setBigDecimal(5, bd(3500 + i * 120));
                ps.setBigDecimal(6, bd(60 + i * 2));
                ps.setString(7, i % 4 == 0 ? "万吨" : "万件");
                ps.setBigDecimal(8, bd(8000 + i * 80));
                ps.setInt(9, 80 + i * 3);
                ps.setString(10, i % 3 == 0 ? "电、水、气" : "电、水、压缩空气");
                ps.setString(11, "空压机、冷却塔、生产线" + i);
                ps.setBoolean(12, i % 5 == 0);
                ps.setBoolean(13, i % 2 == 0);
                ps.executeUpdate();
                enterpriseIds.add(generatedId(ps));
            }
        }
    }

    private void seedDevicesAndPoints(Connection c) throws Exception {
        String[] deviceTypes = {"electric_meter", "water_meter", "gas_meter", "ac_loop", "lighting_loop", "air_compressor", "pump", "gateway", "environment_sensor"};
        String[] comms = {"excel", "api", "mqtt"};
        String[] statuses = {"online", "offline", "unknown"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO device (code, name, type_code, object_type, building_id, enterprise_id, location, communication_code, online_status_code, manufacturer, model, install_date, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '振坤能源', ?, ?, 'V8批量设备')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 320; i++) {
                boolean isBuilding = i % 2 == 0;
                String type = deviceTypes[i % deviceTypes.length];
                ps.setString(1, "DEMO8-DEV-" + String.format("%04d", i));
                ps.setString(2, "DEMO8" + (isBuilding ? "建筑" : "企业") + "设备" + i);
                ps.setString(3, type);
                ps.setString(4, isBuilding ? "building" : "enterprise");
                if (isBuilding) {
                    ps.setLong(5, buildingIds.get(i % buildingIds.size()));
                    ps.setNull(6, java.sql.Types.BIGINT);
                } else {
                    ps.setNull(5, java.sql.Types.BIGINT);
                    ps.setLong(6, enterpriseIds.get(i % enterpriseIds.size()));
                }
                ps.setString(7, isBuilding ? ((i % 20) + 1) + "楼配电间" : ((i % 12) + 1) + "号车间");
                ps.setString(8, comms[i % comms.length]);
                ps.setString(9, statuses[i % statuses.length]);
                ps.setString(10, "ZK-DEMO8-" + type);
                ps.setDate(11, Date.valueOf(LocalDate.of(2025, (i % 12) + 1, (i % 25) + 1)));
                ps.executeUpdate();
                deviceIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO measure_point (code, name, device_id, data_type_code, unit, energy_type_code, point_usage_code, is_analysis_enabled, is_check_enabled, collect_frequency, sort_order, remark) VALUES (?, ?, ?, 'numeric', ?, ?, ?, 1, 1, 'hour', ?, 'V8批量测点')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 640; i++) {
                long deviceId = deviceIds.get(i % deviceIds.size());
                String energy = i % 5 == 0 ? "gas" : i % 3 == 0 ? "water" : "electricity";
                String unit = "water".equals(energy) || "gas".equals(energy) ? "m3" : "kWh";
                ps.setString(1, "DEMO8-POINT-" + String.format("%04d", i));
                ps.setString(2, "DEMO8测点" + i + ("water".equals(energy) ? "累计水量" : "gas".equals(energy) ? "累计气量" : "累计电量"));
                ps.setLong(3, deviceId);
                ps.setString(4, unit);
                ps.setString(5, energy);
                ps.setString(6, i % 4 == 0 ? "check" : "analysis");
                ps.setInt(7, i);
                ps.executeUpdate();
                long pointId = generatedId(ps);
                pointIds.add(pointId);
                pointEnergyType.put(pointId, energy);
                pointUnit.put(pointId, unit);
                Map<String, Object> object = queryOne(c, "SELECT object_type, building_id, enterprise_id FROM device WHERE id = " + deviceId);
                pointObjectType.put(pointId, String.valueOf(object.get("object_type")));
                pointBuilding.put(pointId, asLong(object.get("building_id")));
                pointEnterprise.put(pointId, asLong(object.get("enterprise_id")));
            }
        }
    }

    private void seedFiles(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO file_resource (file_name, original_name, file_type, file_size, storage_path, business_type_code, uploader_id, remark) VALUES (?, ?, ?, ?, ?, ?, ?, 'V8批量文件')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 220; i++) {
                String ext = i % 4 == 0 ? "pdf" : i % 4 == 1 ? "xlsx" : i % 4 == 2 ? "csv" : "docx";
                ps.setString(1, "demo8-file-" + i + "." + ext);
                ps.setString(2, "DEMO8演示文件" + i + "." + ext);
                ps.setString(3, ext);
                ps.setLong(4, 12000L + i * 307L);
                ps.setString(5, "/files/demo8/demo8-file-" + i + "." + ext);
                ps.setString(6, i % 3 == 0 ? "report" : "import");
                ps.setLong(7, userIds.get(i % userIds.size()));
                ps.executeUpdate();
                fileIds.add(generatedId(ps));
            }
        }
    }

    private void seedImportsAndErrors(Connection c) throws Exception {
        String[] importTypes = {"customer", "building", "enterprise", "device", "measure_point", "energy_data"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO import_record (batch_no, file_name, import_type_code, object_type, building_id, enterprise_id, file_resource_id, total_rows, success_rows, failed_rows, status_code, started_at, finished_at, operator_id, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量导入批次')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 140; i++) {
                boolean buildingMode = i % 2 == 0;
                String importType = importTypes[i % importTypes.length];
                int failed = i % 7;
                int total = 300 + i * 3;
                ps.setString(1, "IMP-DEMO8-" + String.format("%04d", i));
                ps.setString(2, "DEMO8导入文件" + i + (i % 2 == 0 ? ".xlsx" : ".csv"));
                ps.setString(3, importType);
                ps.setString(4, "energy_data".equals(importType) ? (buildingMode ? "building" : "enterprise") : null);
                if ("energy_data".equals(importType) && buildingMode) ps.setLong(5, buildingIds.get(i % buildingIds.size())); else ps.setNull(5, java.sql.Types.BIGINT);
                if ("energy_data".equals(importType) && !buildingMode) ps.setLong(6, enterpriseIds.get(i % enterpriseIds.size())); else ps.setNull(6, java.sql.Types.BIGINT);
                ps.setLong(7, fileIds.get(i % fileIds.size()));
                ps.setInt(8, total);
                ps.setInt(9, total - failed);
                ps.setInt(10, failed);
                ps.setString(11, failed == 0 ? "success" : "quality_pending");
                ps.setTimestamp(12, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 9, 0));
                ps.setTimestamp(13, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 9, 20));
                ps.setLong(14, userIds.get(i % userIds.size()));
                ps.executeUpdate();
                importIds.add(generatedId(ps));
            }
        }
        String[] errorTypes = {"point_not_found", "missing_value", "negative_value", "duplicate", "unit_mismatch", "spike", "continuity_gap"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO import_error (import_record_id, row_no, field_name, raw_value, error_type_code, error_message, remark) VALUES (?, ?, ?, ?, ?, ?, 'V8批量导入错误')")) {
            for (int i = 1; i <= 220; i++) {
                String type = errorTypes[i % errorTypes.length];
                ps.setLong(1, importIds.get(i % importIds.size()));
                ps.setInt(2, 10 + i);
                ps.setString(3, i % 2 == 0 ? "测点编码" : "数据值");
                ps.setString(4, i % 2 == 0 ? "DEMO8-UNKNOWN-" + i : String.valueOf(-i));
                ps.setString(5, type);
                ps.setString(6, "V8模拟导入错误：" + type);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedEnergy(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_data (measure_point_id, object_type, building_id, enterprise_id, data_time, data_value, unit, energy_type_code, granularity_code, source_code, import_record_id, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'hour', 'excel', ?, 'V8批量原始能耗')")) {
            int inserted = 0;
            for (int p = 0; p < pointIds.size() && inserted < 12000; p++) {
                long pointId = pointIds.get(p);
                for (int h = 0; h < 24 && inserted < 12000; h++) {
                    LocalDateTime time = LocalDateTime.of(2026, ((p % 6) + 1), ((p % 20) + 1), h, 0);
                    String energy = pointEnergyType.get(pointId);
                    double base = "electricity".equals(energy) ? 80 + (p % 30) * 3 : "water".equals(energy) ? 2 + (p % 12) * 0.5 : 8 + (p % 10);
                    double value = base + (h >= 8 && h <= 20 ? base * 0.55 : base * 0.12) + (h % 5);
                    ps.setLong(1, pointId);
                    ps.setString(2, pointObjectType.get(pointId));
                    setLongOrNull(ps, 3, pointBuilding.get(pointId));
                    setLongOrNull(ps, 4, pointEnterprise.get(pointId));
                    ps.setTimestamp(5, Timestamp.valueOf(time));
                    ps.setBigDecimal(6, bd(value));
                    ps.setString(7, pointUnit.get(pointId));
                    ps.setString(8, energy);
                    ps.setLong(9, importIds.get(inserted % importIds.size()));
                    ps.addBatch();
                    inserted++;
                }
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_daily_stat (object_type, building_id, enterprise_id, stat_date, electricity, water, gas, carbon, energy_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量日统计') ON DUPLICATE KEY UPDATE electricity = VALUES(electricity), water = VALUES(water), gas = VALUES(gas), carbon = VALUES(carbon), energy_cost = VALUES(energy_cost)")) {
            int count = 0;
            for (Long buildingId : buildingIds) {
                if (count++ >= 180) break;
                for (int d = 1; d <= 3; d++) insertDaily(ps, "building", buildingId, null, d, count);
            }
            for (Long enterpriseId : enterpriseIds) {
                if (count++ >= 360) break;
                for (int d = 1; d <= 3; d++) insertDaily(ps, "enterprise", null, enterpriseId, d, count);
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_monthly_stat (object_type, building_id, enterprise_id, stat_month, electricity, water, gas, carbon, energy_cost, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量月统计') ON DUPLICATE KEY UPDATE electricity = VALUES(electricity), water = VALUES(water), gas = VALUES(gas), carbon = VALUES(carbon), energy_cost = VALUES(energy_cost)")) {
            int idx = 0;
            for (Long buildingId : buildingIds) {
                for (int m = 1; m <= 6; m++) insertMonthly(ps, "building", buildingId, null, m, ++idx);
            }
            for (Long enterpriseId : enterpriseIds) {
                for (int m = 1; m <= 6; m++) insertMonthly(ps, "enterprise", null, enterpriseId, m, ++idx);
            }
            ps.executeBatch();
        }
    }

    private void seedProduction(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO enterprise_production_data (enterprise_id, stat_month, output_value, output_amount, output_unit, remark) VALUES (?, ?, ?, ?, ?, 'V8批量企业产量') ON DUPLICATE KEY UPDATE output_value = VALUES(output_value), output_amount = VALUES(output_amount), output_unit = VALUES(output_unit)")) {
            int i = 0;
            for (Long enterpriseId : enterpriseIds) {
                for (int m = 1; m <= 12; m++) {
                    ps.setLong(1, enterpriseId);
                    ps.setString(2, "2026-" + String.format("%02d", m));
                    ps.setBigDecimal(3, bd(480 + i * 7 + m * 15));
                    ps.setBigDecimal(4, bd(30 + i * 0.5 + m));
                    ps.setString(5, i % 3 == 0 ? "万吨" : "万件");
                    ps.addBatch();
                }
                i++;
            }
            ps.executeBatch();
        }
    }

    private void seedQuality(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO data_quality_check (check_no, import_record_id, object_type, building_id, enterprise_id, score, grade_code, status_code, checked_at, remark) VALUES (?, ?, ?, ?, ?, ?, ?, 'completed', ?, 'V8批量质量检查')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 140; i++) {
                boolean buildingMode = i % 2 == 0;
                int score = 55 + (i % 45);
                ps.setString(1, "DQ-DEMO8-" + String.format("%04d", i));
                ps.setLong(2, importIds.get(i % importIds.size()));
                ps.setString(3, buildingMode ? "building" : "enterprise");
                if (buildingMode) ps.setLong(4, buildingIds.get(i % buildingIds.size())); else ps.setNull(4, java.sql.Types.BIGINT);
                if (!buildingMode) ps.setLong(5, enterpriseIds.get(i % enterpriseIds.size())); else ps.setNull(5, java.sql.Types.BIGINT);
                ps.setInt(6, score);
                ps.setString(7, grade(score));
                ps.setTimestamp(8, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 10, 0));
                ps.executeUpdate();
                qualityIds.add(generatedId(ps));
            }
        }
        String[] issueTypes = {"missing_value", "unit_mismatch", "spike", "duplicate", "negative_value", "point_not_found", "granularity_mixed", "continuity_gap"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO data_quality_issue (quality_check_id, issue_code, issue_type_code, measure_point_id, data_time, severity_code, basis, suggestion, status_code, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量质量问题')")) {
            for (int i = 1; i <= 650; i++) {
                String type = issueTypes[i % issueTypes.length];
                ps.setLong(1, qualityIds.get(i % qualityIds.size()));
                ps.setString(2, "DQI-DEMO8-" + String.format("%05d", i));
                ps.setString(3, type);
                ps.setLong(4, pointIds.get(i % pointIds.size()));
                ps.setTimestamp(5, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, i % 24, 0));
                ps.setString(6, i % 5 == 0 ? "serious" : i % 3 == 0 ? "medium" : "normal");
                ps.setString(7, "V8模拟质量问题：" + type);
                ps.setString(8, "建议核查源文件、测点映射或采集链路");
                ps.setString(9, i % 6 == 0 ? "processed" : i % 7 == 0 ? "ignored" : "pending");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedRules(Connection c) throws Exception {
        String[] categories = {"electricity", "water", "building", "enterprise"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO diagnosis_rule (code, name, category_code, object_scope_code, energy_type_code, logic_text, threshold_value, threshold_unit, enabled, severity_code, suggestion_template, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, 'V8批量诊断规则')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 80; i++) {
                String category = categories[i % categories.length];
                ps.setString(1, "D8R" + String.format("%03d", i));
                ps.setString(2, "DEMO8诊断规则" + i);
                ps.setString(3, category);
                ps.setString(4, "building".equals(category) ? "building" : "enterprise".equals(category) ? "enterprise" : "all");
                ps.setString(5, "water".equals(category) ? "water" : "electricity");
                ps.setString(6, "V8模拟判断逻辑：连续周期指标超过阈值");
                ps.setBigDecimal(7, bd(10 + i));
                ps.setString(8, i % 2 == 0 ? "%" : "kWh");
                ps.setString(9, i % 4 == 0 ? "serious" : i % 3 == 0 ? "medium" : "normal");
                ps.setString(10, "建议结合现场运行策略进行复核");
                ps.executeUpdate();
                ruleIds.add(generatedId(ps));
            }
        }
        ruleIds.addAll(queryIds(c, "SELECT id FROM diagnosis_rule WHERE deleted = 0 ORDER BY id LIMIT 30"));
    }

    private void seedChecksAlertsProfilesReportsProjects(Connection c) throws Exception {
        seedCheckTasks(c);
        seedCheckResultsAndHits(c);
        seedAlerts(c);
        seedProfiles(c);
        seedReports(c);
        seedProjects(c);
    }

    private void seedCheckTasks(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO check_task (task_no, name, object_type, building_id, enterprise_id, start_date, end_date, quality_check_id, status_code, score, grade_code, started_at, finished_at, creator_id, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量体检任务')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 140; i++) {
                boolean buildingMode = i % 2 == 0;
                int score = 58 + (i % 38);
                ps.setString(1, "TASK-DEMO8-" + String.format("%04d", i));
                ps.setString(2, "DEMO8" + (buildingMode ? "建筑" : "企业") + "能效体检任务" + i);
                ps.setString(3, buildingMode ? "building" : "enterprise");
                if (buildingMode) ps.setLong(4, buildingIds.get(i % buildingIds.size())); else ps.setNull(4, java.sql.Types.BIGINT);
                if (!buildingMode) ps.setLong(5, enterpriseIds.get(i % enterpriseIds.size())); else ps.setNull(5, java.sql.Types.BIGINT);
                ps.setDate(6, Date.valueOf(LocalDate.of(2026, 1, 1)));
                ps.setDate(7, Date.valueOf(LocalDate.of(2026, 12, 31)));
                ps.setLong(8, qualityIds.get(i % qualityIds.size()));
                ps.setString(9, i % 5 == 0 ? "reported" : "completed");
                ps.setInt(10, score);
                ps.setString(11, grade(score));
                ps.setTimestamp(12, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 11, 0));
                ps.setTimestamp(13, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 12, 0));
                ps.setLong(14, userIds.get(i % userIds.size()));
                ps.executeUpdate();
                taskIds.add(generatedId(ps));
            }
        }
    }

    private void seedCheckResultsAndHits(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO check_result (check_task_id, score, grade_code, quality_grade_code, summary, generated_at, remark) VALUES (?, ?, ?, ?, ?, ?, 'V8批量体检结果')")) {
            int i = 0;
            for (Long taskId : taskIds) {
                int score = 58 + (i % 38);
                ps.setLong(1, taskId);
                ps.setInt(2, score);
                ps.setString(3, grade(score));
                ps.setString(4, grade(60 + (i % 35)));
                ps.setString(5, "V8体检结果摘要：对象存在夜间基荷、周末运行和数据质量等优化空间。");
                ps.setTimestamp(6, ts(2026, ((i) % 6) + 1, ((i) % 25) + 1, 12, 10));
                ps.addBatch();
                i++;
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO check_rule_hit (check_task_id, rule_id, measure_point_id, hit_time, hit_value, threshold_value, basis, severity_code, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'V8批量规则命中')")) {
            for (int i = 1; i <= 900; i++) {
                ps.setLong(1, taskIds.get(i % taskIds.size()));
                ps.setLong(2, ruleIds.get(i % ruleIds.size()));
                ps.setLong(3, pointIds.get(i % pointIds.size()));
                ps.setTimestamp(4, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, i % 24, 0));
                ps.setBigDecimal(5, bd(20 + i % 120));
                ps.setBigDecimal(6, bd(15 + i % 80));
                ps.setString(7, "V8规则命中：指标超过规则阈值");
                ps.setString(8, i % 5 == 0 ? "serious" : i % 3 == 0 ? "medium" : "normal");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedAlerts(Connection c) throws Exception {
        String[] types = {"electricity", "water", "building", "enterprise"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO diagnosis_alert (alert_no, check_task_id, rule_id, object_type, building_id, enterprise_id, device_id, measure_point_id, alert_type_code, occurred_at, severity_code, basis, suggestion, status_code, confirmed_by, confirmed_at, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量异常')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 220; i++) {
                long taskId = taskIds.get(i % taskIds.size());
                Map<String, Object> task = queryOne(c, "SELECT object_type, building_id, enterprise_id FROM check_task WHERE id = " + taskId);
                String objectType = String.valueOf(task.get("object_type"));
                ps.setString(1, "ALERT-DEMO8-" + String.format("%05d", i));
                ps.setLong(2, taskId);
                ps.setLong(3, ruleIds.get(i % ruleIds.size()));
                ps.setString(4, objectType);
                Long buildingId = asLong(task.get("building_id"));
                Long enterpriseId = asLong(task.get("enterprise_id"));
                setLongOrNull(ps, 5, buildingId);
                setLongOrNull(ps, 6, enterpriseId);
                ps.setLong(7, deviceIds.get(i % deviceIds.size()));
                ps.setLong(8, pointIds.get(i % pointIds.size()));
                ps.setString(9, types[i % types.length]);
                ps.setTimestamp(10, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, i % 24, 0));
                ps.setString(11, i % 5 == 0 ? "serious" : i % 3 == 0 ? "medium" : "normal");
                ps.setString(12, "V8异常依据：夜间或周末能耗占比偏高");
                ps.setString(13, "建议核查运行策略并安排现场复核");
                ps.setString(14, i % 4 == 0 ? "confirmed" : i % 7 == 0 ? "ignored" : "pending");
                if (i % 4 == 0) {
                    ps.setLong(15, userIds.get(i % userIds.size()));
                    ps.setTimestamp(16, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 15, 0));
                } else {
                    ps.setNull(15, java.sql.Types.BIGINT);
                    ps.setNull(16, java.sql.Types.TIMESTAMP);
                }
                ps.executeUpdate();
                alertIds.add(generatedId(ps));
            }
        }
    }

    private void seedProfiles(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_profile (profile_no, object_type, building_id, enterprise_id, stat_start_date, stat_end_date, score, grade_code, quality_grade_code, annual_electricity, annual_water, annual_gas, annual_carbon, night_ratio, weekend_ratio, conclusion, generated_at, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量画像')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 160; i++) {
                boolean buildingMode = i % 2 == 0;
                int score = 60 + (i % 36);
                ps.setString(1, "PROFILE-DEMO8-" + String.format("%05d", i));
                ps.setString(2, buildingMode ? "building" : "enterprise");
                if (buildingMode) ps.setLong(3, buildingIds.get(i % buildingIds.size())); else ps.setNull(3, java.sql.Types.BIGINT);
                if (!buildingMode) ps.setLong(4, enterpriseIds.get(i % enterpriseIds.size())); else ps.setNull(4, java.sql.Types.BIGINT);
                ps.setDate(5, Date.valueOf(LocalDate.of(2026, ((i - 1) % 6) + 1, 1)));
                ps.setDate(6, Date.valueOf(LocalDate.of(2026, ((i - 1) % 6) + 1, 28)));
                ps.setInt(7, score);
                ps.setString(8, grade(score));
                ps.setString(9, grade(62 + i % 30));
                ps.setBigDecimal(10, bd(400000 + i * 5000));
                ps.setBigDecimal(11, bd(8000 + i * 90));
                ps.setBigDecimal(12, bd(1200 + i * 12));
                ps.setBigDecimal(13, bd(260 + i * 4));
                ps.setBigDecimal(14, bd(18 + i % 22));
                ps.setBigDecimal(15, bd(25 + i % 35));
                ps.setString(16, "V8能源画像结论：对象存在运行策略、用能结构和数据质量优化空间。");
                ps.setTimestamp(17, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 16, 0));
                ps.executeUpdate();
                profileIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_profile_metric (profile_id, metric_code, metric_name, metric_value, unit, benchmark_value, status_code, sort_order, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'V8画像指标')")) {
            String[] codes = {"annual_electricity", "annual_water", "night_ratio", "weekend_ratio", "carbon", "unit_area_energy"};
            for (int i = 0; i < profileIds.size(); i++) {
                for (int j = 0; j < codes.length; j++) {
                    ps.setLong(1, profileIds.get(i));
                    ps.setString(2, codes[j]);
                    ps.setString(3, "V8画像指标" + (j + 1));
                    ps.setBigDecimal(4, bd(100 + i * 2 + j * 10));
                    ps.setString(5, j == 2 || j == 3 ? "%" : j == 1 ? "m3" : "kWh");
                    ps.setBigDecimal(6, bd(90 + j * 8));
                    ps.setString(7, j % 3 == 0 ? "warn" : "normal");
                    ps.setInt(8, j + 1);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO energy_profile_conclusion (profile_id, conclusion_type_code, content, severity_code, sort_order, remark) VALUES (?, ?, ?, ?, ?, 'V8画像结论')")) {
            for (int i = 0; i < profileIds.size(); i++) {
                for (int j = 1; j <= 3; j++) {
                    ps.setLong(1, profileIds.get(i));
                    ps.setString(2, j == 1 ? "summary" : j == 2 ? "risk" : "suggestion");
                    ps.setString(3, "V8画像结论" + j + "：建议关注夜间基荷、周末运行和重点设备能效。");
                    ps.setString(4, j == 2 ? "medium" : "normal");
                    ps.setInt(5, j);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void seedReports(Connection c) throws Exception {
        String[] reportTypes = {"building_check", "enterprise_check", "monthly_brief"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO report_record (report_no, name, type_code, check_task_id, object_type, building_id, enterprise_id, engineer_id, status_code, conclusion, file_resource_id, generated_at, reviewed_at, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量报告')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 140; i++) {
                long taskId = taskIds.get(i % taskIds.size());
                Map<String, Object> task = queryOne(c, "SELECT object_type, building_id, enterprise_id FROM check_task WHERE id = " + taskId);
                ps.setString(1, "RPT-DEMO8-" + String.format("%05d", i));
                ps.setString(2, "DEMO8体检报告" + i);
                ps.setString(3, reportTypes[i % reportTypes.length]);
                ps.setLong(4, taskId);
                ps.setString(5, String.valueOf(task.get("object_type")));
                setLongOrNull(ps, 6, asLong(task.get("building_id")));
                setLongOrNull(ps, 7, asLong(task.get("enterprise_id")));
                ps.setLong(8, userIds.get(i % userIds.size()));
                ps.setString(9, i % 4 == 0 ? "reviewing" : i % 5 == 0 ? "draft" : "ready");
                ps.setString(10, "V8报告结论：已完成结构化体检分析，可用于项目建议转化。");
                ps.setLong(11, fileIds.get(i % fileIds.size()));
                ps.setTimestamp(12, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 17, 0));
                ps.setTimestamp(13, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 18, 0));
                ps.executeUpdate();
                reportIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO report_section (report_id, section_code, title, content, sort_order, remark) VALUES (?, ?, ?, ?, ?, 'V8报告章节')")) {
            String[] titles = {"封面", "对象说明", "数据质量", "能源总览", "趋势分析", "异常清单", "能效评分", "节能处方", "项目建议", "后续服务"};
            for (Long reportId : reportIds) {
                for (int j = 0; j < titles.length; j++) {
                    ps.setLong(1, reportId);
                    ps.setString(2, "DEMO8_SEC_" + (j + 1));
                    ps.setString(3, titles[j]);
                    ps.setString(4, "V8报告章节内容：" + titles[j] + "，用于报告预览和目录展示。");
                    ps.setInt(5, j + 1);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void seedProjects(Connection c) throws Exception {
        String[] projectTypes = {"ac_optimization", "water_leakage", "central_ac", "air_compressor"};
        String[] statuses = {"pending", "surveyed", "approved", "converted"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO project_suggestion (project_no, name, source_alert_id, check_task_id, object_type, building_id, enterprise_id, project_type_code, measure_code, investment_level_code, saving_potential_code, estimated_saving, estimated_saving_unit, estimated_rate, payback_period, partner, service_mode_code, priority_code, status_code, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量项目建议')", Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 1; i <= 140; i++) {
                long taskId = taskIds.get(i % taskIds.size());
                Map<String, Object> task = queryOne(c, "SELECT object_type, building_id, enterprise_id FROM check_task WHERE id = " + taskId);
                ps.setString(1, "PRJ-DEMO8-" + String.format("%05d", i));
                ps.setString(2, "DEMO8节能项目建议" + i);
                ps.setLong(3, alertIds.get(i % alertIds.size()));
                ps.setLong(4, taskId);
                ps.setString(5, String.valueOf(task.get("object_type")));
                setLongOrNull(ps, 6, asLong(task.get("building_id")));
                setLongOrNull(ps, 7, asLong(task.get("enterprise_id")));
                ps.setString(8, projectTypes[i % projectTypes.length]);
                ps.setString(9, i % 2 == 0 ? "control_strategy" : "system_optimization");
                ps.setString(10, i % 3 == 0 ? "high" : i % 3 == 1 ? "medium" : "low");
                ps.setString(11, i % 4 == 0 ? "high" : "medium");
                ps.setBigDecimal(12, bd(12000 + i * 850));
                ps.setString(13, i % 5 == 0 ? "m3" : "kWh");
                ps.setBigDecimal(14, bd(5 + i % 18));
                ps.setBigDecimal(15, bd(0.8 + (i % 30) / 10.0));
                ps.setString(16, i % 2 == 0 ? "振坤能源" : "合作服务商");
                ps.setString(17, i % 3 == 0 ? "emc" : "service");
                ps.setString(18, i % 4 == 0 ? "high" : "medium");
                ps.setString(19, statuses[i % statuses.length]);
                ps.executeUpdate();
                projectIds.add(generatedId(ps));
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO project_followup (project_id, stage_code, content, followup_by, followup_at, next_action, remark) VALUES (?, ?, ?, ?, ?, ?, 'V8项目跟进')")) {
            for (int i = 1; i <= 650; i++) {
                ps.setLong(1, projectIds.get(i % projectIds.size()));
                ps.setString(2, statuses[i % statuses.length]);
                ps.setString(3, "V8项目跟进记录：已完成客户沟通或现场踏勘安排。");
                ps.setLong(4, userIds.get(i % userIds.size()));
                ps.setTimestamp(5, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, 14, 0));
                ps.setString(6, "继续跟进方案确认和商务测算");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedCarbonFactors(Connection c) throws Exception {
        String[] energyTypes = {"electricity", "water", "gas", "heat", "cold", "steam", "compressed_air"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO carbon_factor (energy_type_code, factor_value, factor_unit, region_code, source, effective_date, expiry_date, status_code, remark) VALUES (?, ?, ?, ?, 'V8演示因子来源', ?, ?, 'enabled', 'V8批量碳排因子')")) {
            for (int i = 1; i <= 40; i++) {
                ps.setString(1, energyTypes[i % energyTypes.length]);
                ps.setBigDecimal(2, bd(0.05 + i * 0.013));
                ps.setString(3, i % 2 == 0 ? "kgCO2/kWh" : "kgCO2/m3");
                ps.setString(4, "demo8_region_" + (i % 12 + 1));
                ps.setDate(5, Date.valueOf(LocalDate.of(2026, 1, 1)));
                ps.setDate(6, Date.valueOf(LocalDate.of(2026, 12, 31)));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedOperationLogs(Connection c) throws Exception {
        String[] modules = {"客户管理", "建筑管理", "企业管理", "数据导入", "数据质量检查", "用电分析", "体检任务", "报告中心", "项目建议", "系统设置"};
        String[] actions = {"新增", "编辑", "删除", "查询", "导出", "运行诊断", "生成报告"};
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO operation_log (user_id, module_name, action_name, business_id, request_method, request_path, request_body, ip_address, operated_at, remark) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'V8批量操作日志')")) {
            for (int i = 1; i <= 500; i++) {
                ps.setLong(1, userIds.get(i % userIds.size()));
                ps.setString(2, modules[i % modules.length]);
                ps.setString(3, actions[i % actions.length]);
                ps.setLong(4, i);
                ps.setString(5, i % 3 == 0 ? "POST" : "GET");
                ps.setString(6, "/api/demo8/" + i);
                ps.setString(7, "{\"demo8\":true,\"index\":" + i + "}");
                ps.setString(8, "192.168.8." + (i % 240 + 1));
                ps.setTimestamp(9, ts(2026, ((i - 1) % 6) + 1, ((i - 1) % 25) + 1, i % 24, 0));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertDaily(PreparedStatement ps, String objectType, Long buildingId, Long enterpriseId, int day, int seed) throws Exception {
        ps.setString(1, objectType);
        setLongOrNull(ps, 2, buildingId);
        setLongOrNull(ps, 3, enterpriseId);
        ps.setDate(4, Date.valueOf(LocalDate.of(2026, (seed % 6) + 1, day)));
        double electricity = 1600 + seed * 12 + day * 40;
        double water = 50 + seed * 0.8 + day * 3;
        double gas = 12 + seed * 0.2;
        ps.setBigDecimal(5, bd(electricity));
        ps.setBigDecimal(6, bd(water));
        ps.setBigDecimal(7, bd(gas));
        ps.setBigDecimal(8, bd(electricity * 0.0005703 + water * 0.000168 + gas * 0.0021622));
        ps.setBigDecimal(9, bd(electricity * 0.82 + water * 4.2 + gas * 3.4));
        ps.addBatch();
    }

    private void insertMonthly(PreparedStatement ps, String objectType, Long buildingId, Long enterpriseId, int month, int seed) throws Exception {
        ps.setString(1, objectType);
        setLongOrNull(ps, 2, buildingId);
        setLongOrNull(ps, 3, enterpriseId);
        ps.setString(4, "2026-" + String.format("%02d", month));
        double electricity = 42000 + seed * 95 + month * 1600;
        double water = 1200 + seed * 4 + month * 75;
        double gas = 200 + seed * 0.8 + month * 18;
        ps.setBigDecimal(5, bd(electricity));
        ps.setBigDecimal(6, bd(water));
        ps.setBigDecimal(7, bd(gas));
        ps.setBigDecimal(8, bd(electricity * 0.0005703 + water * 0.000168 + gas * 0.0021622));
        ps.setBigDecimal(9, bd(electricity * 0.82 + water * 4.2 + gas * 3.4));
        ps.addBatch();
    }

    private Map<String, Object> queryOne(Connection c, String sql) throws Exception {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            Map<String, Object> row = new HashMap<>();
            if (rs.next()) {
                int columns = rs.getMetaData().getColumnCount();
                for (int i = 1; i <= columns; i++) {
                    row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
                }
            }
            return row;
        }
    }

    private List<Long> queryIds(Connection c, String sql) throws Exception {
        List<Long> ids = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) ids.add(rs.getLong(1));
        }
        return ids;
    }

    private long generatedId(PreparedStatement ps) throws Exception {
        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (rs.next()) return rs.getLong(1);
        }
        throw new IllegalStateException("No generated key returned");
    }

    private void setLongOrNull(PreparedStatement ps, int index, Long value) throws Exception {
        if (value == null) ps.setNull(index, java.sql.Types.BIGINT); else ps.setLong(index, value);
    }

    private Long asLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private String grade(int score) {
        if (score >= 90) return "A";
        if (score >= 80) return "B";
        if (score >= 70) return "C";
        if (score >= 60) return "D";
        return "E";
    }

    private BigDecimal bd(double value) {
        return BigDecimal.valueOf(value).setScale(2, BigDecimal.ROUND_HALF_UP);
    }

    private Timestamp ts(int year, int month, int day, int hour, int minute) {
        return Timestamp.valueOf(LocalDateTime.of(year, month, day, hour, minute));
    }
}
