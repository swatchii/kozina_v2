import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { apiErrorMessage } from '../../core/api/api-error';
import { formatMoney } from '../../core/api/money';
import { HouseholdService } from '../../core/household/household.service';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  ALL_SLOTS,
  MealSlot,
  Plan,
  PlanMeal,
  PlanShortfallOption,
  PlanSummary,
  PlanSubstitution,
  RecipeDetail,
} from '../../core/plan/plan.models';
import { PlanService } from '../../core/plan/plan.service';
import { RecipePhotoComponent } from '../../shared/recipe-photo/recipe-photo.component';

interface DayColumn {
  date: string;
  meals: (PlanMeal | null)[];
}

@Component({
  selector: 'app-planner-page',
  imports: [RouterLink, RecipePhotoComponent],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.planner') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('plan.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">{{ i18n.t('plan.sub') }}</p>
      </header>

      @if (error()) {
        <div role="alert" class="rounded-2xl border border-red-200 bg-red-50 px-5 py-4 text-[13px] font-medium text-red-700">
          {{ error() }}
        </div>
      }

      <!-- Generator -->
      <section class="card space-y-4 p-6">
        <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('plan.new') }}</h2>
        <div class="grid gap-4 sm:grid-cols-3">
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.start') }}</span>
            <input type="date" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="startsOn()" (input)="startsOn.set($any($event.target).value)" />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.days') }}</span>
            <input type="number" min="1" max="31" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="days()" (input)="days.set(+$any($event.target).value)" />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.maxMinutes') }}</span>
            <input type="number" min="10" max="180" step="5" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="maxMinutes()" (input)="maxMinutes.set(+$any($event.target).value)" />
          </label>
        </div>
        <fieldset>
          <legend class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.slots') }}</legend>
          <div class="mt-2 flex flex-wrap gap-2">
            @for (slot of allSlots; track slot) {
              <button type="button"
                class="rounded-full border px-3 py-1.5 text-xs font-semibold transition"
                [class.border-brand-300]="slots().includes(slot)" [class.bg-brand-50]="slots().includes(slot)"
                [class.text-brand-700]="slots().includes(slot)" [class.border-sand-200]="!slots().includes(slot)"
                [class.text-ink-600]="!slots().includes(slot)"
                [attr.aria-pressed]="slots().includes(slot)" (click)="toggleSlot(slot)">
                {{ i18n.t('slot.' + slot) }}
              </button>
            }
          </div>
        </fieldset>
        <div class="rounded-2xl bg-sand-50 px-4 py-3">
          <label class="flex items-start gap-2.5 text-sm">
            <input type="checkbox" class="mt-0.5" [checked]="singleStore()"
              (change)="singleStore.set($any($event.target).checked)" />
            <span>
              <span class="font-semibold text-ink-800">{{ i18n.t('plan.singleStore') }}</span>
              <span class="mt-0.5 block text-[12px] leading-relaxed text-ink-600">{{ i18n.t('plan.singleStoreHint') }}</span>
            </span>
          </label>
        </div>
        <button type="button"
          class="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:opacity-60"
          [disabled]="busy() || slots().length === 0" (click)="generate()">
          {{ busy() ? i18n.t('plan.generating') : i18n.t('plan.generate') }}
        </button>
      </section>

      <!-- History -->
      @if (history().length > 0) {
        <section class="card flex flex-wrap items-center gap-3 p-4">
          <label class="text-[12px] font-semibold text-ink-700" for="plan-select">{{ i18n.t('plan.history') }}</label>
          <select id="plan-select" class="min-w-0 flex-1 rounded-xl border border-sand-200 bg-white px-3 py-2 text-sm"
            [value]="plan()?.id ?? ''" (change)="open(+$any($event.target).value)">
            @for (p of history(); track p.id) {
              <option [value]="p.id">
                {{ p.name }} · {{ p.startsOn }} → {{ p.endsOn }} · {{ money(p.estimatedTotal) }}{{ p.status === 'ACTIVE' ? ' ★' : '' }}
              </option>
            }
          </select>
        </section>
      }

      @if (plan(); as p) {
        <!-- Totals -->
        <section class="card space-y-4 p-6">
          <div class="flex flex-wrap items-center gap-3">
            <h2 class="text-lg font-bold text-ink-900">{{ p.name }}</h2>
            <span class="rounded-full px-3 py-1 text-[11px] font-semibold"
              [class.bg-green-50]="p.feasibility === 'FEASIBLE'" [class.text-green-700]="p.feasibility === 'FEASIBLE'"
              [class.bg-amber-50]="p.feasibility === 'FEASIBLE_WITH_WARNINGS'" [class.text-amber-700]="p.feasibility === 'FEASIBLE_WITH_WARNINGS'"
              [class.bg-red-50]="p.feasibility === 'INFEASIBLE'" [class.text-red-700]="p.feasibility === 'INFEASIBLE'">
              {{ i18n.t('plan.feas.' + p.feasibility) }}
            </span>
            @if (p.status === 'ACTIVE') {
              <span class="rounded-full bg-brand-50 px-3 py-1 text-[11px] font-semibold text-brand-700">{{ i18n.t('plan.active') }}</span>
            }
            <div class="ms-auto flex flex-wrap gap-2">
              @if (p.status !== 'ACTIVE') {
                <button type="button" class="rounded-xl border border-sand-200 bg-white px-3 py-1.5 text-xs font-semibold text-ink-700 hover:border-brand-200"
                  [disabled]="busy()" (click)="run(planService.activate(p.id))">{{ i18n.t('plan.activate') }}</button>
              }
              <button type="button" class="rounded-xl border border-sand-200 bg-white px-3 py-1.5 text-xs font-semibold text-ink-700 hover:border-brand-200"
                [disabled]="busy()" (click)="run(planService.regenerate(p.id))">{{ i18n.t('plan.regenerate') }}</button>
              <a class="rounded-xl bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                [routerLink]="['/app/shopping']" [queryParams]="{ plan: p.id }">{{ i18n.t('plan.shopping') }}</a>
            </div>
          </div>

          <dl class="grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
            @for (row of totals(p); track row.key) {
              <div class="rounded-2xl bg-sand-50 px-4 py-3">
                <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t(row.key) }}</dt>
                <dd class="mt-1 font-semibold text-ink-900" dir="ltr">{{ row.value }}</dd>
              </div>
            }
          </dl>
          <p class="text-[11px] leading-relaxed text-ink-500">{{ i18n.t('plan.totalHint') }}</p>

          @if (p.shortfall; as shortfall) {
            <div class="rounded-2xl border border-red-200 bg-red-50/70 p-4">
              <h3 class="text-sm font-bold text-red-800">{{ i18n.t('plan.shortfall') }}</h3>
              <p class="mt-1 text-[12px] text-red-700">
                {{ i18n.t('plan.shortfall.increase', { amount: money(shortfall.gap) }) }} ·
                {{ i18n.t('plan.total') }} {{ money(shortfall.plan) }} / {{ i18n.t('plan.available') }} {{ money(shortfall.available) }}
              </p>
              <p class="mt-1 text-[11px] text-red-700/80">{{ i18n.t('plan.shortfallHint') }}</p>
              <ul class="mt-2 space-y-1.5">
                @for (option of shortfall.options; track $index) {
                  <li class="rounded-xl bg-white/70 px-3 py-2 text-[12px] text-red-800">{{ shortfallText(option) }}</li>
                }
              </ul>
            </div>
          }

          @if (p.substitutions.length > 0) {
            <div class="rounded-2xl border border-brand-200 bg-brand-50/60 p-4">
              <h3 class="text-sm font-bold text-brand-800">{{ i18n.t('plan.substitutions') }}</h3>
              <ul class="mt-2 space-y-1 text-[12px] text-brand-800">
                @for (s of p.substitutions; track $index) {
                  <li>{{ substitutionText(s) }}</li>
                }
              </ul>
            </div>
          }

          @if (p.warnings.length > 0) {
            <ul class="space-y-1.5">
              @for (w of p.warnings; track w.code) {
                <li class="rounded-xl bg-amber-50 px-3 py-2 text-[12px] text-amber-800">
                  <span class="font-semibold">{{ w.code }}</span> — {{ w.message }}
                </li>
              }
            </ul>
          }
        </section>

        <!-- Week grid -->
        <section class="grid gap-4 md:grid-cols-2 xl:grid-cols-3" [attr.aria-label]="i18n.t('plan.grid')">
          @for (day of grid(); track day.date) {
            <article class="card space-y-3 p-4">
              <h3 class="text-sm font-bold text-ink-900">{{ dayLabel(day.date) }}</h3>
              @for (meal of day.meals; track $index) {
                @if (meal) {
                  <div class="overflow-hidden rounded-2xl border border-sand-200/80 bg-white"
                    [class.border-brand-300]="meal.locked">
                    <button type="button" class="block aspect-[16/9] w-full"
                      [attr.aria-label]="i18n.t('recipe.view') + ' : ' + meal.recipe.name" (click)="showRecipe(meal)">
                      <app-recipe-photo [src]="meal.recipe.imageUrl"
                        [alt]="i18n.t('recipe.photoAlt', { name: meal.recipe.name })" />
                    </button>
                    <div class="p-3">
                      <p class="text-[10px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('slot.' + meal.slot) }}</p>
                      <button type="button" class="mt-0.5 text-start text-sm font-semibold text-ink-900 hover:text-brand-700"
                        (click)="showRecipe(meal)">{{ meal.recipe.name }}</button>
                      <p class="mt-0.5 text-[11px] text-ink-500">
                        {{ meal.recipe.totalMinutes }} {{ i18n.t('plan.min') }} ·
                        <span dir="ltr">{{ money(meal.estimatedCost) }}</span>
                      </p>
                      <div class="mt-2 flex flex-wrap items-center gap-1.5">
                        <div class="flex items-center rounded-lg border border-sand-200" [attr.aria-label]="i18n.t('plan.servings')">
                          <button type="button" class="px-2 py-0.5 text-sm" [disabled]="busy() || meal.servings <= 1"
                            [attr.aria-label]="i18n.t('plan.fewer')"
                            (click)="run(planService.setServings(p.id, meal.id, meal.servings - 1))">−</button>
                          <span class="px-1.5 text-xs font-semibold">{{ meal.servings }}</span>
                          <button type="button" class="px-2 py-0.5 text-sm" [disabled]="busy() || meal.servings >= 20"
                            [attr.aria-label]="i18n.t('plan.more')"
                            (click)="run(planService.setServings(p.id, meal.id, meal.servings + 1))">+</button>
                        </div>
                        <button type="button" class="rounded-lg border border-sand-200 px-2 py-0.5 text-[11px] font-semibold text-ink-700"
                          [disabled]="busy()" [attr.aria-pressed]="meal.locked"
                          (click)="run(planService.lockMeal(p.id, meal.id, !meal.locked))">
                          {{ meal.locked ? i18n.t('plan.unlock') : i18n.t('plan.lock') }}
                        </button>
                        @if (!meal.locked) {
                          <button type="button" class="rounded-lg border border-sand-200 px-2 py-0.5 text-[11px] font-semibold text-ink-700"
                            [disabled]="busy()" (click)="run(planService.replaceMeal(p.id, meal.id))">
                            {{ i18n.t('plan.replace') }}
                          </button>
                        }
                      </div>
                    </div>
                  </div>
                }
              }
            </article>
          }
        </section>
      } @else if (!loading() && history().length === 0) {
        <p class="card p-6 text-sm text-ink-500">{{ i18n.t('plan.empty') }}</p>
      }

      <!-- Recipe detail -->
      @if (recipe(); as r) {
        <div class="fixed inset-0 z-30 flex items-end justify-center bg-ink-900/30 p-4 sm:items-center" (click)="recipe.set(null)">
          <section role="dialog" aria-modal="true" [attr.aria-label]="r.name"
            class="card max-h-[85dvh] w-full max-w-lg overflow-y-auto p-6" (click)="$event.stopPropagation()">
            @if (r.image; as image) {
              <figure class="mb-4 overflow-hidden rounded-xl border border-sand-200/60">
                <div class="aspect-[16/9]">
                  <app-recipe-photo [src]="image.url" [alt]="i18n.t('recipe.photoAlt', { name: r.name })" />
                </div>
                <figcaption class="bg-sand-50 px-3 py-2 text-[10px] leading-snug text-ink-500">
                  {{ i18n.t('recipe.photoCredit') }}
                  <a [href]="image.sourceUrl" target="_blank" rel="noopener noreferrer nofollow"
                    class="underline decoration-dotted underline-offset-2 hover:text-brand-700">{{ image.credit }}</a>
                  ·
                  <a [href]="image.licenseUrl" target="_blank" rel="noopener noreferrer nofollow"
                    class="underline decoration-dotted underline-offset-2 hover:text-brand-700">{{ image.license }}</a>
                </figcaption>
              </figure>
            }
            <div class="flex items-start gap-3">
              <div>
                <h2 class="text-lg font-bold text-ink-900">{{ r.name }}</h2>
                <p class="mt-1 text-[12px] text-ink-500">
                  {{ r.totalMinutes }} {{ i18n.t('plan.min') }} · {{ r.dietaryTags.join(', ') }}
                </p>
              </div>
              <button type="button" class="ms-auto rounded-lg border border-sand-200 px-2 py-1 text-xs" (click)="recipe.set(null)">
                {{ i18n.t('common.close') }}
              </button>
            </div>
            @if (r.description) {
              <p class="mt-3 text-sm text-ink-700">{{ r.description }}</p>
            }
            <p class="mt-3 text-[12px] font-semibold text-ink-700">
              {{ i18n.t('recipe.costPerServing') }}:
              <span dir="ltr">{{ r.costPerServing ? money(r.costPerServing) : i18n.t('recipe.noPrice') }}</span>
            </p>
            <h3 class="mt-4 text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
              {{ i18n.t('recipe.ingredients') }} ({{ i18n.t('recipe.perServing') }})
            </h3>
            <ul class="mt-2 space-y-1 text-sm">
              @for (ing of r.ingredients; track ing.ingredientId) {
                <li class="flex justify-between gap-3">
                  <span>{{ ing.name }}@if (!ing.priced) { <span class="text-[10px] text-amber-700"> · {{ i18n.t('recipe.noPrice') }}</span> }</span>
                  <span class="text-ink-500" dir="ltr">{{ ing.quantity }} {{ ing.unit }}</span>
                </li>
              }
            </ul>
            <h3 class="mt-4 text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('recipe.steps') }}</h3>
            <ol class="mt-2 list-decimal space-y-1.5 ps-5 text-sm text-ink-700">
              @for (step of r.steps; track step.position) {
                <li>{{ step.instruction }}</li>
              }
            </ol>
          </section>
        </div>
      }
    </div>
  `,
})
export class PlannerPage implements OnInit {
  readonly planService = inject(PlanService);
  private readonly households = inject(HouseholdService);
  readonly i18n = inject(I18nService);

  readonly allSlots = ALL_SLOTS;
  readonly startsOn = signal(new Date().toISOString().slice(0, 10));
  readonly days = signal(7);
  readonly maxMinutes = signal(45);
  readonly singleStore = signal(false);
  readonly slots = signal<MealSlot[]>(['BREAKFAST', 'LUNCH', 'DINNER']);

  readonly history = signal<PlanSummary[]>([]);
  readonly plan = signal<Plan | null>(null);
  readonly recipe = signal<RecipeDetail | null>(null);
  readonly loading = signal(false);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  private readonly householdId = computed(
    () => this.households.detail()?.household?.id ?? this.households.households()[0]?.id ?? 0,
  );

  /** One column per day; one row per plan slot. */
  readonly grid = computed<DayColumn[]>(() => {
    const p = this.plan();
    if (!p) return [];
    const byDate = new Map<string, (PlanMeal | null)[]>();
    for (const meal of p.meals) {
      const row = byDate.get(meal.date) ?? p.slots.map(() => null);
      row[p.slots.indexOf(meal.slot)] = meal;
      byDate.set(meal.date, row);
    }
    return [...byDate.entries()].map(([date, meals]) => ({ date, meals }));
  });

  ngOnInit(): void {
    if (this.householdId()) {
      this.loadHistory();
    } else {
      this.loading.set(true);
      this.households.load().subscribe({
        next: () => this.loadHistory(),
        error: () => {
          this.loading.set(false);
          this.error.set(this.i18n.t('common.error'));
        },
      });
    }
  }

  toggleSlot(slot: MealSlot): void {
    const current = this.slots();
    this.slots.set(current.includes(slot) ? current.filter((s) => s !== slot) : [...current, slot]);
  }

  generate(): void {
    const start = this.startsOn();
    const days = Math.min(Math.max(this.days() || 1, 1), 31);
    const end = new Date(`${start}T00:00:00Z`);
    end.setUTCDate(end.getUTCDate() + days - 1);
    this.run(
      this.planService.generate(this.householdId(), {
        startsOn: start,
        endsOn: end.toISOString().slice(0, 10),
        slots: ALL_SLOTS.filter((s) => this.slots().includes(s)),
        maxCookMinutes: this.maxMinutes(),
        singleStore: this.singleStore(),
      }),
      true,
    );
  }

  open(planId: number): void {
    if (!planId) return;
    this.run(this.planService.get(planId));
  }

  /** Runs a plan mutation and shows the server's recomputed plan. */
  run(request: Observable<Plan>, refreshHistory = false): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (plan) => {
        this.plan.set(plan);
        this.busy.set(false);
        if (refreshHistory || plan.status === 'ACTIVE') this.loadHistory(false);
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(apiErrorMessage(err, this.i18n.t('common.error')));
      },
    });
  }

  showRecipe(meal: PlanMeal): void {
    this.planService.recipe(meal.recipe.id, this.i18n.locale()).subscribe({
      next: (r) => this.recipe.set(r),
      error: (err) => this.error.set(apiErrorMessage(err, this.i18n.t('common.error'))),
    });
  }

  totals(p: Plan): { key: string; value: string }[] {
    const rows = [
      { key: 'plan.budget', value: this.money(p.budget) },
      { key: 'plan.reserve', value: this.money(p.reserve) },
      { key: 'plan.available', value: this.money(p.available) },
      { key: 'plan.total', value: this.money(p.estimatedTotal) },
      { key: 'plan.remaining', value: this.money(p.remaining) },
      { key: 'plan.waste', value: `${this.money(p.waste)} (${p.wastePercent}%)` },
    ];
    if (p.storeName) {
      rows.push({ key: 'plan.store', value: p.storeName });
    }
    if (p.seasonalScore > 0) {
      rows.push({ key: 'plan.seasonal', value: `${p.seasonalScore}` });
    }
    return rows;
  }

  shortfallText(option: PlanShortfallOption): string {
    if (option.code === 'INCREASE_BUDGET') {
      return this.i18n.t('plan.shortfall.increase', { amount: this.money(option.saves) });
    }
    if (option.code === 'REMOVE_MEALS') {
      return this.i18n.t('plan.shortfall.remove', {
        count: option.mealCount ?? 0,
        slot: option.slot ? this.i18n.t('slot.' + option.slot) : '',
        amount: this.money(option.saves),
      });
    }
    return this.i18n.t('plan.shortfall.swap', {
      from: option.fromCode ?? '',
      to: option.toCode ?? '',
      amount: this.money(option.saves),
    });
  }

  substitutionText(s: PlanSubstitution): string {
    return `${s.date} · ${this.i18n.t('slot.' + s.slot)} — ` +
      this.i18n.t('plan.substitutionLine', {
        from: s.fromCode,
        to: s.toCode,
        amount: this.money(s.saved),
      });
  }

  dayLabel(date: string): string {
    const locale = { fr: 'fr-MA', ar: 'ar-MA', en: 'en-GB' }[this.i18n.locale()];
    return new Date(`${date}T00:00:00Z`).toLocaleDateString(locale, {
      weekday: 'long',
      day: 'numeric',
      month: 'short',
      timeZone: 'UTC',
    });
  }

  money = formatMoney;

  private loadHistory(openLatest = true): void {
    const id = this.householdId();
    if (!id) {
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.planService.list(id).subscribe({
      next: (plans) => {
        this.history.set(plans);
        this.loading.set(false);
        if (openLatest && !this.plan() && plans.length > 0) {
          const preferred = plans.find((p) => p.status === 'ACTIVE') ?? plans[0];
          this.open(preferred.id);
        }
      },
      error: () => {
        this.loading.set(false);
        this.error.set(this.i18n.t('common.error'));
      },
    });
  }
}
