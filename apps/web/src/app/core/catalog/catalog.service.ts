import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  IngredientDetail,
  IngredientSearchPage,
  IngredientSummary,
  ProductSummary,
  Store,
} from './catalog.models';

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);

  search(
    q: string,
    category: string | null,
    locale: string,
    page: number,
    size: number,
  ): Observable<IngredientSearchPage> {
    const params: Record<string, string | number> = { q, locale, page, size };
    if (category) {
      params['category'] = category;
    }
    return this.http.get<IngredientSearchPage>(`${API}/ingredients`, { params });
  }

  detail(id: number, locale: string): Observable<IngredientDetail> {
    return this.http.get<IngredientDetail>(`${API}/ingredients/${id}`, { params: { locale } });
  }

  stores(city: string | null, countryCode: string | null): Observable<Store[]> {
    const params: Record<string, string> = {};
    if (city) {
      params['city'] = city;
    }
    if (countryCode) {
      params['countryCode'] = countryCode;
    }
    return this.http.get<Store[]>(`${API}/stores`, { params });
  }

  products(ingredientId: number, storeId: number | null): Observable<ProductSummary[]> {
    const params: Record<string, number> = { ingredientId };
    if (storeId) {
      params['storeId'] = storeId;
    }
    return this.http.get<ProductSummary[]>(`${API}/products`, { params });
  }
}
