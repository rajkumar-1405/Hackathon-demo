import type { CoverageDetermination } from '../../lib/types';

interface Props {
  data: CoverageDetermination;
}

export function CoverageBadgeCard({ data }: Props) {
  const badgeClass = data.covered
    ? 'bg-mint-300/80 text-mint-700'
    : 'bg-coral-400/80 text-coral-600';
  const badgeLabel = data.covered ? 'Covered' : 'Not covered';

  const waitingLabel = data.waitingPeriodMonths === 0
    ? 'None'
    : data.waitingPeriodCleared
      ? `${data.waitingPeriodMonths} months — cleared`
      : `${data.waitingPeriodMonths} months — still pending`;

  const networkLabel = data.networkOnly
    ? 'Network only'
    : data.covered
      ? 'Cashless at network · reimbursable out-of-network'
      : '—';

  return (
    <article className="rounded-card border border-cream-200 bg-cream-50 p-5 shadow-card">
      <header className="flex items-center gap-3">
        <span className={`rounded-full px-3 py-1 text-xs font-semibold ${badgeClass}`}>
          {badgeLabel}
        </span>
        <h3 className="font-display text-base font-semibold text-teal-900">{data.treatment}</h3>
      </header>

      <dl className="mt-4 grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
        <Row label="Sub-limit" value={data.subLimitFormatted} emphasise />
        <Row
          label="Pre-authorisation"
          value={
            data.preAuthRequired
              ? `Required, ${data.preAuthLeadHours ?? '—'}h lead time`
              : 'Not required'
          }
        />
        <Row label="Waiting period" value={waitingLabel} />
        <Row label="Network" value={networkLabel} />
      </dl>

      {data.covered && (
        <div className="mt-4 space-y-2 text-xs">
          {data.inNetworkNote && (
            <p className="rounded-bubble bg-mint-300/30 px-3 py-2 text-mint-700">
              <strong className="font-semibold">In-network:</strong> {data.inNetworkNote}
            </p>
          )}
          {data.outOfNetworkNote && !data.networkOnly && (
            <p className="rounded-bubble bg-amber-300/30 px-3 py-2 text-amber-700">
              <strong className="font-semibold">Out-of-network:</strong> {data.outOfNetworkNote}
            </p>
          )}
        </div>
      )}
    </article>
  );
}

function Row({ label, value, emphasise }: { label: string; value: string; emphasise?: boolean }) {
  return (
    <div>
      <dt className="text-xs uppercase tracking-wide text-slate-500">{label}</dt>
      <dd className={emphasise ? 'inr text-base text-teal-700' : 'text-slate-700'}>{value}</dd>
    </div>
  );
}
