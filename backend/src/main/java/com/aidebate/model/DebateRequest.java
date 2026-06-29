package com.aidebate.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 토론 시작 요청 페이로드.
 *
 * @param prompt    사용자가 입력한 주제/질문
 * @param maxRounds 최대 토론 라운드 수 (1라운드 = 선택된 모델이 한 번씩 발언)
 * @param modelIds  토론에 참여시킬 모델 id 목록 (ModelInfo.id)
 */
public record DebateRequest(
        @NotBlank(message = "프롬프트(주제)는 비어 있을 수 없습니다.")
        String prompt,

        @Min(value = 1, message = "최대 라운드는 1 이상이어야 합니다.")
        @Max(value = 6, message = "최대 라운드는 6 이하로 제한합니다.")
        int maxRounds,

        @NotEmpty(message = "최소 1개 이상의 모델을 선택해야 합니다.")
        List<String> modelIds
) {}
