import { useEffect, useRef } from 'react'

/**
 * 2) AI 끼리의 토론을 채팅방 형식으로 시각화.
 *    SYSTEM/MESSAGE/SUMMARY 메시지를 말풍선으로 렌더링하고,
 *    진행 중일 때는 "입력 중" 표시를 보여준다.
 */
export default function DebateChat({ messages, running, status }) {
  const endRef = useRef(null)

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, running])

  const pill =
    status === 'DEBATING'
      ? <span className="status-pill live">● LIVE</span>
      : status === 'SUMMARIZED' || status === 'PLANNED' || status === 'EXECUTING' || status === 'EXECUTED'
      ? <span className="status-pill done">토론 완료</span>
      : <span className="status-pill">대기 중</span>

  return (
    <div className="panel">
      <h2 className="flex-between">
        <span><span className="step">2</span> 토론 채팅방</span>
        {pill}
      </h2>

      <div className="chat">
        {messages.length === 0 && (
          <div className="empty">왼쪽에서 주제와 모델을 정하고 <b>토론 시작</b>을 누르세요.</div>
        )}

        {messages.map((m) => (
          <Bubble key={m.id} m={m} />
        ))}

        {running && (
          <div className="bubble">
            <div className="ava">⏳</div>
            <div className="body">
              <div className="content">
                <span className="typing"><span></span><span></span><span></span></span>
                <span className="muted" style={{ marginLeft: 8 }}>다음 AI가 응답을 작성 중…</span>
              </div>
            </div>
          </div>
        )}
        <div ref={endRef} />
      </div>
    </div>
  )
}

function Bubble({ m }) {
  const kind =
    m.type === 'SYSTEM' ? 'system' :
    m.type === 'SUMMARY' ? 'summary' :
    m.modelId

  return (
    <div className={`bubble ${kind}`}>
      <div className="ava">{m.avatar}</div>
      <div className="body">
        <div className="head">
          <span className="name">{m.speaker}</span>
          {m.type === 'MESSAGE' && <span className="role">{m.role}</span>}
          {m.round > 0 && m.type === 'MESSAGE' && <span className="rnd">R{m.round}</span>}
          {m.type === 'SUMMARY' && <span className="rnd">최종</span>}
        </div>
        <div className="content">{m.content}</div>
      </div>
    </div>
  )
}
