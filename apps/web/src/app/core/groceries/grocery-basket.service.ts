import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Money } from '../api/money';

export interface GroceryBasketItem {
  id: number | null;
  productId: number | null;
  ingredientId: number | null;
  requiredQty: number;
  pantryQty: number;
  outstandingQty: number;
  actualTotal: Money;
  usedByMeals: { mealId: number; recipeName: string; servings: number; date: string }[];
  name: string;
  category: string;
  unit: string;
  packSize: number;
  packs: number;
  purchaseQty: number;
  unitPrice: Money | null;
  lineTotal: Money;
  priced: boolean;
  estimatedPrice: boolean;
  imageSlug: string | null;
  purchased: boolean;
}
export interface GroceryBasket {
  id: number;
  name: string;
  budget: Money;
  estimatedTotal: Money;
  remaining: Money;
  planId: number | null;
  shoppingListId: number | null;
  days: number;
  mealCount: number;
  totalPortions: number;
  unpricedCount: number;
  actualTotal: Money;
  itemCount: number;
  categoryCount: number;
  overBudget: boolean;
  items: GroceryBasketItem[];
}

const API = '/api/v1/grocery-baskets';
@Injectable({ providedIn: 'root' })
export class GroceryBasketService {
  private readonly http = inject(HttpClient);
  generate(mealPlanId: number, name?: string): Observable<GroceryBasket> {
    return this.http.post<GroceryBasket>(`${API}/generate`, { mealPlanId, name });
  }
  list(): Observable<GroceryBasket[]> {
    return this.http.get<GroceryBasket[]>(API);
  }
  get(id: number): Observable<GroceryBasket> {
    return this.http.get<GroceryBasket>(`${API}/${id}`);
  }
  catalog(category?: string): Observable<GroceryBasketItem[]> {
    return this.http.get<GroceryBasketItem[]>(`${API}/catalog`, {
      params: category ? { category } : {},
    });
  }
  updateItem(
    basketId: number,
    itemId: number,
    body: { packs?: number; purchased?: boolean },
  ): Observable<GroceryBasket> {
    return this.http.patch<GroceryBasket>(`${API}/${basketId}/items/${itemId}`, body);
  }
  deleteItem(basketId: number, itemId: number): Observable<GroceryBasket> {
    return this.http.delete<GroceryBasket>(`${API}/${basketId}/items/${itemId}`);
  }
  addItem(basketId: number, productId: number, packs = 1): Observable<GroceryBasket> {
    return this.http.post<GroceryBasket>(`${API}/${basketId}/items`, { productId, packs });
  }
  replaceItem(basketId: number, itemId: number): Observable<GroceryBasket> {
    return this.http.post<GroceryBasket>(`${API}/${basketId}/items/${itemId}/replace`, {});
  }
  deleteBasket(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/${id}`);
  }
}
