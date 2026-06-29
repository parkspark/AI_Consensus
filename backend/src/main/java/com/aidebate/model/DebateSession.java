package com.aidebate.model;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 하나의 토론 세션 상태(인메모리). 토론 발언, 최종 요약, 분배 계획을 모두 보관한다.
 *
 * status: CREATED → DEBATING → SUMMARIZED → (PLANNED) → (EXECUTING) → (EXECUTED)
 */
public class DebateSession {
    public String id;
    public String prompt;
    public int maxRounds;
    public List<String> modelIds;
    public String status;
    public Instant createdAt;

    public final List<DebateMessage> messages = new CopyOnWriteArrayList<>();
    public volatile String summary;          // 최종 종합 답안 본문
    public volatile DistributionPlan plan;   // 분배 계획 (생성 후)

    // SSE 스트림이 토론을 중복 실행하지 않도록 보호하는 플래그
    public volatile boolean debateStarted = false;

    public DebateSession(String id, String prompt, int maxRounds, List<String> modelIds) {
        this.id = id;
        this.prompt = prompt;
        this.maxRounds = maxRounds;
        this.modelIds = modelIds;
        this.status = "CREATED";
        this.createdAt = Instant.now();
    }
}
