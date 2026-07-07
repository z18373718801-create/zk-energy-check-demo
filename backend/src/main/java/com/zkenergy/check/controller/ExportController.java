package com.zkenergy.check.controller;

import com.zkenergy.check.service.ExcelService;
import com.zkenergy.check.service.MapService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ExportController {
    private final ExcelService excelService;
    private final MapService mapService;

    public ExportController(ExcelService excelService, MapService mapService) {
        this.excelService = excelService;
        this.mapService = mapService;
    }

    @GetMapping("/imports/templates/{type}")
    public ResponseEntity<byte[]> template(@PathVariable String type) {
        return xlsx(excelService.template(type), "导入模板-" + type + ".xlsx");
    }

    @GetMapping("/import-records/export")
    public ResponseEntity<byte[]> importRecords() {
        return xlsx(excelService.importRecords(), "导入记录.xlsx");
    }

    @GetMapping("/data-quality/issues/export")
    public ResponseEntity<byte[]> qualityIssues() {
        return xlsx(excelService.qualityIssues(), "质检问题.xlsx");
    }

    @PostMapping("/data-quality/report")
    public ResponseEntity<byte[]> qualityReport() {
        return xlsx(excelService.qualityReport(), "数据质量报告.xlsx");
    }

    @GetMapping("/alerts/rectification-list/export")
    public ResponseEntity<byte[]> rectificationList() {
        return xlsx(excelService.rectificationList(), "整改清单.xlsx");
    }

    @GetMapping("/exports/{type}")
    public ResponseEntity<byte[]> exportGeneric(@PathVariable String type) {
        Map<String, byte[]> exports = Map.of(
                "import-records", excelService.importRecords(),
                "quality-issues", excelService.qualityIssues(),
                "rectification-list", excelService.rectificationList()
        );
        return xlsx(exports.getOrDefault(type, excelService.importRecords()), type + ".xlsx");
    }

    @GetMapping("/export/{resource}")
    public ResponseEntity<byte[]> exportResource(@PathVariable String resource) {
        String table = tableName(resource);
        return xlsx(excelService.exportTable(resourceLabel(resource), mapService.list(table, "id")), resourceLabel(resource) + ".xlsx");
    }

    private String tableName(String resource) {
        switch (resource) {
            case "customers":
                return "customer";
            case "buildings":
                return "building";
            case "enterprises":
                return "enterprise";
            case "devices":
                return "device";
            case "measure-points":
                return "measure_point";
            case "rules":
                return "diagnosis_rule";
            case "check-tasks":
                return "check_task";
            case "alerts":
                return "diagnosis_alert";
            case "reports":
                return "report_record";
            case "project-suggestions":
                return "project_suggestion";
            case "carbon-factors":
                return "carbon_factor";
            case "import-records":
                return "import_record";
            case "quality-checks":
                return "data_quality_check";
            case "quality-issues":
                return "data_quality_issue";
            case "users":
                return "sys_user";
            case "roles":
                return "sys_role";
            case "dictionaries":
                return "dict_type";
            case "analysis":
                return "energy_monthly_stat";
            default:
                return "customer";
        }
    }

    private String resourceLabel(String resource) {
        switch (resource) {
            case "customers":
                return "客户管理";
            case "buildings":
                return "建筑管理";
            case "enterprises":
                return "企业管理";
            case "devices":
                return "设备台账";
            case "measure-points":
                return "测点管理";
            case "rules":
                return "诊断规则";
            case "check-tasks":
                return "体检任务";
            case "alerts":
                return "异常问题";
            case "reports":
                return "体检报告";
            case "project-suggestions":
                return "项目建议";
            case "carbon-factors":
                return "碳排因子";
            case "import-records":
                return "导入记录";
            case "quality-checks":
                return "质检记录";
            case "quality-issues":
                return "质检问题";
            case "users":
                return "用户管理";
            case "roles":
                return "角色管理";
            case "dictionaries":
                return "数据字典";
            case "analysis":
                return "能耗分析数据";
            default:
                return resource;
        }
    }

    private ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(bytes);
    }
}
