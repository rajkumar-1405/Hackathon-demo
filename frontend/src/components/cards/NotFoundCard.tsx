import type { NotFoundCard as NotFoundT } from '../../lib/types';

interface Props {
  data: NotFoundT;
}

export function NotFoundCard({ data }: Props) {
  return (
    <article className="rounded-card border border-cream-200 bg-cream-50 p-5 shadow-card">
      <h3 className="font-display text-base font-semibold text-teal-900">{data.message}</h3>
      <dl className="mt-3 grid grid-cols-1 gap-2 text-sm text-slate-700">
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Support phone</dt>
          <dd>
            <a className="text-teal-700 underline" href={`tel:${data.supportPhone}`}>
              {data.supportPhone}
            </a>
          </dd>
        </div>
        <div>
          <dt className="text-xs uppercase tracking-wide text-slate-500">Support email</dt>
          <dd>
            <a className="text-teal-700 underline" href={`mailto:${data.supportEmail}`}>
              {data.supportEmail}
            </a>
          </dd>
        </div>
      </dl>
      <p className="mt-3 text-xs text-slate-500">{data.suggestion}</p>
    </article>
  );
}
