export interface IngredientSummary {
  id: number;
  code: string;
  category: string;
  baseUnit: string;
  shelfLifeDays: number | null;
  storage: string | null;
  isStaple: boolean;
  name: string;
}

export interface SeasonalAvailability {
  month: number;
  level: string;
}

export interface IngredientDetail {
  id: number;
  code: string;
  category: string;
  baseUnit: string;
  shelfLifeDays: number | null;
  storage: string | null;
  isStaple: boolean;
  name: string;
  allergens: string[];
  seasonality: SeasonalAvailability[];
  translations: Record<string, string>;
}

export interface IngredientSearchPage {
  content: IngredientSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Store {
  id: number;
  name: string;
  chainCode: string;
  city: string;
  countryCode: string;
  type: string;
}

export interface Money {
  amount: number;
  currency: string;
}

export interface ProductSummary {
  id: number;
  ingredientId: number;
  ingredientCode: string;
  ingredientName: string;
  name: string;
  brand: string;
  packSize: number | null;
  packUnit: string;
  isLoose: boolean;
  latestPrice: Money | null;
  latestPriceObservedOn: string | null;
  latestPriceSource: string | null;
}
