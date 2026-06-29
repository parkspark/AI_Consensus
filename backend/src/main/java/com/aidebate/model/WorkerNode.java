package com.aidebate.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 분배된 작업을 실제로 처리하는 워커 노드(시뮬레이션).
 *
 * status: IDLE / RUNNING / DONE / FAILED
 * progress: 0~100 (배정된 전체 작업 대비 진행률)
 */
public class WorkerNode {
    public String id;
    public String name;
    public String host;
    public String status;
    public int progress;
    public String currentTaskTitle;
    public int totalTasks;
    public int completedTasks;
    public List<SubTask> tasks = new ArrayList<>();
    public List<String> log = new ArrayList<>();

    public WorkerNode() {
        this.status = "IDLE";
    }

    public WorkerNode(String id, String name, String host) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.status = "IDLE";
        this.progress = 0;
    }
}
