package com.aidebate.model;

/**
 * 최종 답안을 실행하기 위해 쪼갠 하위 작업 한 건.
 * 분배 계획 단계에서 워커에 배정된다.
 */
public class SubTask {
    public String id;
    public String title;
    public String description;
    public String assignedWorkerId;
    public int weight;          // 상대적 작업량 (실행 시뮬레이션 시간 가중치)
    public String status;       // PENDING / RUNNING / DONE

    public SubTask() {
        this.status = "PENDING";
    }

    public SubTask(String id, String title, String description, int weight) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.weight = weight;
        this.status = "PENDING";
    }
}
