import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Money } from '../api/money';

const API = '/api/v1/admin/pricing';

export interface ReferencePrice {
  ingredientId: number;
  ingredientCode: string;
  market: string;
  weekOf: string;
  minPerKg: Money;
  maxPerKg: Money;
  sourceName: string;
  sourceUrl?: string | null;
}

export interface ChecklistProduct {
  productId: number;
  name: string;
  packSize: number;
  storeId?: number | null;
  storeName?: string | null;
  latestPrice?: Money | null;
  observedOn?: string | null;
  stale: boolean;
}

export interface ChecklistItem {
  ingredientId: number;
  code: string;
  name: string;
  baseUnit: 'G' | 'ML' | 'PIECE';
  recipeCount: number;
  priced: boolean;
  reference?: ReferencePrice | null;
  products: ChecklistProduct[];
}

export interface ShelfPriceEntry {
  storeId: number;
  ingredientId: number;
  packSize: number;
  priceCentimes: number;
  observedOn: string;
}

export interface ShelfPriceResult {
  productId: number;
  productName: string;
  storeName: string;
  price: Money;
  observedOn: string;
  productCreated: boolean;
  warning?: string | null;
}

export interface ReferenceImport {
  market: string;
  weekOf: string;
  sourceName: string;
  sourceUrl?: string;
  rows: { ingredientCode: string; minCentimes: number; maxCentimes: number }[];
}

export interface BulletinRun {
  id: number;
  status: 'OK' | 'PARTIAL' | 'EMPTY' | 'FAILED';
  trigger: 'SCHEDULED' | 'MANUAL';
  articleUrl?: string | null;
  articleTitle?: string | null;
  publishedOn?: string | null;
  importedCount: number;
  skippedCount: number;
  details: {
    imported?: { code: string; minCentimes: number; maxCentimes: number; completedFrom?: string | null }[];
    skipped?: { code?: string | null; reason: string; snippet?: string | null }[];
  };
  error?: string | null;
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class PriceCollectionService {
  private readonly http = inject(HttpClient);

  checklist(locale: string): Observable<ChecklistItem[]> {
    return this.http.get<ChecklistItem[]>(`${API}/checklist`, { params: { locale } });
  }

  recordShelfPrices(entries: ShelfPriceEntry[]): Observable<ShelfPriceResult[]> {
    return this.http.post<ShelfPriceResult[]>(`${API}/shelf-prices`, { entries });
  }

  importReference(payload: ReferenceImport): Observable<ReferencePrice[]> {
    return this.http.post<ReferencePrice[]>(`${API}/reference-prices`, payload);
  }

  bulletinRuns(): Observable<BulletinRun[]> {
    return this.http.get<BulletinRun[]>(`${API}/bulletin/runs`);
  }

  runBulletin(): Observable<BulletinRun[]> {
    return this.http.post<BulletinRun[]>(`${API}/bulletin/run`, {});
  }
}
