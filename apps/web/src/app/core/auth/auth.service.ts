import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, finalize, firstValueFrom, shareReplay, tap, timeout } from 'rxjs';
import { LoginPayload, RegisterPayload, TokenPair, User } from './auth.models';

const API = '/api/v1';
const REFRESH_KEY = 'kouzina.refreshToken';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly accessTokenState = signal<string | null>(null);
  private readonly userState = signal<User | null>(null);
  private refreshInFlight: Observable<TokenPair> | null = null;

  readonly accessToken = this.accessTokenState.asReadonly();
  readonly user = this.userState.asReadonly();
  readonly isAuthenticated = computed(() => this.userState() !== null && this.accessTokenState() !== null);
  readonly initials = computed(() => {
    const name = this.userState()?.displayName?.trim();
    if (!name) return 'K';
    return name
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
  });

  async restore(): Promise<void> {
    if (!sessionStorage.getItem(REFRESH_KEY)) return;
    try {
      await firstValueFrom(this.refresh().pipe(timeout(5000)));
    } catch {
      this.clear();
    }
  }

  login(payload: LoginPayload): Observable<TokenPair> {
    return this.http
      .post<TokenPair>(`${API}/auth/login`, payload)
      .pipe(tap((pair) => this.apply(pair)));
  }

  register(payload: RegisterPayload): Observable<TokenPair> {
    return this.http
      .post<TokenPair>(`${API}/auth/register`, payload)
      .pipe(tap((pair) => this.apply(pair)));
  }

  refresh(): Observable<TokenPair> {
    if (this.refreshInFlight) {
      return this.refreshInFlight;
    }
    const refreshToken = sessionStorage.getItem(REFRESH_KEY);
    if (!refreshToken) {
      throw new Error('No refresh token available');
    }
    this.refreshInFlight = this.http
      .post<TokenPair>(`${API}/auth/refresh`, { refreshToken })
      .pipe(
        tap((pair) => this.apply(pair)),
        finalize(() => {
          this.refreshInFlight = null;
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    return this.refreshInFlight;
  }

  logout(): Observable<void> {
    const refreshToken = sessionStorage.getItem(REFRESH_KEY);
    return this.http
      .post<void>(`${API}/auth/logout`, refreshToken ? { refreshToken } : {})
      .pipe(tap({ next: () => this.clear(), error: () => this.clear() }));
  }

  updateUser(user: User): void {
    this.userState.set(user);
  }

  clear(): void {
    this.accessTokenState.set(null);
    this.userState.set(null);
    sessionStorage.removeItem(REFRESH_KEY);
  }

  private apply(pair: TokenPair): void {
    this.accessTokenState.set(pair.accessToken);
    this.userState.set(pair.user);
    sessionStorage.setItem(REFRESH_KEY, pair.refreshToken);
  }
}
