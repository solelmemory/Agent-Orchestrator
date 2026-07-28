package com.orchestrator.task;

import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TaskStore {
    private final AtomicLong sequence = new AtomicLong(6);
    private final List<Map<String, Object>> tasks = new CopyOnWriteArrayList<>(List.of(
        task(1, null, "增加学生年级修改功能", "Planner", "PLANNED", "HIGH", 80, 0),
        task(2, 1L, "编辑页面与 API 调整", "Coding", "DEVELOPING", "MEDIUM", 65, 3),
        task(3, 1L, "Controller、Service、Mapper", "Coding", "DONE", "LOW", 100, 4),
        task(4, 1L, "生成数据库迁移 SQL", "Coding", "TESTING", "HIGH", 75, 2),
        task(5, 1L, "接口与回归测试", "Test", "TODO", "MEDIUM", 0, 0)
    ));

    public List<Map<String, Object>> list() { return tasks; }
    public Map<String, Object> create(String name, String agent, String risk, Long parentId, String status) {
        Map<String, Object> value = task(sequence.getAndIncrement(), parentId, name, agent, status, risk == null ? "MEDIUM" : risk, 0, 0);
        tasks.add(value); return value;
    }
    public Map<String, Object> get(long id) { return tasks.stream().filter(t -> Objects.equals(t.get("id"), id)).findFirst().orElseThrow(() -> new NoSuchElementException("任务不存在: " + id)); }
    public Map<String, Object> transition(long id, String status) { return transition(id, status, "SYSTEM", "状态流转"); }
    public Map<String, Object> transition(long id, String status, String agent, String message) { Map<String, Object> current = get(id); current.put("status", status); current.put("updatedAt", OffsetDateTime.now().toString()); timeline(current).add(Map.of("status", status, "agent", agent, "message", message, "time", OffsetDateTime.now().toString())); if ("RELEASED".equals(status)) current.put("progress", 100); return current; }
    public void setProgress(long id, int progress) { get(id).put("progress", progress); }
    public void setFileCount(long id, int files) { get(id).put("fileCount", files); }
    private Map<String, Object> task(long id, Long parentId, String name, String agent, String status, String risk, int progress, int files) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", id); value.put("parentId", parentId); value.put("name", name); value.put("agent", agent); value.put("status", status); value.put("risk", risk); value.put("progress", progress); value.put("fileCount", files); value.put("updatedAt", OffsetDateTime.now().toString()); value.put("timeline", new CopyOnWriteArrayList<>(List.of(Map.of("status", status, "agent", agent, "message", "任务已创建", "time", OffsetDateTime.now().toString())))); return value;
    }
    @SuppressWarnings("unchecked") private List<Map<String, Object>> timeline(Map<String, Object> task) { return (List<Map<String, Object>>) task.get("timeline"); }
}
