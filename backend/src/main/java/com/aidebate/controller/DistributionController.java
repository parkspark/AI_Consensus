package com.aidebate.controller;

import com.aidebate.model.DistributionPlan;
import com.aidebate.service.DistributionService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 분배 라이프사이클:
 *   POST /api/distribution/{sessionId}/plan?workerCount=3 → 분배 계획 생성/반환
 *   GET  /api/distribution/{sessionId}/execute            → SSE: 워커 진행상태 스트림
 */
@RestController
@RequestMapping("/api/distribution")
public class DistributionController {

    private final DistributionService distributionService;

    public DistributionController(DistributionService distributionService) {
        this.distributionService = distributionService;
    }

    @PostMapping("/{sessionId}/plan")
    public DistributionPlan plan(@PathVariable String sessionId,
                                 @RequestParam(defaultValue = "3") int workerCount) {
        return distributionService.plan(sessionId, workerCount);
    }

    @GetMapping(value = "/{sessionId}/execute", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter execute(@PathVariable String sessionId) {
        return distributionService.execute(sessionId);
    }
}
