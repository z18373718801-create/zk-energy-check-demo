package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AnalysisService {
    private static final LocalDate DISPLAY_START_DATE = LocalDate.of(2026, 1, 1);
    private static final String DISPLAY_START_MONTH = "2026-01";
    private static final LocalDate DISPLAY_END_DATE = LocalDate.of(2026, 6, 25);
    private static final String DISPLAY_END_MONTH = "2026-06";
    private final JdbcTemplate jdbcTemplate;

    public AnalysisService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void rebuildStats(LocalDate startDate, LocalDate endDate) {
        jdbcTemplate.update("DELETE FROM energy_daily_stat WHERE deleted = 0");
        jdbcTemplate.update(
                "INSERT INTO energy_daily_stat (object_type, building_id, enterprise_id, stat_date, electricity, water, gas, carbon, energy_cost) " +
                        "SELECT object_type, building_id, enterprise_id, DATE(data_time) AS stat_date, " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'gas' THEN data_value ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value * 0.0005703 WHEN energy_type_code = 'water' THEN data_value * 0.000168 WHEN energy_type_code = 'gas' THEN data_value * 0.0021622 ELSE 0 END), " +
                        "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value * 0.82 WHEN energy_type_code = 'water' THEN data_value * 4.2 WHEN energy_type_code = 'gas' THEN data_value * 3.4 ELSE 0 END) " +
                        "FROM energy_data WHERE deleted = 0 GROUP BY object_type, building_id, enterprise_id, DATE(data_time)");
        List<Map<String, Object>> objects = jdbcTemplate.queryForList("SELECT DISTINCT object_type, building_id, enterprise_id FROM energy_data WHERE deleted = 0");
        for (Map<String, Object> object : objects) {
            if (object.get("building_id") != null) {
                jdbcTemplate.update("DELETE FROM energy_monthly_stat WHERE object_type = ? AND building_id = ? AND deleted = 0", object.get("object_type"), object.get("building_id"));
            } else if (object.get("enterprise_id") != null) {
                jdbcTemplate.update("DELETE FROM energy_monthly_stat WHERE object_type = ? AND enterprise_id = ? AND deleted = 0", object.get("object_type"), object.get("enterprise_id"));
            }
        }
        jdbcTemplate.update(
                "INSERT INTO energy_monthly_stat (object_type, building_id, enterprise_id, stat_month, electricity, water, gas, carbon, energy_cost) " +
                        "SELECT object_type, building_id, enterprise_id, DATE_FORMAT(stat_date, '%Y-%m') AS stat_month, SUM(electricity), SUM(water), SUM(gas), SUM(carbon), SUM(energy_cost) " +
                        "FROM energy_daily_stat WHERE deleted = 0 GROUP BY object_type, building_id, enterprise_id, DATE_FORMAT(stat_date, '%Y-%m')");
    }

    public Map<String, Object> summary(Map<String, String> filters) {
        List<Object> args = new ArrayList<>();
        String where = monthlyWhere(filters, args);
        Map<String, Object> totals = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(electricity), 0) AS electricity, COALESCE(SUM(water), 0) AS water, COALESCE(SUM(gas), 0) AS gas, " +
                        "COALESCE(SUM(carbon), 0) AS carbon, COALESCE(SUM(energy_cost), 0) AS energyCost FROM energy_monthly_stat WHERE deleted = 0 " + where,
                args.toArray());
        BigDecimal electricity = decimal(totals.get("electricity"));
        BigDecimal water = decimal(totals.get("water"));
        BigDecimal gas = decimal(totals.get("gas"));
        BigDecimal carbon = decimal(totals.get("carbon"));
        BigDecimal cost = decimal(totals.get("energyCost"));
        BigDecimal area = objectArea(filters);
        BigDecimal output = objectOutput(filters);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalElectricity", scale(electricity, 0));
        result.put("totalWater", scale(water, 0));
        result.put("totalGas", scale(gas, 0));
        result.put("comprehensiveEnergy", scale(electricity.divide(new BigDecimal("1229"), 4, RoundingMode.HALF_UP).add(gas.multiply(new BigDecimal("0.00133"))), 2));
        result.put("totalCarbon", scale(carbon, 2));
        result.put("energyCost", scale(cost.divide(new BigDecimal("10000"), 4, RoundingMode.HALF_UP), 2));
        result.put("unitAreaElectricity", area.signum() > 0 ? scale(electricity.divide(area, 4, RoundingMode.HALF_UP), 2) : null);
        result.put("unitAreaWater", area.signum() > 0 ? scale(water.divide(area, 4, RoundingMode.HALF_UP), 3) : null);
        result.put("unitOutputEnergy", output.signum() > 0 ? scale(electricity.divide(output, 4, RoundingMode.HALF_UP), 2) : null);
        result.put("mom", compare(filters, -1));
        result.put("yoy", compare(filters, -12));
        return result;
    }

    public List<Map<String, Object>> trend(Map<String, String> filters) {
        String granularity = filters.getOrDefault("granularity", "month");
        List<Object> args = new ArrayList<>();
        String where;
        String sql;
        if ("hour".equals(granularity)) {
            where = energyWhere(filters, args);
            sql = "SELECT DATE_FORMAT(data_time, '%m-%d %H:%i') AS label, " +
                    "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value ELSE 0 END) AS electricity, " +
                    "SUM(CASE WHEN energy_type_code = 'water' THEN data_value ELSE 0 END) AS water, " +
                    "SUM(CASE WHEN energy_type_code = 'gas' THEN data_value ELSE 0 END) AS gas, " +
                    "SUM(CASE WHEN energy_type_code = 'electricity' THEN data_value * 0.0005703 WHEN energy_type_code = 'water' THEN data_value * 0.000168 WHEN energy_type_code = 'gas' THEN data_value * 0.0021622 ELSE 0 END) AS carbon " +
                    "FROM energy_data WHERE deleted = 0 " + where + " GROUP BY data_time ORDER BY data_time LIMIT 240";
        } else if ("day".equals(granularity)) {
            where = dailyWhere(filters, args);
            sql = "SELECT DATE_FORMAT(stat_date, '%m-%d') AS label, SUM(electricity) AS electricity, SUM(water) AS water, SUM(gas) AS gas, SUM(carbon) AS carbon " +
                    "FROM energy_daily_stat WHERE deleted = 0 " + where + " GROUP BY stat_date ORDER BY stat_date";
        } else {
            where = monthlyWhere(filters, args);
            sql = "SELECT CONCAT(CAST(SUBSTRING(stat_month, 6, 2) AS UNSIGNED), '月') AS label, stat_month AS month, SUM(electricity) AS electricity, SUM(water) AS water, SUM(gas) AS gas, SUM(carbon) AS carbon " +
                    "FROM energy_monthly_stat WHERE deleted = 0 " + where + " GROUP BY stat_month ORDER BY stat_month";
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, args.toArray());
        return "month".equals(granularity) ? fillMonthlyRows(filters, rows) : rows;
    }

    public List<Map<String, Object>> top(Map<String, String> filters) {
        List<Object> args = new ArrayList<>();
        String where = monthlyWhere(filters, args);
        String energyType = filters.getOrDefault("energyType", "electricity");
        String valueExpr;
        if ("water".equals(energyType)) {
            valueExpr = "SUM(s.water)";
        } else if ("energy".equals(energyType) || "comprehensive".equals(energyType)) {
            valueExpr = "SUM(s.electricity + s.gas * 10 + s.water * 0.5)";
        } else {
            valueExpr = "SUM(s.electricity)";
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COALESCE(b.name, e.name) AS name, " + valueExpr + " AS value " +
                        "FROM energy_monthly_stat s LEFT JOIN building b ON b.id = s.building_id LEFT JOIN enterprise e ON e.id = s.enterprise_id " +
                        "WHERE s.deleted = 0 " + where.replace("object_type", "s.object_type").replace("building_id", "s.building_id").replace("enterprise_id", "s.enterprise_id").replace("stat_month", "s.stat_month") +
                        " GROUP BY s.object_type, s.building_id, s.enterprise_id, COALESCE(b.name, e.name) ORDER BY value DESC LIMIT 10",
                args.toArray());
        return rows;
    }

    public Map<String, Object> nightWeekend(Map<String, String> filters) {
        List<Object> args = new ArrayList<>();
        String where = energyWhere(filters, args);
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT COALESCE(SUM(data_value), 0) AS total, " +
                        "COALESCE(SUM(CASE WHEN HOUR(data_time) >= 22 OR HOUR(data_time) < 6 THEN data_value ELSE 0 END), 0) AS night, " +
                        "COALESCE(SUM(CASE WHEN DAYOFWEEK(data_time) IN (1, 7) THEN data_value ELSE 0 END), 0) AS weekend " +
                        "FROM energy_data WHERE deleted = 0 " + where,
                args.toArray());
        BigDecimal total = decimal(row.get("total"));
        BigDecimal night = decimal(row.get("night"));
        BigDecimal weekend = decimal(row.get("weekend"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nightRatio", ratio(night, total));
        result.put("weekendRatio", ratio(weekend, total));
        result.put("nightValue", scale(night, 2));
        result.put("weekendValue", scale(weekend, 2));
        result.put("totalValue", scale(total, 2));
        return result;
    }

    public List<Map<String, Object>> curve(Map<String, String> filters) {
        List<Object> args = new ArrayList<>();
        String granularity = filters.getOrDefault("granularity", "day");
        String energyType = filters.getOrDefault("energyType", "electricity");
        if ("hour".equals(granularity)) {
            String where = energyWhere(filters, args);
            return jdbcTemplate.queryForList(
                    "SELECT DATE_FORMAT(data_time, '%Y-%m-%d %H:%i') AS time, SUM(data_value) AS value " +
                            "FROM energy_data WHERE deleted = 0 " + where + " GROUP BY data_time ORDER BY data_time LIMIT 744",
                    args.toArray());
        }
        String where = dailyWhere(filters, args);
        String column = "water".equals(energyType) ? "water" : "gas".equals(energyType) ? "gas" : "electricity";
        if ("energy".equals(energyType) || "comprehensive".equals(energyType)) {
            return jdbcTemplate.queryForList(
                    "SELECT DATE_FORMAT(stat_date, '%Y-%m-%d') AS time, SUM(electricity + gas * 10 + water * 0.5) AS value " +
                            "FROM energy_daily_stat WHERE deleted = 0 " + where + " GROUP BY stat_date ORDER BY stat_date",
                    args.toArray());
        }
        return jdbcTemplate.queryForList(
                "SELECT DATE_FORMAT(stat_date, '%Y-%m-%d') AS time, SUM(" + column + ") AS value " +
                        "FROM energy_daily_stat WHERE deleted = 0 " + where + " GROUP BY stat_date ORDER BY stat_date",
                args.toArray());
    }

    private String monthlyWhere(Map<String, String> filters, List<Object> args) {
        StringBuilder where = new StringBuilder();
        addObjectFilters(where, args, filters);
        String start = filters.get("startDate");
        String end = clippedEndDate(filters);
        where.append(" AND stat_month >= ?");
        args.add(StringUtils.hasText(start) ? (start.length() >= 7 ? start.substring(0, 7) : start) : DISPLAY_START_MONTH);
        where.append(" AND stat_month <= ?");
        args.add(end.length() >= 7 ? end.substring(0, 7) : latestDataMonth());
        return where.toString();
    }

    private List<Map<String, Object>> fillMonthlyRows(Map<String, String> filters, List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> rowByMonth = rows.stream()
                .filter(row -> row.get("month") != null)
                .collect(Collectors.toMap(row -> String.valueOf(row.get("month")), row -> row, (left, right) -> left, LinkedHashMap::new));
        String start = filters.get("startDate");
        YearMonth startMonth = YearMonth.parse(StringUtils.hasText(start) ? start.substring(0, 7) : DISPLAY_START_MONTH);
        YearMonth endMonth = YearMonth.parse(clippedEndDate(filters).substring(0, 7));
        List<Map<String, Object>> filled = new ArrayList<>();
        for (YearMonth cursor = startMonth; !cursor.isAfter(endMonth); cursor = cursor.plusMonths(1)) {
            String month = cursor.toString();
            Map<String, Object> row = rowByMonth.get(month);
            if (row == null) {
                row = new LinkedHashMap<>();
                row.put("label", cursor.getMonthValue() + "月");
                row.put("month", month);
                row.put("electricity", BigDecimal.ZERO);
                row.put("water", BigDecimal.ZERO);
                row.put("gas", BigDecimal.ZERO);
                row.put("carbon", BigDecimal.ZERO);
            }
            filled.add(row);
        }
        return filled;
    }

    private String dailyWhere(Map<String, String> filters, List<Object> args) {
        StringBuilder where = new StringBuilder();
        addObjectFilters(where, args, filters);
        where.append(" AND stat_date >= ?");
        args.add(StringUtils.hasText(filters.get("startDate")) ? filters.get("startDate") : DISPLAY_START_DATE.toString());
        where.append(" AND stat_date <= ?");
        args.add(clippedEndDate(filters));
        return where.toString();
    }

    private String energyWhere(Map<String, String> filters, List<Object> args) {
        StringBuilder where = new StringBuilder();
        addObjectFilters(where, args, filters);
        if (StringUtils.hasText(filters.get("energyType")) && !"energy".equals(filters.get("energyType"))) {
            where.append(" AND energy_type_code = ?");
            args.add(filters.get("energyType"));
        }
        where.append(" AND data_time >= ?");
        args.add((StringUtils.hasText(filters.get("startDate")) ? filters.get("startDate") : DISPLAY_START_DATE.toString()) + " 00:00:00");
        where.append(" AND data_time <= ?");
        args.add(clippedEndDate(filters) + " 23:59:59");
        return where.toString();
    }

    private void addObjectFilters(StringBuilder where, List<Object> args, Map<String, String> filters) {
        if (StringUtils.hasText(filters.get("objectType"))) {
            where.append(" AND object_type = ?");
            args.add(filters.get("objectType"));
        }
        if (StringUtils.hasText(filters.get("buildingId"))) {
            where.append(" AND building_id = ?");
            args.add(Long.parseLong(filters.get("buildingId")));
        }
        if (StringUtils.hasText(filters.get("enterpriseId"))) {
            where.append(" AND enterprise_id = ?");
            args.add(Long.parseLong(filters.get("enterpriseId")));
        }
    }

    private BigDecimal compare(Map<String, String> filters, int monthOffset) {
        String end = clippedEndDate(filters);
        LocalDate endDate = LocalDate.parse(end.length() >= 10 ? end.substring(0, 10) : end + "-01");
        String currentMonth = endDate.format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String compareMonth = endDate.plusMonths(monthOffset).format(DateTimeFormatter.ofPattern("yyyy-MM"));
        BigDecimal current = monthTotal(filters, currentMonth);
        BigDecimal previous = monthTotal(filters, compareMonth);
        if (previous.signum() == 0) return null;
        return scale(current.subtract(previous).multiply(new BigDecimal("100")).divide(previous, 4, RoundingMode.HALF_UP), 1);
    }

    private BigDecimal monthTotal(Map<String, String> filters, String month) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" AND stat_month = ?");
        args.add(month);
        addObjectFilters(where, args, filters);
        BigDecimal value = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(electricity), 0) FROM energy_monthly_stat WHERE deleted = 0 " + where, BigDecimal.class, args.toArray());
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal objectArea(Map<String, String> filters) {
        if (StringUtils.hasText(filters.get("buildingId"))) {
            return queryDecimal("SELECT COALESCE(area, 0) FROM building WHERE id = ?", Long.parseLong(filters.get("buildingId")));
        }
        if (StringUtils.hasText(filters.get("enterpriseId"))) {
            return queryDecimal("SELECT COALESCE(area, 0) FROM enterprise WHERE id = ?", Long.parseLong(filters.get("enterpriseId")));
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal objectOutput(Map<String, String> filters) {
        if (!StringUtils.hasText(filters.get("enterpriseId"))) {
            return BigDecimal.ZERO;
        }
        String endMonth = clippedEndDate(filters).substring(0, 7);
        BigDecimal value = queryDecimal("SELECT COALESCE(SUM(output_value), 0) FROM enterprise_production_data WHERE enterprise_id = ? AND deleted = 0 AND stat_month <= ?", Long.parseLong(filters.get("enterpriseId")), endMonth);
        return value.signum() > 0 ? value : queryDecimal("SELECT COALESCE(output_value, 0) FROM enterprise WHERE id = ?", Long.parseLong(filters.get("enterpriseId")));
    }

    private String clippedEndDate(Map<String, String> filters) {
        String end = filters.get("endDate");
        if (!StringUtils.hasText(end)) {
            return latestDataDate().toString();
        }
        return LocalDate.parse(end.length() >= 10 ? end.substring(0, 10) : end + "-01").toString();
    }

    private LocalDate latestDataDate() {
        java.sql.Date value = jdbcTemplate.queryForObject(
                "SELECT MAX(latest_date) FROM (" +
                        "SELECT DATE(MAX(data_time)) AS latest_date FROM energy_data WHERE deleted = 0 " +
                        "UNION ALL SELECT MAX(stat_date) AS latest_date FROM energy_daily_stat WHERE deleted = 0" +
                        ") t",
                java.sql.Date.class);
        return value == null ? DISPLAY_END_DATE : value.toLocalDate();
    }

    private String latestDataMonth() {
        return latestDataDate().format(DateTimeFormatter.ofPattern("yyyy-MM"));
    }

    private BigDecimal queryDecimal(String sql, Object... args) {
        BigDecimal value = jdbcTemplate.queryForObject(sql, BigDecimal.class, args);
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return BigDecimal.valueOf(((Number) value).doubleValue());
        return BigDecimal.ZERO;
    }

    private BigDecimal scale(BigDecimal value, int scale) {
        return value.setScale(scale, RoundingMode.HALF_UP);
    }

    private BigDecimal ratio(BigDecimal part, BigDecimal total) {
        if (total.signum() == 0) return BigDecimal.ZERO;
        return scale(part.multiply(new BigDecimal("100")).divide(total, 4, RoundingMode.HALF_UP), 1);
    }
}
