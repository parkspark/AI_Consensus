package com.aidebate.service;

import com.aidebate.model.DebateSession;
import com.aidebate.model.DistributionPlan;
import com.aidebate.model.SubTask;
import com.aidebate.model.WorkerNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 토론 최종 답안을 "실행 가능한 하위 작업"으로 쪼개 워커에 라운드로빈 배분(계획)하고,
 * 실행 단계에서는 각 워커의 진행률을 SSE로 스트리밍한다. (모두 시뮬레이션)
 */
@Service
public class DistributionService {

    private final DebateService debateService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    @Value("${debate.worker-tick-ms:450}")
    private long tickMs;

    public DistributionService(DebateService debateService) {
        this.debateService = debateService;
    }

    /** 분배 계획을 생성해 세션에 저장하고 반환한다. */
    public DistributionPlan plan(String sessionId, int workerCount) {
        DebateSession session = debateService.get(sessionId);
        if (session.summary == null) {
            throw new IllegalStateException("토론 요약이 아직 없습니다. 토론을 먼저 완료하세요.");
        }
        int workers = Math.max(1, Math.min(workerCount, 6));

        DistributionPlan p = new DistributionPlan();
        p.planId = UUID.randomUUID().toString().substring(0, 8);
        p.workerCount = workers;
        p.strategy = "최종 답안을 " + DEFAULT_TASKS.length + "개 하위 작업으로 분해 → "
                + workers + "개 워커에 라운드로빈으로 배분 (작업량 가중치 기반).";

        // 1) 하위 작업 생성
        for (int i = 0; i < DEFAULT_TASKS.length; i++) {
            String[] t = DEFAULT_TASKS[i];
            SubTask task = new SubTask(
                    "T" + (i + 1),
                    t[0],
                    t[1],
                    3 + ThreadLocalRandom.current().nextInt(6) // weight 3~8
            );
            p.tasks.add(task);
        }

        // 2) 워커 생성
        for (int w = 0; w < workers; w++) {
            WorkerNode node = new WorkerNode(
                    "w" + (w + 1),
                    "worker-" + (w + 1),
                    "10.0.0." + (11 + w));
            p.workers.add(node);
        }

        // 3) 라운드로빈 배분
        for (int i = 0; i < p.tasks.size(); i++) {
            WorkerNode node = p.workers.get(i % workers);
            SubTask task = p.tasks.get(i);
            task.assignedWorkerId = node.id;
            node.tasks.add(task);
        }
        int maxLoad = 0;
        for (WorkerNode node : p.workers) {
            node.totalTasks = node.tasks.size();
            int load = node.tasks.stream().mapToInt(t -> t.weight).sum();
            maxLoad = Math.max(maxLoad, load);
        }
        // 병렬 실행이므로 총 소요 ≈ 가장 무거운 워커의 작업량
        p.estimatedSeconds = Math.max(3, maxLoad);

        session.plan = p;
        session.status = "PLANNED";
        return p;
    }

    /**
     * 실행 단계: 각 워커가 배정된 작업을 순차 처리하는 과정을 tick 단위로 진행시키며
     * 전체 워커 스냅샷을 SSE로 푸시한다.
     */
    public SseEmitter execute(String sessionId) {
        DebateSession session = debateService.get(sessionId);
        DistributionPlan plan = session.plan;
        SseEmitter emitter = new SseEmitter(0L);
        if (plan == null) {
            safeSend(emitter, "error", new ErrorEvent("분배 계획이 없습니다. 먼저 계획을 생성하세요."));
            emitter.complete();
            return emitter;
        }
        executor.submit(() -> runExecution(session, plan, emitter));
        return emitter;
    }

    private void runExecution(DebateSession session, DistributionPlan plan, SseEmitter emitter) {
        try {
            session.status = "EXECUTING";

            // 워커 상태 초기화
            for (WorkerNode w : plan.workers) {
                w.status = w.totalTasks == 0 ? "DONE" : "RUNNING";
                w.progress = w.totalTasks == 0 ? 100 : 0;
                w.completedTasks = 0;
                w.log.clear();
                if (w.totalTasks > 0) {
                    w.currentTaskTitle = w.tasks.get(0).title;
                    w.log.add("작업 시작: " + w.currentTaskTitle);
                }
            }
            safeSend(emitter, "progress", snapshot(plan));

            // 각 워커별 진행도(0~totalWeight). 누적으로 굴린다.
            int[] doneWeight = new int[plan.workers.size()];

            boolean allDone = false;
            while (!allDone) {
                sleep(tickMs);
                allDone = true;

                for (int i = 0; i < plan.workers.size(); i++) {
                    WorkerNode w = plan.workers.get(i);
                    if (!"RUNNING".equals(w.status)) continue;

                    int totalWeight = w.tasks.stream().mapToInt(t -> t.weight).sum();
                    if (totalWeight == 0) {
                        w.status = "DONE";
                        w.progress = 100;
                        continue;
                    }

                    // 이번 tick에 진행할 양 (랜덤)
                    doneWeight[i] += 1 + ThreadLocalRandom.current().nextInt(2);
                    if (doneWeight[i] > totalWeight) doneWeight[i] = totalWeight;

                    // 누적 진행을 작업 경계에 매핑 → currentTask / completedTasks 갱신
                    int acc = 0, completed = 0;
                    String current = null;
                    for (SubTask t : w.tasks) {
                        if (doneWeight[i] >= acc + t.weight) {
                            if (!"DONE".equals(t.status)) {
                                t.status = "DONE";
                                w.log.add("완료: " + t.title);
                            }
                            completed++;
                        } else if (current == null) {
                            t.status = "RUNNING";
                            current = t.title;
                        }
                        acc += t.weight;
                    }
                    w.completedTasks = completed;
                    w.currentTaskTitle = current;
                    w.progress = (int) Math.round(doneWeight[i] * 100.0 / totalWeight);

                    if (doneWeight[i] >= totalWeight) {
                        w.status = "DONE";
                        w.progress = 100;
                        w.currentTaskTitle = null;
                        w.log.add("모든 작업 완료 ✓");
                    } else {
                        allDone = false;
                    }
                }
                safeSend(emitter, "progress", snapshot(plan));
            }

            session.status = "EXECUTED";
            safeSend(emitter, "done", new DoneEvent("EXECUTED",
                    plan.tasks.size(), plan.workers.size()));
            emitter.complete();
        } catch (Exception e) {
            session.status = "ERROR";
            safeSend(emitter, "error", new ErrorEvent(e.getMessage()));
            emitter.completeWithError(e);
        }
    }

    /** SSE로 보낼 워커 스냅샷(불변 복사). */
    private List<WorkerNode> snapshot(DistributionPlan plan) {
        // CopyOnWrite가 아니므로 얕은 복사본을 만들어 직렬화 중 변형 위험을 줄인다.
        return new ArrayList<>(plan.workers);
    }

    private void safeSend(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException e) {
            // 클라이언트 종료 — 무시
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public record DoneEvent(String status, int totalTasks, int workerCount) {}
    public record ErrorEvent(String message) {}

    /** 최종 답안 실행을 위한 표준 하위 작업 템플릿 (제목, 설명). */
    private static final String[][] DEFAULT_TASKS = {
            {"근거 데이터 수집", "최종 답안이 인용한 주장에 대한 1차 데이터/출처를 수집한다."},
            {"반례 검증", "비판자가 제기한 경계 사례가 실제로 성립하는지 확인한다."},
            {"실행 가능성 분석", "검증자가 지적한 비용/리스크를 정량화한다."},
            {"이해관계자 영향 분석", "그룹별 영향 분포를 추정한다(평균이 아닌 분포)."},
            {"파일럿 설계", "조건부 권장안을 소규모로 검증할 실험을 설계한다."},
            {"리포트 작성", "결과를 의사결정용 요약 리포트로 종합한다."},
    };
}
