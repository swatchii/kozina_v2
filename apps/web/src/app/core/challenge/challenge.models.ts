export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
export interface Challenge {
  id: number;
  authorId: number;
  authorName: string;
  title: string;
  description: string;
  servings: number;
  cookMinutes: number;
  targetCostCentimes: number;
  videoUrl: string | null;
  createdAt: string;
  trialCount: number;
  averageRating: number | null;
  averageCostPerServingCentimes: number | null;
}
export interface TrialInput {
  rating: number;
  costCentimes: number;
  servings: number;
  note: string;
  videoUrl: string | null;
}
export interface Trial extends TrialInput {
  id: number;
  userId: number;
  authorName: string;
  createdAt: string;
}
export interface ChallengeDetail {
  challenge: Challenge;
  ingredients: string[];
  steps: string[];
  trials: Trial[];
  myTrial: TrialInput | null;
}
export interface ChallengeInput {
  title: string;
  description: string;
  servings: number;
  cookMinutes: number;
  targetCostCentimes: number;
  ingredients: string[];
  steps: string[];
  videoUrl: string | null;
}
/** Decimal input to integer centimes without floating-point rounding. */
export function parseCentimes(value: string): number | null {
  const match = /^(\d{1,7})(?:[.,](\d{1,2}))?$/.exec(value.trim());
  if (!match) return null;
  const amount = Number(match[1]) * 100 + Number((match[2] ?? '').padEnd(2, '0'));
  return amount <= 100_000_000 ? amount : null;
}
