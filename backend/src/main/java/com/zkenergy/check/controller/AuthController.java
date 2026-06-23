package com.zkenergy.check.controller;

import com.zkenergy.check.service.MapService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final MapService mapService;

    public AuthController(MapService mapService) {
        this.mapService = mapService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, Object> body) {
        String username = String.valueOf(body.getOrDefault("username", "admin"));
        String password = String.valueOf(body.getOrDefault("password", "123456"));
        Map<String, Object> user = mapService.auth(username, password);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("message", "用户名或密码错误"));
        }
        return ResponseEntity.ok(user);
    }
}
