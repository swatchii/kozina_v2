import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, forkJoin, of, switchMap } from 'rxjs';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  BarcodeProduct,
  FoodDataService,
  FoodLookup,
  ObservedPrices,
} from '../../core/food-data/food-data.service';

@Component({
  selector: 'app-food-lookup',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      id="barcode-lookup"
      class="card scroll-mt-24 space-y-5 p-5 sm:p-6"
      data-testid="food-lookup"
      aria-labelledby="food-lookup-title"
    >
      <div>
        <h2 id="food-lookup-title" class="text-xl font-semibold tracking-tight text-ink-900">
          {{ i18n.t('food.title') }}
        </h2>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700">
          {{ i18n.t('food.intro') }}
        </p>
      </div>
      <form
        class="flex flex-wrap items-end gap-3"
        (submit)="$event.preventDefault(); search()"
        novalidate
      >
        <label for="food-barcode" class="field-label min-w-0 flex-1"
          >{{ i18n.t('food.barcode') }}
          <input
            id="food-barcode"
            class="field mt-2"
            type="text"
            inputmode="numeric"
            autocomplete="off"
            maxlength="14"
            dir="ltr"
            [formControl]="barcode"
            [attr.aria-invalid]="invalid()"
            aria-describedby="food-barcode-help"
          />
        </label>
        <button class="btn-primary" type="submit" [disabled]="busy()">
          {{ i18n.t('food.search') }}
        </button>
      </form>
      <p
        id="food-barcode-help"
        class="text-xs"
        [class.text-red-700]="invalid()"
        [class.text-ink-600]="!invalid()"
      >
        {{ i18n.t('food.invalid') }}
      </p>
      @if (busy()) {
        <p role="status" class="text-sm text-ink-700">{{ i18n.t('food.loading') }}</p>
      } @else if (lookedUp()) {
        <div class="grid min-w-0 gap-5 xl:grid-cols-2" aria-live="polite">
          <article
            class="min-w-0 rounded-2xl border border-sand-200 p-4"
            data-testid="food-product"
          >
            <h3 class="font-semibold text-ink-900">{{ i18n.t('food.product') }}</h3>
            @if (product()?.data; as p) {
              <h4 class="mt-3 break-words text-lg font-semibold">{{ p.name }}</h4>
              <p class="mt-1 break-words text-sm text-ink-600">
                {{ p.brands }} · {{ p.quantity }} · <bdi>{{ p.barcode }}</bdi>
              </p>
              @if (p.ingredients) {
                <p class="mt-4 text-sm font-semibold">{{ i18n.t('food.ingredients') }}</p>
                <p class="mt-1 break-words text-sm leading-relaxed text-ink-700">
                  {{ p.ingredients }}
                </p>
              }
              <dl class="mt-4 space-y-2 text-sm">
                <div>
                  <dt class="font-semibold">{{ i18n.t('food.allergens') }}</dt>
                  <dd class="mt-1 break-words">{{ tags(p.allergens) }}</dd>
                </div>
                <div>
                  <dt class="font-semibold">{{ i18n.t('food.traces') }}</dt>
                  <dd class="mt-1 break-words">{{ tags(p.traces) }}</dd>
                </div>
              </dl>
              <p class="mt-3 text-xs leading-relaxed text-ink-700">
                {{ i18n.t('food.checkLabel') }}
              </p>
              @if (p.nutrition; as n) {
                <p class="mt-5 text-sm font-semibold">
                  {{ i18n.t('food.basis', { basis: n.basis }) }} ·
                  {{ i18n.t('food.' + n.preparation) }}
                </p>
                <dl class="mt-2 divide-y divide-sand-200 text-sm">
                  @for (nutrient of n.nutrients; track nutrient.code) {
                    <div class="flex flex-wrap justify-between gap-x-4 gap-y-1 py-2">
                      <dt>{{ i18n.t('food.nutrient.' + nutrient.code) }}</dt>
                      <dd class="font-semibold">
                        <bdi
                          >{{ nutrient.modifier }}{{ number(nutrient.value) }}
                          {{ nutrient.unit }}</bdi
                        >
                      </dd>
                    </div>
                  }
                </dl>
              } @else {
                <p class="mt-4 text-sm text-ink-600">
                  {{ i18n.t('food.basis', { basis: '100g / 100ml' }) }}:
                  {{ i18n.t('food.notProvided') }}
                </p>
              }
            } @else {
              <p class="mt-3 text-sm text-ink-700">{{ status(product()) }}</p>
            }
            @if (product(); as result) {
              <div class="mt-4 border-t border-sand-200 pt-3 text-xs leading-relaxed text-ink-700">
                <a
                  [href]="result.source.url"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="underline"
                  >{{ result.source.name }}</a
                >
                ·
                <a
                  [href]="result.source.licenseUrl"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="underline"
                  >{{ result.source.license }}</a
                >
                @if (result.fetchedAt) {
                  <p>{{ i18n.t('food.retrieved', { date: result.fetchedAt!.slice(0, 10) }) }}</p>
                }
                @if (result.source.environment === 'staging') {
                  <p class="font-semibold">{{ i18n.t('food.staging') }}</p>
                }
              </div>
            }
          </article>
          <article class="min-w-0 rounded-2xl border border-sand-200 p-4" data-testid="food-prices">
            <h3 class="font-semibold text-ink-900">{{ i18n.t('food.prices') }}</h3>
            <p class="mt-2 text-xs leading-relaxed text-ink-700">{{ i18n.t('food.priceNote') }}</p>
            @if (prices()?.data; as p) {
              <ul class="mt-4 space-y-3">
                @for (price of p.observations; track price.id) {
                  <li class="rounded-xl bg-sand-50 p-3">
                    <p class="font-semibold">
                      <bdi>{{ money(price.amountCentimes) }}</bdi> ·
                      {{ i18n.t('food.unit.' + price.pricePer) }}
                    </p>
                    <p class="mt-1 break-words text-sm">
                      {{ price.store || i18n.t('food.storeUnknown') }}
                      @if (price.city) {
                        · {{ price.city }}
                      }
                    </p>
                    <p class="mt-1 text-xs">
                      <time [attr.datetime]="price.observedOn">{{ price.observedOn }}</time> · MA
                    </p>
                    @if (price.olderThan30Days) {
                      <p class="mt-1 text-xs font-semibold">{{ i18n.t('food.old') }}</p>
                    }
                    @if (price.discounted) {
                      <p class="mt-1 text-xs font-semibold">{{ i18n.t('food.discounted') }}</p>
                    }
                    <a
                      [href]="price.sourceUrl"
                      target="_blank"
                      rel="noopener noreferrer"
                      class="mt-2 inline-block text-xs underline"
                      >{{ i18n.t('food.source') }} ↗</a
                    >
                  </li>
                } @empty {
                  <li class="text-sm text-ink-700">{{ i18n.t('food.noPrices') }}</li>
                }
              </ul>
            } @else {
              <p class="mt-4 text-sm text-ink-700">{{ status(prices()) }}</p>
            }
            @if (prices(); as result) {
              <div class="mt-4 border-t border-sand-200 pt-3 text-xs leading-relaxed text-ink-700">
                <a
                  [href]="result.source.url"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="underline"
                  >{{ result.source.name }}</a
                >
                ·
                <a
                  [href]="result.source.licenseUrl"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="underline"
                  >{{ result.source.license }}</a
                >
                ·
                <a
                  href="https://www.openstreetmap.org/copyright"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="underline"
                  >© OpenStreetMap contributors</a
                >
                @if (result.fetchedAt) {
                  <p>{{ i18n.t('food.retrieved', { date: result.fetchedAt!.slice(0, 10) }) }}</p>
                }
                @if (result.source.environment === 'staging') {
                  <p class="font-semibold">{{ i18n.t('food.staging') }}</p>
                }
              </div>
            }
          </article>
        </div>
      }
    </section>
  `,
})
export class FoodLookupComponent {
  readonly i18n = inject(I18nService);
  private readonly api = inject(FoodDataService);
  private readonly requests = new Subject<{ code: string; locale: string }>();
  readonly barcode = new FormControl('', {
    nonNullable: true,
    validators: [Validators.pattern(/^(?:[0-9]{8}|[0-9]{12,14})$/), Validators.required],
  });
  readonly busy = signal(false);
  readonly invalid = signal(false);
  readonly lookedUp = signal(false);
  readonly product = signal<FoodLookup<BarcodeProduct> | null>(null);
  readonly prices = signal<FoodLookup<ObservedPrices> | null>(null);
  private lastCode = '';

  constructor() {
    this.requests
      .pipe(
        switchMap(({ code, locale }) =>
          forkJoin({
            product: this.api.product(code, locale).pipe(catchError(() => of(null))),
            prices: this.api.prices(code).pipe(catchError(() => of(null))),
          }),
        ),
        takeUntilDestroyed(),
      )
      .subscribe(({ product, prices }) => {
        this.product.set(product);
        this.prices.set(prices);
        this.busy.set(false);
      });
    effect(() => {
      const locale = this.i18n.locale();
      untracked(() => {
        if (this.lastCode) this.lookup(this.lastCode, locale);
      });
    });
  }
  search() {
    this.invalid.set(this.barcode.invalid);
    if (this.barcode.invalid) return;
    this.lastCode = this.barcode.value;
    this.lookup(this.lastCode, this.i18n.locale());
  }
  private lookup(code: string, locale: string) {
    this.busy.set(true);
    this.lookedUp.set(true);
    this.product.set(null);
    this.prices.set(null);
    this.requests.next({ code, locale });
  }
  status(result: FoodLookup<unknown> | null) {
    return this.i18n.t('food.status.' + (result?.status ?? 'UNAVAILABLE'));
  }
  tags(tags: string[]) {
    const known: Record<string, string> = {
      'en:milk': 'DAIRY',
      'en:eggs': 'EGG',
      'en:gluten': 'GLUTEN',
      'en:fish': 'FISH',
      'en:soybeans': 'SOY',
      'en:peanuts': 'PEANUTS',
      'en:sesame-seeds': 'SESAME',
      'en:nuts': 'TREE_NUTS',
    };
    return tags.length
      ? tags.map((t) => (known[t] ? this.i18n.t('allergen.' + known[t]) : t)).join(', ')
      : this.i18n.t('food.notProvided');
  }
  number(value: number) {
    return new Intl.NumberFormat(this.i18n.locale(), { maximumFractionDigits: 3 }).format(value);
  }
  money(centimes: number) {
    return new Intl.NumberFormat(this.i18n.locale(), { style: 'currency', currency: 'MAD' }).format(
      centimes / 100,
    );
  }
}
