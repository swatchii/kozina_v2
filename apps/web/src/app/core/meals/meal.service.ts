import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { MealCriteria, MealOrder, MealQuote, MealResult } from './meal.models';

@Injectable({ providedIn: 'root' })
export class MealService {
  private readonly http = inject(HttpClient);
  recommend(criteria: MealCriteria) {
    return this.http.post<MealResult>('/api/v1/meals/recommendations', criteria);
  }
  quote(criteria: MealCriteria, recipeId: number, optionKey: string) {
    return this.http.post<MealQuote>('/api/v1/meals/quotes', { criteria, recipeId, optionKey });
  }
  pay(
    quoteId: string,
    idempotencyKey: string,
    outcome: 'APPROVE' | 'DECLINE',
    deliveryArea: string,
  ) {
    return this.http.post<MealOrder>('/api/v1/meals/checkout', {
      quoteId,
      idempotencyKey,
      outcome,
      deliveryArea,
    });
  }
  orders() {
    return this.http.get<MealOrder[]>('/api/v1/meals/orders');
  }
}
