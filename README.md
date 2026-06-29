# 멀티 AI 토론 오케스트레이터 — 웹 대시보드

`ai_debate.py`(작성자→비판자→검증자 토론 루프)의 개념을 **Java + Spring Boot(백엔드)** 와
**React + Vite(프론트엔드)** 웹 대시보드로 옮긴 버전입니다.

> **모든 실제 모델 호출(Claude/Gemini/Ollama)은 pseudo(목업)로 대체**되어 있어
> API 키·Ollama·Discord 없이 전체 흐름을 그대로 데모할 수 있습니다.
> 실제 SDK를 붙이려면 `PseudoModelService.generate(...)` 내부만 교체하면 됩니다.

## 저장소 구성
| 경로 | 설명 |
|---|---|
| `ai_debate.py` | 원본 스타터 — 실제 모델/Discord로 토론을 돌리는 단일 파이썬 스크립트 |
| `backend/` | 웹 대시보드 백엔드 (Spring Boot, Java 17). Maven 래퍼(`mvnw`) 포함 |
| `frontend/` | 웹 대시보드 프론트엔드 (React + Vite) |
| `CLAUDE.md` | 프로젝트 핸드오프 문서 |

> 다른 환경에서 `git clone` 후 아래 "실행" 순서대로만 하면 바로 뜹니다.
> (Maven은 설치 불필요 — `mvnw`가 자동으로 받아오고, 나머지는 JDK 17+ 와 Node 18+ 만 필요)

## 화면 구성 (요청한 5가지)
1. **토론 설정** — 프롬프트 입력 · 최대 토론 횟수(1~6) · 토론시킬 모델 선택(체크박스)
2. **토론 채팅방** — 선택한 AI들이 라운드별로 발언하는 과정을 말풍선으로 실시간 표시(SSE)
3. **토론 결과 요약** — 토론 종료 후 최종 종합 답안
4. **분배 계획** — 최종 답안을 하위 작업으로 분해 → 워커에 라운드로빈 배분(워커 수 조절 가능)
5. **워커 노드 진행 상태** — 실행 시 각 워커의 상태/진행률/현재 작업/로그를 실시간 표시(SSE)

## 사전 요구사항
- **JDK 17+** (Java 26에서 동작 확인됨)
- **Node.js 18+**, npm
- Maven은 **설치 불필요** — 동봉된 `mvnw` 래퍼가 첫 실행 시 자동으로 받아옵니다.

## 실행

### 1) 백엔드 (Spring Boot, 포트 8080)
```powershell
cd backend
.\mvnw.cmd spring-boot:run      # Windows (PowerShell/CMD)
# ./mvnw spring-boot:run        # macOS/Linux
```
> Maven이 이미 설치돼 있다면 `mvn spring-boot:run` 도 동일하게 동작합니다.

### 2) 프론트엔드 (Vite, 포트 5173)
```bash
cd frontend
npm install
npm run dev
```
브라우저에서 **http://localhost:5173** 접속.
(Vite가 `/api` 요청을 `:8080` 백엔드로 프록시하므로 CORS 설정 없이 동작합니다.)

## API 요약
| 메서드 | 경로 | 설명 |
|---|---|---|
| GET  | `/api/models` | 토론 가능한 모델 카탈로그 |
| POST | `/api/debate` | 토론 세션 생성 `{prompt, maxRounds, modelIds}` |
| GET  | `/api/debate/{id}/stream` | SSE: 발언/요약 실시간 수신 |
| GET  | `/api/debate/{id}` | 세션 현재 상태(폴링용) |
| POST | `/api/distribution/{id}/plan?workerCount=N` | 분배 계획 생성 |
| GET  | `/api/distribution/{id}/execute` | SSE: 워커 진행상태 스트림 |

## 속도 조정
`backend/src/main/resources/application.yml`
- `debate.turn-delay-ms` : 발언 간 간격(기본 900ms)
- `debate.worker-tick-ms` : 워커 진행 갱신 주기(기본 450ms)

## 디렉터리
```
backend/   Spring Boot (Java 17)
  controller/  REST + SSE 엔드포인트
  service/     DebateService, DistributionService, PseudoModelService(목업)
  model/       DTO / 세션 / 워커 상태
frontend/  React + Vite
  components/  PromptPanel · DebateChat · SummaryPanel · DistributionPanel · WorkerPanel
  api.js       REST + EventSource(SSE) 래퍼
```
