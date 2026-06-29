/**
 * 5) 분배 실행 시 워커 노드들의 진행 상태 확인.
 *    각 워커 카드에 상태 점, 진행률 바, 현재 작업, 로그를 표시한다.
 */
export default function WorkerPanel({ workers, executing, executed }) {
  const overall = workers.length
    ? Math.round(workers.reduce((s, w) => s + (w.progress || 0), 0) / workers.length)
    : 0

  const pill = executing
    ? <span className="status-pill live">● 실행 중</span>
    : executed
    ? <span className="status-pill done">완료</span>
    : <span className="status-pill">대기 중</span>

  return (
    <div className="panel">
      <h2 className="flex-between">
        <span><span className="step">5</span> 워커 노드 진행 상태</span>
        {pill}
      </h2>

      {workers.length === 0 ? (
        <div className="muted">분배 계획을 실행하면 워커별 진행 상태가 실시간으로 표시됩니다.</div>
      ) : (
        <>
          <div className="flex-between mt8" style={{ marginBottom: 10 }}>
            <span className="muted">전체 진행률</span>
            <span style={{ fontWeight: 700 }}>{overall}%</span>
          </div>
          <div className="bar" style={{ marginBottom: 16 }}>
            <div style={{ width: `${overall}%` }} />
          </div>

          <div className="workers">
            {workers.map((w) => (
              <div className="worker" key={w.id}>
                <div className="top">
                  <div>
                    <div className="nm">
                      <span className={`dot ${w.status}`} />{w.name}
                    </div>
                    <div className="host">{w.host}</div>
                  </div>
                  <span className="tag">{w.status}</span>
                </div>

                <div className="bar"><div style={{ width: `${w.progress || 0}%` }} /></div>
                <div className="meta">
                  <span>{w.completedTasks}/{w.totalTasks} 작업</span>
                  <span>{w.progress || 0}%</span>
                </div>
                <div className="cur">
                  {w.currentTaskTitle ? `▶ ${w.currentTaskTitle}` : (w.status === 'DONE' ? '✓ 완료' : '대기')}
                </div>
                {w.log?.length > 0 && (
                  <div className="log">
                    {w.log.slice(-5).map((line, i) => <div key={i}>· {line}</div>)}
                  </div>
                )}
              </div>
            ))}
          </div>
        </>
      )}
    </div>
  )
}
