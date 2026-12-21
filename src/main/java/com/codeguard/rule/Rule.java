package com.codeguard.rule;

import com.github.javaparser.ast.CompilationUnit;
import java.util.List;

public interface Rule {
    String id();
    String name();
    String riskLevel();
    List<Issue> check(CompilationUnit cu);
}
