import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { User } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';

const API = '/api/v1';

export interface Preferences {
  defaultLocale: 'fr' | 'ar' | 'en';
  maxCookMinutes: number;
  mealsPerDay: number;
  equipment: string[];
  preferredCuisines: string[];
  dietaryPreferences: string[];
}

export interface UpdateProfilePayload {
  displayName?: string;
  locale?: 'fr' | 'ar' | 'en';
}

@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  updateProfile(payload: UpdateProfilePayload): Observable<User> {
    return this.http
      .patch<User>(`${API}/me`, payload)
      .pipe(tap((user) => this.auth.updateUser(user)));
  }

  preferences(): Observable<Preferences> {
    return this.http.get<Preferences>(`${API}/me/preferences`);
  }

  updatePreferences(payload: Partial<Preferences>): Observable<Preferences> {
    return this.http.put<Preferences>(`${API}/me/preferences`, payload);
  }
}
