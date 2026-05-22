import type { CardPayload, Intent, StreamEvent } from './types';

// Server-Sent Events come over a fetch ReadableStream (EventSource doesn't support POST,
// and our /api/chat/stream is a POST). This module: (a) parses raw SSE bytes into
// (event, data) pairs, and (b) maps each pair onto the typed StreamEvent union.

export async function streamChat(
  message: string,
  onEvent: (event: StreamEvent) => void,
  signal?: AbortSignal
): Promise<void> {
  const res = await fetch('/api/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
    },
    body: JSON.stringify({ message }),
    credentials: 'include',
    signal,
  });

  if (!res.ok || !res.body) {
    onEvent({ kind: 'error', error: `HTTP ${res.status}`, code: 'HTTP_ERROR' });
    return;
  }

  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = '';

  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += value;

      let eventEnd: number;
      while ((eventEnd = buffer.indexOf('\n\n')) >= 0) {
        const raw = buffer.slice(0, eventEnd);
        buffer = buffer.slice(eventEnd + 2);
        const parsed = parseRawEvent(raw);
        if (parsed) onEvent(parsed);
      }
    }
    if (buffer.trim().length > 0) {
      const parsed = parseRawEvent(buffer);
      if (parsed) onEvent(parsed);
    }
  } catch (err) {
    if ((err as { name?: string })?.name === 'AbortError') return;
    onEvent({
      kind: 'error',
      error: 'Stream interrupted.',
      code: 'STREAM_ERROR',
    });
  }
}

function parseRawEvent(raw: string): StreamEvent | null {
  let eventName = 'message';
  const dataLines: string[] = [];
  for (const line of raw.split('\n')) {
    if (!line) continue;
    if (line.startsWith(':')) continue;
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim();
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).replace(/^ /, ''));
    }
  }
  if (dataLines.length === 0) return null;
  const dataStr = dataLines.join('\n');
  let data: unknown;
  try {
    data = JSON.parse(dataStr);
  } catch {
    return null;
  }
  return mapToTypedEvent(eventName, data);
}

function mapToTypedEvent(name: string, data: unknown): StreamEvent | null {
  if (!data || typeof data !== 'object') return null;
  const d = data as Record<string, unknown>;
  switch (name) {
    case 'meta':
      return {
        kind: 'meta',
        intent: (d.intent as Intent) ?? 'LOOKUP',
        agent: (d.agent as string) ?? 'unknown',
      };
    case 'text_delta':
      return { kind: 'text_delta', text: (d.text as string) ?? '' };
    case 'card':
      if (typeof d.type === 'string' && d.payload && typeof d.payload === 'object') {
        return { kind: 'card', card: { type: d.type, payload: d.payload } as CardPayload };
      }
      return null;
    case 'quick_replies':
      return { kind: 'quick_replies', replies: (d.replies as string[]) ?? [] };
    case 'done':
      return { kind: 'done' };
    case 'error':
      return {
        kind: 'error',
        error: (d.error as string) ?? 'Unknown error',
        code: (d.code as string) ?? 'UNKNOWN',
      };
    default:
      return null;
  }
}
