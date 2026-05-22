export function TypingIndicator() {
  return (
    <span className="inline-flex items-center gap-1" aria-label="Assistant is typing">
      <span className="h-1.5 w-1.5 rounded-full bg-teal-500 animate-dot" />
      <span className="h-1.5 w-1.5 rounded-full bg-teal-500 animate-dot [animation-delay:0.16s]" />
      <span className="h-1.5 w-1.5 rounded-full bg-teal-500 animate-dot [animation-delay:0.32s]" />
    </span>
  );
}
