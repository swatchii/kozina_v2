import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  Challenge,
  ChallengeDetail,
  ChallengeInput,
  Page,
  Trial,
  TrialInput,
} from './challenge.models';

@Injectable({ providedIn: 'root' })
export class ChallengeService {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/v1/challenges';
  list(q = '', budget: number | null = null, page = 0, size = 12) {
    let params = new HttpParams().set('q', q).set('page', page).set('size', size);
    if (budget !== null) params = params.set('maxCostPerServingCentimes', budget);
    return this.http.get<Page<Challenge>>(this.url, { params });
  }
  detail(id: number) {
    return this.http.get<ChallengeDetail>(`${this.url}/${id}`);
  }
  create(value: ChallengeInput) {
    return this.http.post<ChallengeDetail>(this.url, value);
  }
  saveTrial(id: number, value: TrialInput) {
    return this.http.put<ChallengeDetail>(`${this.url}/${id}/trial`, value);
  }
  trials(id: number, page: number) {
    return this.http.get<Page<Trial>>(`${this.url}/${id}/trials`, { params: { page, size: 12 } });
  }
  remove(id: number) {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
