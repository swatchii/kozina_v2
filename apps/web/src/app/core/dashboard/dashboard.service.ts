import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, forkJoin, map, of, switchMap, throwError } from 'rxjs';
import { BudgetService } from '../budget/budget.service';
import { HouseholdService } from '../household/household.service';
import { Page } from '../challenge/challenge.models';
import { RecipeImage } from '../plan/plan.models';
import { Money } from '../api/money';

export interface RecipePreview {
  id: number;
  name: string;
  totalMinutes: number;
  image: RecipeImage | null;
  costPerServing: Money | null;
}
/** Coordinates independent reads in parallel; dependent budget requests are flattened and cancellable. */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);
  private readonly households = inject(HouseholdService);
  private readonly budgets = inject(BudgetService);
  load(locale: string) {
    const budget = this.households.load().pipe(
      switchMap((h) =>
        h[0]
          ? this.budgets.active(h[0].id).pipe(
              switchMap((b) => this.budgets.summary(b.id)),
              catchError((e) => (e.status === 404 ? of(null) : throwError(() => e))),
            )
          : of(null),
      ),
      map((data) => ({ data, failed: false })),
      catchError(() => of({ data: null, failed: true })),
    );
    const recipes = this.http
      .get<Page<RecipePreview>>('/api/v1/recipes', { params: { size: 3, page: 0, locale } })
      .pipe(
        map((data) => ({ data: data.content, failed: false })),
        catchError(() => of({ data: [] as RecipePreview[], failed: true })),
      );
    return forkJoin({ budget, recipes });
  }
}
