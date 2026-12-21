package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class SqlConcatRule implements Rule {

    // 同时出现 select/insert/update/delete 和 from/into/set/values/where 才当成 SQL 语句
    private static final Pattern SQL_PATTERN = Pattern.compile(
            "(?i)\\b(select|insert|update|delete)\\b[\\s\\S]*\\b(from|into|set|values|where)\\b");

    @Override
    public String id() { return "SQL_CONCAT"; }

    @Override
    public String name() { return "SQL 语句字符串拼接"; }

    @Override
    public String riskLevel() { return "HIGH"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();
        for (BinaryExpr expr : cu.findAll(BinaryExpr.class)) {
            if (expr.getOperator() != BinaryExpr.Operator.PLUS) continue;
            // 只处理最外层拼接，避免 a + b + c 被重复报两次
            if (expr.getParentNode().isPresent()
                    && expr.getParentNode().get() instanceof BinaryExpr parent
                    && parent.getOperator() == BinaryExpr.Operator.PLUS) {
                continue;
            }

            List<Expression> parts = new ArrayList<>();
            flatten(expr, parts);

            StringBuilder literalText = new StringBuilder();
            boolean hasDynamic = false;
            for (Expression part : parts) {
                if (part instanceof StringLiteralExpr literal) {
                    literalText.append(literal.asString()).append(' ');
                } else if (!part.isNullLiteralExpr()) {
                    hasDynamic = true;
                }
            }

            if (hasDynamic && SQL_PATTERN.matcher(literalText).find()) {
                int line = expr.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(expr.toString()),
                        "SQL 语句通过字符串拼接了动态变量，外部输入可能改变 SQL 语义，造成 SQL 注入。建议改用 PreparedStatement 占位符 ? 或 MyBatis 的 #{}。"));
            }
        }
        return issues;
    }

    private static void flatten(Expression expr, List<Expression> parts) {
        if (expr instanceof BinaryExpr be && be.getOperator() == BinaryExpr.Operator.PLUS) {
            flatten(be.getLeft(), parts);
            flatten(be.getRight(), parts);
        } else {
            parts.add(expr);
        }
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
