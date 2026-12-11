export type Priority = 'BALANCED' | 'COST' | 'TIME' | 'NEAREST';
export interface MealCriteria {
  mealSlot: string | null;
  budgetCentimes: number;
  servings: number;
  maxCookMinutes: number;
  maxReadyMinutes: number;
  maxDistanceKm: number;
  latitude: number;
  longitude: number;
  priority: Priority;
  dietaryTags: string[];
  excludedAllergens: string[];
  excludedIngredients: string[];
  minVegetableGrams: number;
  proteinGroup: string | null;
  householdId: number | null;
  usePantry: boolean;
}
export interface BasketLine {
  ingredient: string;
  unit: string;
  requiredQuantity: number;
  pantryQuantity: number;
  packSize: number;
  packs: number;
  subtotalCentimes: number;
}
export interface MealOption {
  key: string;
  mode: 'COOK' | 'INGREDIENTS' | 'PREPARED';
  mealName: string;
  merchantId: string;
  merchantName: string;
  subtotalCentimes: number;
  deliveryCentimes: number;
  serviceCentimes: number;
  totalCentimes: number;
  cookMinutes: number;
  deliveryMinutes: number;
  readyMinutes: number;
  distanceKm: number;
  similarityPercent: number;
  objective: number;
  paretoEfficient: boolean;
  differenceFromCookCentimes?: number | null;
  sandbox: boolean;
  basket: BasketLine[];
}
export interface MealRecommendation {
  recipeId: number;
  name: string;
  vegetableGrams: number;
  proteinGroup: string;
  dietaryTags: string[];
  allergens: string[];
  requirementsPerServing: { id: number; code: string; unit: string; quantity: number }[];
  options: MealOption[];
}
export interface MealResult {
  sandbox: boolean;
  source: string;
  algorithm: string;
  evaluatedOptions: number;
  rejected: Record<string, number>;
  minimumBudgetCentimes: number;
  recommendations: MealRecommendation[];
}
export interface MealQuote {
  id: string;
  expiresAt: string;
  criteria: MealCriteria;
  recipeName: string;
  option: MealOption;
}
export interface MealOrder {
  id: string;
  quoteId: string;
  status: 'SANDBOX_PAID' | 'SANDBOX_DECLINED';
  totalCentimes: number;
  currency: string;
  paymentReference: string;
  deliveryArea: string;
  createdAt: string;
  sandbox: boolean;
  recipeName: string;
  option: MealOption;
}
