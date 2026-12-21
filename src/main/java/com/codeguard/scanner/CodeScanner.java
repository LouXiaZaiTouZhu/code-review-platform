package com.codeguard.scanner;

import com.codeguard.rule.Issue;
import com.codeguard.rule.Rule;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CodeScanner {

    private final List<Rule> rules;

    public CodeScanner(List<Rule> rules) {
        this.rules = rules;
    }

    public ScanResult scan(String code) {
        if (code == null || code.isBlank()) {
            return new ScanResult(false, "代码不能为空", 0, List.of());
        }

        ParserConfiguration config = new ParserConfiguration();
        config.setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17);
        JavaParser parser = new JavaParser(config);
        ParseResult<CompilationUnit> result = parser.parse(code);

        if (!result.isSuccessful() || result.getResult().isEmpty()) {
            String msg = result.getProblems().stream().findFirst()
                    .map(p -> p.getVerboseMessage())
                    .orElse("代码解析失败");
            return new ScanResult(false, "语法解析失败：" + msg, 0, List.of());
        }

        CompilationUnit cu = result.getResult().get();
        List<Issue> issues = new ArrayList<>();
        for (Rule rule : rules) {
            issues.addAll(rule.check(cu));
        }
        issues.sort((a, b) -> Integer.compare(a.line(), b.line()));
        return new ScanResult(true, null, issues.size(), issues);
    }
}

