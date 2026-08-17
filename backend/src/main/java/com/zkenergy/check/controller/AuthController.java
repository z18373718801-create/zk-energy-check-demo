package com.zkenergy.check.controller;

import com.zkenergy.check.service.MapService;
import com.zkenergy.check.service.PermissionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final MapService mapService;
    private final PermissionService permissionService;

    public AuthController(MapService mapService, PermissionService permissionService) {
        this.mapService = mapService;
        this.permissionService = permissionService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, Object> body) {
        String username = text(body.get("username"));
        String password = text(body.get("password"));
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            return ResponseEntity.status(401).body(Map.of("message", "用户名或密码错误"));
        }
        Map<String, Object> user = mapService.auth(username, password);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("message", "用户名或密码错误"));
        }
        return ResponseEntity.ok(permissionService.userPayload(username));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, Object> body) {
        try {
            Map<String, Object> user = mapService.register(body);
            return ResponseEntity.ok(permissionService.userPayload(String.valueOf(user.get("name"))));
        } catch (IllegalArgumentException ex) {
            String message = ex.getMessage() == null ? "注册信息不完整" : ex.getMessage();
            int status = message.contains("已存在") ? 409 : 400;
            return ResponseEntity.status(status).body(Map.of("message", message));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        String username = permissionService.usernameFromToken(authorization);
        if (!StringUtils.hasText(username)) {
            return ResponseEntity.status(401).body(Map.of("message", "登录状态已失效"));
        }
        return ResponseEntity.ok(permissionService.userPayload(username));
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }
}
