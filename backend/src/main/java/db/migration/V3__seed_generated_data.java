package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.PreparedStatement;

public class V3__seed_generated_data extends BaseJavaMigration {
    private static final String[] BUILDINGS = {"第一教学楼", "图书馆", "门诊楼", "住院楼", "园区综合办公楼"};
    private static final String[] ENTERPRISES = {"宁波某机械制造有限公司", "宁波某电子科技有限公司", "宁波某食品加工有限公司"};
    private static final String[] DEVICE_TYPES = {"智能电表", "智能水表", "气表", "空调回路", "照明回路", "空压机", "水泵", "网关设备", "环境传感器"};

    @Override
    public void migrate(Context context) throws Exception {
        seedDevices(context);
        seedMeasurePoints(context);
        seedHourlyEnergy(context);
    }

    private void seedDevices(Context context) throws Exception {
        String sql = "INSERT INTO device (id, name, code, type, object_type, object_id, location, communication, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = context.getConnection().prepareStatement(sql)) {
            for (int index = 0; index < 20; index++) {
                boolean buildingMode = index < 12;
                String objectName = buildingMode ? BUILDINGS[index % BUILDINGS.length] : ENTERPRISES[index % ENTERPRISES.length];
                String type = DEVICE_TYPES[index % DEVICE_TYPES.length];
                ps.setLong(1, index + 1L);
                ps.setString(2, objectName + type);
                ps.setString(3, "DEV-" + String.format("%03d", index + 1));
                ps.setString(4, type);
                ps.setString(5, buildingMode ? "building" : "enterprise");
                ps.setLong(6, buildingMode ? (index % BUILDINGS.length) + 1L : (index % ENTERPRISES.length) + 1L);
                ps.setString(7, buildingMode ? ((index % 8) + 1) + "楼配电间" : ((index % 5) + 1) + "号车间");
                ps.setString(8, index % 3 == 0 ? "Excel" : index % 3 == 1 ? "API" : "MQTT");
                ps.setString(9, index % 6 == 0 ? "离线" : index % 5 == 0 ? "未知" : "在线");
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedMeasurePoints(Context context) throws Exception {
        String sql = "INSERT INTO measure_point (id, name, code, device_id, data_type, unit, energy_type, analysis, `check`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = context.getConnection().prepareStatement(sql)) {
            for (int index = 0; index < 50; index++) {
                int deviceIndex = index % 20;
                String suffix = index % 4 == 0 ? "累计电量" : index % 4 == 1 ? "瞬时功率" : index % 4 == 2 ? "累计水量" : "运行状态";
                String unit = index % 4 == 1 ? "kW" : index % 4 == 2 ? "m3" : index % 4 == 3 ? "-" : "kWh";
                String energyType = index % 4 == 2 ? "水" : index % 5 == 0 ? "气" : "电";
                ps.setLong(1, index + 1L);
                ps.setString(2, "DEV-" + String.format("%03d", deviceIndex + 1) + suffix);
                ps.setString(3, "POINT-" + String.format("%03d", index + 1));
                ps.setLong(4, deviceIndex + 1L);
                ps.setString(5, index % 4 == 3 ? "状态" : "数值");
                ps.setString(6, unit);
                ps.setString(7, energyType);
                ps.setBoolean(8, index % 7 != 0);
                ps.setBoolean(9, index % 6 != 0);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void seedHourlyEnergy(Context context) throws Exception {
        String sql = "INSERT INTO energy_hourly_data (time_label, electricity, water) VALUES (?, ?, ?)";
        try (PreparedStatement ps = context.getConnection().prepareStatement(sql)) {
            for (int index = 0; index < 30 * 24; index++) {
                int day = index / 24 + 1;
                int hour = index % 24;
                double electricity = 85 + Math.round(Math.sin(index / 4.0) * 18) + (hour > 8 && hour < 19 ? 60 : 8);
                double water = 2.6 + Math.round((Math.sin(index / 6.0) * 0.8 + (hour > 7 && hour < 21 ? 2.8 : 0.4)) * 10.0) / 10.0;
                ps.setString(1, "2025-01-" + String.format("%02d", day) + " " + String.format("%02d", hour) + ":00");
                ps.setDouble(2, electricity);
                ps.setDouble(3, water);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
