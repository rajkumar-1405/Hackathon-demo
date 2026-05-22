import type { PolicySummaryCard as PolicySummaryT } from '../../lib/types';

interface Props {
  data: PolicySummaryT;
}

const STATUS_STYLES: Record<PolicySummaryT['status'], string> = {
  ACTIVE: 'bg-mint-300/70 text-mint-700',
  NEAR_EXPIRY: 'bg-amber-300/70 text-amber-700',
  EXPIRED: 'bg-coral-400/70 text-coral-600',
  NOT_FOUND: 'bg-cream-200 text-slate-700',
};

const STATUS_LABEL: Record<PolicySummaryT['status'], string> = {
  ACTIVE: 'Active',
  NEAR_EXPIRY: 'Near expiry',
  EXPIRED: 'Expired',
  NOT_FOUND: 'Not found',
};

export function PolicySummaryCard({ data }: Props) {
  const initials = data.insurer
    .split(/\s+/)
    .map((w) => w[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  const validitySuffix =
    data.daysToExpiry != null
      ? `${data.daysToExpiry} days remaining`
      : data.daysSinceExpiry != null
        ? `${data.daysSinceExpiry} days since expiry`
        : '';

  return (
    <article className="rounded-card border border-cream-200 bg-cream-50 p-5 shadow-card">
      <header className="flex items-center justify-between gap-3 border-b border-cream-200 pb-3">
        <div className="flex items-center gap-3">
          <span className="grid h-10 w-10 place-items-center rounded-full bg-teal-500 font-display text-sm font-bold text-cream-50">
            {initials}
          </span>
          <div>
            <p className="font-display text-base font-semibold text-teal-900">{data.planName}</p>
            <p className="text-xs text-slate-500">{data.insurer}</p>
          </div>
        </div>
        <span
          className={`rounded-full px-3 py-1 text-xs font-semibold ${STATUS_STYLES[data.status]}`}
        >
          {STATUS_LABEL[data.status]}
        </span>
      </header>

      <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Sum insured</dt>
          <dd className="inr text-[22px] text-teal-700">{data.sumInsuredFormatted}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Annual premium</dt>
          <dd className="inr text-[22px] text-teal-700">{data.premiumFormatted}</dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Validity</dt>
          <dd className="text-slate-700">
            {data.validityStart} &rarr; {data.validityEnd}
          </dd>
          {validitySuffix && (
            <dd className="text-xs text-slate-500">{validitySuffix}</dd>
          )}
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Network</dt>
          <dd className="text-slate-700">{data.networkHospitalsCount.toLocaleString()}+ cashless hospitals</dd>
        </div>
      </dl>

      {data.coveredCategories.length > 0 && (
        <div className="mt-4">
          <p className="text-xs uppercase tracking-wide text-slate-500">Covered categories</p>
          <ul className="mt-2 flex flex-wrap gap-2">
            {data.coveredCategories.map((c) => (
              <li
                key={c}
                className="rounded-full bg-teal-50 px-3 py-1 text-xs font-medium text-teal-700"
              >
                {c}
              </li>
            ))}
          </ul>
        </div>
      )}

      <p className="mt-4 text-[11px] text-slate-500">Member ID: {data.memberIdMasked}</p>
    </article>
  );
}
