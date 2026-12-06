import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Budget, BudgetPayload, BudgetSummary } from './budget.models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class BudgetService {
  private readonly http = inject(HttpClient);

  list(householdId: number): Observable<Budget[]> {
    return this.http.get<Budget[]>(`${API}/households/${householdId}/budgets`);
  }

  create(householdId: number, payload: BudgetPayload): Observable<Budget> {
    return this.http.post<Budget>(`${API}/households/${householdId}/budgets`, payload);
  }

  update(budgetId: number, payload: BudgetPayload): Observable<Budget> {
    return this.http.patch<Budget>(`${API}/budgets/${budgetId}`, payload);
  }

  activate(budgetId: number): Observable<Budget> {
    return this.http.post<Budget>(`${API}/budgets/${budgetId}/activate`, {});
  }

  remove(budgetId: number): Observable<void> {
    return this.http.delete<void>(`${API}/budgets/${budgetId}`);
  }

  summary(budgetId: number): Observable<BudgetSummary> {
    return this.http.get<BudgetSummary>(`${API}/budgets/${budgetId}/summary`);
  }

  active(householdId: number): Observable<Budget> {
    return this.http.get<Budget>(`${API}/households/${householdId}/budgets/active`);
  }
}
