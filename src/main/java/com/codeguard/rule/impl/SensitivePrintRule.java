package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.MethodCallExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class SensitivePrintRule implements Rule {

    // 参数里出现这些词就认为打印了敏感信息
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|access_?key|api_?key|idcard|id_card|card_?no)");

    private static final String MESSAGE =
            "使用 System.out 输出包含密码、令牌等敏感信息的变量，控制台输出可能被采集进日志导致泄露。建议删除调试输出，或改用日志框架并对敏感字段做脱敏处理。";

    @Override
    public String id() { return "SENSITIVE_PRINT"; }

    @Override
    public String name() { return "控制台打印敏感信息"; }

    @Override
    public String riskLevel() { return "MEDIUM"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
            String methodName = call.getNameAsString();
            if (!methodName.equals("println") && !methodName.equals("print") && !methodName.equals("printf")) {
                continue;
            }

            // 只关心 System.out.xxx 和 System.err.xxx
            boolean isConsole = call.getScope()
                    .map(scope -> scope.toString().equals("System.out")
                            || scope.toString().equals("System.err"))
                    .orElse(false);
            if (!isConsole) continue;

            // 只要任意一个参数里出现敏感词就命中
            boolean hasSensitive = call.getArguments().stream()
                    .anyMatch(arg -> SENSITIVE.matcher(arg.toString()).find());

            if (hasSensitive) {
                int line = call.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(call.toString()), MESSAGE));
            }
        }

        return issues;
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
