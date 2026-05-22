import { useEffect, useState } from 'react';
import { emailSummaryPreview } from '../../lib/api';
import type { EmailSummaryPreview } from '../../lib/types';

interface Props {
  open: boolean;
  onClose: () => void;
}

export function EmailSummaryModal({ open, onClose }: Props) {
  const [email, setEmail] = useState('patient@example.com');
  const [preview, setPreview] = useState<EmailSummaryPreview | null>(null);
  const [showPlain, setShowPlain] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);

  useEffect(() => {
    if (!open) {
      setPreview(null);
      setShowPlain(false);
      setError(null);
      setSent(false);
    }
  }, [open]);

  useEffect(() => {
    if (!open) return;
    setLoading(true);
    setError(null);
    emailSummaryPreview(email)
      .then((data) => setPreview(data))
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false));
  }, [open, email]);

  function send() {
    setSent(true);
    setTimeout(onClose, 1500);
  }

  if (!open) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Email summary preview"
      className="fixed inset-0 z-30 grid place-items-center bg-teal-900/40 p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[90vh] w-full max-w-[720px] flex-col overflow-hidden rounded-card bg-cream-50 shadow-card"
      >
        <header className="flex items-center justify-between border-b border-cream-200 px-5 py-3">
          <h2 className="font-display text-lg font-semibold text-teal-900">Session summary</h2>
          <button
            type="button"
            aria-label="Close"
            className="focus-ring rounded-full px-2 text-slate-500 hover:text-teal-700"
            onClick={onClose}
          >
            ✕
          </button>
        </header>

        <div className="border-b border-cream-200 px-5 py-3">
          <label className="text-xs uppercase tracking-wide text-slate-500" htmlFor="email-input">
            Send to
          </label>
          <div className="mt-1 flex items-center gap-2">
            <input
              id="email-input"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="focus-ring flex-1 rounded-bubble border border-cream-200 bg-cream-100 px-3 py-2 text-sm text-teal-900"
            />
            <button
              type="button"
              onClick={() => setShowPlain((v) => !v)}
              className="focus-ring rounded-bubble border border-teal-300 px-3 py-2 text-xs font-medium text-teal-700 transition hover:bg-teal-50"
            >
              {showPlain ? 'Show HTML' : 'Show plain text'}
            </button>
          </div>
        </div>

        <div className="flex-1 overflow-auto bg-cream-100 p-5">
          {loading && <p className="text-sm text-slate-500">Building preview…</p>}
          {error && <p className="rounded-bubble bg-coral-400/20 p-3 text-sm text-coral-600">{error}</p>}
          {!loading && !error && preview && !showPlain && (
            <iframe
              title="Email summary preview"
              srcDoc={preview.html}
              sandbox=""
              className="h-[420px] w-full rounded-bubble border border-cream-200 bg-cream-50"
            />
          )}
          {!loading && !error && preview && showPlain && (
            <pre className="max-h-[420px] overflow-auto rounded-bubble border border-cream-200 bg-cream-50 p-3 text-xs leading-relaxed text-slate-700">
              {preview.plainText}
            </pre>
          )}
        </div>

        <footer className="flex items-center justify-between gap-3 border-t border-cream-200 px-5 py-3">
          <p className="text-xs text-slate-500">Preview only. No email is actually sent in this demo.</p>
          <button
            type="button"
            disabled={!preview || loading || sent}
            onClick={send}
            className="focus-ring rounded-bubble bg-teal-500 px-4 py-2 text-sm font-semibold text-cream-50 transition hover:bg-teal-700 disabled:cursor-not-allowed disabled:bg-teal-300/60"
          >
            {sent ? '✓ Sent!' : 'Send'}
          </button>
        </footer>
      </div>
    </div>
  );
}
