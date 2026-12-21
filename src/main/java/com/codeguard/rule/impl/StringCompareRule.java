package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class StringCompareRule implements Rule {

    private static final String MESSAGE_EQ =
            "用 == 或 != 比较字符串时，比较的是两个对象的引用地址而不是内容，结果可能不符合预期。建议改用 equals，并写成 \"常量\".equals(变量) 的形式避免空指针。";

    private static final String MESSAGE_EQUALS =
            "直接在可能为 null 的变量上调用 equals 或 equalsIgnoreCase，变量为 null 时会抛出 NullPointerException。建议常量写在前面，如 \"常量\".equals(变量)，或使用 Objects.equals。";

    @Override
    public String id() { return "STRING_COMPARE"; }

    @Override
    public String name() { return "字符串比较空指针风险"; }

    @Override
    public String riskLevel() { return "MEDIUM"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        // 情况一：变量 == "字面量"，或 "字面量" == 变量
        for (BinaryExpr expr : cu.findAll(BinaryExpr.class)) {
            boolean isEqOp = expr.getOperator() == BinaryExpr.Operator.EQUALS
                    || expr.getOperator() == BinaryExpr.Operator.NOT_EQUALS;
            if (!isEqOp) continue;

            Expression left = expr.getLeft();
            Expression right = expr.getRight();
            boolean leftLit = left instanceof StringLiteralExpr;
            boolean rightLit = right instanceof StringLiteralExpr;

            boolean literalVsDynamic =
                    (leftLit && !rightLit && !(right instanceof NullLiteralExpr))
                            || (rightLit && !leftLit && !(left instanceof NullLiteralExpr));

            if (literalVsDynamic) {
                int line = expr.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(expr.toString()), MESSAGE_EQ));
            }
        }

        // 情况二：变量.equals("字面量")，变量可能为 null
        for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
            String methodName = call.getNameAsString();
            if (!methodName.equals("equals") && !methodName.equals("equalsIgnoreCase")) continue;
            if (call.getScope().isEmpty()) continue;

            // "常量".equals(变量) 是安全写法，不报
            if (call.getScope().get() instanceof StringLiteralExpr) continue;
            // 只处理 equals("常量") 这种和字符串比较的情况
            if (call.getArguments().size() != 1
                    || !(call.getArgument(0) instanceof StringLiteralExpr)) continue;

            int line = call.getBegin().map(p -> p.line).orElse(0);
            issues.add(new Issue(id(), name(), riskLevel(), line,
                    shorten(call.toString()), MESSAGE_EQUALS));
        }

        return issues;
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
