package com.aidebate.model;

/**
 * 토론에 참여시킬 수 있는 AI 모델 카탈로그 항목.
 *
 * @param id      내부 식별자 (요청에서 사용)
 * @param name    표시 이름
 * @param role    토론 역할 (작성자/비판자/검증자/중재자)
 * @param avatar  말풍선 구분용 이모지
 * @param provider 실제로 붙을 경우의 백엔드 (pseudo 데모에서는 라벨 용도)
 */
public record ModelInfo(
        String id,
        String name,
        String role,
        String avatar,
        String provider
) {}
