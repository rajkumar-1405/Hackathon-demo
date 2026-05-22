interface Props {
  replies: string[];
  disabled: boolean;
  onPick: (text: string) => void;
}

export function QuickReplyChips({ replies, disabled, onPick }: Props) {
  if (replies.length === 0) return null;
  return (
    <div className="mt-3 flex flex-wrap gap-2" role="group" aria-label="Suggested follow-up questions">
      {replies.map((r) => (
        <button
          key={r}
          type="button"
          disabled={disabled}
          onClick={() => onPick(r)}
          className="focus-ring rounded-full border border-teal-300 bg-cream-50 px-3 py-1.5 text-xs font-medium text-teal-700 transition hover:bg-teal-50 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {r}
        </button>
      ))}
    </div>
  );
}
