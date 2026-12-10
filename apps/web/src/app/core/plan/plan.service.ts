import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  GeneratePlanPayload,
  Plan,
  PlanSummary,
  RecipeDetail,
  RestaurantSearchResponse,
  RestaurantSuggestion,
  ShoppingList,
} from './plan.models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class PlanService {
  private readonly http = inject(HttpClient);

  list(householdId: number): Observable<PlanSummary[]> {
    return this.http.get<PlanSummary[]>(`${API}/households/${householdId}/plans`);
  }

  generate(householdId: number, payload: GeneratePlanPayload): Observable<Plan> {
    return this.http.post<Plan>(`${API}/households/${householdId}/plans`, payload);
  }

  get(planId: number): Observable<Plan> {
    return this.http.get<Plan>(`${API}/plans/${planId}`);
  }

  activate(planId: number): Observable<Plan> {
    return this.http.post<Plan>(`${API}/plans/${planId}/activate`, {});
  }

  regenerate(planId: number): Observable<Plan> {
    return this.http.post<Plan>(`${API}/plans/${planId}/regenerate`, {});
  }

  replaceMeal(planId: number, mealId: number, recipeId?: number): Observable<Plan> {
    return this.http.post<Plan>(`${API}/plans/${planId}/meals/${mealId}/replace`, recipeId ? { recipeId } : {});
  }

  lockMeal(planId: number, mealId: number, locked: boolean): Observable<Plan> {
    return this.http.post<Plan>(`${API}/plans/${planId}/meals/${mealId}/lock`, { locked });
  }

  setServings(planId: number, mealId: number, servings: number): Observable<Plan> {
    return this.http.patch<Plan>(`${API}/plans/${planId}/meals/${mealId}`, { servings });
  }

  recipe(recipeId: number, locale: string): Observable<RecipeDetail> {
    return this.http.get<RecipeDetail>(`${API}/recipes/${recipeId}`, { params: { locale } });
  }

  shoppingList(planId: number, locale: string): Observable<ShoppingList> {
    return this.http.get<ShoppingList>(`${API}/plans/${planId}/shopping-list`, { params: { locale } });
  }

  setPurchased(listId: number, itemId: number, purchased: boolean, locale: string): Observable<ShoppingList> {
    return this.http.patch<ShoppingList>(
      `${API}/shopping-lists/${listId}/items/${itemId}`,
      { purchased },
      { params: { locale } },
    );
  }

  updateShoppingItem(listId: number, itemId: number, body: { purchased?: boolean; purchaseQty?: number; removed?: boolean }, locale: string): Observable<ShoppingList> {
    return this.http.patch<ShoppingList>(`${API}/shopping-lists/${listId}/items/${itemId}`, body, { params: { locale } });
  }

  addShoppingItem(listId: number, body: { name: string; quantity?: number; unit?: string; estimatedPriceCentimes?: number }, locale: string): Observable<ShoppingList> {
    return this.http.post<ShoppingList>(`${API}/shopping-lists/${listId}/items`, body, { params: { locale } });
  }

  deleteShoppingItem(listId: number, itemId: number, locale: string): Observable<ShoppingList> {
    return this.http.delete<ShoppingList>(`${API}/shopping-lists/${listId}/items/${itemId}`, { params: { locale } });
  }

  searchRestaurants(params: { lat: number; lon: number; radiusMeters?: number; q?: string; mealType?: string; cuisine?: string }): Observable<RestaurantSearchResponse> {
    const q: any = { lat: params.lat, lon: params.lon };
    if (params.radiusMeters) q.radiusMeters = params.radiusMeters;
    if (params.q) q.q = params.q;
    if (params.mealType) q.mealType = params.mealType;
    if (params.cuisine) q.cuisine = params.cuisine;
    return this.http.get<RestaurantSearchResponse>(`${API}/restaurants/search`, { params: q });
  }

  geocodeRestaurants(q: string): Observable<Array<{displayName:string;lat:number;lon:number;type?:string}>> {
    return this.http.get<Array<{displayName:string;lat:number;lon:number;type?:string}>>(`${API}/restaurants/geocode`, { params: { q } });
  }

  favorites(): Observable<RestaurantSuggestion[]> {
    return this.http.get<RestaurantSuggestion[]>(`${API}/restaurants/favorites`);
  }

  addFavorite(body: Partial<RestaurantSuggestion>): Observable<any> {
    return this.http.post(`${API}/restaurants/favorites`, body);
  }

  removeFavorite(source: string, externalId: string): Observable<any> {
    return this.http.delete(`${API}/restaurants/favorites`, { params: { source, externalId } });
  }

  setDiningOut(planId: number, mealId: number, body: any): Observable<Plan> {
    return this.http.post<Plan>(`${API}/plans/${planId}/meals/${mealId}/dining-out`, body);
  }

  clearDiningOut(planId: number, mealId: number): Observable<Plan> {
    return this.http.delete<Plan>(`${API}/plans/${planId}/meals/${mealId}/dining-out`);
  }
}
