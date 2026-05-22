import type { PlanRecommendations } from '../../lib/types';
import { PlanCard } from './PlanCard';

interface Props {
  data: PlanRecommendations;
}

export function PlanComparisonView({ data }: Props) {
  return (
    <div>
      <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
        {data.plans.map((plan) => (
          <PlanCard key={plan.rank} data={plan} />
        ))}
      </div>
    </div>
  );
}
