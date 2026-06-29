package com.aidebate.model;

import java.time.Instant;

/**
 * 토론 채팅방에 표시되는 한 개의 발언.
 *
 * type:
 *  - SYSTEM  : 주제 안내 등 오케스트레이터 시스템 메시지
 *  - MESSAGE : 각 AI의 일반 발언
 *  - SUMMARY : 토론 종료 후 최종 종합 답안
 */
public record DebateMessage(
        String id,
        String modelId,
        String speaker,
        String role,
        String avatar,
        int round,
        String type,
        String content,
        Instant createdAt
) {}
