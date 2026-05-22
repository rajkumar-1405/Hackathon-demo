import type { CardPayload, ChatMessage as ChatMessageT } from '../../lib/types';
import { PolicySummaryCard } from '../cards/PolicySummaryCard';
import { CoverageBadgeCard } from '../cards/CoverageBadgeCard';
import { RenewalAlertCard } from '../cards/RenewalAlertCard';
import { PlanComparisonView } from '../cards/PlanComparisonView';
import { NotFoundCard } from '../cards/NotFoundCard';
import { TypingIndicator } from './TypingIndicator';
import { QuickReplyChips } from './QuickReplyChips';

interface Props {
  message: ChatMessageT;
  showChips: boolean;
  chipsDisabled: boolean;
  onPickChip: (text: string) => void;
}

export function ChatMessage({ message, showChips, chipsDisabled, onPickChip }: Props) {
  const isUser = message.role === 'user';
  return (
    <div className={isUser ? 'flex justify-end' : 'flex justify-start'}>
      <div
        className={
          isUser
            ? 'max-w-[80%] rounded-bubble bg-teal-500 px-4 py-3 text-cream-50 shadow-card'
            : 'max-w-[88%] rounded-bubble bg-cream-100 px-4 py-3 text-teal-900 shadow-card'
        }
      >
        {message.streaming && !message.text && !isUser ? (
          <TypingIndicator />
        ) : (
          message.text && <p className="whitespace-pre-wrap text-[15px] leading-snug">{message.text}</p>
        )}
        {!isUser &&
          message.cards.map((card, idx) => (
            <div key={idx} className="mt-3 animate-cardIn">
              <CardSwitch card={card} />
            </div>
          ))}
        {!isUser && showChips && (
          <QuickReplyChips
            replies={message.quickReplies}
            disabled={chipsDisabled}
            onPick={onPickChip}
          />
        )}
      </div>
    </div>
  );
}

function CardSwitch({ card }: { card: CardPayload }) {
  switch (card.type) {
    case 'POLICY_SUMMARY':
      return <PolicySummaryCard data={card.payload} />;
    case 'COVERAGE_DETERMINATION':
      return <CoverageBadgeCard data={card.payload} />;
    case 'RENEWAL_ALERT':
      return <RenewalAlertCard data={card.payload} />;
    case 'PLAN_RECOMMENDATIONS':
      return <PlanComparisonView data={card.payload} />;
    case 'NOT_FOUND':
      return <NotFoundCard data={card.payload} />;
  }
}
