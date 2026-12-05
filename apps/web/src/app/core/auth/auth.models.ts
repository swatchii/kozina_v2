export type Locale = 'fr' | 'ar' | 'en';

export interface User {
  id: number;
  email: string;
  displayName: string;
  locale: Locale;
  role: 'USER' | 'ADMIN';
  createdAt: string;
}

export interface TokenPair {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface RegisterPayload {
  email: string;
  password: string;
  displayName: string;
  locale: Locale;
}

export interface LoginPayload {
  email: string;
  password: string;
}
