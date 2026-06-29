// 백엔드(Spring) REST + SSE 클라이언트.
// Vite 프록시 덕분에 상대경로 /api 로 호출하면 :8080 으로 전달된다.

const BASE = '/api'

async function asJson(res) {
  const text = await res.text()
  const data = text ? JSON.parse(text) : {}
  if (!res.ok) {
    throw new Error(data.error || `요청 실패 (${res.status})`)
  }
  return data
}

export async function fetchModels() {
  return asJson(await fetch(`${BASE}/models`))
}

export async function createDebate({ prompt, maxRounds, modelIds }) {
  return asJson(
    await fetch(`${BASE}/debate`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ prompt, maxRounds, modelIds }),
    })
  )
}

export async function createPlan(sessionId, workerCount) {
  return asJson(
    await fetch(`${BASE}/distribution/${sessionId}/plan?workerCount=${workerCount}`, {
      method: 'POST',
    })
  )
}

// EventSource 래퍼: 이름 있는 이벤트들을 콜백으로 연결한다.
export function openStream(url, handlers) {
  const es = new EventSource(url)
  Object.entries(handlers).forEach(([event, cb]) => {
    es.addEventListener(event, (e) => {
      let payload = e.data
      try {
        payload = JSON.parse(e.data)
      } catch {
        /* 문자열 그대로 */
      }
      cb(payload)
    })
  })
  return es
}

export const debateStreamUrl = (sessionId) => `${BASE}/debate/${sessionId}/stream`
export const executeStreamUrl = (sessionId) => `${BASE}/distribution/${sessionId}/execute`
