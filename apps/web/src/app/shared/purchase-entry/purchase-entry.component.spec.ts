import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { PurchaseEntryComponent } from './purchase-entry.component';
import { SPENDING_MESSAGES } from '../../core/i18n/spending.messages';

describe('actual purchase entry', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  function create() {
    const fixture = TestBed.createComponent(PurchaseEntryComponent);
    fixture.componentRef.setInput('context', {
      kind: 'SHOPPING',
      listId: 1,
      itemId: 2,
      label: 'Tomatoes',
      quantity: 500,
      unit: 'G',
      estimatedCentimes: 1500,
    });
    http
      .expectOne('/api/v1/spending-context')
      .flush({ today: '2026-12-11', timezone: 'Africa/Casablanca' });
    return fixture.componentInstance;
  }
  it('retries the identical purchase after a failed response', () => {
    const c = create();
    c.form.patchValue({ amount: 15.25, quantity: 500, date: c.today });
    c.submit();
    const first = http.expectOne('/api/v1/shopping-lists/1/items/2/purchases');
    const original = first.request.body;
    expect(original.totalCentimes).toBe(1525);
    expect(original.quantity).toBe(500);
    first.error(new ProgressEvent('network-error'));
    c.form.patchValue({ amount: 99, quantity: 1000 });
    c.submit();
    const retry = http.expectOne('/api/v1/shopping-lists/1/items/2/purchases');
    expect(retry.request.body).toEqual(original);
    retry.flush({ id: 'receipt-1' });
  });
  it('rejects negative paid amounts and nonpositive quantities before sending', () => {
    const c = create();
    c.form.patchValue({ amount: -1, quantity: 0, date: c.today });
    c.submit();
    http.expectNone('/api/v1/shopping-lists/1/items/2/purchases');
  });
  it('has complete English, French and Arabic messages', () => {
    const keys = Object.keys(SPENDING_MESSAGES.en).sort();
    expect(Object.keys(SPENDING_MESSAGES.fr).sort()).toEqual(keys);
    expect(Object.keys(SPENDING_MESSAGES.ar).sort()).toEqual(keys);
  });
});
