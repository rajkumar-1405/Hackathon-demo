import { useState, type FormEvent, type KeyboardEvent } from 'react';

interface Props {
  disabled: boolean;
  onSend: (text: string) => void;
  onOpenEmailSummary: () => void;
  canEmailSummary: boolean;
}

export function ChatComposer({ disabled, onSend, onOpenEmailSummary, canEmailSummary }: Props) {
  const [text, setText] = useState('');

  function submit(e?: FormEvent) {
    e?.preventDefault();
    const t = text.trim();
    if (!t || disabled) return;
    onSend(t);
    setText('');
  }

  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      submit();
    }
  }

  return (
    <div className="border-t border-cream-200 bg-cream-50/95 backdrop-blur">
      <form
        onSubmit={submit}
        className="mx-auto flex max-w-3xl items-end gap-3 px-5 py-3"
      >
        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={onKeyDown}
          rows={1}
          placeholder="Enter your Member ID, like MID-ACTIVE-001, or ask anything."
          aria-label="Chat composer"
          className="focus-ring max-h-24 min-h-[44px] flex-1 resize-none rounded-bubble border border-cream-200 bg-cream-100 px-4 py-2.5 text-[15px] text-teal-900 placeholder:text-slate-500"
        />
        <div className="flex flex-col gap-2">
          <button
            type="submit"
            disabled={disabled || !text.trim()}
            className="focus-ring rounded-bubble bg-teal-500 px-4 py-2.5 text-sm font-semibold text-cream-50 transition hover:bg-teal-700 disabled:cursor-not-allowed disabled:bg-teal-300/60"
          >
            Send
          </button>
          {canEmailSummary && (
            <button
              type="button"
              onClick={onOpenEmailSummary}
              className="focus-ring rounded-bubble border border-teal-300 px-4 py-1.5 text-xs font-medium text-teal-700 transition hover:bg-teal-50"
            >
              Email summary
            </button>
          )}
        </div>
      </form>
    </div>
  );
}
