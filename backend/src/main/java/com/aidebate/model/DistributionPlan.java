package com.aidebate.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 토론 결과(최종 답안)를 실행 가능한 하위 작업으로 쪼개어
 * 워커 노드에 어떻게 배분할지를 담은 계획.
 */
public class DistributionPlan {
    public String planId;
    public String strategy;             // 배분 전략 설명
    public int workerCount;
    public List<SubTask> tasks = new ArrayList<>();
    public List<WorkerNode> workers = new ArrayList<>();
    public int estimatedSeconds;        // 예상 총 소요(시뮬레이션)
}
