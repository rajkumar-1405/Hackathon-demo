import { useCallback, useMemo, useState } from 'react';
import { Header } from './components/layout/Header';
import { Footer } from './components/layout/Footer';
import { ChatThread } from './components/chat/ChatThread';
import { ChatComposer } from './components/chat/ChatComposer';
import { EmailSummaryModal } from './components/modals/EmailSummaryModal';
import { useChatSession } from './hooks/useChatSession';

export function App() {
  const { state, send } = useChatSession();
  const [emailOpen, setEmailOpen] = useState(false);

  const canEmailSummary = useMemo(() => {
    return state.messages.some(
      (m) => m.role === 'bot' && m.cards.length > 0
    );
  }, [state.messages]);

  const handlePickChip = useCallback(
    (text: string) => {
      if (/email me a summary/i.test(text)) {
        setEmailOpen(true);
        return;
      }
      void send(text);
    },
    [send]
  );

  return (
    <div className="flex h-full flex-col bg-cream-50 text-slate-700">
      <Header />
      {state.error && (
        <div className="mx-auto mt-3 max-w-3xl px-5">
          <p className="rounded-bubble bg-coral-400/20 px-3 py-2 text-sm text-coral-600">
            {state.error}
          </p>
        </div>
      )}
      <ChatThread
        messages={state.messages}
        welcome={state.welcome}
        streaming={state.streaming}
        onPickChip={handlePickChip}
      />
      <ChatComposer
        disabled={!state.ready || state.streaming}
        onSend={send}
        onOpenEmailSummary={() => setEmailOpen(true)}
        canEmailSummary={canEmailSummary}
      />
      <Footer />
      <EmailSummaryModal open={emailOpen} onClose={() => setEmailOpen(false)} />
    </div>
  );
}
