package com.codeguard.controller;

import com.codeguard.entity.ScanTask;
import com.codeguard.service.ScanService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin
public class ScanController {

    private final ScanService scanService;

    public ScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    // 请求体：code 必传，fileName 可选（不传就是 null）
    public record ScanRequest(String code, String fileName) {}

    @PostMapping("/scan")
    public ScanService.SubmitResult scan(@RequestBody ScanRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw new IllegalArgumentException("code 不能为空");
        }
        return scanService.submit(request.fileName(), request.code());
    }


    @GetMapping("/tasks")
    public List<ScanTask> listTasks() {
        return scanService.listTasks();
    }

    @GetMapping("/tasks/{id}")
    public ScanService.TaskDetail getTask(@PathVariable Long id) {
        return scanService.getTaskDetail(id);
    }
}
