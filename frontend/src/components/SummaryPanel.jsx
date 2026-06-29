/**
 * 3) 토론 결과 요약.
 *    토론이 끝나면 최종 종합 답안을 보여주고, 다음 단계(분배 계획)로 진행하게 한다.
 */
export default function SummaryPanel({ summary, canPlan, onPlan, planning }) {
  if (!summary) {
    return (
      <div className="panel">
        <h2><span className="step">3</span> 토론 결과 요약</h2>
        <div className="muted">토론이 끝나면 최종 종합 답안이 여기에 표시됩니다.</div>
      </div>
    )
  }

  return (
    <div className="panel">
      <h2><span className="step">3</span> 토론 결과 요약</h2>
      <div className="summary-box">{summary}</div>
      <button className="btn mt8" disabled={!canPlan || planning} onClick={onPlan}>
        {planning ? '분배 계획 생성 중…' : '이 결과로 분배 계획 세우기 →'}
      </button>
    </div>
  )
}
