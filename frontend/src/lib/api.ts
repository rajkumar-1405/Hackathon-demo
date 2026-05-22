import type { EmailSummaryPreview, SessionStartResponse } from './types';

export async function startSession(): Promise<SessionStartResponse> {
  const res = await fetch('/api/session', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: '{}',
    credentials: 'include',
  });
  if (!res.ok) throw new Error(`Failed to start session: ${res.status}`);
  return res.json();
}

export async function endSession(): Promise<void> {
  await fetch('/api/session', {
    method: 'DELETE',
    credentials: 'include',
  }).catch(() => {
    // Best-effort: ignore network errors on teardown.
  });
}

export async function emailSummaryPreview(recipientEmail: string): Promise<EmailSummaryPreview> {
  const res = await fetch('/api/email-summary/preview', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ recipientEmail }),
    credentials: 'include',
  });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new Error(body.error || `Request failed: ${res.status}`);
  }
  return res.json();
}
