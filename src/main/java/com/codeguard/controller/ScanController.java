package com.codeguard.controller;

import com.codeguard.scanner.CodeScanner;
import com.codeguard.scanner.ScanResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@CrossOrigin
public class ScanController {

    private final CodeScanner scanner;

    public ScanController(CodeScanner scanner) {
        this.scanner = scanner;
    }

    public record ScanRequest(String code) {}

    @PostMapping("/scan")
    public ScanResult scan(@RequestBody ScanRequest request) {
        return scanner.scan(request.code());
    }
}
