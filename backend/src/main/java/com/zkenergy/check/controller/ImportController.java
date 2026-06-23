package com.zkenergy.check.controller;

import com.zkenergy.check.service.ImportService;
import com.zkenergy.check.service.QualityService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/imports")
public class ImportController {
    private final ImportService importService;
    private final QualityService qualityService;

    public ImportController(ImportService importService, QualityService qualityService) {
        this.importService = importService;
        this.qualityService = qualityService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "importType", defaultValue = "energy_data") String importType,
                                      @RequestParam(value = "objectType", required = false) String objectType,
                                      @RequestParam(value = "buildingId", required = false) Long buildingId,
                                      @RequestParam(value = "enterpriseId", required = false) Long enterpriseId) {
        return importService.upload(file, importType, objectType, buildingId, enterpriseId);
    }

    @GetMapping("/{id}/errors")
    public List<Map<String, Object>> errors(@PathVariable long id) {
        return importService.errors(id);
    }

    @PostMapping("/{id}/quality-check")
    public Map<String, Object> qualityCheck(@PathVariable long id) {
        return qualityService.runForImport(id);
    }
}
