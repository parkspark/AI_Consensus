package com.aidebate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 멀티 AI 토론 오케스트레이터 — 웹 대시보드 백엔드.
 *
 * 실제 모델(Claude/Gemini/Ollama) 호출은 전부 pseudo(목업)로 대체되어 있어
 * API 키 없이 전체 흐름(토론 → 요약 → 분배 → 실행)을 데모할 수 있다.
 */
@SpringBootApplication
@EnableAsync
public class AiDebateApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiDebateApplication.class, args);
    }
}
