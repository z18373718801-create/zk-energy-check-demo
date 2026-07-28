package com.zkenergy.check.controller;

import com.zkenergy.check.service.MapService;
import com.zkenergy.check.service.DiagnosisService;
import com.zkenergy.check.service.ReportService;
import com.zkenergy.check.service.RealtimeAlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final Logger log = LoggerFactory.getLogger(CrudController.class);
    private final MapService mapService;
    private final DiagnosisService diagnosisService;
    private final ReportService reportService;
    private final RealtimeAlertService realtimeAlertService;

    public CrudController(MapService mapService, DiagnosisService diagnosisService, ReportService reportService, RealtimeAlertService realtimeAlertService) {
        this.mapService = mapService;
        this.diagnosisService = diagnosisService;
        this.reportService = reportService;
        this.realtimeAlertService = realtimeAlertService;
    }

    @GetMapping("/customers")
    public List<Map<String, Object>> customers() {
        return mapService.list("customer", "id");
    }

    @GetMapping("/customers/summary")
    public Map<String, Object> customerSummary() {
        return mapService.moduleSummary("customers");
    }

    @GetMapping("/customers/{id}/detail")
    public Map<String, Object> customerDetail(@PathVariable long id) {
        return mapService.customerDetail(id);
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

    @GetMapping("/buildings/summary")
    public Map<String, Object> buildingSummary() {
        return mapService.moduleSummary("buildings");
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

    @GetMapping("/enterprises/summary")
    public Map<String, Object> enterpriseSummary() {
        return mapService.moduleSummary("enterprises");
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

    @GetMapping("/devices/summary")
    public Map<String, Object> deviceSummary() {
        return mapService.moduleSummary("devices");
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

    @GetMapping("/measure-points/summary")
    public Map<String, Object> measurePointSummary() {
        return mapService.moduleSummary("measure-points");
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

    @GetMapping("/rules/summary")
    public Map<String, Object> ruleSummary() {
        return mapService.moduleSummary("rules");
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

    @GetMapping("/check-tasks/summary")
    public Map<String, Object> checkTaskSummary() {
        return mapService.moduleSummary("check-tasks");
    }

    @PostMapping("/check-tasks")
    public Map<String, Object> createCheckTask(@RequestBody Map<String, Object> body) {
        return diagnosisService.createTask(body);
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
        Map<String, Object> result = diagnosisService.runTask(id);
        try {
            Map<String, Object> report = reportService.generateForTask(id);
            result.put("autoReport", report);
            result.put("autoReportStatus", "success");
        } catch (Exception ex) {
            log.warn("Auto report generation failed for checkTaskId={}: {}", id, ex.getMessage(), ex);
            result.put("autoReportStatus", "failed");
            result.put("autoReportMessage", "诊断已完成，但自动生成报告失败，请稍后重新运行诊断。");
        }
        return result;
    }

    @GetMapping("/check-tasks/{id}/result")
    public Map<String, Object> checkTaskResult(@PathVariable long id) {
        return diagnosisService.result(id);
    }

    @PostMapping("/check-tasks/{id}/reports")
    public Map<String, Object> generateTaskReport(@PathVariable long id) {
        return reportService.generateForTask(id);
    }

    @PostMapping("/check-tasks/reports/batch")
    public Map<String, Object> generateTaskReports(@RequestBody Map<String, Object> body) {
        List<?> ids = (List<?>) body.getOrDefault("ids", List.of());
        int count = 0;
        for (Object id : ids) {
            reportService.generateForTask(Long.parseLong(String.valueOf(id)));
            count++;
        }
        return Map.of("count", count, "message", "已生成" + count + "份报告", "affectedIds", ids);
    }

    @GetMapping("/alerts")
    public List<Map<String, Object>> alerts() {
        return mapService.list("diagnosis_alert", "id");
    }

    @PostMapping("/alerts/realtime-detect")
    public Map<String, Object> realtimeDetectAlerts() {
        return realtimeAlertService.detectLatestData();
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

    @GetMapping("/project-suggestions/{id}")
    public Map<String, Object> projectSuggestion(@PathVariable long id) {
        return mapService.get("project_suggestion", id);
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

    @GetMapping("/carbon-factors/summary")
    public Map<String, Object> carbonFactorSummary() {
        return mapService.moduleSummary("carbon-factors");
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

    @GetMapping("/data-quality/summary")
    public Map<String, Object> dataQualitySummary() {
        return mapService.dataQualitySummary();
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

    @GetMapping("/users/summary")
    public Map<String, Object> userSummary() {
        return mapService.moduleSummary("users");
    }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles() {
        return mapService.list("sys_role", "id");
    }

    @GetMapping("/roles/summary")
    public Map<String, Object> roleSummary() {
        return mapService.moduleSummary("roles");
    }

    @GetMapping("/dictionaries")
    public List<Map<String, Object>> dictionaries() {
        return mapService.list("dict_type", "id");
    }

    @GetMapping("/dictionaries/summary")
    public Map<String, Object> dictionarySummary() {
        return mapService.moduleSummary("dictionaries");
    }

    private List<String> fields(String... fields) {
        return Arrays.asList(fields);
    }
}
