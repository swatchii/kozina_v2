import { Money } from '../api/money';

export type MealSlot = 'BREAKFAST' | 'LUNCH' | 'DINNER' | 'SNACK';
export type Feasibility = 'FEASIBLE' | 'FEASIBLE_WITH_WARNINGS' | 'INFEASIBLE';

export const ALL_SLOTS: MealSlot[] = ['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'];

export interface PlanWarning {
  code: string;
  message: string;
}

export interface RecipeImage {
  url: string;
  credit: string;
  sourceUrl: string;
  license: string;
  licenseUrl: string;
}

export interface PlanMeal {
  id: number;
  date: string;
  slot: MealSlot;
  recipe: { id: number; name: string; totalMinutes: number; imageUrl: string | null };
  servings: number;
  estimatedCost: Money;
  locked: boolean;
}

export interface PlanSubstitution {
  date: string;
  slot: MealSlot;
  fromIngredientId: number;
  fromCode: string;
  toIngredientId: number;
  toCode: string;
  saved: Money;
}

export interface PlanShortfallOption {
  code: 'INCREASE_BUDGET' | 'REMOVE_MEALS' | 'SUBSTITUTE';
  saves: Money;
  slot: MealSlot | null;
  mealCount: number | null;
  fromIngredientId: number | null;
  fromCode: string | null;
  toIngredientId: number | null;
  toCode: string | null;
  message: string;
}

export interface PlanShortfall {
  gap: Money;
  plan: Money;
  available: Money;
  options: PlanShortfallOption[];
}

export interface Plan {
  id: number;
  householdId: number;
  name: string;
  startsOn: string;
  endsOn: string;
  status: 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
  source: string;
  feasibility: Feasibility;
  seed: number;
  slots: MealSlot[];
  maxCookMinutes: number;
  singleStore: boolean;
  budget: Money;
  reserve: Money;
  available: Money;
  estimatedTotal: Money;
  remaining: Money;
  waste: Money;
  wastePercent: number;
  seasonalScore: number;
  storeId: number | null;
  storeName: string | null;
  warnings: PlanWarning[];
  substitutions: PlanSubstitution[];
  shortfall: PlanShortfall | null;
  meals: PlanMeal[];
}

export interface PlanSummary {
  id: number;
  name: string;
  startsOn: string;
  endsOn: string;
  status: Plan['status'];
  feasibility: Feasibility;
  budget: Money;
  estimatedTotal: Money;
  mealCount: number;
}

export interface GeneratePlanPayload {
  name?: string;
  startsOn?: string;
  endsOn?: string;
  slots?: MealSlot[];
  maxCookMinutes?: number;
  servings?: number;
  singleStore?: boolean;
}

export interface RecipeDetail {
  id: number;
  slug: string;
  name: string;
  cuisine: string;
  description: string | null;
  prepMinutes: number;
  cookMinutes: number;
  totalMinutes: number;
  difficulty: string;
  slots: MealSlot[];
  dietaryTags: string[];
  allergens: string[];
  image: RecipeImage | null;
  ingredients: {
    ingredientId: number;
    code: string;
    name: string;
    quantity: number;
    unit: string;
    optional: boolean;
    priced: boolean;
  }[];
  steps: { position: number; instruction: string }[];
  costPerServing?: Money | null;
  missingPrices: string[];
}

export interface ShoppingItem {
  id: number;
  ingredientId: number;
  code: string;
  name: string;
  category: string;
  requiredQty: number;
  pantryQty: number;
  purchaseQty: number;
  packCount: number;
  unit: string;
  productId?: number | null;
  productName?: string | null;
  storeName?: string | null;
  unitPrice?: Money | null;
  total: Money;
  priced: boolean;
  purchased: boolean;
}

export interface ShoppingList {
  id: number;
  planId: number;
  status: string;
  estimatedTotal: Money;
  purchasedTotal: Money;
  unpricedCount: number;
  items: ShoppingItem[];
}
