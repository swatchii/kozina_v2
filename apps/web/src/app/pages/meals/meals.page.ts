import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, map, of, startWith, Subject, switchMap } from 'rxjs';
import { I18nService } from '../../core/i18n/i18n.service';
import { HouseholdService } from '../../core/household/household.service';
import { MealService } from '../../core/meals/meal.service';
import { PlanService } from '../../core/plan/plan.service';
import { RecipeDetail } from '../../core/plan/plan.models';
import {
  MealCriteria,
  MealOption,
  MealOrder,
  MealQuote,
  MealRecommendation,
  MealResult,
  Priority,
} from '../../core/meals/meal.models';

const AREAS = { CENTRE: [33.59, -7.62], MAARIF: [33.58, -7.64], ANFA: [33.599, -7.65] } as const;
type Area = keyof typeof AREAS;
@Component({
  selector: 'app-meals-page',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './meals.page.html',
})
export class MealsPage {
  readonly i18n = inject(I18nService);
  readonly households = inject(HouseholdService);
  private readonly api = inject(MealService);
  private readonly plans = inject(PlanService);
  readonly instructions = signal<RecipeDetail | null>(null);
  readonly instructionLoading = signal(false);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly destroy = inject(DestroyRef);
  private readonly requests = new Subject<MealCriteria | null>();
  readonly form = this.fb.group({
    budget: [150, [Validators.required, Validators.min(0.01), Validators.max(10000)]],
    servings: [
      2,
      [Validators.required, Validators.min(1), Validators.max(12), Validators.pattern(/^\d+$/)],
    ],
    cook: [
      90,
      [Validators.required, Validators.min(0), Validators.max(240), Validators.pattern(/^\d+$/)],
    ],
    ready: [
      120,
      [Validators.required, Validators.min(1), Validators.max(360), Validators.pattern(/^\d+$/)],
    ],
    radius: [8, [Validators.required, Validators.min(0.5), Validators.max(30)]],
    area: this.fb.control<Area>('CENTRE'),
    priority: this.fb.control<Priority>('BALANCED'),
    diet: [''],
    slot: ['LUNCH'],
    protein: [''],
    vegetables: [
      0,
      [Validators.required, Validators.min(0), Validators.max(500), Validators.pattern(/^\d+$/)],
    ],
    exclusions: ['', [Validators.maxLength(300), Validators.pattern(/^[a-z_,\s]*$/)]],
    gluten: [false],
    dairy: [false],
    egg: [false],
    fish: [false],
    peanuts: [false],
    shellfish: [false],
    soy: [false],
    sesame: [false],
    nuts: [false],
    pantry: [false],
  });
  readonly result = signal<MealResult | null>(null);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly quote = signal<MealQuote | null>(null);
  readonly receipt = signal<MealOrder | null>(null);
  readonly orders = signal<MealOrder[]>([]);
  readonly priorities: Priority[] = ['BALANCED', 'COST', 'TIME', 'NEAREST'];
  readonly areas: Area[] = ['CENTRE', 'MAARIF', 'ANFA'];
  readonly proteins = ['LEGUME', 'POULTRY', 'FISH', 'EGG', 'RED_MEAT', 'DAIRY', 'NONE'];
  readonly allergies = [
    'gluten',
    'dairy',
    'egg',
    'fish',
    'peanuts',
    'shellfish',
    'soy',
    'sesame',
    'nuts',
  ] as const;
  readonly outcome = this.fb.control<'APPROVE' | 'DECLINE'>('APPROVE');
  private submitted: MealCriteria | null = null;
  private paymentKey = '';
  private paymentOutcome: 'APPROVE' | 'DECLINE' | null = null;
  private generation = 0;
  constructor() {
    this.households
      .load()
      .pipe(takeUntilDestroyed())
      .subscribe({ error: () => this.error.set('meal.householdError') });
    this.requests
      .pipe(
        switchMap((criteria) =>
          criteria
            ? this.api.recommend(criteria).pipe(
                map((data) => ({ data, loading: false, error: '' })),
                catchError(() => of({ data: null, loading: false, error: 'meal.error' })),
                startWith({ data: null, loading: true, error: '' }),
              )
            : of({ data: null, loading: false, error: '' }),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((state) => {
        this.result.set(state.data);
        this.loading.set(state.loading);
        this.error.set(state.error);
      });
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.generation++;
      this.submitted = null;
      this.quote.set(null);
      this.receipt.set(null);
      this.requests.next(null);
    });
    this.loadOrders();
  }
  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.error.set('meal.invalid');
      return;
    }
    const f = this.form.getRawValue(),
      location = AREAS[f.area];
    const householdId = this.households.households()[0]?.id ?? null;
    if (f.pantry && !householdId) {
      this.error.set('meal.householdError');
      return;
    }
    const codes = {
      gluten: 'GLUTEN',
      dairy: 'DAIRY',
      egg: 'EGG',
      fish: 'FISH',
      peanuts: 'PEANUTS',
      shellfish: 'CRUSTACEAN',
      soy: 'SOY',
      sesame: 'SESAME',
      nuts: 'TREE_NUTS',
    };
    this.submitted = {
      mealSlot: f.slot || null,
      budgetCentimes: Math.round(f.budget * 100),
      servings: f.servings,
      maxCookMinutes: f.cook,
      maxReadyMinutes: f.ready,
      maxDistanceKm: f.radius,
      latitude: location[0],
      longitude: location[1],
      priority: f.priority,
      dietaryTags: f.diet ? [f.diet] : [],
      excludedAllergens: this.allergies.filter((a) => f[a]).map((a) => codes[a]),
      excludedIngredients: [
        ...new Set(
          f.exclusions
            .split(',')
            .map((s) => s.trim())
            .filter(Boolean),
        ),
      ],
      minVegetableGrams: f.vegetables,
      proteinGroup: f.protein || null,
      householdId,
      usePantry: f.pantry,
    };
    this.quote.set(null);
    this.receipt.set(null);
    this.requests.next(this.submitted);
  }
  select(meal: MealRecommendation, option: MealOption) {
    if (!this.submitted || this.busy()) return;
    const generation = this.generation;
    this.busy.set(true);
    this.error.set('');
    this.receipt.set(null);
    this.api
      .quote(this.submitted, meal.recipeId, option.key)
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (quote) => {
          if (generation === this.generation) {
            this.quote.set(quote);
            this.paymentKey = crypto.randomUUID();
            this.paymentOutcome = null;
            this.outcome.enable();
            setTimeout(() => {
              const heading = document.getElementById('checkout-title');
              heading?.scrollIntoView({ block: 'center' });
              heading?.focus({ preventScroll: true });
            });
          }
          this.busy.set(false);
        },
        error: () => {
          this.error.set('meal.quoteError');
          this.busy.set(false);
        },
      });
  }
  pay() {
    const quote = this.quote();
    if (!quote || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.paymentOutcome ??= this.outcome.value;
    this.outcome.disable();
    this.api
      .pay(quote.id, this.paymentKey, this.paymentOutcome, this.form.controls.area.value)
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (order) => {
          this.receipt.set(order);
          this.quote.set(null);
          this.busy.set(false);
          this.loadOrders();
        },
        error: () => {
          this.error.set('meal.paymentError');
          this.busy.set(false);
        },
      });
  }
  loadOrders() {
    this.api
      .orders()
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (orders) => this.orders.set(orders),
        error: () => this.error.set('meal.ordersError'),
      });
  }
  readRecipe(id: number) {
    if (this.instructionLoading()) return;
    this.instructionLoading.set(true);
    this.plans
      .recipe(id, this.i18n.locale())
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (recipe) => {
          this.instructions.set(recipe);
          this.instructionLoading.set(false);
        },
        error: () => {
          this.error.set('meal.recipeError');
          this.instructionLoading.set(false);
        },
      });
  }
  money(amount: number) {
    return new Intl.NumberFormat(this.i18n.locale(), { style: 'currency', currency: 'MAD' }).format(
      amount / 100,
    );
  }
  time(value: string) {
    return new Date(value).toLocaleTimeString(this.i18n.locale(), {
      hour: '2-digit',
      minute: '2-digit',
    });
  }
  ingredient(code: string) {
    return code.replaceAll('_', ' ');
  }
  nearest(meal: MealRecommendation, option: MealOption) {
    return (
      option.mode === 'PREPARED' &&
      option.distanceKm ===
        Math.min(...meal.options.filter((o) => o.mode === 'PREPARED').map((o) => o.distanceKm))
    );
  }
  closest(meal: MealRecommendation, option: MealOption) {
    return (
      option.mode === 'PREPARED' &&
      option.similarityPercent ===
        Math.max(
          ...meal.options.filter((o) => o.mode === 'PREPARED').map((o) => o.similarityPercent),
        )
    );
  }
  hasPrepared(meal: MealRecommendation) {
    return meal.options.some((option) => option.mode === 'PREPARED');
  }
}
