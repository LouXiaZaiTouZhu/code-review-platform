package com.codeguard.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.codeguard.entity.ScanIssue;
import com.codeguard.entity.ScanTask;
import com.codeguard.mapper.ScanIssueMapper;
import com.codeguard.mapper.ScanTaskMapper;
import com.codeguard.rule.Issue;
import com.codeguard.scanner.CodeScanner;
import com.codeguard.scanner.ScanResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ScanService {

    private final CodeScanner scanner;
    private final ScanTaskMapper taskMapper;
    private final ScanIssueMapper issueMapper;

    public ScanService(CodeScanner scanner, ScanTaskMapper taskMapper, ScanIssueMapper issueMapper) {
        this.scanner = scanner;
        this.taskMapper = taskMapper;
        this.issueMapper = issueMapper;
    }

    // 给接口返回的外层格式
    public record ScanResponse(Long taskId, boolean parsed, String error, int total, List<Issue> issues) {}

    // 任务详情：任务本身 + 它的所有问题
    public record TaskDetail(ScanTask task, List<ScanIssue> issues) {}

    @Transactional
    public ScanResponse scanAndSave(String fileName, String code) {
        // 1. 先插入任务记录，状态 RUNNING
        ScanTask task = new ScanTask();
        task.setFileName(fileName);
        task.setStatus("RUNNING");
        task.setTotalIssues(0);
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task); // 插入后 task.getId() 自动回填自增主键

        // 2. 执行规则扫描
        ScanResult result = scanner.scan(code);

        // 3. 每个命中的问题存进 scan_issue 表
        for (Issue issue : result.issues()) {
            ScanIssue row = new ScanIssue();
            row.setTaskId(task.getId());
            row.setRuleId(issue.ruleId());
            row.setRuleName(issue.ruleName());
            row.setRiskLevel(issue.riskLevel());
            row.setLine(issue.line());
            row.setSnippet(issue.snippet());
            row.setMessage(issue.message());
            row.setCreatedAt(LocalDateTime.now());
            issueMapper.insert(row);
        }

        // 4. 更新任务状态：解析成功 SUCCESS，失败 FAILED
        task.setStatus(result.parsed() ? "SUCCESS" : "FAILED");
        task.setTotalIssues(result.total());
        task.setErrorMsg(result.error());
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);

        return new ScanResponse(task.getId(), result.parsed(), result.error(), result.total(), result.issues());
    }

    public TaskDetail getTaskDetail(Long taskId) {
        ScanTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return null;
        }
        List<ScanIssue> issues = issueMapper.selectList(
                new QueryWrapper<ScanIssue>().eq("task_id", taskId).orderByAsc("line"));
        return new TaskDetail(task, issues);
    }

    public List<ScanTask> listTasks() {
        return taskMapper.selectList(
                new QueryWrapper<ScanTask>().orderByDesc("id").last("LIMIT 20"));
    }
}
