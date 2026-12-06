import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { apiErrorMessage } from '../../core/api/api-error';
import { formatMoney } from '../../core/api/money';
import { HouseholdService } from '../../core/household/household.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { PlanSummary, ShoppingItem, ShoppingList } from '../../core/plan/plan.models';
import { PlanService } from '../../core/plan/plan.service';

@Component({
  selector: 'app-shopping-page',
  imports: [RouterLink],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.shopping') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('shop.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">{{ i18n.t('shop.sub') }}</p>
      </header>

      @if (error()) {
        <div role="alert" class="rounded-2xl border border-red-200 bg-red-50 px-5 py-4 text-[13px] font-medium text-red-700">
          {{ error() }}
        </div>
      }

      @if (plans().length > 0) {
        <section class="card flex flex-wrap items-center gap-3 p-4">
          <label class="text-[12px] font-semibold text-ink-700" for="shop-plan">{{ i18n.t('shop.plan') }}</label>
          <select id="shop-plan" class="min-w-0 flex-1 rounded-xl border border-sand-200 bg-white px-3 py-2 text-sm"
            [value]="planId() ?? ''" (change)="select(+$any($event.target).value)">
            @for (p of plans(); track p.id) {
              <option [value]="p.id">{{ p.name }} · {{ p.startsOn }} → {{ p.endsOn }}{{ p.status === 'ACTIVE' ? ' ★' : '' }}</option>
            }
          </select>
        </section>
      } @else if (!loading()) {
        <p class="card p-6 text-sm text-ink-500">
          {{ i18n.t('shop.noPlan') }}
          <a routerLink="/app/planner" class="font-semibold text-brand-700">{{ i18n.t('nav.planner') }}</a>
        </p>
      }

      @if (list(); as l) {
        <section class="card grid gap-3 p-6 text-sm sm:grid-cols-3">
          <div class="rounded-2xl bg-sand-50 px-4 py-3">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('shop.total') }}</p>
            <p class="mt-1 font-semibold text-ink-900" dir="ltr">{{ money(l.estimatedTotal) }}</p>
          </div>
          <div class="rounded-2xl bg-sand-50 px-4 py-3">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('shop.purchased') }}</p>
            <p class="mt-1 font-semibold text-ink-900" dir="ltr">{{ money(l.purchasedTotal) }}</p>
          </div>
          <div class="rounded-2xl bg-sand-50 px-4 py-3">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">{{ i18n.t('shop.progress') }}</p>
            <p class="mt-1 font-semibold text-ink-900">{{ done() }} / {{ l.items.length }}</p>
          </div>
          @if (l.unpricedCount > 0) {
            <p class="rounded-xl bg-amber-50 px-3 py-2 text-[12px] text-amber-800 sm:col-span-3">
              {{ i18n.t('shop.unpriced', { n: l.unpricedCount }) }}
            </p>
          }
        </section>

        @for (group of groups(); track group.category) {
          <section class="card p-4">
            <h2 class="px-2 text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
              {{ i18n.t('cat.' + group.category) }}
            </h2>
            <ul class="mt-2 divide-y divide-sand-200/70">
              @for (item of group.items; track item.id) {
                <li class="flex items-start gap-3 px-2 py-2.5">
                  <input type="checkbox" class="mt-1 size-4 accent-brand-600" [id]="'item-' + item.id"
                    [checked]="item.purchased" [disabled]="busy()" (change)="toggle(item)" />
                  <label [for]="'item-' + item.id" class="min-w-0 flex-1 cursor-pointer">
                    <span class="block text-sm font-semibold text-ink-900" [class.line-through]="item.purchased"
                      [class.text-ink-500]="item.purchased">{{ item.name }}</span>
                    <span class="block text-[11px] text-ink-500">
                      @if (item.packCount > 0) {
                        {{ item.packCount }} × {{ item.productName }}@if (item.storeName) { · {{ item.storeName }} }
                      } @else if (item.priced) {
                        {{ i18n.t('shop.coveredByPantry') }}
                      } @else {
                        {{ i18n.t('recipe.noPrice') }}
                      }
                    </span>
                    <span class="block text-[11px] text-ink-500" dir="ltr">
                      {{ i18n.t('shop.needed') }} {{ qty(item.requiredQty) }} {{ item.unit }}
                      @if (item.pantryQty > 0) { · {{ i18n.t('shop.pantry') }} {{ qty(item.pantryQty) }} }
                      @if (item.packCount > 0) { · {{ i18n.t('shop.buy') }} {{ qty(item.purchaseQty) }} }
                    </span>
                  </label>
                  <span class="text-sm font-semibold text-ink-900" dir="ltr">{{ money(item.total) }}</span>
                </li>
              }
            </ul>
          </section>
        }
      }
    </div>
  `,
})
export class ShoppingPage implements OnInit {
  private readonly planService = inject(PlanService);
  private readonly households = inject(HouseholdService);
  private readonly route = inject(ActivatedRoute);
  readonly i18n = inject(I18nService);

  readonly plans = signal<PlanSummary[]>([]);
  readonly planId = signal<number | null>(null);
  readonly list = signal<ShoppingList | null>(null);
  readonly loading = signal(false);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  private readonly householdId = computed(
    () => this.households.detail()?.household?.id ?? this.households.households()[0]?.id ?? 0,
  );

  readonly done = computed(() => this.list()?.items.filter((i) => i.purchased).length ?? 0);

  /** Server order is already grouped by category; keep it. */
  readonly groups = computed(() => {
    const out: { category: string; items: ShoppingItem[] }[] = [];
    for (const item of this.list()?.items ?? []) {
      const last = out[out.length - 1];
      if (last && last.category === item.category) last.items.push(item);
      else out.push({ category: item.category, items: [item] });
    }
    return out;
  });

  money = formatMoney;

  ngOnInit(): void {
    const start = () => this.loadPlans(Number(this.route.snapshot.queryParamMap.get('plan')) || null);
    if (this.householdId()) {
      start();
    } else {
      this.loading.set(true);
      this.households.load().subscribe({ next: start, error: () => this.fail() });
    }
  }

  select(planId: number): void {
    if (!planId) return;
    this.planId.set(planId);
    this.loading.set(true);
    this.planService.shoppingList(planId, this.i18n.locale()).subscribe({
      next: (list) => {
        this.list.set(list);
        this.loading.set(false);
      },
      error: (err) => this.fail(err),
    });
  }

  toggle(item: ShoppingItem): void {
    const list = this.list();
    if (!list) return;
    this.busy.set(true);
    this.planService.setPurchased(list.id, item.id, !item.purchased, this.i18n.locale()).subscribe({
      next: (updated) => {
        this.list.set(updated);
        this.busy.set(false);
      },
      error: (err) => {
        this.busy.set(false);
        this.fail(err);
      },
    });
  }

  qty(value: number): string {
    return Number(value).toLocaleString('fr-MA', { maximumFractionDigits: 2 });
  }

  private loadPlans(requested: number | null): void {
    const id = this.householdId();
    if (!id) {
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.planService.list(id).subscribe({
      next: (plans) => {
        this.plans.set(plans);
        this.loading.set(false);
        const chosen =
          plans.find((p) => p.id === requested) ?? plans.find((p) => p.status === 'ACTIVE') ?? plans[0];
        if (chosen) this.select(chosen.id);
      },
      error: (err) => this.fail(err),
    });
  }

  private fail(err?: unknown): void {
    this.loading.set(false);
    this.error.set(apiErrorMessage(err, this.i18n.t('common.error')));
  }
}
