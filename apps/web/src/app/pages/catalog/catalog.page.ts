import { Component, effect, inject, signal, untracked } from '@angular/core';
import { CatalogService } from '../../core/catalog/catalog.service';
import { IngredientDetail, IngredientSearchPage } from '../../core/catalog/catalog.models';
import { I18nService } from '../../core/i18n/i18n.service';
import { FoodLookupComponent } from '../../shared/food-lookup/food-lookup.component';

@Component({
  selector: 'app-catalog-page',
  imports: [FoodLookupComponent],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.catalog') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('catalog.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('catalog.sub') }}
        </p>
      </header>

      <app-food-lookup />

      @if (failed()) {
        <div
          role="alert"
          class="flex flex-col items-start gap-3 rounded-2xl border border-red-200 bg-red-50 px-5 py-4 sm:flex-row sm:items-center"
        >
          <p class="text-[13px] font-medium text-red-700">{{ i18n.t('common.error') }}</p>
          <button
            type="button"
            class="rounded-xl border border-red-200 bg-white px-3.5 py-1.5 text-xs font-semibold text-red-700 transition hover:bg-red-100 sm:ms-auto"
            (click)="reload()"
          >
            {{ i18n.t('common.retry') }}
          </button>
        </div>
      }

      <section class="card space-y-4 p-6">
        <div class="flex flex-wrap items-center gap-3">
          <input
            type="search"
            name="q"
            [value]="query()"
            (input)="onQuery($event)"
            placeholder="{{ i18n.t('catalog.search') }}"
            aria-label="{{ i18n.t('catalog.search') }}"
            class="w-full max-w-md rounded-2xl border border-sand-200 bg-white px-4 py-2.5 text-sm text-ink-900 placeholder:text-ink-400 focus:border-brand-300 focus:outline-none sm:w-80"
          />
          <button
            type="button"
            class="rounded-2xl bg-brand-600 px-4 py-2.5 text-xs font-semibold text-white transition hover:bg-brand-700"
            (click)="search()"
          >
            {{ i18n.t('common.search') }}
          </button>
        </div>

        @if (loading()) {
          <div class="space-y-3">
            <div class="h-4 w-40 animate-pulse rounded-full bg-sand-200"></div>
            <div class="h-4 w-64 animate-pulse rounded-full bg-sand-100"></div>
          </div>
        } @else if (results()?.content.length === 0) {
          <p class="text-sm text-ink-500">{{ i18n.t('catalog.empty') }}</p>
        } @else {
          <ul class="divide-y divide-sand-200/70">
            @for (ingredient of results()?.content ?? []; track ingredient.id) {
              <li>
                <button
                  type="button"
                  class="flex w-full items-start justify-between gap-3 px-2 py-3 text-start transition hover:bg-sand-50"
                  (click)="select(ingredient.id)"
                >
                  <span class="min-w-0">
                    <span class="block truncate text-sm font-semibold text-ink-900">{{ ingredient.name }}</span>
                    <span class="mt-0.5 block text-xs text-ink-500">{{ i18n.t('cat.' + ingredient.category) }}</span>
                  </span>
                </button>
              </li>
            }
          </ul>
        }
      </section>

      @if (detail()) {
        <section class="card space-y-4 p-6">
          <div class="flex items-start justify-between gap-3">
            <div>
              <p class="eyebrow">{{ i18n.t('catalog.detail') }}</p>
              <h2 class="mt-1 text-xl font-semibold tracking-tight text-ink-900">{{ detail()!.name }}</h2>
            </div>
            <button
              type="button"
              class="rounded-full border border-sand-200 bg-white px-3 py-1.5 text-[11px] font-semibold text-ink-600 transition hover:border-brand-200 hover:text-brand-700"
              (click)="closeDetail()"
            >
              {{ i18n.t('common.close') }}
            </button>
          </div>

          <dl class="grid gap-3 text-sm sm:grid-cols-2">
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('catalog.category') }}</dt>
              <dd class="mt-1 font-semibold text-ink-900">{{ i18n.t('cat.' + detail()!.category) }}</dd>
            </div>
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('catalog.unit') }}</dt>
              <dd class="mt-1 font-semibold text-ink-900">{{ i18n.t('unit.' + detail()!.baseUnit) }}</dd>
            </div>
            @if (detail()!.allergens.length > 0) {
              <div class="rounded-2xl bg-sand-50 px-4 py-3">
                <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('catalog.allergens') }}</dt>
                <dd class="mt-1 font-semibold text-ink-900">{{ allergenLabels(detail()!.allergens) }}</dd>
              </div>
            }
            @if (seasonLabel(detail()!); as season) {
              <div class="rounded-2xl bg-sand-50 px-4 py-3">
                <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('catalog.inSeason') }}</dt>
                <dd class="mt-1 font-semibold text-ink-900">{{ season }}</dd>
              </div>
            }
          </dl>
        </section>
      }
    </div>
  `,
})
export class CatalogPage {
  private readonly catalog = inject(CatalogService);
  readonly i18n = inject(I18nService);

  readonly query = signal('');
  readonly results = signal<IngredientSearchPage | null>(null);
  readonly detail = signal<IngredientDetail | null>(null);
  readonly loading = signal(false);
  readonly failed = signal(false);

  constructor() {
    // Ingredient names come from the server per locale: reload them when the language changes.
    effect(() => {
      this.i18n.locale();
      untracked(() => {
        const open = this.detail();
        this.search();
        if (open) this.select(open.id);
      });
    });
  }

  onQuery(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.query.set(value);
    this.search();
  }

  search(): void {
    this.loading.set(true);
    this.failed.set(false);
    this.catalog.search(this.query(), null, this.i18n.locale(), 0, 20).subscribe({
      next: (page) => {
        this.results.set(page);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.failed.set(true);
      },
    });
  }

  select(id: number): void {
    this.catalog.detail(id, this.i18n.locale()).subscribe({
      next: (ingredient) => this.detail.set(ingredient),
      error: () => this.failed.set(true),
    });
  }

  allergenLabels(allergens: string[]): string {
    return allergens.map((a) => this.i18n.t('allergen.' + a)).join(', ');
  }

  /**
   * "In season" months, only when it helps: imported months are not "in season", and an ingredient available
   * all year (or with no data) shows nothing. Consecutive months collapse into ranges, e.g. "May – August".
   */
  seasonLabel(ingredient: IngredientDetail): string | null {
    const months = [
      ...new Set(ingredient.seasonality.filter((s) => s.level !== 'IMPORTED').map((s) => s.month)),
    ].sort((a, b) => a - b);
    if (months.length === 0 || months.length === 12) return null;
    const ranges: [number, number][] = [];
    for (const m of months) {
      const last = ranges[ranges.length - 1];
      if (last && m === last[1] + 1) last[1] = m;
      else ranges.push([m, m]);
    }
    const name = (m: number) => this.i18n.t('month.' + m);
    return ranges.map(([a, b]) => (a === b ? name(a) : `${name(a)} – ${name(b)}`)).join(', ');
  }

  closeDetail(): void {
    this.detail.set(null);
  }

  reload(): void {
    this.failed.set(false);
    this.search();
  }
}
