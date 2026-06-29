package com.aidebate.controller;

import com.aidebate.model.DebateMessage;
import com.aidebate.model.DebateRequest;
import com.aidebate.model.DebateSession;
import com.aidebate.service.DebateService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 토론 라이프사이클:
 *   POST /api/debate            → 세션 생성 (프롬프트/라운드/모델)
 *   GET  /api/debate/{id}/stream→ SSE: 발언/요약 실시간 수신 (열릴 때 토론 시작)
 *   GET  /api/debate/{id}       → 현재 세션 상태(폴링/새로고침용)
 */
@RestController
@RequestMapping("/api/debate")
public class DebateController {

    private final DebateService debateService;

    public DebateController(DebateService debateService) {
        this.debateService = debateService;
    }

    @PostMapping
    public Map<String, Object> create(@Valid @RequestBody DebateRequest req) {
        DebateSession s = debateService.create(req);
        return Map.of(
                "sessionId", s.id,
                "status", s.status,
                "prompt", s.prompt,
                "maxRounds", s.maxRounds,
                "modelIds", s.modelIds
        );
    }

    @GetMapping(value = "/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String id) {
        return debateService.stream(id);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable String id) {
        DebateSession s = debateService.get(id);
        List<DebateMessage> msgs = List.copyOf(s.messages);
        return Map.of(
                "sessionId", s.id,
                "status", s.status,
                "prompt", s.prompt,
                "maxRounds", s.maxRounds,
                "modelIds", s.modelIds,
                "messages", msgs,
                "summary", s.summary == null ? "" : s.summary
        );
    }
}
