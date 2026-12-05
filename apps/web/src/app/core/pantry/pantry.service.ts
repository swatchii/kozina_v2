import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AddPantryPayload, PantryItem, UpdatePantryPayload } from './pantry.models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class PantryService {
  private readonly http = inject(HttpClient);

  list(householdId: number): Observable<PantryItem[]> {
    return this.http.get<PantryItem[]>(`${API}/households/${householdId}/pantry`);
  }

  add(householdId: number, payload: AddPantryPayload): Observable<PantryItem> {
    return this.http.post<PantryItem>(`${API}/households/${householdId}/pantry`, payload);
  }

  update(householdId: number, itemId: number, payload: UpdatePantryPayload): Observable<PantryItem> {
    return this.http.patch<PantryItem>(`${API}/households/${householdId}/pantry/${itemId}`, payload);
  }

  remove(householdId: number, itemId: number): Observable<void> {
    return this.http.delete<void>(`${API}/households/${householdId}/pantry/${itemId}`);
  }

  expiring(householdId: number, days: number): Observable<PantryItem[]> {
    return this.http.get<PantryItem[]>(`${API}/households/${householdId}/pantry/expiring`, { params: { days } });
  }
}
