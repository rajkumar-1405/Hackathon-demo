import { useState } from 'react';

export function Header() {
  const [open, setOpen] = useState(false);
  return (
    <header className="sticky top-0 z-10 border-b border-cream-200 bg-cream-50/95 backdrop-blur">
      <div className="mx-auto flex max-w-3xl items-center justify-between px-5 py-4">
        <div className="flex items-center gap-3">
          <span aria-hidden className="text-2xl">🤝</span>
          <div>
            <h1 className="font-display text-xl font-bold leading-tight text-teal-700">
              Know Your Cover
            </h1>
            <p className="text-xs text-slate-500">Your insurance, in plain English</p>
          </div>
        </div>

        <div className="relative">
          <button
            type="button"
            aria-label="PHI-safe session indicator"
            className="focus-ring inline-flex items-center gap-2 rounded-full bg-mint-300/60 px-3 py-1.5 text-xs font-medium text-mint-700 transition hover:bg-mint-300"
            onClick={() => setOpen((v) => !v)}
            onBlur={() => setOpen(false)}
          >
            <span aria-hidden className="h-2 w-2 rounded-full bg-mint-700 animate-pulse" />
            PHI-safe session
          </button>
          {open && (
            <div
              role="tooltip"
              className="absolute right-0 z-20 mt-2 w-72 rounded-card bg-cream-100 p-3 text-xs text-slate-700 shadow-card"
            >
              Your Member ID and any personal details are kept in memory only for this
              browser session. Nothing is written to logs, browser storage, or any third
              party other than the AI provider that powers the responses.
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
