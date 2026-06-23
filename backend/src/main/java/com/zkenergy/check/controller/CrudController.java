package com.zkenergy.check.controller;

import com.zkenergy.check.service.MapService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CrudController {
    private final MapService mapService;

    public CrudController(MapService mapService) {
        this.mapService = mapService;
    }

    @GetMapping("/customers")
    public List<Map<String, Object>> customers() {
        return mapService.list("customer", "id");
    }

    @PostMapping("/customers")
    public Map<String, Object> createCustomer(@RequestBody Map<String, Object> body) {
        return mapService.create("customer", body, fields("name", "type", "region", "contact", "phone", "stage", "mode"));
    }

    @PutMapping("/customers/{id}")
    public Map<String, Object> updateCustomer(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("customer", id, body, fields("name", "type", "region", "contact", "phone", "stage", "mode"));
    }

    @DeleteMapping("/customers/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable long id) {
        mapService.delete("customer", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/buildings")
    public List<Map<String, Object>> buildings() {
        return mapService.list("building", "id");
    }

    @PostMapping("/buildings")
    public Map<String, Object> createBuilding(@RequestBody Map<String, Object> body) {
        return mapService.create("building", body, fields("customerId", "name", "type", "area", "floors", "users", "openTime", "acType", "lightingType", "metering", "waterMeter", "score", "grade"));
    }

    @PutMapping("/buildings/{id}")
    public Map<String, Object> updateBuilding(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("building", id, body, fields("customerId", "name", "type", "area", "floors", "users", "openTime", "acType", "lightingType", "metering", "waterMeter", "score", "grade"));
    }

    @DeleteMapping("/buildings/{id}")
    public ResponseEntity<Void> deleteBuilding(@PathVariable long id) {
        mapService.delete("building", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/enterprises")
    public List<Map<String, Object>> enterprises() {
        return mapService.list("enterprise", "id");
    }

    @PostMapping("/enterprises")
    public Map<String, Object> createEnterprise(@RequestBody Map<String, Object> body) {
        return mapService.create("enterprise", body, fields("customerId", "name", "industry", "product", "outputValue", "outputAmount", "area", "employees", "energyTypes", "keyDevices", "score", "grade"));
    }

    @PutMapping("/enterprises/{id}")
    public Map<String, Object> updateEnterprise(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("enterprise", id, body, fields("customerId", "name", "industry", "product", "outputValue", "outputAmount", "area", "employees", "energyTypes", "keyDevices", "score", "grade"));
    }

    @DeleteMapping("/enterprises/{id}")
    public ResponseEntity<Void> deleteEnterprise(@PathVariable long id) {
        mapService.delete("enterprise", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/devices")
    public List<Map<String, Object>> devices() {
        return mapService.list("device", "id");
    }

    @PostMapping("/devices")
    public Map<String, Object> createDevice(@RequestBody Map<String, Object> body) {
        return mapService.create("device", body, fields("name", "code", "type", "objectType", "objectId", "buildingId", "enterpriseId", "location", "communication", "status"));
    }

    @PutMapping("/devices/{id}")
    public Map<String, Object> updateDevice(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("device", id, body, fields("name", "code", "type", "objectType", "objectId", "buildingId", "enterpriseId", "location", "communication", "status"));
    }

    @DeleteMapping("/devices/{id}")
    public ResponseEntity<Void> deleteDevice(@PathVariable long id) {
        mapService.delete("device", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/measure-points")
    public List<Map<String, Object>> measurePoints() {
        return mapService.list("measure_point", "id");
    }

    @PostMapping("/measure-points")
    public Map<String, Object> createMeasurePoint(@RequestBody Map<String, Object> body) {
        return mapService.create("measure_point", body, fields("name", "code", "deviceId", "dataType", "unit", "energyType", "analysis", "check"));
    }

    @PutMapping("/measure-points/{id}")
    public Map<String, Object> updateMeasurePoint(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("measure_point", id, body, fields("name", "code", "deviceId", "dataType", "unit", "energyType", "analysis", "check"));
    }

    @DeleteMapping("/measure-points/{id}")
    public ResponseEntity<Void> deleteMeasurePoint(@PathVariable long id) {
        mapService.delete("measure_point", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/rules")
    public List<Map<String, Object>> rules() {
        return mapService.list("diagnosis_rule", "id");
    }

    @PostMapping("/rules")
    public Map<String, Object> createRule(@RequestBody Map<String, Object> body) {
        return mapService.create("diagnosis_rule", body, fields("code", "name", "category", "logic", "threshold", "enabled"));
    }

    @PutMapping("/rules/{id}")
    public Map<String, Object> updateRule(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("diagnosis_rule", id, body, fields("code", "name", "category", "logic", "threshold", "enabled"));
    }

    @DeleteMapping("/rules/{id}")
    public ResponseEntity<Void> deleteRule(@PathVariable long id) {
        mapService.delete("diagnosis_rule", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/check-tasks")
    public List<Map<String, Object>> checkTasks() {
        return mapService.list("check_task", "id");
    }

    @PostMapping("/check-tasks")
    public Map<String, Object> createCheckTask(@RequestBody Map<String, Object> body) {
        return mapService.create("check_task", body, fields("taskNo", "name", "objectType", "objectName", "buildingId", "enterpriseId", "startDate", "endDate", "qualityGrade", "score", "grade", "status"));
    }

    @PutMapping("/check-tasks/{id}")
    public Map<String, Object> updateCheckTask(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("check_task", id, body, fields("taskNo", "name", "objectType", "objectName", "buildingId", "enterpriseId", "startDate", "endDate", "qualityGrade", "score", "grade", "status"));
    }

    @DeleteMapping("/check-tasks/{id}")
    public ResponseEntity<Void> deleteCheckTask(@PathVariable long id) {
        mapService.delete("check_task", id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/check-tasks/{id}/run")
    public Map<String, Object> runCheckTask(@PathVariable long id) {
        return mapService.runCheckTask(id);
    }

    @GetMapping("/alerts")
    public List<Map<String, Object>> alerts() {
        return mapService.list("diagnosis_alert", "id");
    }

    @PostMapping("/alerts")
    public Map<String, Object> createAlert(@RequestBody Map<String, Object> body) {
        return mapService.create("diagnosis_alert", body, fields("code", "taskName", "type", "ruleCode", "objectName", "time", "level", "basis", "suggestion", "status"));
    }

    @PutMapping("/alerts/{id}")
    public Map<String, Object> updateAlert(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("diagnosis_alert", id, body, fields("code", "taskName", "type", "ruleCode", "objectName", "time", "level", "basis", "suggestion", "status"));
    }

    @DeleteMapping("/alerts/{id}")
    public ResponseEntity<Void> deleteAlert(@PathVariable long id) {
        mapService.delete("diagnosis_alert", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports")
    public List<Map<String, Object>> reports() {
        return mapService.list("report_record", "id");
    }

    @PostMapping("/reports")
    public Map<String, Object> createReport(@RequestBody Map<String, Object> body) {
        return mapService.create("report_record", body, fields("name", "type", "objectName", "taskName", "engineer", "createdAt", "status"));
    }

    @PutMapping("/reports/{id}")
    public Map<String, Object> updateReport(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("report_record", id, body, fields("name", "type", "objectName", "taskName", "engineer", "createdAt", "status"));
    }

    @DeleteMapping("/reports/{id}")
    public ResponseEntity<Void> deleteReport(@PathVariable long id) {
        mapService.delete("report_record", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/project-suggestions")
    public List<Map<String, Object>> projectSuggestions() {
        return mapService.list("project_suggestion", "id");
    }

    @PostMapping("/project-suggestions")
    public Map<String, Object> createProjectSuggestion(@RequestBody Map<String, Object> body) {
        return mapService.create("project_suggestion", body, fields("name", "sourceAlert", "objectName", "type", "measure", "investment", "potential", "partner", "mode", "priority", "status"));
    }

    @PutMapping("/project-suggestions/{id}")
    public Map<String, Object> updateProjectSuggestion(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("project_suggestion", id, body, fields("name", "sourceAlert", "objectName", "type", "measure", "investment", "potential", "partner", "mode", "priority", "status"));
    }

    @DeleteMapping("/project-suggestions/{id}")
    public ResponseEntity<Void> deleteProjectSuggestion(@PathVariable long id) {
        mapService.delete("project_suggestion", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/carbon-factors")
    public List<Map<String, Object>> carbonFactors() {
        return mapService.list("carbon_factor", "id");
    }

    @PostMapping("/carbon-factors")
    public Map<String, Object> createCarbonFactor(@RequestBody Map<String, Object> body) {
        return mapService.create("carbon_factor", body, fields("energy", "factor", "unit", "region", "status"));
    }

    @PutMapping("/carbon-factors/{id}")
    public Map<String, Object> updateCarbonFactor(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("carbon_factor", id, body, fields("energy", "factor", "unit", "region", "status"));
    }

    @DeleteMapping("/carbon-factors/{id}")
    public ResponseEntity<Void> deleteCarbonFactor(@PathVariable long id) {
        mapService.delete("carbon_factor", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/import-records")
    public List<Map<String, Object>> importRecords() {
        return mapService.list("import_record", "id");
    }

    @GetMapping("/data-quality/checks")
    public List<Map<String, Object>> dataQualityChecks() {
        return mapService.list("data_quality_check", "id");
    }

    @GetMapping("/data-quality/issues")
    public List<Map<String, Object>> dataQualityIssues() {
        return mapService.list("data_quality_issue", "id");
    }

    @GetMapping("/profiles/buildings")
    public List<Map<String, Object>> buildingProfiles() {
        return mapService.energyProfiles("building");
    }

    @GetMapping("/profiles/enterprises")
    public List<Map<String, Object>> enterpriseProfiles() {
        return mapService.energyProfiles("enterprise");
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users() {
        return mapService.list("sys_user", "id");
    }

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody Map<String, Object> body) {
        return mapService.create("sys_user", body, fields("name", "realName", "phone", "email", "status", "password"));
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("sys_user", id, body, fields("name", "realName", "phone", "email", "status", "password"));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable long id) {
        mapService.delete("sys_user", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles() {
        return mapService.list("sys_role", "id");
    }

    @PostMapping("/roles")
    public Map<String, Object> createRole(@RequestBody Map<String, Object> body) {
        return mapService.create("sys_role", body, fields("code", "name", "status"));
    }

    @PutMapping("/roles/{id}")
    public Map<String, Object> updateRole(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("sys_role", id, body, fields("code", "name", "status"));
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<Void> deleteRole(@PathVariable long id) {
        mapService.delete("sys_role", id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/dictionaries")
    public List<Map<String, Object>> dictionaries() {
        return mapService.list("dict_type", "id");
    }

    @PostMapping("/dictionaries")
    public Map<String, Object> createDictionary(@RequestBody Map<String, Object> body) {
        return mapService.create("dict_type", body, fields("code", "name", "status"));
    }

    @PutMapping("/dictionaries/{id}")
    public Map<String, Object> updateDictionary(@PathVariable long id, @RequestBody Map<String, Object> body) {
        return mapService.update("dict_type", id, body, fields("code", "name", "status"));
    }

    @DeleteMapping("/dictionaries/{id}")
    public ResponseEntity<Void> deleteDictionary(@PathVariable long id) {
        mapService.delete("dict_type", id);
        return ResponseEntity.noContent().build();
    }

    private List<String> fields(String... fields) {
        return Arrays.asList(fields);
    }
}
