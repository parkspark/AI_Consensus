# 멀티 AI 토론 오케스트레이터 — 프로젝트 핸드오프

## 목적
Claude · Gemini · 로컬 AI(Ollama) 세 모델이 하나의 주제를 놓고 **토론/반박**을 주고받으며
답의 품질을 끌어올리는 시스템. 대화 과정은 Discord 채널에서 실시간으로 관찰한다.

핵심 가설: 서로 다른 모델은 진짜로 다른 관점을 내므로, "제안 → 반박 → 개선" 루프를 돌리면
단일 모델 답변보다 균형 잡힌 결과가 나온다. (같은 모델끼리는 서로 동의만 해서 효과 없음.)

## 현재 상태
- 동작하는 스타터 스크립트 `ai_debate.py` 가 이미 존재함 (단일 파일, ~190줄).
- 콘솔 출력만으로도 테스트 가능. Discord 웹훅은 선택적으로 붙임.
- 아직 안 된 것: 합의 기반 자동 종료, 비동기 처리, 설정 외부화(.env/yaml), 로그 저장.

## 아키텍처
```
        Claude        Gemini        로컬 AI(Ollama)
          \             |             /
           \            |            /        (각 AI ↔ 오케스트레이터 양방향)
            ──── 오케스트레이터 ────
                 (대화 루프 · 턴 관리 · 종료 판단)
                        |
                        v
                     Discord  (AI별 webhook으로 게시 → 관찰)
```
- 오케스트레이터(파이썬 스크립트 하나)가 공유 대화기록을 보관.
- 매 턴: [기록 + 역할 프롬프트]를 다음 AI에 전달 → 응답 수신 → 해당 AI 웹훅으로 Discord 게시 → 반복.
- 대화 패턴은 **토론/반박형**으로 확정됨:
  - Claude = 답안 작성자 (제안하고, 타당한 비판은 받아들여 개선)
  - Gemini = 비판자 (논리 허점·반례·과장 지적, 최소 1개 약점 필수)
  - Local  = 검증자 (현실성·신뢰도 관점 점검, 놓친 시각 보강)
- 루프: `MAX_ROUNDS`만큼 세 AI가 순서대로 발언 → 마지막에 Claude가 전체를 종합해 최종 답안 생성.

## 기술 스택 (2026-06 기준 확인됨)
| 구성 | 패키지 | 호출 방식 |
|---|---|---|
| Claude | `anthropic` | `client.messages.create(model="claude-sonnet-4-6", max_tokens=, system=, messages=[...])` → `.content[0].text` |
| Gemini | `google-genai` | `genai.Client(api_key=)` → `client.models.generate_content(model="gemini-3.5-flash", contents=, config=GenerateContentConfig(system_instruction=, temperature=))` → `.text` |
| 로컬 AI | `openai` | Ollama의 OpenAI 호환 엔드포인트 `http://localhost:11434/v1`, `chat.completions.create(...)` → `.choices[0].message.content` |
| Discord | `requests` | 웹훅 URL에 POST `{"username", "content"}`, 메시지 2000자 제한 → 청크 분할 필요 |

설치: `pip install anthropic google-genai openai requests`

## ⚠️ 검증된 사실 (변경/수정 금지 — 흔한 오류 주의)
- Gemini SDK는 **`google-genai`** (`from google import genai`)가 현행. 구버전 `google-generativeai`는
  deprecated이므로 되돌리지 말 것.
- 현행 Gemini 모델명은 **`gemini-3.5-flash`**. (더 강하게 하려면 `gemini-3.5-pro` 류로 교체 가능.)
- Claude 모델 문자열은 **`claude-sonnet-4-6`** 사용 중.
- Ollama 클라이언트의 `api_key`는 아무 값이나 무방(로컬). `model`은 사용자가 받아둔 실제 모델명으로
  교체해야 함(`ollama list`로 확인).

## 설정 / 실행
1. 환경변수: `ANTHROPIC_API_KEY`, `GEMINI_API_KEY`
2. Ollama 실행 중이어야 함 (예: `ollama run llama3.1`), 코드의 모델명을 실제 모델로 교체
3. Discord 채널에서 **AI별 웹훅 3개** 생성(채널 설정 → 연동 → 웹훅) 후 `WEBHOOKS` 딕셔너리에 URL 입력
   - 웹훅을 AI마다 따로 만들면 username/아바타가 달라져 말풍선이 구분됨 → 가독성 핵심
   - URL 미입력 시 콘솔로 폴백 출력됨 (먼저 콘솔로 테스트 권장)
4. `python ai_debate.py`

조정 포인트: `TOPIC`(주제), `MAX_ROUNDS`(기본 2), `TURN_DELAY`(발언 간 대기), 각 `Agent.role`(역할 프롬프트).

## 다음 작업 후보 (우선순위 순 제안)
1. 설정 외부화: `TOPIC`/모델명/웹훅을 `.env` + `config.yaml`로 분리.
2. 종료조건 고도화: 현재는 `MAX_ROUNDS` 고정. "비판자가 더 지적할 약점 없음" 또는 심판 AI의
   "충분함" 판정 시 조기 종료하도록 추가.
3. 비동기화: 발언은 순차여야 하지만, API 재시도/타임아웃 처리를 `tenacity` 등으로 견고하게.
4. 로그 저장: 전체 토론을 JSON/Markdown으로 파일 저장(재현·분석용).
5. 역할 교체 실험: 패턴을 토론형 외(심판형·역할분담형)로 바꿔 결과 비교.

## 코드 구조 요약 (ai_debate.py)
- `call_claude / call_gemini / call_ollama`: 세 모델 호출을 `(system, prompt) -> str`로 통일.
- `Agent` dataclass: name / call함수 / role(시스템 프롬프트) / avatar(이모지).
- `render_transcript`: 대화기록을 프로바이더 무관한 단일 텍스트 블록으로 직렬화 → 모든 AI에 동일 형식 전달.
- `post_to_discord`: 2000자 청크 분할 + 웹훅 미설정 시 콘솔 폴백.
- `run_debate`: 라운드 루프 + 마지막 종합 단계. 한 AI가 예외로 죽어도 루프는 지속(try/except).
