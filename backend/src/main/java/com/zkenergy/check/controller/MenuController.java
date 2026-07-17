package com.zkenergy.check.controller;

import com.zkenergy.check.service.PermissionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MenuController {
    private final PermissionService permissionService;

    public MenuController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping("/menus")
    public List<Map<String, Object>> menus(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return permissionService.menusForRole(permissionService.roleFromToken(authorization));
    }
}
