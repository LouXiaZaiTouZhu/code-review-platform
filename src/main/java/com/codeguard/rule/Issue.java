package com.codeguard.rule;

public record Issue(String ruleId, String ruleName, String riskLevel,
                    int line, String snippet, String message) {
}
