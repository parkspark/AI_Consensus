import { useState } from 'react'

/**
 * 1) 사용자 입력 공간:
 *    - 프롬프트(주제) 입력
 *    - 최대 토론 횟수 선택
 *    - 토론시킬 모델 선택 박스
 */
export default function PromptPanel({ models, running, onStart }) {
  const [prompt, setPrompt] = useState('원격근무는 팀 생산성에 장기적으로 이로운가?')
  const [maxRounds, setMaxRounds] = useState(2)
  const [selected, setSelected] = useState(['claude', 'gemini', 'local'])

  const toggle = (id) =>
    setSelected((s) => (s.includes(id) ? s.filter((x) => x !== id) : [...s, id]))

  const canStart = prompt.trim() && selected.length >= 1 && !running

  return (
    <div className="panel">
      <h2><span className="step">1</span> 토론 설정</h2>

      <div className="field">
        <label>프롬프트 / 주제</label>
        <textarea
          rows={3}
          value={prompt}
          placeholder="토론시킬 질문이나 주제를 입력하세요"
          onChange={(e) => setPrompt(e.target.value)}
          disabled={running}
        />
      </div>

      <div className="field">
        <label>최대 토론 라운드: {maxRounds}회</label>
        <div className="rounds-row">
          <input
            type="range" min="1" max="6" value={maxRounds}
            onChange={(e) => setMaxRounds(Number(e.target.value))}
            disabled={running}
          />
          <div className="val">{maxRounds}</div>
        </div>
      </div>

      <div className="field">
        <label>토론에 참여시킬 모델 ({selected.length}개 선택)</label>
        <div className="model-list">
          {models.map((m) => (
            <label
              key={m.id}
              className={`model-chip ${selected.includes(m.id) ? 'selected' : ''}`}
            >
              <input
                type="checkbox"
                checked={selected.includes(m.id)}
                onChange={() => toggle(m.id)}
                disabled={running}
              />
              <span className="ava">{m.avatar}</span>
              <span className="meta">
                <span className="nm">{m.name}</span>
                <span className="role"> · {m.role}</span>
              </span>
            </label>
          ))}
          {models.length === 0 && <div className="muted">모델 목록을 불러오는 중…</div>}
        </div>
      </div>

      <button
        className="btn"
        disabled={!canStart}
        onClick={() => onStart({ prompt: prompt.trim(), maxRounds, modelIds: selected })}
      >
        {running ? '토론 진행 중…' : '토론 시작 ▶'}
      </button>
    </div>
  )
}
