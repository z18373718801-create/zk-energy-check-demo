package com.zkenergy.check.controller;

import com.zkenergy.check.service.PermissionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class SettingsController {
    private static final Set<String> ALLOWED_ROLE_NAMES = Set.of("系统管理员", "项目经理", "能效工程师");
    private final JdbcTemplate jdbcTemplate;
    private final PermissionService permissionService;

    public SettingsController(JdbcTemplate jdbcTemplate, PermissionService permissionService) {
        this.jdbcTemplate = jdbcTemplate;
        this.permissionService = permissionService;
    }

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody Map<String, Object> body) {
        String username = text(body.getOrDefault("name", body.get("username")));
        String password = text(body.get("password"));
        if (!StringUtils.hasText(username)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名不能为空");
        }
        if (!StringUtils.hasText(password)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码不能为空");
        }
        String realName = text(body.getOrDefault("realName", username));
        Long customerId = customerId(body.get("customerId"));
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO sys_user (username, password_hash, real_name, phone, email, customer_id, status_code) VALUES (?, ?, ?, ?, ?, ?, 'enabled')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, password);
            ps.setString(3, realName);
            ps.setString(4, text(body.get("phone")));
            ps.setString(5, text(body.get("email")));
            if (customerId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, customerId);
            return ps;
        }, keyHolder);
        Long userId = keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
        String roleName = normalizeRole(text(body.getOrDefault("role", "能效工程师")));
        bindRole(userId, roleName);
        return Map.of("id", userId, "name", username, "realName", realName, "role", roleName, "status", "启用");
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Long customerId = customerId(body.get("customerId"));
        jdbcTemplate.update(
                "UPDATE sys_user SET real_name = ?, phone = ?, email = ?, customer_id = ?, status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0",
                text(body.getOrDefault("realName", body.get("name"))),
                text(body.get("phone")),
                text(body.get("email")),
                customerId,
                "停用".equals(text(body.get("status"))) ? "disabled" : "enabled",
                id);
        if (body.containsKey("role")) {
            jdbcTemplate.update("UPDATE sys_user_role SET deleted = 1 WHERE user_id = ?", id);
            bindRole(id, normalizeRole(text(body.get("role"))));
        }
        return Map.of("id", id, "status", "已更新");
    }

    private Long customerId(Object value) {
        String text = text(value);
        if (!StringUtils.hasText(text)) return null;
        long id;
        try {
            id = Long.parseLong(text);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "绑定公司无效");
        }
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer WHERE id = ? AND deleted = 0", Integer.class, id);
        if (count == null || count == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "绑定公司不存在或已删除");
        return id;
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable long id) {
        jdbcTemplate.update("UPDATE sys_user SET deleted = 1 WHERE id = ?", id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{id}/reset-password")
    public Map<String, Object> resetPassword(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        String password = body == null ? "" : text(body.get("password"));
        if (!StringUtils.hasText(password)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "新密码不能为空");
        }
        jdbcTemplate.update("UPDATE sys_user SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0", password, id);
        return Map.of("id", id, "message", "密码已重置");
    }

    @PostMapping("/roles")
    public Map<String, Object> createRole(@RequestBody Map<String, Object> body) {
        String name = normalizeRole(text(body.get("name")));
        String code = StringUtils.hasText(text(body.get("code"))) ? text(body.get("code")) : "role_" + System.currentTimeMillis();
        jdbcTemplate.update("INSERT INTO sys_role (code, name, status_code) VALUES (?, ?, 'enabled')", code, name);
        Long id = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return Map.of("id", id, "name", name, "status", "启用");
    }

    @PutMapping("/roles/{id}")
    public Map<String, Object> updateRole(@PathVariable long id, @RequestBody Map<String, Object> body) {
        jdbcTemplate.update("UPDATE sys_role SET name = ?, status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted = 0",
                normalizeRole(text(body.get("name"))),
                "停用".equals(text(body.get("status"))) ? "disabled" : "enabled",
                id);
        return Map.of("id", id, "status", "已更新");
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<Void> deleteRole(@PathVariable long id) {
        jdbcTemplate.update("UPDATE sys_role SET deleted = 1 WHERE id = ?", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/roles/{id}/menus")
    public List<Map<String, Object>> roleMenus(@PathVariable long id) {
        List<String> names = jdbcTemplate.queryForList("SELECT name FROM sys_role WHERE id = ? AND deleted = 0", String.class, id);
        return names.isEmpty() ? List.of() : permissionService.menusForRole(names.get(0));
    }

    @PutMapping("/roles/{id}/menus")
    public Map<String, Object> updateRoleMenus(@PathVariable long id, @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Object> menuIds = (List<Object>) body.getOrDefault("menuIds", List.of());
        jdbcTemplate.update("UPDATE sys_role_menu SET deleted = 1 WHERE role_id = ?", id);
        int count = 0;
        for (Object menuId : menuIds) {
            jdbcTemplate.update(
                    "INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?) ON DUPLICATE KEY UPDATE deleted = 0, updated_at = CURRENT_TIMESTAMP",
                    id,
                    menuId);
            count++;
        }
        return Map.of("roleId", id, "menuCount", count);
    }

    @GetMapping("/dictionaries/{id}/items")
    public List<Map<String, Object>> dictionaryItems(@PathVariable long id) {
        return jdbcTemplate.queryForList(
                "SELECT id, code, name, sort_order AS sort, CASE status_code WHEN 'enabled' THEN '启用' ELSE '停用' END AS status FROM dict_item WHERE dict_type_id = ? AND deleted = 0 ORDER BY sort_order, id",
                id);
    }

    @PostMapping("/dictionaries/{id}/items")
    public Map<String, Object> createDictionaryItem(@PathVariable long id, @RequestBody Map<String, Object> body) {
        jdbcTemplate.update("INSERT INTO dict_item (dict_type_id, code, name, sort_order, status_code) VALUES (?, ?, ?, ?, 'enabled')",
                id, text(body.get("code")), text(body.get("name")), number(body.getOrDefault("sort", 0)));
        Long itemId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return Map.of("id", itemId, "status", "启用");
    }

    @PutMapping("/dictionaries/{id}/items/{itemId}")
    public Map<String, Object> updateDictionaryItem(@PathVariable long id, @PathVariable long itemId, @RequestBody Map<String, Object> body) {
        jdbcTemplate.update("UPDATE dict_item SET code = ?, name = ?, sort_order = ?, status_code = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND dict_type_id = ? AND deleted = 0",
                text(body.get("code")),
                text(body.get("name")),
                number(body.getOrDefault("sort", 0)),
                "停用".equals(text(body.get("status"))) ? "disabled" : "enabled",
                itemId,
                id);
        return Map.of("id", itemId, "status", "已更新");
    }

    @DeleteMapping("/dictionaries/{id}/items/{itemId}")
    public ResponseEntity<Void> deleteDictionaryItem(@PathVariable long id, @PathVariable long itemId) {
        jdbcTemplate.update("UPDATE dict_item SET deleted = 1 WHERE id = ? AND dict_type_id = ?", itemId, id);
        return ResponseEntity.noContent().build();
    }

    private void bindRole(long userId, String roleName) {
        roleName = normalizeRole(roleName);
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM sys_role WHERE name = ? AND deleted = 0 ORDER BY id LIMIT 1", Long.class, roleName);
        if (!ids.isEmpty()) {
            jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?) ON DUPLICATE KEY UPDATE deleted = 0, updated_at = CURRENT_TIMESTAMP", userId, ids.get(0));
        }
    }

    private String normalizeRole(String roleName) {
        String value = StringUtils.hasText(roleName) ? roleName : "能效工程师";
        if (!ALLOWED_ROLE_NAMES.contains(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统角色只能选择系统管理员、项目经理或能效工程师");
        }
        return value;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private int number(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(String.valueOf(value));
    }
}
