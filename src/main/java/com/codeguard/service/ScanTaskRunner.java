package com.codeguard.service;

import com.codeguard.entity.ScanIssue;
import com.codeguard.entity.ScanTask;
import com.codeguard.mapper.ScanIssueMapper;
import com.codeguard.mapper.ScanTaskMapper;
import com.codeguard.rule.Issue;
import com.codeguard.scanner.CodeScanner;
import com.codeguard.scanner.ScanResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ScanTaskRunner {

    private static final Logger log = LoggerFactory.getLogger(ScanTaskRunner.class);

    private final CodeScanner scanner;
    private final ScanTaskMapper taskMapper;
    private final ScanIssueMapper issueMapper;

    public ScanTaskRunner(CodeScanner scanner, ScanTaskMapper taskMapper, ScanIssueMapper issueMapper) {
        this.scanner = scanner;
        this.taskMapper = taskMapper;
        this.issueMapper = issueMapper;
    }

    @Async("scanExecutor")
    public void runScan(Long taskId, String code) {
        ScanTask task = taskMapper.selectById(taskId);
        if (task == null) return;

        try {
            // 1. 标记为 RUNNING
            task.setStatus("RUNNING");
            taskMapper.updateById(task);

            // 2. 执行规则扫描
            ScanResult result = scanner.scan(code);

            // 3. 每个命中的问题存进 scan_issue
            for (Issue issue : result.issues()) {
                ScanIssue row = new ScanIssue();
                row.setTaskId(taskId);
                row.setRuleId(issue.ruleId());
                row.setRuleName(issue.ruleName());
                row.setRiskLevel(issue.riskLevel());
                row.setLine(issue.line());
                row.setSnippet(issue.snippet());
                row.setMessage(issue.message());
                row.setCreatedAt(LocalDateTime.now());
                issueMapper.insert(row);
            }

            // 4. 更新最终状态
            task.setStatus(result.parsed() ? "SUCCESS" : "FAILED");
            task.setTotalIssues(result.total());
            task.setErrorMsg(result.error());
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
        } catch (Exception e) {
            // 兜底：出现意外异常也要把任务标成 FAILED，不能一直卡在 RUNNING
            log.error("扫描任务 {} 执行失败", taskId, e);
            task.setStatus("FAILED");
            task.setErrorMsg("服务内部错误：" + e.getMessage());
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
        }
    }
}
