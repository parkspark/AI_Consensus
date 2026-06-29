/**
 * 4) 분배 계획.
 *    최종 답안을 하위 작업으로 쪼개 워커에 어떻게 배분할지 보여주고,
 *    워커 수를 조절한 뒤 실행을 트리거한다.
 */
export default function DistributionPanel({
  plan, workerCount, setWorkerCount, onReplan, onExecute, executing, executed,
}) {
  if (!plan) {
    return (
      <div className="panel">
        <h2><span className="step">4</span> 분배 계획</h2>
        <div className="muted">요약 단계에서 “분배 계획 세우기”를 누르면 작업 분해/배분 계획이 생성됩니다.</div>
      </div>
    )
  }

  const workerName = (id) => plan.workers.find((w) => w.id === id)?.name ?? id

  return (
    <div className="panel">
      <h2><span className="step">4</span> 분배 계획</h2>

      <div className="plan-strategy">
        <b>전략:</b> {plan.strategy}<br />
        하위 작업 {plan.tasks.length}개 · 워커 {plan.workerCount}개 · 예상 소요 ~{plan.estimatedSeconds}s(병렬)
      </div>

      <div className="field">
        <label>워커 노드 수: {workerCount}대</label>
        <div className="rounds-row">
          <input
            type="range" min="1" max="6" value={workerCount}
            onChange={(e) => setWorkerCount(Number(e.target.value))}
            disabled={executing}
          />
          <div className="val">{workerCount}</div>
          <button className="btn secondary" style={{ width: 'auto', padding: '6px 12px' }}
                  onClick={onReplan} disabled={executing}>
            재분배
          </button>
        </div>
      </div>

      <table className="task-table">
        <thead>
          <tr><th>#</th><th>하위 작업</th><th>배정 워커</th><th>가중치</th></tr>
        </thead>
        <tbody>
          {plan.tasks.map((t) => (
            <tr key={t.id}>
              <td>{t.id}</td>
              <td>
                <div>{t.title}</div>
                <div className="muted" style={{ fontSize: 11 }}>{t.description}</div>
              </td>
              <td><span className="tag">{workerName(t.assignedWorkerId)}</span></td>
              <td>{t.weight}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <button className="btn mt8" onClick={onExecute} disabled={executing}>
        {executing ? '워커 실행 중…' : executed ? '다시 실행 ▶' : '분배 실행 ▶'}
      </button>
    </div>
  )
}
