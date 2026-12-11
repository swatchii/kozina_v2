import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FoodLookupComponent } from './food-lookup.component';
import { FOOD_DATA_MESSAGES } from '../../core/i18n/food-data.messages';

const source = {
  name: 'Open Food Facts',
  url: 'https://world.openfoodfacts.org/product/0012345678905',
  license: 'ODbL-1.0',
  licenseUrl: 'https://opendatacommons.org/licenses/odbl/1-0/',
  environment: 'staging',
};
const product = {
  status: 'AVAILABLE',
  data: { barcode: '0012345678905', name: 'TEST oats', allergens: [], traces: [] },
  source,
  cached: false,
};
const prices = {
  status: 'AVAILABLE',
  data: { barcode: '0012345678905', countryCode: 'MA', currency: 'MAD', observations: [] },
  source: { ...source, name: 'Open Prices' },
  cached: false,
};

describe('free barcode and Moroccan price lookup', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    localStorage.setItem('kouzina.locale', 'en');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  function create() {
    const fixture = TestBed.createComponent(FoodLookupComponent);
    fixture.detectChanges();
    return fixture;
  }
  function requests(code = '0012345678905') {
    return {
      product: http.expectOne((r) => r.url === `/api/v1/food-data/products/${code}`),
      prices: http.expectOne(`/api/v1/food-data/products/${code}/prices`),
    };
  }
  it('only sends requests on submission and rejects invalid input', () => {
    const f = create();
    f.componentInstance.barcode.setValue('12345678');
    http.expectNone((r) => r.url.includes('/food-data/'));
    for (const value of ['https://example.org', '123456789', '1234', '12345678?x=y']) {
      f.componentInstance.barcode.setValue(value);
      f.componentInstance.search();
    }
    expect(f.componentInstance.invalid()).toBe(true);
    http.expectNone((r) => r.url.includes('/food-data/'));
  });
  it('preserves leading zeros and shows empty coverage distinctly from zero prices', () => {
    const f = create();
    const c = f.componentInstance;
    c.barcode.setValue('0012345678905');
    c.search();
    const r = requests();
    expect(r.product.request.params.get('locale')).toBe('en');
    r.product.flush(product);
    r.prices.flush(prices);
    f.detectChanges();
    expect(c.product()?.data?.barcode).toBe('0012345678905');
    expect(f.nativeElement.textContent).toContain('No recent Moroccan MAD price observations');
    expect(f.nativeElement.textContent).toContain('Check the package label');
    expect(f.nativeElement.textContent).toContain('Test environment data');
  });
  it('keeps product data available when the price endpoint fails', () => {
    const f = create();
    const c = f.componentInstance;
    c.barcode.setValue('0012345678905');
    c.search();
    const r = requests();
    r.product.flush(product);
    r.prices.flush({}, { status: 503, statusText: 'Unavailable' });
    f.detectChanges();
    expect(c.product()?.data?.name).toBe('TEST oats');
    expect(c.prices()).toBeNull();
    expect(c.busy()).toBe(false);
    expect(f.nativeElement.textContent).toContain('temporarily unavailable');
  });
  it('cancels superseded requests so stale results cannot replace a newer barcode', () => {
    const f = create();
    const c = f.componentInstance;
    c.barcode.setValue('0012345678905');
    c.search();
    const old = requests();
    c.barcode.setValue('12345678');
    c.search();
    expect(old.product.cancelled).toBe(true);
    expect(old.prices.cancelled).toBe(true);
    const next = requests('12345678');
    next.product.flush({
      ...product,
      data: { ...product.data, barcode: '12345678', name: 'NEXT TEST' },
    });
    next.prices.flush(prices);
    expect(c.product()?.data?.name).toBe('NEXT TEST');
  });
  it('renders provider limits and missing products without claiming success', () => {
    const f = create();
    const c = f.componentInstance;
    c.barcode.setValue('0012345678905');
    c.search();
    const r = requests();
    r.product.flush({ status: 'NOT_FOUND', source, cached: false });
    r.prices.flush({ status: 'RATE_LIMITED', source, cached: false });
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('not in the source database');
    expect(f.nativeElement.textContent).toContain('request limit');
  });
  it('has complete English, French and Arabic labels with matching placeholders', () => {
    const keys = Object.keys(FOOD_DATA_MESSAGES.en).sort();
    for (const locale of ['fr', 'ar'] as const) {
      expect(Object.keys(FOOD_DATA_MESSAGES[locale]).sort()).toEqual(keys);
      for (const key of keys) {
        expect(FOOD_DATA_MESSAGES[locale][key]).toBeTruthy();
        expect(FOOD_DATA_MESSAGES[locale][key].match(/\{\w+\}/g) ?? []).toEqual(
          FOOD_DATA_MESSAGES.en[key].match(/\{\w+\}/g) ?? [],
        );
      }
    }
  });
});
