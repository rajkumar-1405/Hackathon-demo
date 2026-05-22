import type { PlanRecommendation } from '../../lib/types';

interface Props {
  data: PlanRecommendation;
}

export function PlanCard({ data }: Props) {
  return (
    <article className="flex h-full flex-col rounded-card border border-cream-200 bg-cream-50 p-5 shadow-card">
      <div className="flex items-center justify-between gap-2">
        <span className="rounded-full bg-teal-500 px-2.5 py-1 text-[11px] font-semibold text-cream-50">
          #{data.rank}
        </span>
        <p className="text-xs text-slate-500">{data.insurer}</p>
      </div>

      <h3 className="mt-2 font-display text-base font-semibold text-teal-900">{data.planName}</h3>

      <dl className="mt-3 grid grid-cols-2 gap-2 text-sm">
        <div>
          <dt className="text-[11px] uppercase tracking-wide text-slate-500">Premium / yr</dt>
          <dd className="inr text-lg text-teal-700">{data.annualPremiumFormatted}</dd>
        </div>
        <div>
          <dt className="text-[11px] uppercase tracking-wide text-slate-500">Sum insured</dt>
          <dd className="inr text-lg text-teal-700">{data.sumInsuredFormatted}</dd>
        </div>
      </dl>

      <ul className="mt-3 flex-1 list-disc space-y-1 pl-5 text-xs text-slate-700">
        {data.keyFeatures.map((f) => (
          <li key={f}>{f}</li>
        ))}
      </ul>

      <p className="mt-3 border-t border-cream-200 pt-3 text-xs italic text-teal-700">
        {data.justification}
      </p>
    </article>
  );
}
