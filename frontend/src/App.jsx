import { useEffect, useRef, useState } from 'react'
import {
  fetchModels, createDebate, createPlan, openStream,
  debateStreamUrl, executeStreamUrl,
} from './api'
import PromptPanel from './components/PromptPanel'
import DebateChat from './components/DebateChat'
import SummaryPanel from './components/SummaryPanel'
import DistributionPanel from './components/DistributionPanel'
import WorkerPanel from './components/WorkerPanel'

export default function App() {
  const [models, setModels] = useState([])
  const [error, setError] = useState('')

  const [session, setSession] = useState(null)        // { sessionId }
  const [status, setStatus] = useState('IDLE')
  const [messages, setMessages] = useState([])
  const [debateRunning, setDebateRunning] = useState(false)
  const [summary, setSummary] = useState('')

  const [plan, setPlan] = useState(null)
  const [workerCount, setWorkerCount] = useState(3)
  const [planning, setPlanning] = useState(false)

  const [workers, setWorkers] = useState([])
  const [executing, setExecuting] = useState(false)
  const [executed, setExecuted] = useState(false)

  const debateES = useRef(null)
  const executeES = useRef(null)

  useEffect(() => {
    fetchModels().then(setModels).catch((e) => setError(e.message))
    return () => {
      debateES.current?.close()
      executeES.current?.close()
    }
  }, [])

  // ── 1) 토론 시작 ────────────────────────────────────────────
  async function handleStart({ prompt, maxRounds, modelIds }) {
    setError('')
    // 상태 초기화 (재실행 대비)
    debateES.current?.close()
    executeES.current?.close()
    setMessages([]); setSummary(''); setPlan(null); setWorkers([])
    setExecuted(false); setExecuting(false)

    try {
      const s = await createDebate({ prompt, maxRounds, modelIds })
      setSession(s)
      setStatus('DEBATING')
      setDebateRunning(true)

      const es = openStream(debateStreamUrl(s.sessionId), {
        system: (m) => setMessages((prev) => [...prev, m]),
        message: (m) => setMessages((prev) => [...prev, m]),
        summary: (m) => {
          setMessages((prev) => [...prev, m])
          setSummary(m.content)
        },
        done: (d) => {
          setStatus(d.status || 'SUMMARIZED')
          setDebateRunning(false)
          es.close()
        },
        error: (d) => {
          setError(d.message || '토론 스트림 오류')
          setDebateRunning(false)
          es.close()
        },
      })
      debateES.current = es
    } catch (e) {
      setError(e.message)
      setDebateRunning(false)
    }
  }

  // ── 4) 분배 계획 ────────────────────────────────────────────
  async function handlePlan() {
    if (!session) return
    setError(''); setPlanning(true)
    try {
      const p = await createPlan(session.sessionId, workerCount)
      setPlan(p)
      setWorkers(p.workers)
      setExecuted(false)
      setStatus('PLANNED')
    } catch (e) {
      setError(e.message)
    } finally {
      setPlanning(false)
    }
  }

  // ── 5) 분배 실행 → 워커 진행 스트림 ─────────────────────────
  function handleExecute() {
    if (!session || !plan) return
    setError('')
    executeES.current?.close()
    setExecuting(true); setExecuted(false)
    setStatus('EXECUTING')

    const es = openStream(executeStreamUrl(session.sessionId), {
      progress: (list) => setWorkers(Array.isArray(list) ? list : []),
      done: (d) => {
        setExecuting(false); setExecuted(true)
        setStatus(d.status || 'EXECUTED')
        es.close()
      },
      error: (d) => {
        setError(d.message || '실행 스트림 오류')
        setExecuting(false)
        es.close()
      },
    })
    executeES.current = es
  }

  return (
    <div className="app">
      <header className="app-header">
        <div>
          <h1>🧠 멀티 AI 토론 오케스트레이터</h1>
          <div className="sub">Claude · Gemini · Local · GPT 가 토론 → 종합 → 작업 분배 → 워커 실행 (데모: pseudo 모델)</div>
        </div>
        {session && <span className="status-pill">세션 {session.sessionId} · {status}</span>}
      </header>

      {error && <div className="error">⚠ {error}</div>}

      <div className="grid">
        {/* 좌측: 입력 */}
        <div>
          <PromptPanel models={models} running={debateRunning} onStart={handleStart} />
        </div>

        {/* 우측: 토론 → 요약 → 분배 → 워커 */}
        <div>
          <DebateChat messages={messages} running={debateRunning} status={status} />

          <SummaryPanel
            summary={summary}
            canPlan={!!summary && !debateRunning}
            onPlan={handlePlan}
            planning={planning}
          />

          <DistributionPanel
            plan={plan}
            workerCount={workerCount}
            setWorkerCount={setWorkerCount}
            onReplan={handlePlan}
            onExecute={handleExecute}
            executing={executing}
            executed={executed}
          />

          <WorkerPanel workers={workers} executing={executing} executed={executed} />
        </div>
      </div>
    </div>
  )
}
