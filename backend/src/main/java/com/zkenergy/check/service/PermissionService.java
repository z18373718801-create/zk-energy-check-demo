package com.zkenergy.check.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PermissionService {
    private static final String TOKEN_PREFIX = "session-token-";
    private final JdbcTemplate jdbcTemplate;

    public PermissionService(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    public Map<String, Object> userPayload(String username) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT u.username, u.real_name, u.customer_id, c.name AS company_name, r.name AS role_name FROM sys_user u " +
                        "LEFT JOIN customer c ON c.id = u.customer_id AND c.deleted = 0 " +
                        "LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0 " +
                        "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 " +
                        "WHERE u.username = ? AND u.deleted = 0 LIMIT 1", username);
        if (rows.isEmpty()) return result;
        Map<String, Object> row = rows.get(0);
        String role = String.valueOf(row.get("role_name"));
        result.put("name", row.get("username"));
        result.put("realName", row.get("real_name"));
        result.put("customerId", row.get("customer_id"));
        result.put("companyName", row.get("company_name"));
        result.put("role", row.get("role_name"));
        result.put("token", TOKEN_PREFIX + row.get("username"));
        result.put("menus", menusForRole(role));
        result.put("permissions", permissionsForRole(role));
        return result;
    }

    public String usernameFromToken(String authorization) {
        if (!StringUtils.hasText(authorization)) return "";
        String token = authorization.replace("Bearer", "").trim();
        return token.startsWith(TOKEN_PREFIX) ? token.substring(TOKEN_PREFIX.length()) : "";
    }

    public Long userIdFromToken(String authorization) { return userIdFromUsername(usernameFromToken(authorization)); }

    public Long userIdFromUsername(String username) {
        if (!StringUtils.hasText(username)) return null;
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM sys_user WHERE username = ? AND deleted = 0 LIMIT 1", Long.class, username);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public String roleFromToken(String authorization) {
        String username = usernameFromToken(authorization);
        if (!StringUtils.hasText(username)) return "";
        List<String> roles = jdbcTemplate.queryForList(
                "SELECT r.name FROM sys_user u JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0 " +
                        "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 WHERE u.username = ? AND u.deleted = 0 LIMIT 1",
                String.class, username);
        return roles.isEmpty() ? "" : roles.get(0);
    }

    public List<Map<String, Object>> menusForRole(String roleName) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DISTINCT m.id, m.code, m.name, m.parent_id, m.route_path, m.icon, m.sort_order FROM sys_menu m " +
                        "JOIN sys_role_menu rm ON rm.menu_id = m.id AND rm.deleted = 0 JOIN sys_role r ON r.id = rm.role_id AND r.deleted = 0 " +
                        "WHERE m.deleted = 0 AND m.visible = 1 AND m.status_code = 'enabled' AND r.name = ? ORDER BY COALESCE(m.parent_id, 0), m.sort_order, m.id", roleName);
        if (rows.isEmpty() && isSystemAdmin(roleName)) {
            rows = jdbcTemplate.queryForList("SELECT id, code, name, parent_id, route_path, icon, sort_order FROM sys_menu WHERE deleted = 0 AND visible = 1 AND status_code = 'enabled' ORDER BY COALESCE(parent_id, 0), sort_order, id");
        }
        return tree(rows);
    }

    public List<String> permissionsForRole(String roleName) {
        List<String> paths = new ArrayList<>();
        collectPaths(menusForRole(roleName), paths);
        return paths;
    }

    public boolean isAllowed(String roleName, String requestPath, String method) {
        if (!StringUtils.hasText(roleName)) return false;
        if (isSystemAdmin(roleName)) return true;
        if ("OPTIONS".equalsIgnoreCase(method) || requestPath.startsWith("/api/auth")) return true;
        if ("GET".equalsIgnoreCase(method) && requestPath.startsWith("/api/menus")) return true;
        if (requestPath.startsWith("/api/admin/ai")) return hasAnyAiPermission(roleName);
        if (roleName.contains("项目经理")) {
            return matchesAny(requestPath, "/api/dashboard", "/api/customers", "/api/buildings", "/api/enterprises", "/api/analysis", "/api/alerts", "/api/reports", "/api/ai", "/api/project-suggestions", "/api/export", "/api/exports");
        }
        if (roleName.contains("能效工程师")) {
            return matchesAny(requestPath, "/api/dashboard", "/api/devices", "/api/measure-points", "/api/import", "/api/data-quality", "/api/analysis", "/api/profiles", "/api/check-tasks", "/api/alerts", "/api/reports", "/api/ai", "/api/export", "/api/exports");
        }
        return false;
    }

    public boolean hasPermission(String authorization, String permissionCode) {
        String username = usernameFromToken(authorization);
        return StringUtils.hasText(username) && hasRolePermission(roleFromToken(authorization), permissionCode);
    }

    private boolean hasRolePermission(String roleName, String permissionCode) {
        if (!StringUtils.hasText(roleName) || !StringUtils.hasText(permissionCode)) return false;
        if (isSystemAdmin(roleName)) return true;
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id AND rm.deleted = 0 JOIN sys_menu m ON m.id = rm.menu_id AND m.deleted = 0 WHERE r.name = ? AND r.deleted = 0 AND m.permission_code = ?", Integer.class, roleName, permissionCode);
        return count != null && count > 0;
    }

    private boolean hasAnyAiPermission(String roleName) {
        if (isSystemAdmin(roleName)) return true;
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id AND rm.deleted = 0 JOIN sys_menu m ON m.id = rm.menu_id AND m.deleted = 0 WHERE r.name = ? AND r.deleted = 0 AND m.permission_code IN ('ai:audit:view','ai:audit:review','ai:sensitive:view','ai:sensitive:manage','ai:feedback:view')", Integer.class, roleName);
        return count != null && count > 0;
    }

    private boolean isSystemAdmin(String roleName) {
        return roleName != null && (roleName.toLowerCase(java.util.Locale.ROOT).contains("admin") || roleName.contains("\u7cfb\u7edf\u7ba1\u7406\u5458"));
    }

    private boolean matchesAny(String path, String... prefixes) { for (String prefix : prefixes) if (path.startsWith(prefix)) return true; return false; }

    private List<Map<String, Object>> tree(List<Map<String, Object>> rows) {
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            Long id = number(row.get("id")); item.put("id", id); item.put("code", row.get("code")); item.put("title", row.get("name")); item.put("path", row.get("route_path")); item.put("icon", row.get("icon")); item.put("sort", number(row.get("sort_order"))); item.put("children", new ArrayList<Map<String, Object>>()); byId.put(id, item);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = byId.get(number(row.get("id"))); Long parentId = number(row.get("parent_id"));
            if (parentId == null || !byId.containsKey(parentId)) roots.add(item); else ((List<Map<String, Object>>) byId.get(parentId).get("children")).add(item);
        }
        sortTree(roots); return roots;
    }

    private void sortTree(List<Map<String, Object>> items) { items.sort(Comparator.comparing(item -> number(item.get("sort")) == null ? 0L : number(item.get("sort")))); for (Map<String, Object> item : items) sortTree((List<Map<String, Object>>) item.get("children")); }
    private void collectPaths(List<Map<String, Object>> menus, List<String> paths) { for (Map<String, Object> menu : menus) { if (StringUtils.hasText(String.valueOf(menu.get("path")))) paths.add(String.valueOf(menu.get("path"))); collectPaths((List<Map<String, Object>>) menu.getOrDefault("children", List.of()), paths); } }
    private Long number(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return Long.valueOf(((Number) value).longValue());
        return Long.valueOf(Long.parseLong(String.valueOf(value)));
    }

    public List<Map<String, Object>> flatMenus() { return jdbcTemplate.queryForList("SELECT id, code, name, parent_id AS parentId, route_path AS path, icon, sort_order AS sort, visible, status_code AS status FROM sys_menu WHERE deleted = 0 ORDER BY COALESCE(parent_id, 0), sort_order, id").stream().map(row -> new HashMap<String, Object>(row)).collect(Collectors.toList()); }
}
