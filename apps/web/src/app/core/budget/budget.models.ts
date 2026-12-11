export interface Budget {
  id: number;
  householdId: number;
  amountCentimes: number;
  currency: string;
  periodType: string;
  startsOn: string;
  endsOn: string;
  reservePercent: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface BudgetSummary {
  id: number;
  householdId: number;
  amountCentimes: number;
  currency: string;
  periodType: string;
  startsOn: string;
  endsOn: string;
  reservePercent: number;
  unconfirmedPurchases: number;
  spent: number;
  remaining: number;
  dailyAllowance: number;
  utilizationPercent: number;
}

export interface BudgetPayload {
  amountCentimes: number;
  currency?: string;
  periodType?: string;
  startsOn?: string;
  endsOn?: string;
  reservePercent?: number;
}
