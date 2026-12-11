import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type LookupStatus = 'AVAILABLE' | 'NOT_FOUND' | 'UNAVAILABLE' | 'RATE_LIMITED' | 'DISABLED';
export interface FoodSource {
  name: string;
  url: string;
  license: string;
  licenseUrl: string;
  environment: 'production' | 'staging' | 'disabled';
}
export interface FoodLookup<T> {
  status: LookupStatus;
  data?: T;
  source: FoodSource;
  fetchedAt?: string;
  cached: boolean;
}
export interface BarcodeProduct {
  barcode: string;
  name: string;
  brands?: string;
  quantity?: string;
  ingredients?: string;
  allergens: string[];
  traces: string[];
  modifiedAt?: string;
  nutrition?: {
    basis: '100g' | '100ml';
    preparation: 'as_sold' | 'prepared';
    nutrients: { code: string; value: number; unit: string; modifier: string }[];
  };
}
export interface ObservedPrices {
  barcode: string;
  countryCode: 'MA';
  currency: 'MAD';
  observations: {
    id: number;
    amountCentimes: number;
    currency: 'MAD';
    pricePer: 'UNIT' | 'KILOGRAM' | 'LITER' | 'UNKNOWN';
    observedOn: string;
    olderThan30Days: boolean;
    discounted: boolean;
    discountType?: string;
    store?: string;
    city?: string;
    countryCode: 'MA';
    sourceUrl: string;
  }[];
}

@Injectable({ providedIn: 'root' })
export class FoodDataService {
  private readonly http = inject(HttpClient);
  product(barcode: string, locale: string) {
    return this.http.get<FoodLookup<BarcodeProduct>>(
      `/api/v1/food-data/products/${encodeURIComponent(barcode)}`,
      { params: { locale } },
    );
  }
  prices(barcode: string) {
    return this.http.get<FoodLookup<ObservedPrices>>(
      `/api/v1/food-data/products/${encodeURIComponent(barcode)}/prices`,
    );
  }
}
