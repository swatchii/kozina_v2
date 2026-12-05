import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { HouseholdService } from '../../core/household/household.service';
import { PantryService } from '../../core/pantry/pantry.service';
import { AddPantryPayload, PantryItem } from '../../core/pantry/pantry.models';
import { I18nService } from '../../core/i18n/i18n.service';

@Component({
  selector: 'app-pantry-page',
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.pantry') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('pantry.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('pantry.sub') }}
        </p>
      </header>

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
        <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('pantry.list') }}</h2>

        @if (loading()) {
          <div class="space-y-3">
            <div class="h-4 w-40 animate-pulse rounded-full bg-sand-200"></div>
            <div class="h-4 w-64 animate-pulse rounded-full bg-sand-100"></div>
          </div>
        } @else if (items().length === 0) {
          <p class="text-sm text-ink-500">{{ i18n.t('pantry.empty') }}</p>
        } @else {
          <ul class="divide-y divide-sand-200/70">
            @for (item of items(); track item.id) {
              <li class="flex items-center justify-between gap-3 py-2">
                <div class="min-w-0">
                  <p class="truncate text-sm font-semibold text-ink-900">{{ item.ingredientName }}</p>
                  <p class="mt-0.5 text-[11px] text-ink-500">
                    {{ item.ingredientCode }} · {{ item.quantity }} {{ item.unit }}
                    @if (item.expiresOn) {
                      · {{ i18n.t('pantry.expires') }}: {{ item.expiresOn }}
                    }
                  </p>
                </div>
                <button
                  type="button"
                  class="rounded-full border border-sand-200 bg-white px-3 py-1.5 text-[11px] font-semibold text-red-700 transition hover:bg-red-50"
                  (click)="remove(item.id)"
                >
                  {{ i18n.t('common.close') }}
                </button>
              </li>
            }
          </ul>
        }
      </section>

      <section class="card space-y-4 p-6">
        <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">{{ i18n.t('pantry.add') }}</h2>
        <div class="grid gap-3 sm:grid-cols-2">
          <label class="block text-xs font-semibold text-ink-600">
            {{ i18n.t('pantry.ingredient') }}
            <input
              type="number"
              min="1"
              class="mt-1 w-full rounded-2xl border border-sand-200 bg-white px-4 py-2.5 text-sm text-ink-900 focus:border-brand-300 focus:outline-none"
              [value]="ingredientId()"
              (input)="onIngredientId($event)"
            />
          </label>
          <label class="block text-xs font-semibold text-ink-600">
            {{ i18n.t('pantry.quantity') }}
            <input
              type="number"
              min="0"
              step="any"
              class="mt-1 w-full rounded-2xl border border-sand-200 bg-white px-4 py-2.5 text-sm text-ink-900 focus:border-brand-300 focus:outline-none"
              [value]="quantity()"
              (input)="onQuantity($event)"
            />
          </label>
          <label class="block text-xs font-semibold text-ink-600">
            {{ i18n.t('pantry.unit') }}
            <input
              type="text"
              class="mt-1 w-full rounded-2xl border border-sand-200 bg-white px-4 py-2.5 text-sm text-ink-900 focus:border-brand-300 focus:outline-none"
              [value]="unit()"
              (input)="onUnit($event)"
            />
          </label>
          <label class="block text-xs font-semibold text-ink-600">
            {{ i18n.t('pantry.expires') }}
            <input
              type="date"
              class="mt-1 w-full rounded-2xl border border-sand-200 bg-white px-4 py-2.5 text-sm text-ink-900 focus:border-brand-300 focus:outline-none"
              [value]="expiresOn()"
              (input)="onExpiresOn($event)"
            />
          </label>
        </div>
        <button
          type="button"
          class="w-fit rounded-2xl bg-brand-600 px-4 py-2.5 text-xs font-semibold text-white transition hover:bg-brand-700 disabled:opacity-50"
          [disabled]="creating() || !ingredientId()"
          (click)="add()"
        >
          {{ i18n.t('pantry.addAction') }}
        </button>
      </section>
    </div>
  `,
})
export class PantryPage implements OnInit {
  private readonly pantryService = inject(PantryService);
  private readonly householdService = inject(HouseholdService);
  private readonly i18n = inject(I18nService);

  readonly items = signal<PantryItem[]>([]);
  readonly loading = signal(false);
  readonly failed = signal(false);
  readonly creating = signal(false);
  readonly householdId = computed(() => {
    const detail = this.householdService.detail()?.household;
    if (detail?.id) return detail.id;
    return this.householdService.households()[0]?.id ?? 0;
  });
  readonly ingredientId = signal('');
  readonly quantity = signal('1');
  readonly unit = signal('');
  readonly expiresOn = signal('');

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const householdId = this.householdId();
    if (!householdId) {
      this.failed.set(true);
      return;
    }
    this.loading.set(true);
    this.failed.set(false);
    this.pantryService.list(householdId).subscribe({
      next: (items) => {
        this.items.set(items);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.failed.set(true);
      },
    });
  }

  onIngredientId(event: Event): void {
    this.ingredientId.set((event.target as HTMLInputElement).value);
  }

  onQuantity(event: Event): void {
    this.quantity.set((event.target as HTMLInputElement).value);
  }

  onUnit(event: Event): void {
    this.unit.set((event.target as HTMLInputElement).value);
  }

  onExpiresOn(event: Event): void {
    this.expiresOn.set((event.target as HTMLInputElement).value);
  }

  add(): void {
    const ingredient = Number(this.ingredientId());
    const quantityValue = Number(this.quantity());
    if (!ingredient || !quantityValue || quantityValue <= 0) {
      return;
    }
    const payload: AddPantryPayload = {
      ingredientId: ingredient,
      quantity: quantityValue,
      unit: this.unit() || undefined,
      expiresOn: this.expiresOn() || undefined,
    };
    this.creating.set(true);
    this.pantryService.add(this.householdId(), payload).subscribe({
      next: () => {
        this.creating.set(false);
        this.ingredientId.set('');
        this.quantity.set('1');
        this.unit.set('');
        this.expiresOn.set('');
        this.load();
      },
      error: () => this.creating.set(false),
    });
  }

  remove(itemId: number): void {
    const householdId = this.householdId();
    if (!householdId) {
      return;
    }
    this.pantryService.remove(householdId, itemId).subscribe({
      next: () => this.load(),
      error: () => this.failed.set(true),
    });
  }

  reload(): void {
    this.failed.set(false);
    this.load();
  }
}
