import { ChangeDetectionStrategy, Component, inject, signal, DestroyRef } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { switchMap, of } from 'rxjs';
import { I18nService } from '../../core/i18n/i18n.service';
import { HouseholdService } from '../../core/household/household.service';
import { PlanService } from '../../core/plan/plan.service';
import { PlanSummary } from '../../core/plan/plan.models';
import { Money } from '../../core/api/money';
import { GroceryBasket, GroceryBasketService } from '../../core/groceries/grocery-basket.service';
@Component({
  selector: 'app-groceries-page',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header>
      <p class="eyebrow">{{ i18n.t('nav.groceries') }}</p>
      <h1 class="display-title">{{ i18n.t('groceries.title') }}</h1>
      <p class="page-intro">{{ i18n.t('groceries.intro') }}</p>
      <a routerLink="/app/catalog" fragment="barcode-lookup" class="mt-3 inline-block text-sm text-brand-700 underline">{{ i18n.t('food.openLookup') }} ↗</a>
    </header>
    <form
      class="card mt-7 flex flex-wrap items-end gap-4 p-5"
      (submit)="$event.preventDefault(); generate()"
    >
      <label for="grocery-plan" class="field-label min-w-0 flex-1"
        >{{ i18n.t('groceries.plan')
        }}<select id="grocery-plan" class="field mt-2" [formControl]="selected">
          @for (p of plans(); track p.id) {
            <option [value]="p.id">{{ p.name }} · {{ p.startsOn }} → {{ p.endsOn }}</option>
          }
        </select></label
      >
      <button class="btn-primary" type="submit" [disabled]="busy() || !selected.value">
        {{ i18n.t('groceries.create') }}
      </button>
    </form>
    @if (!busy() && !plans().length) {
      <a routerLink="/app/planner" class="btn-secondary mt-5">{{ i18n.t('groceries.noPlan') }} ↗</a>
    }
    @if (error()) {
      <p class="error-banner mt-5" role="alert">{{ i18n.t('groceries.error') }}</p>
    }
    @if (basket(); as b) {
      <section class="mt-6" data-testid="linked-grocery-basket">
        <p class="font-semibold">{{ b.name }}</p>
        <p class="mt-2 text-sm text-ink-700">
          {{
            i18n.t('groceries.scope', {
              days: b.days,
              meals: b.mealCount,
              portions: b.totalPortions,
            })
          }}
        </p>
        @if (b.unpricedCount) {
          <p class="kitchen-note mt-5" role="status">{{ i18n.t('groceries.missing') }}</p>
        }
        <dl class="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          @for (
            stat of [
              { key: 'groceries.budget', value: b.budget },
              { key: 'groceries.forecast', value: b.estimatedTotal },
              { key: 'groceries.remaining', value: b.remaining },
              { key: 'spend.actual', value: b.actualTotal },
            ];
            track stat.key
          ) {
            <div class="card p-5">
              <dt class="text-sm text-ink-700">{{ i18n.t(stat.key) }}</dt>
              <dd class="mt-3 text-2xl font-semibold">{{ money(stat.value) }}</dd>
            </div>
          }
        </dl>
        <div class="my-5 flex flex-wrap gap-3">
          <a class="btn-primary" routerLink="/app/shopping" [queryParams]="{ planId: b.planId }"
            >{{ i18n.t('groceries.shopping') }} ↗</a
          ><a class="btn-secondary" routerLink="/app/planner" [queryParams]="{ planId: b.planId }"
            >{{ i18n.t('groceries.portions') }} ↗</a
          >
        </div>
        <div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          @for (item of b.items; track item.id) {
            <article class="card min-w-0 p-5" data-testid="linked-grocery-item">
              <img
                [src]="'/groceries/' + item.imageSlug + '.png'"
                alt=""
                loading="lazy"
                class="mb-4 h-24 w-24 rounded-xl object-contain"
                (error)="hideImage($event)"
              />
              <h2 class="text-lg font-semibold">{{ item.name }}</h2>
              <dl class="mt-4 space-y-2 text-sm">
                <div>
                  <dt>{{ i18n.t('groceries.required') }}</dt>
                  <dd class="font-semibold">{{ item.requiredQty }} {{ item.unit }}</dd>
                </div>
                <div>
                  <dt>{{ i18n.t('groceries.pantry') }}</dt>
                  <dd>{{ item.pantryQty }} {{ item.unit }}</dd>
                </div>
                <div>
                  <dt>{{ i18n.t('groceries.buy') }}</dt>
                  <dd>
                    {{ item.purchaseQty }} {{ item.unit }} · {{ item.packs }} × {{ item.packSize }}
                  </dd>
                </div>
                <div>
                  <dt>{{ i18n.t('spend.outstanding') }}</dt>
                  <dd>{{ item.outstandingQty }} {{ item.unit }}</dd>
                </div>
              </dl>
              <p class="mt-4 font-semibold">
                {{ item.priced ? money(item.lineTotal) : i18n.t('groceries.unpriced') }}
              </p>
              @if (item.usedByMeals.length) {
                <ul class="mt-4 space-y-1 border-t border-sand-200 pt-3 text-xs text-ink-700">
                  @for (meal of item.usedByMeals; track meal.mealId) {
                    <li>{{ meal.recipeName }} · {{ meal.servings }} · {{ meal.date }}</li>
                  }
                </ul>
              }
            </article>
          } @empty {
            <p class="empty-state">{{ i18n.t('groceries.empty') }}</p>
          }
        </div>
      </section>
    }
  `,
})
export class GroceriesPage {
  readonly i18n = inject(I18nService);
  private readonly api = inject(GroceryBasketService);
  private readonly household = inject(HouseholdService);
  private readonly planner = inject(PlanService);
  private readonly destroy = inject(DestroyRef);
  readonly plans = signal<PlanSummary[]>([]);
  readonly selected = new FormControl<number | null>(null);
  readonly basket = signal<GroceryBasket | null>(null);
  readonly busy = signal(true);
  readonly error = signal(false);
  constructor() {
    this.household
      .load()
      .pipe(
        switchMap((h) => (h[0] ? this.planner.list(h[0].id) : of([]))),
        takeUntilDestroyed(),
      )
      .subscribe({
        next: (p) => {
          this.plans.set(p);
          this.selected.setValue(p[0]?.id ?? null);
          this.busy.set(false);
        },
        error: () => {
          this.error.set(true);
          this.busy.set(false);
        },
      });
    this.selected.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.basket.set(null));
  }
  generate() {
    if (!this.selected.value || this.busy()) return;
    this.busy.set(true);
    this.error.set(false);
    this.api
      .generate(Number(this.selected.value))
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (b) => {
          this.basket.set(b);
          this.busy.set(false);
        },
        error: () => {
          this.error.set(true);
          this.busy.set(false);
        },
      });
  }
  money(m: Money) {
    return new Intl.NumberFormat(this.i18n.locale(), {
      style: 'currency',
      currency: m.currency,
    }).format(m.amount / 100);
  }
  hideImage(e: Event) {
    (e.target as HTMLImageElement).hidden = true;
  }
}
