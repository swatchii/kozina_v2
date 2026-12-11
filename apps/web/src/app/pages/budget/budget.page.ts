import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { BudgetService } from '../../core/budget/budget.service';
import { Budget, BudgetSummary } from '../../core/budget/budget.models';
import { HouseholdService } from '../../core/household/household.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { apiErrorMessage } from '../../core/api/api-error';
import { Observable } from 'rxjs';

/** YYYY-MM-DD in the user's own time zone (toISOString would shift late-evening dates to UTC). */
function localIsoDate(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

@Component({
  selector: 'app-budget-page',
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.budget') }}</p>
        <h1
          class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl"
        >
          {{ i18n.t('budget.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('budget.sub') }}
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
        <div>
          <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
            {{ i18n.t(activeBudget() ? 'budget.replace' : 'budget.new') }}
          </h2>
          @if (activeBudget()) {
            <p class="mt-1 text-[12px] text-ink-500">{{ i18n.t('budget.replaceHint') }}</p>
          }
        </div>
        <form
          class="grid gap-3 sm:grid-cols-2 lg:grid-cols-5 lg:items-end"
          (submit)="$event.preventDefault(); create()"
        >
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{
              i18n.t('budget.amount')
            }}</span>
            <input
              type="number"
              min="1"
              step="0.01"
              inputmode="decimal"
              required
              dir="ltr"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="amountMad()"
              (input)="amountMad.set($any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('budget.start') }}</span>
            <input
              type="date"
              required
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="startsOn()"
              (input)="startsOn.set($any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('budget.days') }}</span>
            <input
              type="number"
              min="1"
              max="31"
              required
              dir="ltr"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="days()"
              (input)="days.set(+$any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{
              i18n.t('budget.reservePercent')
            }}</span>
            <input
              type="number"
              min="0"
              max="30"
              step="1"
              dir="ltr"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="reservePercent()"
              (input)="reservePercent.set(+$any($event.target).value)"
            />
          </label>
          <button
            type="submit"
            class="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:opacity-60"
            [disabled]="creating() || !(+amountMad() > 0) || !startsOn()"
          >
            {{ creating() ? i18n.t('auth.loading') : i18n.t('budget.create') }}
          </button>
        </form>
        @if (createError()) {
          <p
            role="alert"
            class="rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-[12px] font-medium text-red-700"
          >
            {{ createError() }}
          </p>
        }
        @if (created()) {
          <p
            role="status"
            class="rounded-xl border border-brand-200 bg-brand-50 px-3.5 py-2.5 text-[12px] font-medium text-brand-700"
          >
            {{ i18n.t('budget.created') }}
          </p>
        }
      </section>

      <section class="card space-y-5 p-6">
        <div class="flex items-start justify-between gap-3">
          <div>
            <p class="eyebrow">{{ i18n.t('dashboard.budget') }}</p>
            <p class="mt-2 text-2xl font-bold tracking-tight text-ink-900">
              {{ formatMoney(summary()?.amountCentimes) }}
              <span class="ms-2 text-sm font-medium text-ink-500">{{ summary()?.currency }}</span>
            </p>
            <p class="mt-1 text-xs text-ink-500">
              {{ i18n.t('budget.days') }}: {{ budgetDays(summary()) }} ·
              {{ i18n.t('budget.reserve') }}: {{ summary()?.reservePercent ?? 0 }}%
            </p>
          </div>
          @if (activeBudget()) {
            <span class="rounded-full bg-sand-100 px-3 py-1 text-[11px] font-semibold text-ink-700">
              {{ i18n.t('budget.status.active') }}
            </span>
          }
        </div>

        @if (summary()?.unconfirmedPurchases) {
          <p class="kitchen-note" role="status">{{ i18n.t('spend.unknown') }}</p>
        }
        @if (summary()) {
          <dl class="grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                {{ i18n.t('budget.spent') }}
              </dt>
              <dd class="mt-1 font-semibold text-ink-900" dir="ltr">
                {{ formatMoney(summary()!.spent) }}
              </dd>
            </div>
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                {{ i18n.t('budget.remaining') }}
              </dt>
              <dd class="mt-1 font-semibold text-ink-900" dir="ltr">
                {{ formatMoney(summary()!.remaining) }}
              </dd>
            </div>
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                {{ i18n.t('budget.daily') }}
              </dt>
              <dd class="mt-1 font-semibold text-ink-900" dir="ltr">
                {{ formatMoney(summary()!.dailyAllowance) }}
              </dd>
            </div>
            <div class="rounded-2xl bg-sand-50 px-4 py-3">
              <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                {{ i18n.t('budget.utilization') }}
              </dt>
              <dd class="mt-1 font-semibold text-ink-900" dir="ltr">
                {{ summary()!.utilizationPercent }}%
              </dd>
            </div>
          </dl>
        } @else {
          <p class="text-sm text-ink-500">{{ i18n.t('budget.empty') }}</p>
        }
      </section>

      <section class="card space-y-4 p-6">
        <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
          {{ i18n.t('budget.list') }}
        </h2>
        @if (budgets().length === 0) {
          <p class="text-sm text-ink-500">{{ i18n.t('budget.empty') }}</p>
        } @else {
          <ul class="divide-y divide-sand-200/70">
            @for (budget of budgets(); track budget.id) {
              <li class="py-3">
                <div class="flex flex-wrap items-center gap-3">
                  <div class="min-w-0 flex-1">
                    <p class="text-sm font-semibold text-ink-900" dir="ltr">
                      {{ formatMoney(budget.amountCentimes) }} {{ budget.currency }}
                    </p>
                    <p class="text-[11px] text-ink-500">
                      {{ i18n.t('budget.from') }}
                      <span dir="ltr">{{ budget.startsOn }} → {{ budget.endsOn }}</span> ·
                      {{ i18n.t('budget.reserve') }} {{ budget.reservePercent }}%
                    </p>
                  </div>
                  <span
                    class="rounded-full px-2.5 py-1 text-[10px] font-semibold"
                    [class.bg-sand-200]="!budget.active"
                    [class.bg-brand-50]="budget.active"
                    [class.text-brand-700]="budget.active"
                    [class.text-ink-600]="!budget.active"
                  >
                    {{ i18n.t('budget.status.' + (budget.active ? 'active' : 'paused')) }}
                  </span>
                  <div class="flex gap-1.5">
                    @if (!budget.active) {
                      <button
                        type="button"
                        class="rounded-lg border border-sand-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-ink-700 hover:border-brand-200"
                        [disabled]="busyId() === budget.id"
                        (click)="activate(budget)"
                      >
                        {{ i18n.t('budget.activate') }}
                      </button>
                    }
                    <button
                      type="button"
                      class="rounded-lg border border-sand-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-ink-700 hover:border-brand-200"
                      [disabled]="busyId() === budget.id"
                      (click)="startEdit(budget)"
                    >
                      {{ i18n.t('budget.edit') }}
                    </button>
                    <button
                      type="button"
                      class="rounded-lg border border-red-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-red-700 hover:bg-red-50"
                      [disabled]="busyId() === budget.id"
                      (click)="remove(budget)"
                    >
                      {{ i18n.t('budget.delete') }}
                    </button>
                  </div>
                </div>
                @if (editingId() === budget.id) {
                  <form
                    class="mt-3 grid gap-3 rounded-2xl bg-sand-50 p-3 sm:grid-cols-2 lg:grid-cols-5 lg:items-end"
                    (submit)="$event.preventDefault(); saveEdit(budget)"
                  >
                    <label class="block text-sm">
                      <span class="text-[12px] font-semibold text-ink-700">{{
                        i18n.t('budget.amount')
                      }}</span>
                      <input
                        type="number"
                        min="1"
                        step="0.01"
                        dir="ltr"
                        class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                        [value]="editAmount()"
                        (input)="editAmount.set($any($event.target).value)"
                      />
                    </label>
                    <label class="block text-sm">
                      <span class="text-[12px] font-semibold text-ink-700">{{
                        i18n.t('budget.start')
                      }}</span>
                      <input
                        type="date"
                        class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                        [value]="editStart()"
                        (input)="editStart.set($any($event.target).value)"
                      />
                    </label>
                    <label class="block text-sm">
                      <span class="text-[12px] font-semibold text-ink-700">{{
                        i18n.t('budget.end')
                      }}</span>
                      <input
                        type="date"
                        class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                        [value]="editEnd()"
                        (input)="editEnd.set($any($event.target).value)"
                      />
                    </label>
                    <label class="block text-sm">
                      <span class="text-[12px] font-semibold text-ink-700">{{
                        i18n.t('budget.reservePercent')
                      }}</span>
                      <input
                        type="number"
                        min="0"
                        max="30"
                        dir="ltr"
                        class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                        [value]="editReserve()"
                        (input)="editReserve.set(+$any($event.target).value)"
                      />
                    </label>
                    <div class="flex gap-2">
                      <button
                        type="submit"
                        class="rounded-xl bg-brand-600 px-3 py-2 text-xs font-semibold text-white hover:bg-brand-700"
                        [disabled]="busyId() === budget.id"
                      >
                        {{ i18n.t('common.save') }}
                      </button>
                      <button
                        type="button"
                        class="rounded-xl border border-sand-200 bg-white px-3 py-2 text-xs font-semibold text-ink-700"
                        (click)="editingId.set(null)"
                      >
                        {{ i18n.t('budget.cancel') }}
                      </button>
                    </div>
                  </form>
                }
              </li>
            }
          </ul>
        }
      </section>
    </div>
  `,
})
export class BudgetPage implements OnInit {
  private readonly budgetService = inject(BudgetService);
  private readonly householdService = inject(HouseholdService);
  readonly i18n = inject(I18nService);

  readonly budgets = signal<Budget[]>([]);
  readonly activeBudget = signal<Budget | null>(null);
  readonly summary = signal<BudgetSummary | null>(null);
  readonly loading = signal(false);
  readonly failed = signal(false);

  readonly amountMad = signal('1000');
  readonly startsOn = signal(localIsoDate(new Date()));
  readonly days = signal(7);
  readonly reservePercent = signal(8);
  readonly creating = signal(false);
  readonly createError = signal<string | null>(null);
  readonly created = signal(false);

  readonly householdId = computed(() => {
    const detail = this.householdService.detail()?.household;
    if (detail?.id) return detail.id;
    return this.householdService.households()[0]?.id ?? 0;
  });

  ngOnInit(): void {
    if (this.householdId()) {
      this.load();
      return;
    }
    // Opened directly: the household list may not be loaded yet.
    this.loading.set(true);
    this.householdService.load().subscribe({
      next: () => this.load(),
      error: () => {
        this.loading.set(false);
        this.failed.set(true);
      },
    });
  }

  load(): void {
    const householdId = this.householdId();
    if (!householdId) {
      this.failed.set(true);
      return;
    }
    this.loading.set(true);
    this.failed.set(false);
    this.budgetService.list(householdId).subscribe({
      next: (budgets) => this.budgets.set(budgets),
      error: () => this.failed.set(true),
    });
    this.budgetService.active(householdId).subscribe({
      next: (budget) => {
        this.activeBudget.set(budget);
        this.budgetService.summary(budget.id).subscribe({
          next: (summary) => {
            this.summary.set(summary);
            this.loading.set(false);
          },
          error: () => {
            this.summary.set(null);
            this.loading.set(false);
          },
        });
      },
      error: () => {
        // 404 simply means "no active budget yet".
        this.activeBudget.set(null);
        this.summary.set(null);
        this.loading.set(false);
      },
    });
  }

  create(): void {
    const amountCentimes = Math.round((Number(this.amountMad()) || 0) * 100);
    const days = Math.min(Math.max(Math.trunc(this.days()) || 1, 1), 31);
    const reserve = Math.min(Math.max(Number(this.reservePercent()) || 0, 0), 30);
    if (amountCentimes <= 0 || !this.startsOn()) {
      return;
    }
    const end = new Date(`${this.startsOn()}T00:00:00`);
    end.setDate(end.getDate() + days - 1);

    this.creating.set(true);
    this.createError.set(null);
    this.created.set(false);
    this.budgetService
      .create(this.householdId(), {
        amountCentimes,
        periodType: days === 7 ? 'WEEKLY' : 'CUSTOM',
        startsOn: this.startsOn(),
        endsOn: localIsoDate(end),
        reservePercent: reserve,
      })
      .subscribe({
        next: () => {
          this.creating.set(false);
          this.created.set(true);
          this.load();
        },
        error: (err) => {
          this.creating.set(false);
          this.createError.set(apiErrorMessage(err, this.i18n.t('common.error')));
        },
      });
  }

  readonly editingId = signal<number | null>(null);
  readonly busyId = signal<number | null>(null);
  readonly editAmount = signal('');
  readonly editStart = signal('');
  readonly editEnd = signal('');
  readonly editReserve = signal(8);

  startEdit(budget: Budget): void {
    this.editingId.set(budget.id);
    this.editAmount.set(String(budget.amountCentimes / 100));
    this.editStart.set(budget.startsOn);
    this.editEnd.set(budget.endsOn);
    this.editReserve.set(Number(budget.reservePercent));
  }

  saveEdit(budget: Budget): void {
    const amountCentimes = Math.round((Number(this.editAmount()) || 0) * 100);
    if (amountCentimes <= 0) return;
    this.mutate(
      budget,
      this.budgetService.update(budget.id, {
        amountCentimes,
        startsOn: this.editStart(),
        endsOn: this.editEnd(),
        reservePercent: this.editReserve(),
      }),
      () => this.editingId.set(null),
    );
  }

  activate(budget: Budget): void {
    this.mutate(budget, this.budgetService.activate(budget.id));
  }

  remove(budget: Budget): void {
    if (!confirm(this.i18n.t('budget.confirmDelete'))) return;
    this.mutate(budget, this.budgetService.remove(budget.id));
  }

  private mutate(budget: Budget, request: Observable<unknown>, done?: () => void): void {
    this.busyId.set(budget.id);
    this.createError.set(null);
    this.created.set(false);
    request.subscribe({
      next: () => {
        this.busyId.set(null);
        done?.();
        this.load();
      },
      error: (err) => {
        this.busyId.set(null);
        this.createError.set(apiErrorMessage(err, this.i18n.t('common.error')));
      },
    });
  }

  reload(): void {
    this.failed.set(false);
    this.load();
  }

  budgetDays(summary: BudgetSummary | null): number {
    if (!summary) {
      return 0;
    }
    const start = new Date(summary.startsOn);
    const end = new Date(summary.endsOn);
    const days = Math.round((end.getTime() - start.getTime()) / (24 * 60 * 60 * 1000)) + 1;
    return Number.isFinite(days) && days > 0 ? days : 7;
  }

  formatMoney(amountCentimes: number | undefined): string {
    if (amountCentimes == null) {
      return '—';
    }
    return (amountCentimes / 100).toLocaleString('fr-MA');
  }
}
