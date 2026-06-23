package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class V5__seed_formal_data extends BaseJavaMigration {
    private static final String[] BUILDINGS = {"第一教学楼", "图书馆", "门诊楼", "住院楼", "园区综合办公楼"};
    private static final String[] ENTERPRISES = {"宁波某机械制造有限公司", "宁波某电子科技有限公司", "宁波某食品加工有限公司"};
    private static final String[] DEVICE_TYPES = {"electric_meter", "water_meter", "gas_meter", "ac_loop", "lighting_loop", "air_compressor", "pump", "gateway", "environment_sensor"};
    private static final String[] DEVICE_TYPE_NAMES = {"智能电表", "智能水表", "气表", "空调回路", "照明回路", "空压机", "水泵", "网关设备", "环境传感器"};

    @Override
    public void migrate(Context context) throws Exception {
        seedDictionaries(context);
        seedUsersRolesMenus(context);
        seedArchives(context);
        seedDevicesAndPoints(context);
        seedImportAndEnergy(context);
        seedQuality(context);
        seedRules(context);
        seedCheckProfileReportProject(context);
        seedCarbonFactors(context);
    }

    private void seedDictionaries(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO dict_type (id, code, name, status_code) VALUES (?, ?, ?, 'enabled')")) {
            String[][] types = {
                    {"1", "customer_type", "客户类型"}, {"2", "service_stage", "服务阶段"}, {"3", "cooperation_mode", "合作模式"},
                    {"4", "building_type", "建筑类型"}, {"5", "enterprise_industry", "企业行业"}, {"6", "energy_type", "能源类型"},
                    {"7", "device_type", "设备类型"}, {"8", "communication", "通讯方式"}, {"9", "data_granularity", "数据粒度"},
                    {"10", "quality_grade", "质量等级"}, {"11", "check_status", "体检状态"}, {"12", "alert_level", "异常等级"},
                    {"13", "project_status", "项目状态"}, {"14", "report_type", "报告类型"}, {"15", "report_status", "报告状态"}
            };
            for (String[] row : types) {
                ps.setLong(1, Long.parseLong(row[0]));
                ps.setString(2, row[1]);
                ps.setString(3, row[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO dict_item (dict_type_id, code, name, sort_order, status_code) VALUES (?, ?, ?, ?, 'enabled')")) {
            addItems(ps, 1, "school:学校,hospital:医院,park:园区,enterprise:企业,government:机关,commercial:商业建筑");
            addItems(ps, 2, "first_visit:初访,checking:体检,proposal:方案,implementation:实施,hosting:托管");
            addItems(ps, 3, "check:体检,retrofit:改造,emc:EMC,hosting:托管,service:技术服务");
            addItems(ps, 4, "school_teaching:学校教学楼,public:公共建筑,hospital:医院,office:办公,commercial:商业,venue:场馆");
            addItems(ps, 5, "machinery:机械制造,electronics:电子,food:食品,textile:纺织,chemical:化工,other:其他");
            addItems(ps, 6, "electricity:电,water:水,gas:气,heat:热,cold:冷,steam:蒸汽,compressed_air:压缩空气");
            addItems(ps, 7, "electric_meter:智能电表,water_meter:智能水表,gas_meter:气表,ac_loop:空调回路,lighting_loop:照明回路,air_compressor:空压机,pump:水泵,gateway:网关设备,environment_sensor:环境传感器");
            addItems(ps, 8, "excel:Excel,api:API,mqtt:MQTT");
            addItems(ps, 9, "hour:小时,day:日,month:月");
            addItems(ps, 10, "A:A,B:B,C:C,D:D,E:E");
            addItems(ps, 11, "not_started:未开始,running:运行中,completed:已完成,reported:已生成报告");
            addItems(ps, 12, "normal:一般,medium:中等,serious:严重");
            addItems(ps, 13, "pending:待沟通,surveyed:已踏勘,approved:已立项,converted:已转化");
            addItems(ps, 14, "building_check:建筑体检报告,enterprise_check:企业体检报告,monthly_brief:月度能源简报");
            addItems(ps, 15, "reviewing:待复核,ready:可下载,draft:草稿");
            ps.executeBatch();
        }
    }

    private void addItems(PreparedStatement ps, long typeId, String items) throws Exception {
        String[] parts = items.split(",");
        for (int i = 0; i < parts.length; i++) {
            String[] pair = parts[i].split(":");
            ps.setLong(1, typeId);
            ps.setString(2, pair[0]);
            ps.setString(3, pair[1]);
            ps.setInt(4, i + 1);
            ps.addBatch();
        }
    }

    private void seedUsersRolesMenus(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO sys_user (id, username, password_hash, real_name, phone, email, status_code, last_login_at) VALUES (?, ?, ?, ?, ?, ?, 'enabled', ?)")) {
            Object[][] users = {
                    {1L, "admin", "123456", "系统管理员", "13800000001", "admin@zkenergy.local"},
                    {2L, "pm01", "123456", "项目经理", "13800000002", "pm@zkenergy.local"},
                    {3L, "engineer", "123456", "能效工程师", "13800000003", "engineer@zkenergy.local"}
            };
            for (Object[] row : users) {
                ps.setLong(1, (Long) row[0]);
                ps.setString(2, (String) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setString(5, (String) row[4]);
                ps.setString(6, (String) row[5]);
                ps.setTimestamp(7, Timestamp.valueOf(LocalDateTime.of(2026, 6, 17, 14, 20)));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO sys_role (id, code, name, status_code, remark) VALUES (?, ?, ?, 'enabled', ?)")) {
            Object[][] roles = {
                    {1L, "admin", "系统管理员", "全部菜单、规则、字典、用户管理"},
                    {2L, "pm", "项目经理", "客户、建筑、企业、报告、项目建议"},
                    {3L, "engineer", "能效工程师", "数据导入、能耗分析、AI体检、报告编辑"},
                    {4L, "sales", "销售/客户经理", "客户、画像、报告、项目建议查看"}
            };
            for (Object[] row : roles) {
                ps.setLong(1, (Long) row[0]);
                ps.setString(2, (String) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)")) {
            long[][] rows = {{1, 1}, {2, 2}, {3, 3}};
            for (long[] row : rows) {
                ps.setLong(1, row[0]);
                ps.setLong(2, row[1]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO sys_menu (id, code, name, parent_id, route_path, component_path, icon, sort_order, visible, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, 'enabled')")) {
            Object[][] menus = {
                    {1L, "dashboard", "首页驾驶舱", null, "/dashboard", "Dashboard", "DataBoard", 1},
                    {2L, "basic", "基础档案", null, "/basic", "", "OfficeBuilding", 2},
                    {3L, "basic_customers", "客户管理", 2L, "/basic/customers", "Customers", "", 1},
                    {4L, "basic_buildings", "建筑管理", 2L, "/basic/buildings", "Buildings", "", 2},
                    {5L, "basic_enterprises", "企业管理", 2L, "/basic/enterprises", "Enterprises", "", 3},
                    {6L, "basic_devices_points", "设备与测点", 2L, "/basic/devices-points", "DevicesAndPoints", "", 4},
                    {7L, "data_analysis", "数据与分析", null, "/data-analysis", "", "TrendCharts", 3},
                    {8L, "data_import", "数据导入", 7L, "/data-analysis/import", "DataImport", "", 1},
                    {9L, "data_quality", "数据质量检查", 7L, "/data-analysis/quality", "DataQuality", "", 2},
                    {10L, "analysis_electricity", "用电分析", 7L, "/data-analysis/electricity", "Electricity", "", 3},
                    {11L, "analysis_water", "用水分析", 7L, "/data-analysis/water", "Water", "", 4},
                    {12L, "analysis_energy", "综合能耗分析", 7L, "/data-analysis/energy", "Energy", "", 5},
                    {13L, "profile_analysis", "画像分析", null, "/profile-analysis", "", "Histogram", 4},
                    {14L, "alerts", "异常问题清单", 13L, "/profile-analysis/alerts", "Alerts", "", 1},
                    {15L, "building_profile", "建筑能源画像", 13L, "/profile-analysis/buildings", "BuildingProfile", "", 2},
                    {16L, "enterprise_profile", "企业能源画像", 13L, "/profile-analysis/enterprises", "EnterpriseProfile", "", 3},
                    {17L, "report_analysis", "报告分析", null, "/report-analysis", "", "Document", 5},
                    {18L, "check_tasks", "体检任务", 17L, "/report-analysis/tasks", "Tasks", "", 1},
                    {19L, "reports", "体检报告", 17L, "/report-analysis/reports", "CheckReports", "", 2},
                    {20L, "suggestions", "项目建议清单", 17L, "/report-analysis/suggestions", "SuggestionList", "", 3},
                    {21L, "settings", "系统设置", null, "/settings", "", "Setting", 6},
                    {22L, "accounts", "账号权限", 21L, "/settings/accounts", "AccountPermissions", "", 1},
                    {23L, "dictionary", "数据字典", 21L, "/settings/dictionary", "Dictionary", "", 2},
                    {24L, "rules", "诊断规则设置", 21L, "/settings/rules", "Rules", "", 3},
                    {25L, "carbon", "碳排因子设置", 21L, "/settings/carbon", "CarbonFactors", "", 4}
            };
            for (Object[] row : menus) {
                ps.setLong(1, (Long) row[0]);
                ps.setString(2, (String) row[1]);
                ps.setString(3, (String) row[2]);
                if (row[3] == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, (Long) row[3]);
                ps.setString(5, (String) row[4]);
                ps.setString(6, (String) row[5]);
                ps.setString(7, (String) row[6]);
                ps.setInt(8, (Integer) row[7]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (1, ?)")) {
            for (long menuId = 1; menuId <= 25; menuId++) {
                ps.setLong(1, menuId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedArchives(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO customer (id, name, type_code, region_province, region_city, contact_name, contact_phone, service_stage_code, cooperation_mode_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            Object[][] customers = {
                    {1L, "宁波某职业学校", "school", "浙江省", "宁波市", "王老师", "13800010001", "checking", "check"},
                    {2L, "宁波市某医院", "hospital", "浙江省", "宁波市", "陈主任", "13800010002", "proposal", "hosting"},
                    {3L, "某工业园区", "park", "浙江省", "宁波市", "李经理", "13800010003", "first_visit", "retrofit"}
            };
            for (Object[] row : customers) {
                for (int i = 0; i < row.length; i++) {
                    if (row[i] instanceof Long) ps.setLong(i + 1, (Long) row[i]); else ps.setString(i + 1, (String) row[i]);
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO building (id, customer_id, name, type_code, area, floors, user_count, open_time, ac_type_code, lighting_type_code, has_sub_metering, has_water_meter, longitude, latitude) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            Object[][] buildings = {
                    {1L, 1L, "第一教学楼", "school_teaching", 12000.0, 6, 1800, "07:30-21:30", "split", "normal", false, true, 121.620100, 29.866900},
                    {2L, 1L, "图书馆", "public", 9800.0, 5, 900, "08:00-22:00", "vrf", "smart", true, true, 121.621000, 29.867200},
                    {3L, 2L, "门诊楼", "hospital", 26500.0, 12, 4200, "全天", "central", "mixed", true, true, 121.552000, 29.875000},
                    {4L, 2L, "住院楼", "hospital", 32000.0, 16, 3600, "全天", "central", "normal", true, true, 121.553000, 29.874500},
                    {5L, 3L, "园区综合办公楼", "office", 15600.0, 9, 1200, "08:30-18:00", "vrf", "smart", true, true, 121.490100, 29.903300}
            };
            for (Object[] row : buildings) {
                ps.setLong(1, (Long) row[0]);
                ps.setLong(2, (Long) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setDouble(5, (Double) row[4]);
                ps.setInt(6, (Integer) row[5]);
                ps.setInt(7, (Integer) row[6]);
                ps.setString(8, (String) row[7]);
                ps.setString(9, (String) row[8]);
                ps.setString(10, (String) row[9]);
                ps.setBoolean(11, (Boolean) row[10]);
                ps.setBoolean(12, (Boolean) row[11]);
                ps.setDouble(13, (Double) row[12]);
                ps.setDouble(14, (Double) row[13]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO enterprise (id, customer_id, name, industry_code, product, output_value, output_amount, output_unit, area, employee_count, energy_types, key_devices, is_key_energy_user, has_carbon_service_demand) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            Object[][] enterprises = {
                    {1L, 3L, "宁波某机械制造有限公司", "machinery", "汽车零部件", 8000.0, 120.0, "万件", 18000.0, 320, "电、水、压缩空气", "空压机、电机、数控机床、水泵", false, true},
                    {2L, 3L, "宁波某电子科技有限公司", "electronics", "控制板", 12000.0, 260.0, "万件", 14500.0, 460, "电、水", "空调、洁净车间、贴片线", false, true},
                    {3L, 3L, "宁波某食品加工有限公司", "food", "预制食品", 6500.0, 80.0, "万吨", 11000.0, 210, "电、水、气", "冷库、锅炉、水泵", false, false}
            };
            for (Object[] row : enterprises) {
                ps.setLong(1, (Long) row[0]);
                ps.setLong(2, (Long) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setString(5, (String) row[4]);
                ps.setDouble(6, (Double) row[5]);
                ps.setDouble(7, (Double) row[6]);
                ps.setString(8, (String) row[7]);
                ps.setDouble(9, (Double) row[8]);
                ps.setInt(10, (Integer) row[9]);
                ps.setString(11, (String) row[10]);
                ps.setString(12, (String) row[11]);
                ps.setBoolean(13, (Boolean) row[12]);
                ps.setBoolean(14, (Boolean) row[13]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedDevicesAndPoints(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO device (id, name, code, type_code, object_type, building_id, enterprise_id, location, communication_code, online_status_code, manufacturer, model, install_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (int index = 0; index < 20; index++) {
                boolean buildingMode = index < 12;
                int objectIndex = buildingMode ? index % BUILDINGS.length : index % ENTERPRISES.length;
                int typeIndex = index % DEVICE_TYPES.length;
                ps.setLong(1, index + 1L);
                ps.setString(2, (buildingMode ? BUILDINGS[objectIndex] : ENTERPRISES[objectIndex]) + DEVICE_TYPE_NAMES[typeIndex]);
                ps.setString(3, "DEV-" + String.format("%03d", index + 1));
                ps.setString(4, DEVICE_TYPES[typeIndex]);
                ps.setString(5, buildingMode ? "building" : "enterprise");
                if (buildingMode) {
                    ps.setLong(6, objectIndex + 1L);
                    ps.setNull(7, java.sql.Types.BIGINT);
                } else {
                    ps.setNull(6, java.sql.Types.BIGINT);
                    ps.setLong(7, objectIndex + 1L);
                }
                ps.setString(8, buildingMode ? ((index % 8) + 1) + "楼配电间" : ((index % 5) + 1) + "号车间");
                ps.setString(9, index % 3 == 0 ? "excel" : index % 3 == 1 ? "api" : "mqtt");
                ps.setString(10, index % 6 == 0 ? "offline" : index % 5 == 0 ? "unknown" : "online");
                ps.setString(11, "振坤能源");
                ps.setString(12, "ZK-" + DEVICE_TYPES[typeIndex]);
                ps.setDate(13, Date.valueOf(LocalDate.of(2025, 1, (index % 20) + 1)));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO measure_point (id, name, code, device_id, data_type_code, unit, energy_type_code, point_usage_code, is_analysis_enabled, is_check_enabled, collect_frequency, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (int index = 0; index < 50; index++) {
                int deviceIndex = index % 20;
                String suffix = index % 4 == 0 ? "累计电量" : index % 4 == 1 ? "瞬时功率" : index % 4 == 2 ? "累计水量" : "运行状态";
                String unit = index % 4 == 1 ? "kW" : index % 4 == 2 ? "m3" : index % 4 == 3 ? "-" : "kWh";
                String energyType = index % 4 == 2 ? "water" : index % 5 == 0 ? "gas" : "electricity";
                ps.setLong(1, index + 1L);
                ps.setString(2, "DEV-" + String.format("%03d", deviceIndex + 1) + suffix);
                ps.setString(3, "POINT-" + String.format("%03d", index + 1));
                ps.setLong(4, deviceIndex + 1L);
                ps.setString(5, index % 4 == 3 ? "status" : "numeric");
                ps.setString(6, unit);
                ps.setString(7, energyType);
                ps.setString(8, index % 6 == 0 ? "check" : "analysis");
                ps.setBoolean(9, index % 7 != 0);
                ps.setBoolean(10, index % 6 != 0);
                ps.setString(11, index % 4 == 3 ? "5min" : "hour");
                ps.setInt(12, index + 1);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedImportAndEnergy(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO file_resource (id, file_name, original_name, file_type, file_size, storage_path, business_type_code, uploader_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, 1L);
            ps.setString(2, "2025-building-energy.xlsx");
            ps.setString(3, "2025年第一教学楼小时能耗.xlsx");
            ps.setString(4, "xlsx");
            ps.setLong(5, 128000L);
            ps.setString(6, "/files/import/2025-building-energy.xlsx");
            ps.setString(7, "import");
            ps.setLong(8, 3L);
            ps.addBatch();
            ps.setLong(1, 2L);
            ps.setString(2, "first-building-check-report.pdf");
            ps.setString(3, "第一教学楼AI能效体检报告.pdf");
            ps.setString(4, "pdf");
            ps.setLong(5, 560000L);
            ps.setString(6, "/files/report/first-building-check-report.pdf");
            ps.setString(7, "report");
            ps.setLong(8, 3L);
            ps.addBatch();
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO import_record (id, batch_no, file_name, import_type_code, object_type, building_id, enterprise_id, file_resource_id, total_rows, success_rows, failed_rows, status_code, started_at, finished_at, operator_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertImport(ps, 1, "IMP202506170001", "2025年第一教学楼小时能耗.xlsx", "energy_data", "building", 1L, null, 1L, 720, 718, 2, "success");
            insertImport(ps, 2, "IMP202506160001", "园区设备台账.xlsx", "device", null, null, null, null, 20, 20, 0, "success");
            insertImport(ps, 3, "IMP202506150001", "测点配置补充.xlsx", "measure_point", null, null, null, null, 50, 48, 2, "quality_pending");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO import_error (import_record_id, row_no, field_name, raw_value, error_type_code, error_message) VALUES (?, ?, ?, ?, ?, ?)")) {
            for (int i = 1; i <= 4; i++) {
                ps.setLong(1, i <= 2 ? 1L : 3L);
                ps.setInt(2, 120 + i);
                ps.setString(3, i % 2 == 0 ? "测点编码" : "数据值");
                ps.setString(4, i % 2 == 0 ? "UNKNOWN_POINT" : "-12.3");
                ps.setString(5, i % 2 == 0 ? "point_not_found" : "negative_value");
                ps.setString(6, i % 2 == 0 ? "测点编码不存在" : "能耗数据不能为负");
                ps.addBatch();
            }
            ps.executeBatch();
        }
        seedHourlyEnergy(context);
        seedMonthlyStats(context);
    }

    private void insertImport(PreparedStatement ps, long id, String batchNo, String fileName, String importType, String objectType, Long buildingId, Long enterpriseId, Long fileId, int total, int success, int failed, String status) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, batchNo);
        ps.setString(3, fileName);
        ps.setString(4, importType);
        ps.setString(5, objectType);
        if (buildingId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, buildingId);
        if (enterpriseId == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, enterpriseId);
        if (fileId == null) ps.setNull(8, java.sql.Types.BIGINT); else ps.setLong(8, fileId);
        ps.setInt(9, total);
        ps.setInt(10, success);
        ps.setInt(11, failed);
        ps.setString(12, status);
        ps.setTimestamp(13, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 10, 0)));
        ps.setTimestamp(14, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 10, 30)));
        ps.setLong(15, 3L);
        ps.addBatch();
    }

    private void seedHourlyEnergy(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO energy_data (measure_point_id, object_type, building_id, enterprise_id, data_time, data_value, unit, energy_type_code, granularity_code, source_code, import_record_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'hour', 'excel', 1)")) {
            LocalDateTime start = LocalDateTime.of(2025, 1, 1, 0, 0);
            for (int index = 0; index < 30 * 24; index++) {
                LocalDateTime time = start.plusHours(index);
                int hour = time.getHour();
                double electricity = 85 + Math.round(Math.sin(index / 4.0) * 18) + (hour > 8 && hour < 19 ? 60 : 8);
                double water = 2.6 + Math.round((Math.sin(index / 6.0) * 0.8 + (hour > 7 && hour < 21 ? 2.8 : 0.4)) * 10.0) / 10.0;
                insertEnergy(ps, 1L, "building", 1L, null, time, electricity, "kWh", "electricity");
                insertEnergy(ps, 3L, "building", 1L, null, time, water, "m3", "water");
            }
            ps.executeBatch();
        }
    }

    private void insertEnergy(PreparedStatement ps, long pointId, String objectType, Long buildingId, Long enterpriseId, LocalDateTime time, double value, String unit, String energyType) throws Exception {
        ps.setLong(1, pointId);
        ps.setString(2, objectType);
        if (buildingId == null) ps.setNull(3, java.sql.Types.BIGINT); else ps.setLong(3, buildingId);
        if (enterpriseId == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, enterpriseId);
        ps.setTimestamp(5, Timestamp.valueOf(time));
        ps.setDouble(6, value);
        ps.setString(7, unit);
        ps.setString(8, energyType);
        ps.addBatch();
    }

    private void seedMonthlyStats(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO energy_monthly_stat (object_type, building_id, enterprise_id, stat_month, electricity, water, gas, carbon, energy_cost) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (int month = 1; month <= 12; month++) {
                String statMonth = "2025-" + String.format("%02d", month);
                for (int b = 1; b <= 5; b++) {
                    double electricity = 52000 + month * 3600 + b * 7800;
                    double water = 1200 + month * 130 + b * 260;
                    double gas = b == 3 || b == 4 ? 500 + month * 35 : 120 + month * 12;
                    insertMonthly(ps, "building", (long) b, null, statMonth, electricity, water, gas);
                }
                for (int e = 1; e <= 3; e++) {
                    double electricity = 96000 + month * 4200 + e * 26000;
                    double water = 1800 + month * 150 + e * 380;
                    double gas = e == 3 ? 900 + month * 60 : 220 + month * 18;
                    insertMonthly(ps, "enterprise", null, (long) e, statMonth, electricity, water, gas);
                }
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO enterprise_production_data (enterprise_id, stat_month, output_value, output_amount, output_unit) VALUES (?, ?, ?, ?, ?)")) {
            for (int month = 1; month <= 12; month++) {
                String statMonth = "2025-" + String.format("%02d", month);
                for (int e = 1; e <= 3; e++) {
                    ps.setLong(1, e);
                    ps.setString(2, statMonth);
                    ps.setDouble(3, 550 + month * 18 + e * 65);
                    ps.setDouble(4, 8 + month * 0.8 + e * 1.6);
                    ps.setString(5, e == 3 ? "万吨" : "万件");
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void insertMonthly(PreparedStatement ps, String objectType, Long buildingId, Long enterpriseId, String month, double electricity, double water, double gas) throws Exception {
        ps.setString(1, objectType);
        if (buildingId == null) ps.setNull(2, java.sql.Types.BIGINT); else ps.setLong(2, buildingId);
        if (enterpriseId == null) ps.setNull(3, java.sql.Types.BIGINT); else ps.setLong(3, enterpriseId);
        ps.setString(4, month);
        ps.setDouble(5, electricity);
        ps.setDouble(6, water);
        ps.setDouble(7, gas);
        ps.setDouble(8, electricity * 0.0005703 + gas * 0.0021622);
        ps.setDouble(9, electricity * 0.82 + water * 4.2 + gas * 3.4);
        ps.addBatch();
    }

    private void seedQuality(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO data_quality_check (id, check_no, import_record_id, object_type, building_id, enterprise_id, score, grade_code, status_code, checked_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, 1L);
            ps.setString(2, "DQ202506170001");
            ps.setLong(3, 1L);
            ps.setString(4, "building");
            ps.setLong(5, 1L);
            ps.setNull(6, java.sql.Types.BIGINT);
            ps.setInt(7, 84);
            ps.setString(8, "B");
            ps.setString(9, "completed");
            ps.setTimestamp(10, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 11, 0)));
            ps.executeUpdate();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO data_quality_issue (quality_check_id, issue_code, issue_type_code, measure_point_id, data_time, severity_code, basis, suggestion, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            String[] types = {"missing_value", "unit_mismatch", "spike", "duplicate", "negative_value", "point_not_found", "granularity_mixed", "continuity_gap"};
            for (int i = 0; i < 8; i++) {
                ps.setLong(1, 1L);
                ps.setString(2, "DQI-" + String.format("%03d", i + 1));
                ps.setString(3, types[i]);
                ps.setLong(4, (i % 10) + 1L);
                ps.setTimestamp(5, Timestamp.valueOf(LocalDateTime.of(2025, 1, (i % 28) + 1, i % 24, 0)));
                ps.setString(6, i % 3 == 0 ? "serious" : i % 3 == 1 ? "medium" : "normal");
                ps.setString(7, "导入数据存在" + types[i] + "问题");
                ps.setString(8, "建议补录、核查或调整测点映射");
                ps.setString(9, i % 4 == 0 ? "ignored" : i % 3 == 0 ? "processed" : "pending");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedRules(Context context) throws Exception {
        String[][] rules = {
                {"E01", "夜间用电异常", "electricity", "all", "electricity", "夜间用电高于基线30%以上", "30", "%", "medium", "核查空调、照明或其他设备非工作时段运行"},
                {"E02", "周末用电异常", "electricity", "all", "electricity", "周末用电接近或高于工作日均值", "70", "%", "medium", "设置周末低能耗模式"},
                {"E03", "当日用电突增", "electricity", "all", "electricity", "当日用电高于近30日均值30%以上", "30", "%", "medium", "核查生产或设备运行变化"},
                {"E04", "当月用电同比增长", "electricity", "all", "electricity", "当月同比增长20%以上", "20", "%", "normal", "分析同比增长原因"},
                {"E05", "非开放时段用电偏高", "electricity", "building", "electricity", "非开放时段用电占比高于25%", "25", "%", "medium", "设置非开放时段关停策略"},
                {"E06", "设备连续运行过长", "electricity", "all", "electricity", "状态或功率持续超过设定时长", "12", "小时", "medium", "排查设备连续运行原因"},
                {"E07", "测点离线", "electricity", "all", "electricity", "连续6小时或1天无数据", "6", "小时", "normal", "核查采集设备和通讯链路"},
                {"E08", "数据突增突降", "electricity", "all", "electricity", "超过历史均值3倍", "3", "倍", "normal", "核查采集数据质量"},
                {"W01", "夜间最小流量异常", "water", "all", "water", "夜间最小流量连续3天不为零", "3", "天", "serious", "开展水管网排查并增加分区水表"},
                {"W02", "日用水突增", "water", "all", "water", "日用水较30日均值增长50%以上", "50", "%", "medium", "核查施工、漏水或特殊用水"},
                {"W03", "周末用水异常", "water", "building", "water", "周末用水接近工作日水平", "70", "%", "normal", "核查周末用水区域"},
                {"W04", "连续高流量", "water", "all", "water", "持续高流量超过设定时长", "6", "小时", "medium", "排查阀门或管网异常"},
                {"W05", "总分表差额异常", "water", "building", "water", "总分表差额超过20%", "20", "%", "medium", "核查分表覆盖和计量误差"},
                {"B01", "单位面积电耗偏高", "building", "building", "electricity", "单位面积电耗高于系统设定阈值", "85", "kWh/m2", "medium", "开展建筑节能专项诊断"},
                {"B02", "空调用能占比偏高", "building", "building", "electricity", "空调分项占比高于阈值", "45", "%", "medium", "开展中央空调专项诊断"},
                {"B03", "照明用能占比偏高", "building", "building", "electricity", "照明分项占比高于阈值", "20", "%", "normal", "优化照明分区和控制策略"},
                {"B04", "节假日能耗未下降", "building", "building", "electricity", "节假日能耗接近工作日", "80", "%", "normal", "核查节假日运行策略"},
                {"B05", "水耗强度偏高", "building", "building", "water", "单位面积水耗高于阈值", "2.5", "m3/m2", "medium", "开展用水管理和漏损排查"},
                {"C01", "夜间基荷偏高", "enterprise", "enterprise", "electricity", "夜间基荷长期偏高", "35", "%", "normal", "排查空压机、冷却系统和待机设备"},
                {"C02", "单位产值能耗偏高", "enterprise", "enterprise", "electricity", "单位产值能耗高于阈值", "1", "行业阈值", "medium", "分析生产设备和工艺能耗"},
                {"C03", "单位产品能耗偏高", "enterprise", "enterprise", "electricity", "单位产品能耗高于阈值", "1", "行业阈值", "medium", "开展企业节能诊断"},
                {"C04", "峰时用电占比偏高", "enterprise", "enterprise", "electricity", "峰时用电占比高于阈值", "45", "%", "normal", "优化用电时段"},
                {"C05", "基础碳排强度偏高", "enterprise", "enterprise", "electricity", "单位产值碳排高于阈值", "1", "行业阈值", "medium", "开展企业能碳管理服务"}
        };
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO diagnosis_rule (id, code, name, category_code, object_scope_code, energy_type_code, logic_text, threshold_value, threshold_unit, enabled, severity_code, suggestion_template) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)")) {
            for (int i = 0; i < rules.length; i++) {
                ps.setLong(1, i + 1L);
                ps.setString(2, rules[i][0]);
                ps.setString(3, rules[i][1]);
                ps.setString(4, rules[i][2]);
                ps.setString(5, rules[i][3]);
                ps.setString(6, rules[i][4]);
                ps.setString(7, rules[i][5]);
                ps.setDouble(8, parseDouble(rules[i][6]));
                ps.setString(9, rules[i][7]);
                ps.setString(10, rules[i][8]);
                ps.setString(11, rules[i][9]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            return 0D;
        }
    }

    private void seedCheckProfileReportProject(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO check_task (id, task_no, name, object_type, building_id, enterprise_id, start_date, end_date, quality_check_id, status_code, score, grade_code, started_at, finished_at, creator_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertTask(ps, 1, "TASK-2025-001", "第一教学楼2025年能效体检", "building", 1L, null, 1L, "completed", 78, "C");
            insertTask(ps, 2, "TASK-2025-002", "门诊楼中央空调用能体检", "building", 3L, null, null, "reported", 72, "C");
            insertTask(ps, 3, "TASK-2025-003", "机械制造企业能碳体检", "enterprise", null, 1L, null, "completed", 81, "B");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO check_result (check_task_id, score, grade_code, quality_grade_code, summary, generated_at) VALUES (?, ?, ?, ?, ?, ?)")) {
            insertResult(ps, 1, 78, "C", "B", "第一教学楼夜间用电和用水异常较突出，建议优先处理。");
            insertResult(ps, 2, 72, "C", "A", "门诊楼空调用能占比较高，适合开展中央空调专项诊断。");
            insertResult(ps, 3, 81, "B", "B", "机械制造企业夜间基荷偏高，存在空压站优化机会。");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO check_rule_hit (check_task_id, rule_id, measure_point_id, hit_time, hit_value, threshold_value, basis, severity_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertHit(ps, 1, 1, 1, 28, 25, "夜间用电占比达到28%，高于25%阈值", "medium");
            insertHit(ps, 1, 9, 3, 1.8, 0, "连续3天夜间最小小时用水量大于0", "serious");
            insertHit(ps, 2, 15, 5, 52, 45, "空调用能占比达到52%", "medium");
            insertHit(ps, 3, 19, 14, 38, 35, "夜间基荷占比达到38%", "normal");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO diagnosis_alert (id, alert_no, check_task_id, rule_id, object_type, building_id, enterprise_id, device_id, measure_point_id, alert_type_code, occurred_at, severity_code, basis, suggestion, status_code, confirmed_by, confirmed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertAlert(ps, 1, "ALERT-001", 1, 1, "building", 1L, null, 1L, 1L, "electricity", "medium", "夜间用电占比达到28%，高于25%阈值", "核查空调、照明或其他设备非工作时段运行", "pending", null);
            insertAlert(ps, 2, "ALERT-002", 1, 9, "building", 1L, null, 2L, 3L, "water", "serious", "连续3天夜间最小小时用水量大于0", "开展水管网排查并增加分区水表", "confirmed", 3L);
            insertAlert(ps, 3, "ALERT-003", 2, 15, "building", 3L, null, 3L, 5L, "building", "medium", "空调用能占比达到52%", "开展中央空调专项诊断", "pending", null);
            insertAlert(ps, 4, "ALERT-004", 3, 19, "enterprise", null, 1L, 14L, 14L, "enterprise", "normal", "夜间基荷占比达到38%", "排查空压机、冷却系统和待机设备", "confirmed", 3L);
            ps.executeBatch();
        }
        seedProfiles(context);
        seedReports(context);
        seedProjects(context);
    }

    private void insertTask(PreparedStatement ps, long id, String no, String name, String type, Long buildingId, Long enterpriseId, Long qualityId, String status, int score, String grade) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, no);
        ps.setString(3, name);
        ps.setString(4, type);
        if (buildingId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, buildingId);
        if (enterpriseId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, enterpriseId);
        ps.setDate(7, Date.valueOf(LocalDate.of(2025, 1, 1)));
        ps.setDate(8, Date.valueOf(LocalDate.of(2025, 12, 31)));
        if (qualityId == null) ps.setNull(9, java.sql.Types.BIGINT); else ps.setLong(9, qualityId);
        ps.setString(10, status);
        ps.setInt(11, score);
        ps.setString(12, grade);
        ps.setTimestamp(13, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 9, 0)));
        ps.setTimestamp(14, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 10, 0)));
        ps.setLong(15, 3L);
        ps.addBatch();
    }

    private void insertResult(PreparedStatement ps, long taskId, int score, String grade, String qualityGrade, String summary) throws Exception {
        ps.setLong(1, taskId);
        ps.setInt(2, score);
        ps.setString(3, grade);
        ps.setString(4, qualityGrade);
        ps.setString(5, summary);
        ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 10, 5)));
        ps.addBatch();
    }

    private void insertHit(PreparedStatement ps, long taskId, long ruleId, long pointId, double hitValue, double threshold, String basis, String severity) throws Exception {
        ps.setLong(1, taskId);
        ps.setLong(2, ruleId);
        ps.setLong(3, pointId);
        ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.of(2025, 6, 12, 23, 0)));
        ps.setDouble(5, hitValue);
        ps.setDouble(6, threshold);
        ps.setString(7, basis);
        ps.setString(8, severity);
        ps.addBatch();
    }

    private void insertAlert(PreparedStatement ps, long id, String no, long taskId, long ruleId, String objectType, Long buildingId, Long enterpriseId, Long deviceId, Long pointId, String alertType, String severity, String basis, String suggestion, String status, Long confirmedBy) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, no);
        ps.setLong(3, taskId);
        ps.setLong(4, ruleId);
        ps.setString(5, objectType);
        if (buildingId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, buildingId);
        if (enterpriseId == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, enterpriseId);
        ps.setLong(8, deviceId);
        ps.setLong(9, pointId);
        ps.setString(10, alertType);
        ps.setTimestamp(11, Timestamp.valueOf(LocalDateTime.of(2025, 6, 12, 23, 0)));
        ps.setString(12, severity);
        ps.setString(13, basis);
        ps.setString(14, suggestion);
        ps.setString(15, status);
        if (confirmedBy == null) {
            ps.setNull(16, java.sql.Types.BIGINT);
            ps.setNull(17, java.sql.Types.TIMESTAMP);
        } else {
            ps.setLong(16, confirmedBy);
            ps.setTimestamp(17, Timestamp.valueOf(LocalDateTime.of(2025, 6, 13, 10, 0)));
        }
        ps.addBatch();
    }

    private void seedProfiles(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO energy_profile (id, profile_no, object_type, building_id, enterprise_id, stat_start_date, stat_end_date, score, grade_code, quality_grade_code, annual_electricity, annual_water, annual_gas, annual_carbon, night_ratio, weekend_ratio, conclusion, generated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertProfile(ps, 1, "PROFILE-B-001", "building", 1L, null, 78, "C", "B", "该建筑夜间用电偏高，建议开展空调与照明运行策略优化。");
            insertProfile(ps, 2, "PROFILE-B-002", "building", 3L, null, 72, "C", "A", "门诊楼空调用能占比偏高，建议开展中央空调专项诊断。");
            insertProfile(ps, 3, "PROFILE-E-001", "enterprise", null, 1L, 81, "B", "B", "该企业夜间基荷占比偏高，适合开展空压站专项体检。");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO energy_profile_metric (profile_id, metric_code, metric_name, metric_value, unit, benchmark_value, status_code, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (long profileId = 1; profileId <= 3; profileId++) {
                insertMetric(ps, profileId, "annual_electricity", "年度用电量", 1245678, "kWh", 1100000, "warn", 1);
                insertMetric(ps, profileId, "annual_water", "年度用水量", 12345, "m3", 10000, "normal", 2);
                insertMetric(ps, profileId, "night_ratio", "夜间用电占比", 28, "%", 25, "warn", 3);
                insertMetric(ps, profileId, "carbon", "碳排估算", 876.5, "tCO2e", 780, "warn", 4);
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO energy_profile_conclusion (profile_id, conclusion_type_code, content, severity_code, sort_order) VALUES (?, ?, ?, ?, ?)")) {
            for (long profileId = 1; profileId <= 3; profileId++) {
                ps.setLong(1, profileId);
                ps.setString(2, "summary");
                ps.setString(3, "对象总体能效处于可优化区间，夜间和周末用能需要重点关注。");
                ps.setString(4, "medium");
                ps.setInt(5, 1);
                ps.addBatch();
                ps.setLong(1, profileId);
                ps.setString(2, "suggestion");
                ps.setString(3, "建议优先开展运行策略优化、设备待机排查和数据补点。");
                ps.setString(4, "normal");
                ps.setInt(5, 2);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertProfile(PreparedStatement ps, long id, String no, String objectType, Long buildingId, Long enterpriseId, int score, String grade, String qualityGrade, String conclusion) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, no);
        ps.setString(3, objectType);
        if (buildingId == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, buildingId);
        if (enterpriseId == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, enterpriseId);
        ps.setDate(6, Date.valueOf(LocalDate.of(2025, 1, 1)));
        ps.setDate(7, Date.valueOf(LocalDate.of(2025, 12, 31)));
        ps.setInt(8, score);
        ps.setString(9, grade);
        ps.setString(10, qualityGrade);
        ps.setDouble(11, 1245678);
        ps.setDouble(12, 12345);
        ps.setDouble(13, 1530);
        ps.setDouble(14, 876.5);
        ps.setDouble(15, 28);
        ps.setDouble(16, 68);
        ps.setString(17, conclusion);
        ps.setTimestamp(18, Timestamp.valueOf(LocalDateTime.of(2025, 6, 17, 11, 0)));
        ps.addBatch();
    }

    private void insertMetric(PreparedStatement ps, long profileId, String code, String name, double value, String unit, double benchmark, String status, int sort) throws Exception {
        ps.setLong(1, profileId);
        ps.setString(2, code);
        ps.setString(3, name);
        ps.setDouble(4, value);
        ps.setString(5, unit);
        ps.setDouble(6, benchmark);
        ps.setString(7, status);
        ps.setInt(8, sort);
        ps.addBatch();
    }

    private void seedReports(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO report_record (id, report_no, name, type_code, check_task_id, object_type, building_id, enterprise_id, engineer_id, status_code, conclusion, file_resource_id, generated_at, reviewed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertReport(ps, 1, "RPT-2025-001", "第一教学楼AI能效体检报告", "building_check", 1L, "building", 1L, null, "ready", 2L);
            insertReport(ps, 2, "RPT-2025-002", "门诊楼AI能效体检报告", "building_check", 2L, "building", 3L, null, "reviewing", null);
            insertReport(ps, 3, "RPT-2025-003", "机械制造企业AI能碳体检报告", "enterprise_check", 3L, "enterprise", null, 1L, "ready", null);
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO report_section (report_id, section_code, title, content, sort_order) VALUES (?, ?, ?, ?, ?)")) {
            String[] buildingSections = {"封面", "体检对象说明", "数据质量评价", "能源消费总览", "用电趋势分析", "用水趋势分析", "单位面积能耗分析", "夜间与周末异常分析", "异常问题清单", "建筑能效评分", "节能处方", "推荐项目", "后续服务建议"};
            for (int i = 0; i < buildingSections.length; i++) {
                ps.setLong(1, 1L);
                ps.setString(2, "B_SEC_" + (i + 1));
                ps.setString(3, buildingSections[i]);
                ps.setString(4, buildingSections[i] + "内容占位，后续由报告模板生成。");
                ps.setInt(5, i + 1);
                ps.addBatch();
            }
            String[] enterpriseSections = {"封面", "企业基本信息", "数据质量评价", "能源结构分析", "用能趋势分析", "单位产值/产品能耗", "夜间基荷分析", "基础碳排估算", "异常问题清单", "企业能碳评分", "节能项目建议", "绿色低碳服务建议"};
            for (int i = 0; i < enterpriseSections.length; i++) {
                ps.setLong(1, 3L);
                ps.setString(2, "E_SEC_" + (i + 1));
                ps.setString(3, enterpriseSections[i]);
                ps.setString(4, enterpriseSections[i] + "内容占位，后续由报告模板生成。");
                ps.setInt(5, i + 1);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertReport(PreparedStatement ps, long id, String no, String name, String type, Long taskId, String objectType, Long buildingId, Long enterpriseId, String status, Long fileId) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, no);
        ps.setString(3, name);
        ps.setString(4, type);
        ps.setLong(5, taskId);
        ps.setString(6, objectType);
        if (buildingId == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, buildingId);
        if (enterpriseId == null) ps.setNull(8, java.sql.Types.BIGINT); else ps.setLong(8, enterpriseId);
        ps.setLong(9, 3L);
        ps.setString(10, status);
        ps.setString(11, "报告已根据体检结果自动生成，可由工程师复核后导出。");
        if (fileId == null) ps.setNull(12, java.sql.Types.BIGINT); else ps.setLong(12, fileId);
        ps.setTimestamp(13, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, 10, 0)));
        ps.setTimestamp(14, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, 11, 0)));
        ps.addBatch();
    }

    private void seedProjects(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO project_suggestion (id, project_no, name, source_alert_id, check_task_id, object_type, building_id, enterprise_id, project_type_code, measure_code, investment_level_code, saving_potential_code, estimated_saving, estimated_saving_unit, estimated_rate, payback_period, partner, service_mode_code, priority_code, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insertProject(ps, 1, "PRJ-001", "教学楼空调与照明运行策略优化项目", 1L, 1L, "building", 1L, null, "ac_optimization", "control_strategy", "low", "medium", 142560, "kWh", 11.4, 1.8, "振坤能源", "service", "high", "pending");
            insertProject(ps, 2, "PRJ-002", "校园水管网漏损治理项目", 2L, 1L, "building", 1L, null, "water_leakage", "operation_check", "medium", "high", 1968, "m3", 15.9, 0.9, "振坤能源", "service", "high", "surveyed");
            insertProject(ps, 3, "PRJ-003", "医院中央空调AI节能专项诊断项目", 3L, 2L, "building", 3L, null, "central_ac", "system_optimization", "medium", "high", 268000, "kWh", 12.6, 2.1, "南京福加", "emc", "medium", "approved");
            insertProject(ps, 4, "PRJ-004", "空压站节能体检项目", 4L, 3L, "enterprise", null, 1L, "air_compressor", "system_optimization", "medium", "medium", 92000, "kWh", 8.2, 1.6, "振坤能源", "service", "medium", "pending");
            ps.executeBatch();
        }
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO project_followup (project_id, stage_code, content, followup_by, followup_at, next_action) VALUES (?, ?, ?, ?, ?, ?)")) {
            for (int i = 1; i <= 4; i++) {
                ps.setLong(1, i);
                ps.setString(2, i == 3 ? "approved" : i == 2 ? "surveyed" : "pending");
                ps.setString(3, "已形成项目建议，等待业务人员跟进。");
                ps.setLong(4, 2L);
                ps.setTimestamp(5, Timestamp.valueOf(LocalDateTime.of(2025, 6, 18, 14, 0)));
                ps.setString(6, "联系客户确认现场踏勘时间");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertProject(PreparedStatement ps, long id, String no, String name, Long alertId, Long taskId, String objectType, Long buildingId, Long enterpriseId, String projectType, String measure, String investment, String potential, double saving, String unit, double rate, double payback, String partner, String mode, String priority, String status) throws Exception {
        ps.setLong(1, id);
        ps.setString(2, no);
        ps.setString(3, name);
        ps.setLong(4, alertId);
        ps.setLong(5, taskId);
        ps.setString(6, objectType);
        if (buildingId == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, buildingId);
        if (enterpriseId == null) ps.setNull(8, java.sql.Types.BIGINT); else ps.setLong(8, enterpriseId);
        ps.setString(9, projectType);
        ps.setString(10, measure);
        ps.setString(11, investment);
        ps.setString(12, potential);
        ps.setDouble(13, saving);
        ps.setString(14, unit);
        ps.setDouble(15, rate);
        ps.setDouble(16, payback);
        ps.setString(17, partner);
        ps.setString(18, mode);
        ps.setString(19, priority);
        ps.setString(20, status);
        ps.addBatch();
    }

    private void seedCarbonFactors(Context context) throws Exception {
        try (PreparedStatement ps = context.getConnection().prepareStatement("INSERT INTO carbon_factor (energy_type_code, factor_value, factor_unit, region_code, source, effective_date, expiry_date, status_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            Object[][] rows = {
                    {"electricity", 0.570300, "kgCO2/kWh", "east_china", "生态环境部公开因子", "2025-01-01", "2025-12-31", "enabled"},
                    {"gas", 2.162200, "kgCO2/m3", "national", "默认估算因子", "2025-01-01", "2025-12-31", "enabled"},
                    {"water", 0.168000, "kgCO2/m3", "national", "默认估算因子", "2025-01-01", "2025-12-31", "enabled"}
            };
            for (Object[] row : rows) {
                ps.setString(1, (String) row[0]);
                ps.setDouble(2, (Double) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setString(5, (String) row[4]);
                ps.setDate(6, Date.valueOf((String) row[5]));
                ps.setDate(7, Date.valueOf((String) row[6]));
                ps.setString(8, (String) row[7]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
