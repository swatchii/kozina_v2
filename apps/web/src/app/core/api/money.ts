/** Server money: integer centimes + ISO currency. The web app never computes totals, it only displays them. */
export interface Money {
  amount: number;
  currency: string;
}

export function formatMoney(money: Money | null | undefined): string {
  if (!money) {
    return '—';
  }
  const value = (money.amount / 100).toLocaleString('fr-MA', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return `${value} ${money.currency}`;
}
