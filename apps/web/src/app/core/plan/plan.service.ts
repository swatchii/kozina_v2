import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  GeneratePlanPayload,
  Plan,
  PlanSummary,
  RecipeDetail,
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
}
