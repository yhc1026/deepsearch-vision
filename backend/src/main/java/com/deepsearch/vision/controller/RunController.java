package com.deepsearch.vision.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.RunDetail;
import com.deepsearch.vision.service.VisionService;

/**
 * 查询入口：Vision 前端调用。
 */
@RestController
@RequestMapping("/api/runs")
public class RunController {

    private final VisionService visionService;

    public RunController(VisionService visionService) {
        this.visionService = visionService;
    }

    @GetMapping
    public List<Run> listRuns(@RequestParam(defaultValue = "50") int limit) {
        return visionService.listRuns(limit);
    }

    @GetMapping("/{runId}")
    public RunDetail getRunDetail(@PathVariable UUID runId) {
        return visionService.getRunDetail(runId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "run not found"));
    }

    @GetMapping("/{runId}/logs")
    public List<LogEntry> getLogs(@PathVariable UUID runId,
                                  @RequestParam(defaultValue = "500") int limit) {
        return visionService.listLogs(runId, limit);
    }
}
