import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, map, mergeMap, of, tap } from 'rxjs';
import { Household, HouseholdDetail } from './household.models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class HouseholdService {
  private readonly http = inject(HttpClient);

  readonly households = signal<Household[]>([]);
  readonly detail = signal<HouseholdDetail | null>(null);

  load(): Observable<Household[]> {
    return this.http.get<Household[]>(`${API}/households`).pipe(
      tap((households) => this.households.set(households)),
      mergeMap((households) => {
        const first = households[0];
        return first ? this.loadDetail(first.id) : of(null);
      }),
      map(() => this.households()),
    );
  }

  loadDetail(id: number): Observable<HouseholdDetail> {
    return this.http
      .get<HouseholdDetail>(`${API}/households/${id}`)
      .pipe(tap((detail) => this.detail.set(detail)));
  }
}
