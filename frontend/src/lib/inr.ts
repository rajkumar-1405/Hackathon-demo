// Indian numbering formatter — mirrors backend/src/main/java/.../format/InrFormatter.java (rule 2.2).
// 500_000   -> "₹5,00,000 (5 lakh)"
// 1_00_00_000 -> "₹1,00,00,000 (1 crore)"
// 14_500    -> "₹14,500"

const RUPEE = '₹';
const LAKH = 100_000;
const CRORE = 10_000_000;

export function formatInr(amount: number): string {
  const grouped = indianGroup(amount);
  const suffix = lakhCroreSuffix(amount);
  return suffix ? `${RUPEE}${grouped} (${suffix})` : `${RUPEE}${grouped}`;
}

export function formatInrNullable(amount: number | null | undefined): string {
  if (amount == null) return 'Up to full sum insured';
  return formatInr(amount);
}

function indianGroup(amount: number): string {
  if (amount < 0) return '-' + indianGroup(-amount);
  const s = String(Math.trunc(amount));
  if (s.length <= 3) return s;
  const last3 = s.slice(-3);
  const rest = s.slice(0, -3);
  const groups: string[] = [];
  let i = rest.length;
  while (i > 0) {
    const start = Math.max(0, i - 2);
    groups.unshift(rest.slice(start, i));
    i = start;
  }
  return groups.join(',') + ',' + last3;
}

function lakhCroreSuffix(amount: number): string | null {
  if (amount < LAKH) return null;
  if (amount < CRORE) {
    return `${trimTrailingZeros(amount / LAKH)} lakh`;
  }
  return `${trimTrailingZeros(amount / CRORE)} crore`;
}

function trimTrailingZeros(value: number): string {
  if (Number.isInteger(value)) return String(value);
  const s = value.toFixed(2);
  return s.replace(/\.?0+$/, '');
}
