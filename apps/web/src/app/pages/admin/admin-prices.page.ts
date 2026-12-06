import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { apiErrorMessage } from '../../core/api/api-error';
import { formatMoney } from '../../core/api/money';
import { Store } from '../../core/catalog/catalog.models';
import { CatalogService } from '../../core/catalog/catalog.service';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  BulletinRun,
  ChecklistItem,
  PriceCollectionService,
  ShelfPriceEntry,
  ShelfPriceResult,
} from '../../core/pricing/price-collection.service';

interface RowInput {
  pack: string;
  price: string;
}

@Component({
  selector: 'app-admin-prices-page',
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.prices') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('adm.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">{{ i18n.t('adm.sub') }}</p>
      </header>

      @if (error()) {
        <div role="alert" class="rounded-2xl border border-red-200 bg-red-50 px-5 py-4 text-[13px] font-medium text-red-700">
          <p>{{ error() }}</p>
          @for (d of errorDetails(); track $index) {
            <p class="mt-1 text-[12px]">{{ d }}</p>
          }
        </div>
      }

      <!-- Shelf prices -->
      <section class="card space-y-4 p-6">
        <div>
          <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('adm.shelf') }}</h2>
          <p class="mt-1 text-[12px] text-ink-500">{{ i18n.t('adm.shelfHint') }}</p>
        </div>
        <div class="grid gap-3 sm:grid-cols-3">
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.store') }}</span>
            <select class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="storeId() ?? ''" (change)="storeId.set(+$any($event.target).value || null)">
              <option value="">—</option>
              @for (s of stores(); track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.date') }}</span>
            <input type="date" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="observedOn()" [max]="today" (input)="observedOn.set($any($event.target).value)" />
          </label>
          <label class="flex items-end gap-2 pb-2 text-sm">
            <input type="checkbox" class="size-4 accent-brand-600" [checked]="onlyMissing()"
              (change)="onlyMissing.set(!onlyMissing())" />
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.onlyMissing') }}</span>
          </label>
        </div>

        <p class="text-[12px] text-ink-500">
          {{ i18n.t('adm.progress', { done: pricedCount(), total: items().length }) }}
        </p>

        <ul class="divide-y divide-sand-200/70">
          @for (item of visible(); track item.ingredientId) {
            <li class="grid gap-2 py-3 sm:grid-cols-[1fr_auto] sm:items-center">
              <div class="min-w-0">
                <p class="text-sm font-semibold text-ink-900">
                  {{ item.name }}
                  <span class="ms-1 text-[11px] font-normal text-ink-500">· {{ i18n.t('adm.recipes', { n: item.recipeCount }) }}</span>
                </p>
                @if (item.reference; as ref) {
                  <p class="text-[11px] text-ink-500" dir="ltr">
                    {{ i18n.t('adm.wholesale') }} {{ money(ref.minPerKg) }} – {{ money(ref.maxPerKg) }} / kg · {{ ref.weekOf }}
                  </p>
                }
                @for (p of storeProducts(item); track p.productId) {
                  <p class="text-[11px] text-ink-500">
                    {{ p.name }}:
                    @if (p.latestPrice) {
                      <span dir="ltr">{{ money(p.latestPrice) }}</span> ({{ p.observedOn }})@if (p.stale) { · <span class="text-amber-700">{{ i18n.t('adm.stale') }}</span> }
                    } @else {
                      {{ i18n.t('recipe.noPrice') }}
                    }
                  </p>
                }
              </div>
              <div class="flex items-center gap-2">
                <label class="sr-only" [for]="'pack-' + item.ingredientId">{{ i18n.t('adm.pack') }}</label>
                <input [id]="'pack-' + item.ingredientId" type="number" min="0" step="any" inputmode="decimal"
                  class="w-24 rounded-xl border border-sand-200 bg-white px-2 py-1.5 text-sm" dir="ltr"
                  [placeholder]="i18n.t('adm.pack')" [value]="input(item).pack"
                  (input)="setInput(item, 'pack', $any($event.target).value)" />
                <span class="w-10 text-[11px] text-ink-500">{{ i18n.t('unit.' + item.baseUnit) }}</span>
                <label class="sr-only" [for]="'price-' + item.ingredientId">{{ i18n.t('adm.price') }}</label>
                <input [id]="'price-' + item.ingredientId" type="number" min="0" step="0.01" inputmode="decimal"
                  class="w-24 rounded-xl border border-sand-200 bg-white px-2 py-1.5 text-sm" dir="ltr"
                  [placeholder]="i18n.t('adm.price')" [value]="input(item).price"
                  (input)="setInput(item, 'price', $any($event.target).value)" />
                <span class="text-[11px] text-ink-500">MAD</span>
              </div>
            </li>
          } @empty {
            <li class="py-3 text-sm text-ink-500">{{ i18n.t('adm.allPriced') }}</li>
          }
        </ul>

        <button type="button"
          class="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:opacity-60"
          [disabled]="busy() || !storeId() || entries().length === 0" (click)="saveShelf()">
          {{ i18n.t('adm.save', { n: entries().length }) }}
        </button>

        @if (results().length > 0) {
          <ul class="space-y-1.5">
            @for (r of results(); track $index) {
              <li class="rounded-xl px-3 py-2 text-[12px]" [class.bg-amber-50]="r.warning" [class.text-amber-800]="r.warning"
                [class.bg-green-50]="!r.warning" [class.text-green-800]="!r.warning">
                {{ r.storeName }} · {{ r.productName }} · <span dir="ltr">{{ money(r.price) }}</span>
                @if (r.productCreated) { · {{ i18n.t('adm.newPack') }} }
                @if (r.warning) { — {{ r.warning }} }
              </li>
            }
          </ul>
        }
      </section>

      <!-- Automatic bulletin import -->
      <section class="card space-y-4 p-6">
        <div class="flex flex-wrap items-start gap-3">
          <div class="min-w-0 flex-1">
            <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('adm.auto') }}</h2>
            <p class="mt-1 text-[12px] text-ink-500">{{ i18n.t('adm.autoHint') }}</p>
          </div>
          <button type="button"
            class="rounded-xl border border-sand-200 bg-white px-3 py-1.5 text-xs font-semibold text-ink-700 hover:border-brand-200 disabled:opacity-60"
            [disabled]="busy()" (click)="runBulletin()">
            {{ i18n.t('adm.runNow') }}
          </button>
        </div>
        @if (lastRunMessage()) {
          <p role="status" class="text-[12px] text-ink-700">{{ lastRunMessage() }}</p>
        }
        @if (runs().length === 0) {
          <p class="text-[12px] text-ink-500">{{ i18n.t('adm.noRuns') }}</p>
        } @else {
          <ul class="divide-y divide-sand-200/70">
            @for (run of runs(); track run.id) {
              <li class="py-2.5">
                <div class="flex flex-wrap items-center gap-2 text-[12px]">
                  <span class="rounded-full px-2 py-0.5 text-[10px] font-semibold"
                    [class.bg-green-50]="run.status === 'OK'" [class.text-green-700]="run.status === 'OK'"
                    [class.bg-amber-50]="run.status === 'PARTIAL' || run.status === 'EMPTY'"
                    [class.text-amber-700]="run.status === 'PARTIAL' || run.status === 'EMPTY'"
                    [class.bg-red-50]="run.status === 'FAILED'" [class.text-red-700]="run.status === 'FAILED'">
                    {{ i18n.t('adm.status.' + run.status) }}
                  </span>
                  <span class="text-ink-500" dir="ltr">{{ run.publishedOn ?? run.createdAt.slice(0, 10) }}</span>
                  @if (run.articleUrl) {
                    <a class="min-w-0 truncate font-semibold text-brand-700" [href]="run.articleUrl" target="_blank" rel="noopener">
                      {{ run.articleTitle }}
                    </a>
                  }
                  <span class="text-ink-500">· {{ i18n.t('adm.runCounts', { ok: run.importedCount, skip: run.skippedCount }) }}</span>
                </div>
                @if (run.error) {
                  <p class="mt-1 text-[11px] text-red-700">{{ run.error }}</p>
                }
                @for (s of run.details.skipped ?? []; track $index) {
                  <p class="mt-1 text-[11px] text-amber-800">{{ s.code }} — {{ s.reason }}</p>
                }
              </li>
            }
          </ul>
        }
      </section>

      <!-- Wholesale bulletin -->
      <section class="card space-y-4 p-6">
        <div>
          <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('adm.bulletin') }}</h2>
          <p class="mt-1 text-[12px] text-ink-500">{{ i18n.t('adm.bulletinHint') }}</p>
        </div>
        <div class="grid gap-3 sm:grid-cols-2">
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.market') }}</span>
            <input class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2" [value]="market()"
              (input)="market.set($any($event.target).value)" />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.week') }}</span>
            <input type="date" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2" [value]="weekOf()"
              (input)="weekOf.set($any($event.target).value)" />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.source') }}</span>
            <input class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2" [value]="sourceName()"
              (input)="sourceName.set($any($event.target).value)" />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.url') }}</span>
            <input type="url" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2" dir="ltr"
              [value]="sourceUrl()" (input)="sourceUrl.set($any($event.target).value)" />
          </label>
        </div>
        <label class="block text-sm">
          <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('adm.lines') }}</span>
          <textarea rows="6" class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2 font-mono text-xs" dir="ltr"
            placeholder="tomato;2.50;7.00&#10;carrot;1.80;3.30&#10;beef;85;108"
            [value]="lines()" (input)="lines.set($any($event.target).value)"></textarea>
        </label>
        @for (e of parsed().errors; track $index) {
          <p class="text-[12px] text-red-700">{{ e }}</p>
        }
        <button type="button"
          class="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:opacity-60"
          [disabled]="busy() || parsed().rows.length === 0 || parsed().errors.length > 0 || !weekOf()"
          (click)="importBulletin()">
          {{ i18n.t('adm.import', { n: parsed().rows.length }) }}
        </button>
        @if (imported() !== null) {
          <p role="status" class="text-[12px] text-green-800">{{ i18n.t('adm.imported', { n: imported()! }) }}</p>
        }
      </section>
    </div>
  `,
})
export class AdminPricesPage implements OnInit {
  private readonly pricing = inject(PriceCollectionService);
  private readonly catalog = inject(CatalogService);
  readonly i18n = inject(I18nService);

  readonly today = new Date().toISOString().slice(0, 10);
  readonly items = signal<ChecklistItem[]>([]);
  readonly stores = signal<Store[]>([]);
  readonly storeId = signal<number | null>(null);
  readonly observedOn = signal(this.today);
  readonly onlyMissing = signal(true);
  readonly inputs = signal<Record<number, RowInput>>({});
  readonly results = signal<ShelfPriceResult[]>([]);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);
  readonly errorDetails = signal<string[]>([]);

  readonly market = signal('Marché de gros de Casablanca');
  readonly weekOf = signal('');
  readonly sourceName = signal('Casablanca Prestations');
  readonly sourceUrl = signal('https://www.casaprestations.ma/');
  readonly lines = signal('');
  readonly imported = signal<number | null>(null);
  readonly runs = signal<BulletinRun[]>([]);
  readonly lastRunMessage = signal<string | null>(null);

  readonly pricedCount = computed(() => this.items().filter((i) => i.priced).length);
  readonly visible = computed(() => this.items().filter((i) => !this.onlyMissing() || !i.priced));

  /** Filled rows only; a row needs both a pack size and a price. */
  readonly entries = computed<ShelfPriceEntry[]>(() => {
    const store = this.storeId();
    if (!store) return [];
    const out: ShelfPriceEntry[] = [];
    for (const item of this.items()) {
      const row = this.inputs()[item.ingredientId];
      const pack = Number(row?.pack);
      const price = Number(row?.price);
      if (row && pack > 0 && price > 0) {
        out.push({
          storeId: store,
          ingredientId: item.ingredientId,
          packSize: pack,
          priceCentimes: Math.round(price * 100),
          observedOn: this.observedOn(),
        });
      }
    }
    return out;
  });

  /** Bulletin lines: "code;min;max" in MAD per kg. Parsed client-side for feedback; the server re-validates. */
  readonly parsed = computed(() => {
    const rows: { ingredientCode: string; minCentimes: number; maxCentimes: number }[] = [];
    const errors: string[] = [];
    this.lines()
      .split('\n')
      .map((l) => l.trim())
      .filter((l) => l.length > 0)
      .forEach((line, index) => {
        const [code, min, max] = line.split(/[;,\t]/).map((p) => p.trim());
        const minValue = Number(min?.replace(',', '.'));
        const maxValue = Number(max?.replace(',', '.'));
        if (!code || !(minValue > 0) || !(maxValue > 0)) {
          errors.push(this.i18n.t('adm.badLine', { n: index + 1, line }));
        } else {
          rows.push({
            ingredientCode: code,
            minCentimes: Math.round(minValue * 100),
            maxCentimes: Math.round(maxValue * 100),
          });
        }
      });
    return { rows, errors };
  });

  money = formatMoney;

  ngOnInit(): void {
    this.catalog.stores(null, 'MA').subscribe({
      next: (stores) => this.stores.set(stores),
      error: (err) => this.fail(err),
    });
    this.loadChecklist();
    this.loadRuns();
  }

  runBulletin(): void {
    this.run(this.pricing.runBulletin(), (created) => {
      this.lastRunMessage.set(
        created.length === 0 ? this.i18n.t('adm.nothingNew') : this.i18n.t('adm.runDone', { n: created.length }),
      );
      this.loadRuns();
      this.loadChecklist();
    });
  }

  private loadRuns(): void {
    this.pricing.bulletinRuns().subscribe({
      next: (runs) => this.runs.set(runs),
      error: (err) => this.fail(err),
    });
  }

  storeProducts(item: ChecklistItem) {
    const store = this.storeId();
    return store ? item.products.filter((p) => p.storeId === store) : [];
  }

  input(item: ChecklistItem): RowInput {
    const existing = this.inputs()[item.ingredientId];
    if (existing) return existing;
    const known = this.storeProducts(item)[0] ?? item.products[0];
    return { pack: known ? String(known.packSize) : item.baseUnit === 'PIECE' ? '1' : '1000', price: '' };
  }

  setInput(item: ChecklistItem, field: keyof RowInput, value: string): void {
    this.inputs.update((all) => ({ ...all, [item.ingredientId]: { ...this.input(item), [field]: value } }));
  }

  saveShelf(): void {
    this.run(this.pricing.recordShelfPrices(this.entries()), (results) => {
      this.results.set(results);
      this.inputs.set({});
      this.loadChecklist();
    });
  }

  importBulletin(): void {
    this.run(
      this.pricing.importReference({
        market: this.market(),
        weekOf: this.weekOf(),
        sourceName: this.sourceName(),
        sourceUrl: this.sourceUrl() || undefined,
        rows: this.parsed().rows,
      }),
      (rows) => {
        this.imported.set(rows.length);
        this.lines.set('');
        this.loadChecklist();
      },
    );
  }

  private loadChecklist(): void {
    this.pricing.checklist(this.i18n.locale()).subscribe({
      next: (items) => this.items.set(items),
      error: (err) => this.fail(err),
    });
  }

  private run<T>(request: import('rxjs').Observable<T>, done: (value: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.errorDetails.set([]);
    request.subscribe({
      next: (value) => {
        this.busy.set(false);
        done(value);
      },
      error: (err) => {
        this.busy.set(false);
        this.fail(err);
      },
    });
  }

  private fail(err: unknown): void {
    this.error.set(apiErrorMessage(err, this.i18n.t('common.error')));
    const details = (err as { error?: { details?: { field: string; issue: string }[] } })?.error?.details ?? [];
    this.errorDetails.set(details.map((d) => `${d.field}: ${d.issue}`));
  }
}
