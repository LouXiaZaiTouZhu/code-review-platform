package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class PathTraversalRule implements Rule {

    // 用这些类创建对象时，参数会被当成文件路径
    private static final Set<String> FILE_TYPES = Set.of(
            "File", "FileInputStream", "FileOutputStream",
            "FileReader", "FileWriter", "RandomAccessFile");

    private static final String MESSAGE =
            "文件路径由变量或拼接内容动态生成，如果变量来自用户输入，攻击者可以用 ../ 跳出原本的目录读取任意文件（路径穿越）。建议对路径做规范化校验，例如校验 path.toRealPath().startsWith(基准目录)。";

    @Override
    public String id() { return "PATH_TRAVERSAL"; }

    @Override
    public String name() { return "路径穿越风险"; }

    @Override
    public String riskLevel() { return "HIGH"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        // 情况一：new File(xxx)、new FileInputStream(xxx) 等
        for (ObjectCreationExpr expr : cu.findAll(ObjectCreationExpr.class)) {
            String typeName = expr.getType().getNameAsString();
            if (!FILE_TYPES.contains(typeName)) continue;
            if (hasDynamicArgument(expr.getArguments())) {
                int line = expr.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(expr.toString()), MESSAGE));
            }
        }

        // 情况二：Paths.get(xxx)、Path.of(xxx)
        for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
            String scope = call.getScope().map(Expression::toString).orElse("");
            boolean isPathsGet = (scope.equals("Paths") || scope.equals("Path"))
                    && (call.getNameAsString().equals("get") || call.getNameAsString().equals("of"));
            if (!isPathsGet) continue;
            if (hasDynamicArgument(call.getArguments())) {
                int line = call.getBegin().map(p -> p.line).orElse(0);
                issues.add(new Issue(id(), name(), riskLevel(), line,
                        shorten(call.toString()), MESSAGE));
            }
        }

        return issues;
    }

    // 参数里只要有一个不是字符串字面量，就算动态路径
    private static boolean hasDynamicArgument(List<Expression> args) {
        return args.stream().anyMatch(arg -> !(arg instanceof StringLiteralExpr));
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
