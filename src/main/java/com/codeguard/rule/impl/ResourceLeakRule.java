package com.codeguard.rule.impl;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.stmt.TryStmt;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class ResourceLeakRule implements Rule {

    // 类型名以这些结尾的，都算需要手动关闭的资源
    private static final Pattern RESOURCE_TYPE = Pattern.compile(
            ".*(InputStream|OutputStream|Reader|Writer|Connection|Statement|ResultSet|RandomAccessFile|FileChannel|Socket)$");

    private static final String MESSAGE =
            "资源（输入输出流、数据库连接等）没有用 try-with-resources 管理或及时关闭，发生异常时容易泄漏，导致句柄或连接耗尽。建议写成 try (InputStream in = ...) { ... }，让 Java 自动关闭。";

    @Override
    public String id() { return "RESOURCE_LEAK"; }

    @Override
    public String name() { return "资源未关闭"; }

    @Override
    public String riskLevel() { return "MEDIUM"; }

    @Override
    public List<Issue> check(CompilationUnit cu) {
        List<Issue> issues = new ArrayList<>();

        for (VariableDeclarator vd : cu.findAll(VariableDeclarator.class)) {
            String typeName = vd.getType().asString();
            if (!RESOURCE_TYPE.matcher(typeName).matches()) continue;
            if (vd.getInitializer().isEmpty()) continue;
            if (inTryResource(vd)) continue;
            if (closedByCall(cu, vd.getNameAsString())) continue;

            int line = vd.getBegin().map(p -> p.line).orElse(0);
            issues.add(new Issue(id(), name(), riskLevel(), line,
                    shorten(vd.toString()), MESSAGE));
        }

        return issues;
    }

    // 判断这个变量声明是不是写在 try (...) 的括号里
    private static boolean inTryResource(VariableDeclarator vd) {
        if (vd.getParentNode().isEmpty()) return false;
        return vd.getParentNode().get().getParentNode()
                .filter(node -> node instanceof TryStmt tryStmt
                        && tryStmt.getResources().contains(vd.getParentNode().get()))
                .isPresent();
    }

    // 代码里已经有 变量名.close() 调用，就不算漏关
    private static boolean closedByCall(CompilationUnit cu, String varName) {
        return cu.findAll(MethodCallExpr.class).stream()
                .anyMatch(call -> call.getNameAsString().equals("close")
                        && call.getScope().map(scope -> scope.toString().equals(varName)).orElse(false));
    }

    private static String shorten(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }
}
