package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class LogInjectionRule implements Rule {

    // 日志框架常见的输出级别方法
    private static final Set<String> LOG_METHODS = Set.of(
            "trace", "debug", "info", "warn", "error");

    private static final String MESSAGE =
            "日志内容直接用 + 拼接变量，如果变量来自用户输入，攻击者可以伪造换行注入假日志（日志注入），拼接也会带来额外的性能开销。建议使用日志框架的占位符，例如 log.info(\"user: {}\", name)。";

    @Override
    public String id() { return "LOG_INJECTION"; }

    @Override
    public String name() { return "日志直接拼接变量"; }

    @Override
    public String riskLevel() { return "MEDIUM"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
            if (!LOG_METHODS.contains(call.getNameAsString())) continue;

            // 调用对象的名字里带 log 就当作日志对象：log、logger、LOG、auditLog 等
            String scope = call.getScope().map(Expression::toString).orElse("").toLowerCase();
            if (!scope.contains("log")) continue;

            // 参数里有字符串拼接就命中
            boolean hasConcat = call.getArguments().stream()
                    .anyMatch(arg -> arg instanceof BinaryExpr be
                            && be.getOperator() == BinaryExpr.Operator.PLUS);

            if (hasConcat) {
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
