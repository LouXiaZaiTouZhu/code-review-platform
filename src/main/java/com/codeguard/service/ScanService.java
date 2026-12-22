package com.codeguard.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.codeguard.entity.ScanIssue;
import com.codeguard.entity.ScanTask;
import com.codeguard.mapper.ScanIssueMapper;
import com.codeguard.mapper.ScanTaskMapper;
import org.springframework.stereotype.Service;
import com.codeguard.exception.NotFoundException;


import java.time.LocalDateTime;
import java.util.List;

@Service
public class ScanService {

    private final ScanTaskRunner runner;
    private final ScanTaskMapper taskMapper;
    private final ScanIssueMapper issueMapper;

    public ScanService(ScanTaskRunner runner, ScanTaskMapper taskMapper, ScanIssueMapper issueMapper) {
        this.runner = runner;
        this.taskMapper = taskMapper;
        this.issueMapper = issueMapper;
    }

    // 提交扫描后的返回值：任务 ID 和初始状态
    public record SubmitResult(Long taskId, String status) {}

    // 任务详情：任务本身 + 它的所有问题
    public record TaskDetail(ScanTask task, List<ScanIssue> issues) {}

    public SubmitResult submit(String fileName, String code) {
        // 1. 创建任务，初始状态 PENDING（排队中）
        ScanTask task = new ScanTask();
        task.setFileName(fileName);
        task.setStatus("PENDING");
        task.setTotalIssues(0);
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        // 2. 交给后台线程池异步执行，这一行立刻返回
        runner.runScan(task.getId(), code);

        return new SubmitResult(task.getId(), "PENDING");
    }

    public TaskDetail getTaskDetail(Long taskId) {
        ScanTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new NotFoundException("任务 " + taskId + " 不存在");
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
