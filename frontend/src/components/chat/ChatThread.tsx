import { useEffect, useMemo, useRef } from 'react';
import type { ChatMessage as ChatMessageT } from '../../lib/types';
import { ChatMessage } from './ChatMessage';

interface Props {
  messages: ChatMessageT[];
  welcome: string | null;
  streaming: boolean;
  onPickChip: (text: string) => void;
}

export function ChatThread({ messages, welcome, streaming, onPickChip }: Props) {
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages]);

  // Chips render only on the most recent bot message (per ui.md).
  const latestBotId = useMemo(() => {
    for (let i = messages.length - 1; i >= 0; i--) {
      if (messages[i].role === 'bot') return messages[i].id;
    }
    return null;
  }, [messages]);

  return (
    <div
      role="log"
      aria-live="polite"
      aria-atomic="false"
      className="flex-1 overflow-y-auto"
    >
      <div className="mx-auto flex max-w-3xl flex-col gap-4 px-5 py-6">
        {welcome && messages.length === 0 && (
          <div className="rounded-bubble bg-cream-100 px-4 py-3 text-teal-900 shadow-card">
            <p className="text-[15px] leading-snug">{welcome}</p>
            <p className="mt-2 text-xs text-slate-500">
              Tip: try <code className="font-mono">MID-ACTIVE-001</code>,{' '}
              <code className="font-mono">MID-NEAR-002</code>, or{' '}
              <code className="font-mono">MID-EXPIRED-003</code>.
            </p>
          </div>
        )}
        {messages.map((m) => (
          <ChatMessage
            key={m.id}
            message={m}
            showChips={m.id === latestBotId && !m.streaming}
            chipsDisabled={streaming}
            onPickChip={onPickChip}
          />
        ))}
        <div ref={bottomRef} />
      </div>
    </div>
  );
}
