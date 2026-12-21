package com.codeguard.scanner;

import com.codeguard.rule.Issue;
import java.util.List;

public record ScanResult(boolean parsed, String error, int total, List<Issue> issues) {
}
