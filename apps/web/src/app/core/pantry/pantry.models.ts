export interface PantryItem {
  id: number;
  householdId: number;
  ingredientId: number;
  ingredientCode: string;
  ingredientName: string;
  quantity: number;
  unit: string;
  expiresOn: string | null;
  addedAt: string;
}

export interface AddPantryPayload {
  ingredientId: number;
  quantity: number;
  unit?: string;
  expiresOn?: string;
}

export interface UpdatePantryPayload {
  quantity?: number;
  unit?: string;
  expiresOn?: string;
}
