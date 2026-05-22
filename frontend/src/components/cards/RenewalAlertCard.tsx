import type { RenewalAlertCard as RenewalAlertT } from '../../lib/types';

interface Props {
  data: RenewalAlertT;
}

export function RenewalAlertCard({ data }: Props) {
  const isHigh = data.urgency === 'HIGH';
  const bannerClass = isHigh
    ? 'bg-amber-500 text-cream-50'
    : 'bg-amber-300 text-amber-700';

  const title =
    data.daysSinceExpiry != null
      ? `Your policy expired ${data.daysSinceExpiry} day${data.daysSinceExpiry === 1 ? '' : 's'} ago`
      : data.daysToExpiry != null
        ? `Your policy expires in ${data.daysToExpiry} day${data.daysToExpiry === 1 ? '' : 's'}`
        : 'Your policy needs attention';

  const graceLeft =
    data.daysSinceExpiry != null
      ? Math.max(0, data.gracePeriodDays - data.daysSinceExpiry)
      : null;

  return (
    <article className="overflow-hidden rounded-card border border-cream-200 bg-cream-50 shadow-card">
      <div className={`flex items-center gap-2 px-5 py-2 text-xs font-semibold ${bannerClass}`}>
        <span aria-hidden>⚠️</span>
        <span>Renewal needed · {data.urgency.toLowerCase()} urgency</span>
      </div>

      <div className="p-5">
        <h3 className="font-display text-base font-semibold text-teal-900">{title}</h3>

        <section className="mt-3">
          <p className="text-xs uppercase tracking-wide text-slate-500">What you'll lose</p>
          <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
            {data.gapConsequences.map((c) => (
              <li key={c}>{c}</li>
            ))}
          </ul>
        </section>

        <section className="mt-3">
          <p className="text-xs uppercase tracking-wide text-slate-500">Renew in 3 steps</p>
          <ol className="mt-2 list-decimal space-y-1 pl-5 text-sm text-slate-700">
            {data.renewalSteps.map((s) => (
              <li key={s}>{s}</li>
            ))}
          </ol>
        </section>

        <div className="mt-4 flex items-center justify-between gap-3 border-t border-cream-200 pt-3 text-xs text-slate-500">
          <span>
            Grace period: {data.gracePeriodDays} days
            {graceLeft != null && <> · {graceLeft} day{graceLeft === 1 ? '' : 's'} remaining</>}
          </span>
          <a
            href={data.renewalPortalUrl}
            target="_blank"
            rel="noreferrer noopener"
            className="focus-ring rounded-full bg-teal-500 px-3 py-1.5 text-xs font-semibold text-cream-50 transition hover:bg-teal-700"
          >
            Open renewal portal &rarr;
          </a>
        </div>
      </div>
    </article>
  );
}
