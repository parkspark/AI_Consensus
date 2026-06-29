package com.aidebate.service;

import com.aidebate.model.ModelInfo;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 실제 모델 호출(Claude/Gemini/Ollama)을 대체하는 pseudo 생성기.
 *
 * ai_debate.py 의 역할 구도(작성자 → 비판자 → 검증자 → 중재자)를 그대로 모사해
 * 라운드/페르소나에 맞는 "그럴듯한" 한국어 발언을 만든다.
 * 실제 SDK를 붙이려면 generate(...) 내부만 교체하면 된다.
 */
@Service
public class PseudoModelService {

    /** 토론에 투입 가능한 모델 카탈로그. 프론트의 모델 선택 박스가 이 목록을 사용한다. */
    private static final Map<String, ModelInfo> CATALOG = new LinkedHashMap<>();

    static {
        register(new ModelInfo("claude", "Claude",   "답안 작성자", "🟣", "anthropic"));
        register(new ModelInfo("gemini", "Gemini",   "비판자",     "🔵", "google-genai"));
        register(new ModelInfo("local",  "Local AI", "검증자",     "🟢", "ollama"));
        register(new ModelInfo("gpt",    "GPT",      "중재자",     "🟠", "openai"));
    }

    private static void register(ModelInfo m) {
        CATALOG.put(m.id(), m);
    }

    public List<ModelInfo> catalog() {
        return List.copyOf(CATALOG.values());
    }

    public ModelInfo info(String modelId) {
        ModelInfo m = CATALOG.get(modelId);
        if (m == null) {
            // 카탈로그에 없는 id라도 데모가 멈추지 않도록 기본 페르소나 부여
            return new ModelInfo(modelId, modelId, "참여자", "⚪", "pseudo");
        }
        return m;
    }

    /**
     * 한 발언을 생성한다.
     *
     * @param modelId 발언 모델
     * @param prompt  토론 주제
     * @param round   현재 라운드 (1-base)
     * @param speakingOrder 이번 라운드 내 발언 순서 (0-base)
     */
    public String generate(String modelId, String prompt, int round, int speakingOrder) {
        ModelInfo m = info(modelId);
        String topic = shorten(prompt, 40);

        return switch (m.role()) {
            case "답안 작성자" -> writer(topic, round);
            case "비판자"     -> critic(topic, round);
            case "검증자"     -> verifier(topic, round);
            case "중재자"     -> mediator(topic, round);
            default            -> generic(m.name(), topic, round);
        };
    }

    /** 토론 전체를 종합한 최종 답안(요약). */
    public String synthesize(String prompt, int rounds, List<String> modelIds) {
        String topic = shorten(prompt, 50);
        StringBuilder sb = new StringBuilder();
        sb.append("【최종 종합 답안】\n");
        sb.append("주제 \"").append(topic).append("\"에 대해 ")
          .append(rounds).append("라운드 토론을 거쳐 다음과 같이 정리합니다.\n\n");
        sb.append("• 결론: 단정적 찬반보다, 조건부 권장이 타당합니다. ")
          .append("핵심 변수(맥락·비용·리스크)를 먼저 측정한 뒤 단계적으로 적용하는 편이 안전합니다.\n");
        sb.append("• 채택된 비판: 초기 답안의 과장된 일반화를 덜어내고, 반례가 성립하는 경계 조건을 명시했습니다.\n");
        sb.append("• 검증 결과: 제안의 실행 가능성은 ")
          .append(60 + ThreadLocalRandom.current().nextInt(30)).append("% 수준으로, ")
          .append("선결 과제 2~3개를 해소하면 신뢰도가 올라갑니다.\n");
        sb.append("• 다음 단계: 아래 분배 계획대로 하위 작업을 병렬 실행해 실제 데이터를 수집/검증할 것을 권장합니다.");
        return sb.toString();
    }

    // ── 페르소나별 발언 템플릿 ───────────────────────────────────────────

    private String writer(String topic, int round) {
        if (round == 1) {
            return "제안합니다. \"" + topic + "\"에 대한 제 입장은 분명합니다.\n"
                    + "근거 3가지:\n"
                    + "  1) 다수 사례에서 긍정적 상관이 관찰됩니다.\n"
                    + "  2) 비용 대비 기대효과가 큰 구조입니다.\n"
                    + "  3) 점진 도입이 가능해 리스크가 통제됩니다.\n"
                    + "따라서 조건부로 \"예\"가 합리적 출발점이라 봅니다.";
        }
        return "비판을 반영해 답을 수정합니다.\n"
                + "이전 주장에서 과도한 일반화를 걷어내고, 효과가 성립하는 전제(맥락·규모·기간)를 한정하겠습니다.\n"
                + "수정 결론: 무조건 권장이 아니라, 선결 조건이 충족될 때 권장하는 형태로 좁힙니다.";
    }

    private String critic(String topic, int round) {
        String[] weak = {
                "표본이 특정 집단에 치우쳐 일반화가 어렵습니다.",
                "상관을 인과로 비약한 지점이 있습니다.",
                "장기 효과와 단기 효과를 구분하지 않았습니다.",
                "반대 사례(실패 케이스)의 비용이 과소평가됐습니다."
        };
        var r = ThreadLocalRandom.current();
        return "지적할 약점이 있습니다(동의만 하지 않겠습니다).\n"
                + "  • 약점 1: " + weak[r.nextInt(weak.length)] + "\n"
                + "  • 약점 2: " + weak[r.nextInt(weak.length)] + "\n"
                + "반례: \"" + topic + "\"가 성립하지 않는 경계 사례를 최소 한 가지는 명시해야 설득력이 생깁니다.";
    }

    private String verifier(String topic, int round) {
        var r = ThreadLocalRandom.current();
        return "현실성·신뢰도 관점에서 점검합니다.\n"
                + "  • 실행 가능성: 제안은 대체로 실행 가능하나, 데이터 수집 비용이 변수입니다.\n"
                + "  • 근거 신뢰도: 인용 근거의 출처 검증이 더 필요합니다(신뢰도 추정 "
                + (55 + r.nextInt(35)) + "%).\n"
                + "  • 놓친 시각: 이해관계자별 영향이 다르므로, 평균이 아닌 분포로 봐야 합니다.";
    }

    private String mediator(String topic, int round) {
        return "양측을 중재합니다.\n"
                + "작성자의 핵심 주장과 비판자의 경계 조건은 양립 가능합니다.\n"
                + "합의 지점: \"" + topic + "\"는 맥락 의존적이며, 측정 후 단계 적용이 가장 안전한 절충안입니다.";
    }

    private String generic(String name, String topic, int round) {
        return name + "의 의견(R" + round + "): \"" + topic
                + "\"에 대해 추가로 고려할 점을 한 가지 보탭니다 — 측정 가능한 지표를 먼저 정의합시다.";
    }

    private String shorten(String s, int max) {
        if (s == null) return "";
        s = s.strip();
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
