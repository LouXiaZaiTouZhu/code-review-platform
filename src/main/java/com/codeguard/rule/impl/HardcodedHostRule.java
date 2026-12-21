package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class HardcodedHostRule implements Rule {

    // 匹配写死的本机地址、IP 地址、带端口的地址
    private static final Pattern HARDCODED_HOST = Pattern.compile(
            "(?i)(https?://)?(localhost|127\\.0\\.0\\.1|0\\.0\\.0\\.0)(:\\d+)?"
                    + "|\\b\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?\\b");

    private static final String MESSAGE =
            "代码中写死了本地地址、IP 或端口，换到其他环境部署时可能连不上，也不方便切换配置。建议把地址提取到 application.yml 或环境变量中统一配置。";

    @Override
    public String id() { return "HARDCODED_HOST"; }

    @Override
    public String name() { return "写死本地地址或端口"; }

    @Override
    public String riskLevel() { return "LOW"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        for (StringLiteralExpr literal : cu.findAll(StringLiteralExpr.class)) {
            if (HARDCODED_HOST.matcher(literal.asString()).find()) {
                int line = literal.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(literal.toString()), MESSAGE));
            }
        }

        return issues;
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
