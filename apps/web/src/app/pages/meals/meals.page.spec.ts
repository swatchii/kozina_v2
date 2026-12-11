import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MealsPage } from './meals.page';
import {
  MealCriteria,
  MealOption,
  MealRecommendation,
  MealQuote,
} from '../../core/meals/meal.models';
import { MEAL_MESSAGES } from '../../core/i18n/meal.messages';

describe('meal comparison and test checkout', () => {
  let http: HttpTestingController;
  let page: MealsPage;
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(MealsPage);
    page = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/households').flush([]);
    http.expectOne('/api/v1/meals/orders').flush([]);
  });
  afterEach(() => http.verify());
  it('sends integer centimes, district coordinates and explicit requirements', () => {
    page.form.patchValue({
      budget: 42.15,
      dairy: true,
      slot: 'DINNER',
      exclusions: 'beef, beef, peanuts',
    });
    page.submit();
    const req = http.expectOne('/api/v1/meals/recommendations');
    expect(req.request.body.budgetCentimes).toBe(4215);
    expect(req.request.body.mealSlot).toBe('DINNER');
    expect(req.request.body.excludedAllergens).toEqual(['DAIRY']);
    expect(req.request.body.excludedIngredients).toEqual(['beef', 'peanuts']);
    expect(req.request.body.latitude).toBe(33.59);
    req.flush({ recommendations: [] });
    page.form.controls.servings.setValue(0);
    page.submit();
    http.expectNone('/api/v1/meals/recommendations');
    expect(page.error()).toBe('meal.invalid');
  });
  it('cancels a pending comparison when criteria change', () => {
    page.submit();
    const req = http.expectOne('/api/v1/meals/recommendations');
    page.form.controls.budget.setValue(50);
    expect(req.cancelled).toBe(true);
    expect(page.result()).toBeNull();
    expect(page.loading()).toBe(false);
  });
  it('retries the identical payment request after a network failure', () => {
    page.submit();
    http.expectOne('/api/v1/meals/recommendations').flush({ recommendations: [] });
    const option = {
      key: 'ingredients:demo',
      mode: 'INGREDIENTS',
      totalCentimes: 1000,
    } as MealOption;
    page.select({ recipeId: 1 } as MealRecommendation, option);
    const criteria = {} as MealCriteria;
    http.expectOne('/api/v1/meals/quotes').flush({ id: 'quote-1', option, criteria } as MealQuote);
    page.pay();
    const first = http.expectOne('/api/v1/meals/checkout');
    const body = first.request.body;
    first.error(new ProgressEvent('network-error'));
    page.outcome.setValue('DECLINE');
    page.pay();
    const retry = http.expectOne('/api/v1/meals/checkout');
    expect(retry.request.body).toEqual(body);
    expect(retry.request.body.outcome).toBe('APPROVE');
    retry.flush({ id: 'order-1', status: 'SANDBOX_PAID' });
    http.expectOne('/api/v1/meals/orders').flush([]);
  });
  it('provides complete French, Arabic and English messages', () => {
    const keys = Object.keys(MEAL_MESSAGES.en).sort();
    for (const lang of ['fr', 'ar'] as const) {
      expect(Object.keys(MEAL_MESSAGES[lang]).sort()).toEqual(keys);
      expect(Object.values(MEAL_MESSAGES[lang]).every((value) => value.length > 0)).toBe(true);
    }
  });
});
