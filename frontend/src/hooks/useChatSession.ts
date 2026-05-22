import { useCallback, useEffect, useReducer, useRef } from 'react';
import { startSession } from '../lib/api';
import { streamChat } from '../lib/parseAgentEvents';
import type { ChatMessage, StreamEvent } from '../lib/types';

interface State {
  ready: boolean;
  welcome: string | null;
  messages: ChatMessage[];
  streaming: boolean;
  error: string | null;
}

type Action =
  | { type: 'ready'; welcome: string }
  | { type: 'user_send'; text: string }
  | { type: 'bot_start' }
  | { type: 'bot_event'; event: StreamEvent }
  | { type: 'bot_done' }
  | { type: 'error'; message: string }
  | { type: 'reset' };

const initialState: State = {
  ready: false,
  welcome: null,
  messages: [],
  streaming: false,
  error: null,
};

let idCounter = 0;
const nextId = () => `m-${Date.now()}-${++idCounter}`;

function reducer(state: State, action: Action): State {
  switch (action.type) {
    case 'ready':
      return { ...state, ready: true, welcome: action.welcome };
    case 'user_send':
      return {
        ...state,
        streaming: true,
        error: null,
        messages: [
          ...state.messages,
          {
            id: nextId(),
            role: 'user',
            text: action.text,
            cards: [],
            quickReplies: [],
            streaming: false,
          },
        ],
      };
    case 'bot_start':
      return {
        ...state,
        messages: [
          ...state.messages,
          {
            id: nextId(),
            role: 'bot',
            text: '',
            cards: [],
            quickReplies: [],
            streaming: true,
          },
        ],
      };
    case 'bot_event': {
      const messages = [...state.messages];
      const last = messages[messages.length - 1];
      if (!last || last.role !== 'bot') return state;
      const updated: ChatMessage = {
        ...last,
        cards: [...last.cards],
        quickReplies: [...last.quickReplies],
      };
      switch (action.event.kind) {
        case 'meta':
          break;
        case 'text_delta':
          updated.text = updated.text + action.event.text;
          break;
        case 'card':
          updated.cards.push(action.event.card);
          break;
        case 'quick_replies':
          updated.quickReplies = action.event.replies;
          break;
        case 'error':
          updated.text =
            updated.text + (updated.text ? '\n\n' : '') + 'Something went wrong: ' + action.event.error;
          updated.streaming = false;
          break;
        case 'done':
          break;
      }
      messages[messages.length - 1] = updated;
      return { ...state, messages };
    }
    case 'bot_done': {
      const messages = [...state.messages];
      const last = messages[messages.length - 1];
      if (last && last.role === 'bot') {
        messages[messages.length - 1] = { ...last, streaming: false };
      }
      return { ...state, messages, streaming: false };
    }
    case 'error':
      return { ...state, error: action.message, streaming: false };
    case 'reset':
      return initialState;
  }
}

export function useChatSession() {
  const [state, dispatch] = useReducer(reducer, initialState);
  const abortRef = useRef<AbortController | null>(null);
  const startedRef = useRef(false);

  useEffect(() => {
    // Guard against React 18 StrictMode double-mount: only start once per page load.
    if (startedRef.current) return;
    startedRef.current = true;
    (async () => {
      try {
        const res = await startSession();
        dispatch({ type: 'ready', welcome: res.welcome });
      } catch (err) {
        dispatch({
          type: 'error',
          message: (err as Error).message || 'Could not start session.',
        });
      }
    })();
    // No endSession() in cleanup: in dev StrictMode the cleanup fires between the
    // double-mount and would wipe the session before the ready dispatch lands. The
    // backend SessionSweeper evicts on TTL (rule 1.7) and the cookie's Max-Age=1800
    // bounds the client side too.
  }, []);

  const send = useCallback(async (text: string) => {
    const trimmed = text.trim();
    if (!trimmed) return;
    abortRef.current?.abort();
    abortRef.current = new AbortController();

    dispatch({ type: 'user_send', text: trimmed });
    dispatch({ type: 'bot_start' });

    try {
      await streamChat(
        trimmed,
        (event) => dispatch({ type: 'bot_event', event }),
        abortRef.current.signal
      );
    } finally {
      dispatch({ type: 'bot_done' });
    }
  }, []);

  return {
    state,
    send,
  };
}
