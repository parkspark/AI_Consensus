"""
토론/반박형 멀티 AI 오케스트레이터
=====================================
Claude · Gemini · 로컬 AI(Ollama)가 하나의 주제를 놓고
[제안 → 반박 → 개선]을 반복하며 답의 품질을 끌어올립니다.
각 AI의 발언은 Discord 채널에 서로 다른 이름/아바타로 게시됩니다.

필요 패키지:
    pip install anthropic google-genai openai requests

사전 준비:
    1) 환경변수: ANTHROPIC_API_KEY, GEMINI_API_KEY
    2) Ollama 실행 중이어야 함 (예: `ollama run llama3.1`)
    3) Discord 채널에서 AI별 웹훅 생성 후 아래 WEBHOOKS에 URL 입력
       (채널 설정 → 연동 → 웹훅 → 새 웹훅. AI마다 따로 만들면 말풍선이 구분됩니다.)
"""

import os
import time
import requests
from dataclasses import dataclass, field

from anthropic import Anthropic
from google import genai
from google.genai import types
from openai import OpenAI

# ── 설정 ─────────────────────────────────────────────────────────────
TOPIC = "원격근무는 팀 생산성에 장기적으로 이로운가?"   # 토론 주제 / 풀고 싶은 질문
MAX_ROUNDS = 2          # 전체 라운드 수 (1라운드 = 세 AI가 한 번씩 발언)
TURN_DELAY = 2          # 발언 사이 대기(초) — Discord 가독성 + 레이트리밋 여유

# AI별 Discord 웹훅 URL (각각 따로 만드세요)
WEBHOOKS = {
    "Claude": "https://discord.com/api/webhooks/XXXX/YYYY",
    "Gemini": "https://discord.com/api/webhooks/XXXX/YYYY",
    "Local":  "https://discord.com/api/webhooks/XXXX/YYYY",
}

# ── API 클라이언트 ───────────────────────────────────────────────────
anthropic_client = Anthropic(api_key=os.environ["ANTHROPIC_API_KEY"])
gemini_client = genai.Client(api_key=os.environ["GEMINI_API_KEY"])
ollama_client = OpenAI(base_url="http://localhost:11434/v1", api_key="ollama")  # 키는 아무 값이나

# ── 각 모델 호출 함수 (모두 (system, prompt) -> str 형태로 통일) ──────
def call_claude(system: str, prompt: str) -> str:
    msg = anthropic_client.messages.create(
        model="claude-sonnet-4-6",
        max_tokens=1024,
        system=system,
        messages=[{"role": "user", "content": prompt}],
    )
    return msg.content[0].text


def call_gemini(system: str, prompt: str) -> str:
    resp = gemini_client.models.generate_content(
        model="gemini-3.5-flash",   # 더 강한 답이 필요하면 gemini-3.5-pro 등으로 교체
        contents=prompt,
        config=types.GenerateContentConfig(system_instruction=system, temperature=0.7),
    )
    return resp.text


def call_ollama(system: str, prompt: str) -> str:
    resp = ollama_client.chat.completions.create(
        model="llama3.1",          # 본인이 받아둔 모델명으로 교체 (ollama list 로 확인)
        messages=[
            {"role": "system", "content": system},
            {"role": "user", "content": prompt},
        ],
    )
    return resp.choices[0].message.content


# ── 에이전트 정의 (이름 / 호출함수 / 역할 / 아바타 이모지) ────────────
@dataclass
class Agent:
    name: str
    call: callable
    role: str          # 시스템 프롬프트로 들어갈 역할 지시
    avatar: str = ""   # Discord username 앞에 붙일 이모지

AGENTS = [
    Agent(
        name="Claude",
        call=call_claude,
        avatar="🟣",
        role=(
            "너는 '답안 작성자'다. 주제에 대해 가장 설득력 있고 근거가 탄탄한 답을 제시한다. "
            "다른 AI가 허점을 지적하면, 변명하지 말고 타당한 비판은 받아들여 답을 개선해 다시 제시한다. "
            "한국어로, 핵심 위주로 간결하게 답하라."
        ),
    ),
    Agent(
        name="Gemini",
        call=call_gemini,
        avatar="🔵",
        role=(
            "너는 '비판자'다. 직전까지의 답안에서 논리적 허점, 빠진 관점, 반례, 과장된 주장을 "
            "날카롭게 찾아내 지적한다. 동의만 하지 말고 반드시 1개 이상 구체적인 약점을 제시하라. "
            "한국어로 간결하게."
        ),
    ),
    Agent(
        name="Local",
        call=call_ollama,
        avatar="🟢",
        role=(
            "너는 '검증자'다. 현실성·실행가능성·근거의 신뢰도 관점에서 답안을 점검하고, "
            "두 AI가 놓친 다른 시각이나 반대 사례를 보탠다. 한국어로 간결하게."
        ),
    ),
]

# ── Discord 게시 (2000자 제한 → 청크 분할) ───────────────────────────
def post_to_discord(agent: Agent, text: str) -> None:
    url = WEBHOOKS.get(agent.name)
    username = f"{agent.avatar} {agent.name}".strip()
    if not url or "XXXX" in url:
        print(f"[{username}] (웹훅 미설정 — 콘솔 출력)\n{text}\n")
        return
    for i in range(0, len(text), 1900):
        chunk = text[i:i + 1900]
        try:
            requests.post(url, json={"username": username, "content": chunk}, timeout=15)
        except requests.RequestException as e:
            print(f"Discord 전송 실패({username}): {e}")


# ── 대화 기록을 하나의 텍스트로 직렬화 ───────────────────────────────
def render_transcript(history: list[tuple[str, str]]) -> str:
    if not history:
        return "(아직 발언 없음 — 당신이 첫 답안을 제시한다)"
    return "\n\n".join(f"[{speaker}]\n{content}" for speaker, content in history)


# ── 토론 루프 ────────────────────────────────────────────────────────
def run_debate() -> str:
    history: list[tuple[str, str]] = []

    # 주제 안내를 Discord에 먼저 게시
    post_to_discord(AGENTS[0], f"📌 **토론 주제**: {TOPIC}")

    for rnd in range(1, MAX_ROUNDS + 1):
        for agent in AGENTS:
            prompt = (
                f"주제: {TOPIC}\n\n"
                f"지금까지의 토론:\n{render_transcript(history)}\n\n"
                f"이제 너({agent.name})의 차례다. 위 역할에 맞게 응답하라."
            )
            try:
                reply = agent.call(agent.role, prompt)
            except Exception as e:               # 한 AI가 죽어도 루프는 계속
                reply = f"(오류로 응답 실패: {e})"

            history.append((agent.name, reply))
            post_to_discord(agent, reply)
            print(f"\n=== R{rnd} · {agent.name} ===\n{reply}")
            time.sleep(TURN_DELAY)

    # 마지막: Claude가 토론 전체를 종합해 최종 답안 작성
    synth_prompt = (
        f"주제: {TOPIC}\n\n"
        f"아래는 세 AI의 전체 토론이다:\n{render_transcript(history)}\n\n"
        "이 토론에서 나온 타당한 비판을 모두 반영해, 최종적으로 가장 균형 잡히고 "
        "근거가 탄탄한 답을 한국어로 정리하라."
    )
    final = call_claude("너는 토론 전체를 종합하는 최종 정리자다.", synth_prompt)
    post_to_discord(AGENTS[0], f"✅ **최종 종합 답안**\n{final}")
    print(f"\n=== 최종 종합 ===\n{final}")
    return final


if __name__ == "__main__":
    run_debate()
