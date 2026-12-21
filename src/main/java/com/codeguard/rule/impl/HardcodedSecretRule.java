package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class HardcodedSecretRule implements Rule {

    // 变量名里带这些词就认为是敏感信息
    private static final Pattern SECRET_NAME = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|access_?key|api_?key|token)");

    private static final String MESSAGE =
            "代码中直接写死了密码或密钥，源码一旦外泄，所有环境都会受影响。建议改为从环境变量或配置中心读取，并尽快轮换已经写进代码的密钥。";

    @Override
    public String id() { return "HARDCODED_SECRET"; }

    @Override
    public String name() { return "硬编码密码或密钥"; }

    @Override
    public String riskLevel() { return "HIGH"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        // 情况一：变量声明时直接赋值为字符串，如 String password = "123456";
        for (VariableDeclarator vd : cu.findAll(VariableDeclarator.class)) {
            if (!SECRET_NAME.matcher(vd.getNameAsString()).find()) continue;
            if (vd.getInitializer().isPresent()
                    && vd.getInitializer().get() instanceof StringLiteralExpr literal
                    && literal.asString().length() >= 4) {
                int line = vd.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(vd.toString()), MESSAGE));
            }
        }

        // 情况二：赋值语句，如 this.password = "123456";
        for (AssignExpr assign : cu.findAll(AssignExpr.class)) {
            String targetName = null;
            if (assign.getTarget() instanceof NameExpr n) {
                targetName = n.getNameAsString();
            } else if (assign.getTarget() instanceof FieldAccessExpr f) {
                targetName = f.getNameAsString();
            }
            if (targetName == null || !SECRET_NAME.matcher(targetName).find()) continue;
            if (assign.getValue() instanceof StringLiteralExpr literal
                    && literal.asString().length() >= 4) {
                int line = assign.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(assign.toString()), MESSAGE));
            }
        }

        return issues;
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
