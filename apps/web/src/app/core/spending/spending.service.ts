import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Money } from '../api/money';
export interface PurchaseContext {
  kind: 'SHOPPING' | 'DINING';
  listId?: number;
  itemId?: number;
  planId?: number;
  mealId?: number;
  label: string;
  quantity: number;
  unit: string;
  estimatedCentimes: number;
}
export interface PurchaseBody {
  idempotencyKey: string;
  totalCentimes: number;
  quantity: number;
  occurredOn: string;
}
export interface Receipt {
  id: string;
  sourceKey: string;
  kind: string;
  total: Money;
  quantity: number;
  unit: string;
  occurredOn: string;
  description: string;
}
@Injectable({ providedIn: 'root' })
export class SpendingService {
  context() {
    return this.http.get<{ today: string; timezone: string }>('/api/v1/spending-context');
  }
  private readonly http = inject(HttpClient);
  record(context: PurchaseContext, body: PurchaseBody) {
    const path =
      context.kind === 'SHOPPING'
        ? `shopping-lists/${context.listId}/items/${context.itemId}`
        : `plans/${context.planId}/meals/${context.mealId}`;
    return this.http.post<Receipt>(`/api/v1/${path}/purchases`, body);
  }
  dining(planId: number) {
    return this.http.get<Receipt[]>(`/api/v1/plans/${planId}/purchases`);
  }
  void(id: string) {
    return this.http.delete<void>(`/api/v1/expenses/${id}`);
  }
}
