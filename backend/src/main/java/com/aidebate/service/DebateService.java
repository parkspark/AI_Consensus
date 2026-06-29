package com.aidebate.service;

import com.aidebate.model.DebateMessage;
import com.aidebate.model.DebateRequest;
import com.aidebate.model.DebateSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 토론 세션의 생성·조회·실행을 담당. 발언은 SSE로 실시간 푸시한다.
 *
 * ai_debate.py 의 run_debate() 루프를 그대로 옮겼다:
 *   라운드 × 선택 모델 순회 → 마지막에 종합 답안.
 * 단, 모델 호출은 PseudoModelService 로 대체.
 */
@Service
public class DebateService {

    private final PseudoModelService models;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, DebateSession> sessions = new ConcurrentHashMap<>();

    @Value("${debate.turn-delay-ms:900}")
    private long turnDelayMs;

    public DebateService(PseudoModelService models) {
        this.models = models;
    }

    public DebateSession create(DebateRequest req) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        DebateSession session = new DebateSession(id, req.prompt(), req.maxRounds(), req.modelIds());
        sessions.put(id, session);
        return session;
    }

    public DebateSession get(String id) {
        DebateSession s = sessions.get(id);
        if (s == null) {
            throw new IllegalArgumentException("세션을 찾을 수 없습니다: " + id);
        }
        return s;
    }

    /**
     * SSE 스트림을 연다. 스트림이 열릴 때 토론을 시작(1회 보장)하고,
     * 이미 쌓인 발언이 있으면 먼저 재생(replay)한 뒤 라이브로 이어붙인다.
     */
    public SseEmitter stream(String id) {
        DebateSession session = get(id);
        SseEmitter emitter = new SseEmitter(0L); // 무제한 타임아웃

        // 재접속 시: 기존 메시지 재생
        for (DebateMessage m : session.messages) {
            safeSend(emitter, eventTypeFor(m), m);
        }

        synchronized (session) {
            if (session.debateStarted) {
                // 이미 끝난 토론이면 done 이벤트로 마무리
                if (!"DEBATING".equals(session.status) && !"CREATED".equals(session.status)) {
                    safeSend(emitter, "done", new DoneEvent(session.status));
                    emitter.complete();
                }
                return emitter;
            }
            session.debateStarted = true;
        }

        executor.submit(() -> runDebate(session, emitter));
        return emitter;
    }

    private void runDebate(DebateSession session, SseEmitter emitter) {
        try {
            session.status = "DEBATING";

            // 0) 주제 안내(시스템 메시지)
            DebateMessage intro = system(session,
                    "📌 토론 주제: " + session.prompt
                    + "  ·  최대 " + session.maxRounds + "라운드"
                    + "  ·  참여 모델 " + session.modelIds.size() + "개");
            push(session, emitter, intro);
            sleep(turnDelayMs);

            // 1) 라운드 루프
            for (int round = 1; round <= session.maxRounds; round++) {
                int order = 0;
                for (String modelId : session.modelIds) {
                    var info = models.info(modelId);
                    String content = models.generate(modelId, session.prompt, round, order);
                    DebateMessage msg = new DebateMessage(
                            UUID.randomUUID().toString(),
                            modelId, info.name(), info.role(), info.avatar(),
                            round, "MESSAGE", content, Instant.now());
                    push(session, emitter, msg);
                    order++;
                    sleep(turnDelayMs);
                }
            }

            // 2) 최종 종합 답안
            String summaryText = models.synthesize(session.prompt, session.maxRounds, session.modelIds);
            session.summary = summaryText;
            DebateMessage summary = new DebateMessage(
                    UUID.randomUUID().toString(),
                    "claude", "Claude", "최종 종합", "✅",
                    session.maxRounds, "SUMMARY", summaryText, Instant.now());
            push(session, emitter, summary);

            session.status = "SUMMARIZED";
            safeSend(emitter, "done", new DoneEvent(session.status));
            emitter.complete();
        } catch (Exception e) {
            session.status = "ERROR";
            safeSend(emitter, "error", new ErrorEvent(e.getMessage()));
            emitter.completeWithError(e);
        }
    }

    // ── 내부 헬퍼 ────────────────────────────────────────────────────────

    private DebateMessage system(DebateSession session, String text) {
        return new DebateMessage(UUID.randomUUID().toString(),
                "system", "오케스트레이터", "system", "📡", 0, "SYSTEM", text, Instant.now());
    }

    private void push(DebateSession session, SseEmitter emitter, DebateMessage msg) {
        session.messages.add(msg);
        safeSend(emitter, eventTypeFor(msg), msg);
    }

    private String eventTypeFor(DebateMessage m) {
        return switch (m.type()) {
            case "SUMMARY" -> "summary";
            case "SYSTEM" -> "system";
            default -> "message";
        };
    }

    private void safeSend(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException e) {
            // 클라이언트가 끊겼을 수 있음 — 데모에서는 조용히 무시
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // SSE 이벤트 페이로드
    public record DoneEvent(String status) {}
    public record ErrorEvent(String message) {}
}
