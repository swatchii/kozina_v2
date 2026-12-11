import { PurchaseEntryComponent } from '../../shared/purchase-entry/purchase-entry.component';
import { PurchaseContext, SpendingService, Receipt } from '../../core/spending/spending.service';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';
import { I18nService } from '../../core/i18n/i18n.service';
import { Money } from '../../core/api/money';
import { HouseholdService } from '../../core/household/household.service';
import { Plan, PlanSummary, ShoppingItem, ShoppingList } from '../../core/plan/plan.models';
import { PlanService } from '../../core/plan/plan.service';

@Component({
  selector: 'app-shopping-page',
  imports: [FormsModule, RouterLink, PurchaseEntryComponent],
  template: `
    <div class="space-y-6">
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
            {{ i18n.t('nav.shopping') }}
          </p>
          <h1 class="mt-2 font-display text-3xl text-ink-950">{{ i18n.t('shop.title') }}</h1>
          <p class="mt-2 text-sm text-ink-600">
            @if (plan()) {
              Plan : {{ plan()!.name }} · Budget total {{ money(plan()!.budget) }} · Reste estimé
              {{ money(remainingBudget()) }}
            } @else {
              Générez ou sélectionnez un plan pour voir sa liste de courses.
            }
          </p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          @if (plans().length > 1) {
            <label class="text-sm text-ink-700">
              <span class="mr-2 font-semibold">Plan</span>
              <select
                class="rounded-full border border-sand-300 bg-white px-3 py-2 text-sm"
                [ngModel]="selectedPlanId()"
                (ngModelChange)="onSelectPlan($event)"
              >
                @for (p of plans(); track p.id) {
                  <option [ngValue]="p.id">{{ p.name }} ({{ p.startsOn }} → {{ p.endsOn }})</option>
                }
              </select>
            </label>
          }
          @if (plan()) {
            <a
              [routerLink]="['/app/planner']"
              class="rounded-full border border-sand-300 px-4 py-2.5 text-sm font-semibold text-ink-800 hover:bg-sand-100"
              >← Plan repas</a
            >
          }
        </div>
      </div>

      @if (loading()) {
        <div
          class="rounded-[24px] border border-sand-200 bg-white/90 px-5 py-8 text-sm text-ink-600"
        >
          Chargement...
        </div>
      } @else if (error()) {
        <div class="rounded-2xl border border-clay-100 bg-clay-50 px-4 py-3 text-sm text-clay-700">
          {{ error() }}
        </div>
      } @else if (!plan()) {
        <div class="rounded-[28px] border border-sand-200 bg-white/90 p-8 text-center shadow-soft">
          <p class="font-display text-2xl text-ink-950">Aucune liste de courses</p>
          <p class="mx-auto mt-3 max-w-md text-sm text-ink-600">
            Créez d'abord un plan repas (semaine ou mode étudiant) pour générer automatiquement
            votre liste de courses.
          </p>
          <a
            routerLink="/app/planner"
            class="mt-5 inline-flex rounded-full bg-moss-700 px-5 py-3 text-sm font-semibold text-white hover:bg-moss-900"
            >Créer un plan repas</a
          >
        </div>
      } @else if (!list()) {
        <div
          class="rounded-[24px] border border-sand-200 bg-white/90 px-5 py-8 text-sm text-ink-600"
        >
          Aucune liste pour ce plan.
        </div>
      } @else {
        <div class="grid gap-4 md:grid-cols-4">
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
              Budget total
            </p>
            <p class="mt-2 font-display text-2xl text-ink-950" dir="ltr">
              {{ money(plan()!.budget) }}
            </p>
          </div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
              Courses estimées
            </p>
            <p class="mt-2 font-display text-2xl text-ink-950" dir="ltr">
              {{ money(list()!.estimatedTotal) }}
            </p>
            <p class="mt-2 text-xs text-ink-600">
              Prix estimés (prix approuvés). Achat paquet ≠ quantité consommée.
            </p>
          </div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
              {{ i18n.t('spend.actual') }}
            </p>
            <p class="mt-2 font-display text-2xl text-ink-950" dir="ltr">
              {{ money(list()!.purchasedTotal) }}
            </p>
            <p class="mt-2 text-xs text-ink-600">
              {{ done() }}/{{ activeItems().length }} articles · {{ remainingItems().length }} à
              acheter
            </p>
          </div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
              Reste budget
            </p>
            <p
              class="mt-2 font-display text-2xl"
              [class.text-clay-700]="remainingBudget().amount < 0"
              [class.text-ink-950]="remainingBudget().amount >= 0"
              dir="ltr"
            >
              {{ money(remainingBudget()) }}
            </p>
            <p class="mt-2 text-xs text-ink-600">Budget - courses estimées</p>
          </div>
        </div>

        @if (list()!.unpricedCount > 0) {
          <div
            class="rounded-2xl border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-800"
          >
            {{ list()!.unpricedCount }} article(s) sans prix approuvé : total partiel.
          </div>
        }

        <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft">
          <p class="font-display text-lg text-ink-950">Ajouter un article</p>
          <div class="mt-3 grid gap-3 md:grid-cols-5">
            <input
              class="rounded-2xl border border-sand-300 bg-white px-3 py-2.5 text-sm md:col-span-2"
              placeholder="Nom (ex: sacs poubelle)"
              [(ngModel)]="customName"
            />
            <input
              class="rounded-2xl border border-sand-300 bg-white px-3 py-2.5 text-sm"
              type="number"
              min="0.1"
              step="0.1"
              placeholder="Quantité"
              [(ngModel)]="customQty"
            />
            <input
              class="rounded-2xl border border-sand-300 bg-white px-3 py-2.5 text-sm"
              placeholder="Unité (PIECE/KG...)"
              [(ngModel)]="customUnit"
            />
            <div class="flex gap-2">
              <input
                class="w-full rounded-2xl border border-sand-300 bg-white px-3 py-2.5 text-sm"
                type="number"
                min="0"
                step="0.5"
                placeholder="Prix MAD"
                [(ngModel)]="customPrice"
              />
              <button
                type="button"
                class="rounded-full bg-moss-700 px-4 py-2.5 text-sm font-semibold text-white"
                [disabled]="busy()"
                (click)="addCustom()"
              >
                Ajouter
              </button>
            </div>
          </div>
        </div>

        <div class="grid gap-5 xl:grid-cols-2">
          <section class="rounded-[28px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <div class="flex items-center justify-between gap-3">
              <p class="font-display text-xl text-ink-950">À acheter</p>
              <span class="text-sm text-ink-600">{{ remainingItems().length }}</span>
            </div>
            <div class="mt-4 grid gap-4">
              @for (group of grouped(remainingItems()); track group.category) {
                <div>
                  <p class="mb-2 text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                    {{ i18n.t('cat.' + group.category) }}
                  </p>
                  <div class="grid gap-2">
                    @for (item of group.items; track item.id) {
                      <div class="rounded-2xl border border-sand-200 bg-sand-50/70 px-4 py-3">
                        <div class="flex items-start gap-3">
                          <button
                            type="button"
                            class="btn-secondary !px-3 !py-2 !text-xs"
                            [disabled]="busy()"
                            (click)="toggle(item)"
                          >
                            {{ i18n.t('spend.record') }}
                          </button>
                          <div class="min-w-0 flex-1">
                            <div class="flex items-start justify-between gap-3">
                              <div>
                                <span class="block text-sm font-semibold text-ink-900">{{
                                  item.name
                                }}</span>
                                <span class="mt-0.5 block text-xs text-ink-600" dir="ltr">
                                  Requis {{ fmtQty(item.requiredQty) }} {{ item.unit }} · Acheter
                                  {{ fmtQty(item.purchaseQty) }} {{ item.unit }}
                                  @if (item.packCount > 0 && !item.custom) {
                                    ({{ item.packCount }} paquet(s))
                                  }
                                  @if ((item.leftoverQty ?? 0) > 0) {
                                    · reste ~{{ fmtQty(item.leftoverQty ?? 0) }} {{ item.unit }}
                                  }
                                  @if (item.storeName) {
                                    · {{ item.storeName }}
                                  }
                                </span>
                              </div>
                              <span class="shrink-0 text-sm font-semibold text-ink-900" dir="ltr">{{
                                money(item.total)
                              }}</span>
                            </div>
                            @if (item.usedByMeals?.length) {
                              <p class="mt-2 text-[11px] text-ink-500">
                                Repas : {{ mealsLabel(item) }}
                              </p>
                            }
                            <div class="mt-2 flex flex-wrap items-center gap-2">
                              <label class="text-[11px] text-ink-500"
                                >Qté achat
                                <input
                                  class="ml-1 w-24 rounded-xl border border-sand-300 bg-white px-2 py-1 text-xs"
                                  type="number"
                                  min="0.1"
                                  step="0.1"
                                  [ngModel]="item.purchaseQty"
                                  [readOnly]="!item.custom"
                                  [disabled]="busy()"
                                  (change)="editQty(item, $any($event.target).value)"
                                />
                              </label>
                              @if (item.custom) {
                                <button
                                  type="button"
                                  class="text-[11px] font-semibold text-clay-700 underline"
                                  (click)="remove(item)"
                                >
                                  Supprimer
                                </button>
                              }
                              @if (!item.priced && !item.custom) {
                                <span class="text-[11px] font-semibold text-clay-700"
                                  >sans prix approuvé</span
                                >
                              }
                            </div>
                          </div>
                        </div>
                      </div>
                    }
                  </div>
                </div>
              }
              @if (remainingItems().length === 0) {
                <p class="text-sm text-ink-600">Tout est acheté.</p>
              }
            </div>
          </section>

          <section class="rounded-[28px] border border-sand-200 bg-white/90 p-5 shadow-soft">
            <div class="flex items-center justify-between gap-3">
              <p class="font-display text-xl text-ink-950">Achetés</p>
              <span class="text-sm text-ink-600">{{ purchasedItems().length }}</span>
            </div>
            <div class="mt-4 grid gap-2">
              @for (item of purchasedItems(); track item.id) {
                <label
                  class="flex items-center gap-3 rounded-2xl border border-sand-200 bg-sand-50/40 px-4 py-3"
                >
                  <button
                    type="button"
                    class="btn-secondary !px-3 !py-2 !text-xs"
                    [disabled]="busy()"
                    (click)="toggle(item)"
                  >
                    {{ i18n.t('spend.record') }}
                  </button>
                  <span class="flex-1 text-sm font-semibold text-ink-500 line-through">{{
                    item.name
                  }}</span>
                  <span class="text-sm text-ink-500" dir="ltr">{{ money(item.total) }}</span>
                </label>
              }
              @if (purchasedItems().length === 0) {
                <p class="text-sm text-ink-600">Aucun article acheté pour l'instant.</p>
              }
            </div>
          </section>
        </div>
      }
    </div>

    @if (list(); as purchasesList) {
      <section class="card mt-6 p-5" aria-labelledby="purchases-title">
        <h2 id="purchases-title" class="section-title">{{ i18n.t('spend.receipts') }}</h2>
        @for (receipt of purchasesList.purchases; track receipt.id) {
          <div
            class="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-sand-200 pt-4"
          >
            <div>
              <p class="font-semibold">{{ receipt.description }} · {{ money(receipt.total) }}</p>
              <p class="mt-2 text-sm">
                {{ receipt.quantity }} {{ receipt.unit }} · {{ receipt.occurredOn }}
              </p>
            </div>
            <button
              type="button"
              class="back-link"
              [disabled]="busy()"
              (click)="voidPurchase(receipt)"
            >
              {{ i18n.t('spend.void') }}
            </button>
          </div>
        }
      </section>
    }
    @if (purchaseContext(); as context) {
      <app-purchase-entry
        [context]="context"
        (closed)="purchaseContext.set(null)"
        (saved)="purchaseSaved()"
      />
    }
  `,
})
export class ShoppingPage {
  readonly i18n = inject(I18nService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly planService = inject(PlanService);
  private readonly households = inject(HouseholdService);

  readonly loading = signal(true);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly list = signal<ShoppingList | null>(null);
  readonly plan = signal<Plan | null>(null);
  readonly plans = signal<PlanSummary[]>([]);
  readonly selectedPlanId = signal<number | null>(null);

  customName = '';
  customQty: number | null = 1;
  customUnit = 'PIECE';
  customPrice: number | null = null;

  readonly activeItems = computed(() => (this.list()?.items ?? []).filter((i) => !i.removed));
  readonly remainingItems = computed(() => this.activeItems().filter((i) => !i.purchased));
  readonly purchasedItems = computed(() => this.activeItems().filter((i) => i.purchased));
  readonly done = computed(() => this.purchasedItems().length);
  readonly remainingBudget = computed(() => {
    const p = this.plan();
    const l = this.list();
    if (!p || !l) return { amount: 0, currency: 'MAD' } as Money;
    return {
      amount: p.budget.amount - l.estimatedTotal.amount,
      currency: p.budget.currency || 'MAD',
    };
  });

  constructor() {
    const planId = Number(
      this.route.snapshot.queryParamMap.get('planId') ||
        this.route.snapshot.queryParamMap.get('plan'),
    );
    if (planId) {
      this.selectedPlanId.set(planId);
      this.loadForPlan(planId, true);
      return;
    }
    this.households
      .load()
      .pipe(
        switchMap((hhs) => {
          const household = hhs[0];
          if (!household) return of([] as PlanSummary[]);
          return this.planService.list(household.id);
        }),
        catchError((err) => {
          this.error.set(err?.error?.message ?? err?.message ?? 'Erreur');
          return of([] as PlanSummary[]);
        }),
      )
      .subscribe((plans) => {
        this.plans.set(plans ?? []);
        const picked = this.pickPlan(plans ?? []);
        if (!picked) {
          this.loading.set(false);
          return;
        }
        this.selectedPlanId.set(picked.id);
        void this.router.navigate([], {
          relativeTo: this.route,
          queryParams: { planId: picked.id },
          queryParamsHandling: 'merge',
          replaceUrl: true,
        });
        this.loadForPlan(picked.id, false);
      });
  }

  onSelectPlan(value: unknown): void {
    const planId = Number(value);
    if (!planId || planId === this.selectedPlanId()) return;
    this.selectedPlanId.set(planId);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { planId },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    this.loadForPlan(planId, false);
  }

  private pickPlan(plans: PlanSummary[]): PlanSummary | null {
    if (!plans.length) return null;
    const today = new Date().toISOString().slice(0, 10);
    const current = plans.find((p) => p.startsOn <= today && p.endsOn >= today);
    if (current) return current;
    return [...plans].sort((a, b) =>
      a.startsOn < b.startsOn ? 1 : a.startsOn > b.startsOn ? -1 : b.id - a.id,
    )[0];
  }

  private loadForPlan(planId: number, loadPlansToo: boolean): void {
    this.loading.set(true);
    this.error.set('');
    const plan$ = this.planService.get(planId);
    const list$ = this.planService.shoppingList(planId, this.i18n.locale());
    const plans$ = loadPlansToo
      ? this.households.load().pipe(
          switchMap((hhs) => (hhs[0] ? this.planService.list(hhs[0].id) : of([] as PlanSummary[]))),
          catchError(() => of([] as PlanSummary[])),
        )
      : of(this.plans());
    forkJoin({ plan: plan$, list: list$, plans: plans$ }).subscribe({
      next: ({ plan, list, plans }) => {
        this.plan.set(plan);
        this.list.set(list);
        this.plans.set(plans ?? []);
        this.selectedPlanId.set(plan.id);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message ?? err?.message ?? 'Erreur');
        this.loading.set(false);
      },
    });
  }

  grouped(items: ShoppingItem[]): { category: string; items: ShoppingItem[] }[] {
    const out: { category: string; items: ShoppingItem[] }[] = [];
    for (const item of items) {
      const last = out[out.length - 1];
      if (last && last.category === item.category) last.items.push(item);
      else out.push({ category: item.category, items: [item] });
    }
    return out;
  }

  money(m: Money | { amount: number; currency: string }): string {
    return new Intl.NumberFormat(this.i18n.locale(), {
      style: 'currency',
      currency: m.currency || 'MAD',
      maximumFractionDigits: 2,
    }).format((m.amount || 0) / 100);
  }

  fmtQty(n: number): string {
    return Number(n).toLocaleString(this.i18n.locale(), { maximumFractionDigits: 2 });
  }

  mealsLabel(item: ShoppingItem): string {
    return (item.usedByMeals || [])
      .map((m) => m.recipeName)
      .filter((v, i, a) => a.indexOf(v) === i)
      .join(', ');
  }

  readonly purchaseContext = signal<PurchaseContext | null>(null);
  private readonly spending = inject(SpendingService);
  toggle(item: ShoppingItem): void {
    const list = this.list();
    if (!list) return;
    this.purchaseContext.set({
      kind: 'SHOPPING',
      listId: list.id,
      itemId: item.id,
      label: item.name,
      quantity: item.outstandingQty > 0 ? item.outstandingQty : item.purchaseQty || 1,
      unit: item.unit,
      estimatedCentimes: item.total.amount,
    });
  }
  purchaseSaved() {
    this.purchaseContext.set(null);
    if (this.selectedPlanId()) this.loadForPlan(this.selectedPlanId()!, false);
  }
  voidPurchase(receipt: Receipt) {
    this.busy.set(true);
    this.spending.void(receipt.id).subscribe({
      next: () => {
        this.busy.set(false);
        this.purchaseSaved();
      },
      error: () => {
        this.busy.set(false);
        this.error.set(this.i18n.t('spend.error'));
      },
    });
  }

  editQty(item: ShoppingItem, value: string): void {
    const list = this.list();
    const qty = Number(value);
    if (!list || !Number.isFinite(qty) || qty <= 0) return;
    this.busy.set(true);
    this.planService
      .updateShoppingItem(list.id, item.id, { purchaseQty: qty }, this.i18n.locale())
      .subscribe({
        next: (next) => {
          this.list.set(next);
          this.busy.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message ?? err?.message ?? 'Erreur');
          this.busy.set(false);
        },
      });
  }

  remove(item: ShoppingItem): void {
    const list = this.list();
    if (!list) return;
    this.busy.set(true);
    const req = item.custom
      ? this.planService.deleteShoppingItem(list.id, item.id, this.i18n.locale())
      : this.planService.updateShoppingItem(
          list.id,
          item.id,
          { removed: true },
          this.i18n.locale(),
        );
    req.subscribe({
      next: (next) => {
        this.list.set(next);
        this.busy.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message ?? err?.message ?? 'Erreur');
        this.busy.set(false);
      },
    });
  }

  addCustom(): void {
    const list = this.list();
    const name = this.customName.trim();
    if (!list || !name) return;
    this.busy.set(true);
    const price =
      this.customPrice != null && Number.isFinite(this.customPrice)
        ? Math.round(this.customPrice * 100)
        : undefined;
    this.planService
      .addShoppingItem(
        list.id,
        {
          name,
          quantity: this.customQty ?? 1,
          unit: this.customUnit || 'PIECE',
          estimatedPriceCentimes: price,
        },
        this.i18n.locale(),
      )
      .subscribe({
        next: (next) => {
          this.list.set(next);
          this.customName = '';
          this.customQty = 1;
          this.customPrice = null;
          this.busy.set(false);
        },
        error: (err) => {
          this.error.set(err?.error?.message ?? err?.message ?? 'Erreur');
          this.busy.set(false);
        },
      });
  }
}
