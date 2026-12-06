import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { BudgetSummary } from '../../core/budget/budget.models';
import { BudgetService } from '../../core/budget/budget.service';
import { HouseholdMember } from '../../core/household/household.models';
import { HouseholdService } from '../../core/household/household.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { Preferences, UserService } from '../../core/user/user.service';

@Component({
  selector: 'app-dashboard-page',
  imports: [RouterLink],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.dashboard') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('dashboard.hello', { name: auth.user()?.displayName ?? '' }) }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('dashboard.sub') }}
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

      @if (loading()) {
        <div class="grid gap-5 lg:grid-cols-3">
          <div class="card space-y-4 p-6 lg:col-span-2">
            <div class="h-5 w-32 animate-pulse rounded-full bg-sand-200"></div>
            <div class="h-4 w-48 animate-pulse rounded-full bg-sand-100"></div>
            <div class="space-y-3 pt-4">
              @for (row of [1, 2]; track row) {
                <div class="flex items-center gap-3">
                  <div class="size-10 animate-pulse rounded-full bg-sand-200"></div>
                  <div class="h-4 w-40 animate-pulse rounded-full bg-sand-100"></div>
                </div>
              }
            </div>
          </div>
          <div class="space-y-5">
            <div class="card h-48 animate-pulse p-6"></div>
            <div class="card h-40 animate-pulse p-6"></div>
          </div>
        </div>
      } @else {
        <div class="grid gap-5 lg:grid-cols-3">
          <section class="rise rise-delay-1 card p-6 lg:col-span-2">
            <div class="flex items-start gap-3">
              <span
                class="grid size-11 shrink-0 place-items-center rounded-2xl bg-brand-50 text-brand-600 ring-1 ring-brand-100"
                aria-hidden="true"
              >
                <svg viewBox="0 0 24 24" class="size-5" fill="none">
                  <path
                    d="M4 10.5 12 3l8 7.5"
                    stroke="currentColor"
                    stroke-width="1.6"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                  <path
                    d="M6 9.5V21h12V9.5M10 21v-5h4v5"
                    stroke="currentColor"
                    stroke-width="1.6"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </span>
              <div class="min-w-0 flex-1">
                <p class="eyebrow">{{ i18n.t('dashboard.household') }}</p>
                <h2 class="mt-1 truncate text-xl font-semibold tracking-tight text-ink-900">
                  {{ household()?.name ?? '—' }}
                </h2>
                <p class="mt-1 text-xs text-ink-500">
                  {{ household()?.countryCode }} · {{ household()?.currency }} ·
                  {{ i18n.t('dashboard.householdSub') }}
                </p>
              </div>
              <span
                class="shrink-0 rounded-full bg-sand-100 px-3 py-1 text-[11px] font-semibold text-ink-700"
              >
                {{ members().length }} {{ i18n.t('dashboard.members') }}
              </span>
            </div>

            <div class="mt-6 border-t border-sand-200/70 pt-5">
              <h3 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
                {{ i18n.t('dashboard.membersTitle') }}
              </h3>
              <ul class="mt-4 space-y-2.5">
                @for (member of members(); track member.id) {
                  <li
                    class="flex items-center gap-3 rounded-2xl border border-sand-200/60 bg-sand-50/50 px-3.5 py-3"
                  >
                    <span
                      class="grid size-9 shrink-0 place-items-center rounded-full bg-white text-xs font-bold text-brand-700 ring-1 ring-sand-200"
                      aria-hidden="true"
                    >
                      {{ initials(member.displayName) }}
                    </span>
                    <div class="min-w-0 flex-1">
                      <p class="flex flex-wrap items-center gap-2 text-sm font-medium text-ink-900">
                        <span class="truncate">{{ member.displayName }}</span>
                        @if (isOwner(member)) {
                          <span
                            class="rounded-full bg-brand-600/10 px-2 py-0.5 text-[9.5px] font-bold tracking-wide text-brand-700 uppercase"
                          >
                            {{ i18n.t('dashboard.owner') }}
                          </span>
                        }
                      </p>
                      <p class="mt-0.5 text-[11px] text-ink-500">
                        {{ i18n.t('dashboard.age.' + member.ageGroup) }}
                      </p>
                    </div>
                  </li>
                } @empty {
                  <li class="rounded-2xl bg-sand-50 px-4 py-3 text-xs text-ink-500">
                    {{ i18n.t('common.error') }}
                  </li>
                }
              </ul>
              <p class="mt-4 text-[11px] text-ink-500">{{ i18n.t('dashboard.addMemberSoon') }}</p>
            </div>
          </section>

          <div class="space-y-5">
            <section class="rise rise-delay-2 card p-6">
              <div class="flex items-start justify-between gap-3">
                <div>
                  <p class="eyebrow">{{ i18n.t('dashboard.preferences') }}</p>
                  <p class="mt-1 text-xs text-ink-500">{{ i18n.t('dashboard.preferencesSub') }}</p>
                </div>
                <a
                  routerLink="/app/settings"
                  class="grid size-8 shrink-0 place-items-center rounded-full border border-sand-200 text-ink-500 transition hover:border-brand-200 hover:text-brand-700"
                  [attr.aria-label]="i18n.t('nav.settings')"
                >
                  <svg viewBox="0 0 20 20" class="size-3.5 rtl:-scale-x-100" fill="none" aria-hidden="true">
                    <path
                      d="M4 10h11m-4-4 4 4-4 4"
                      stroke="currentColor"
                      stroke-width="1.7"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  </svg>
                </a>
              </div>

              <dl class="mt-5 space-y-3 text-sm">
                <div class="flex items-baseline justify-between gap-4">
                  <dt class="text-ink-500">{{ i18n.t('settings.mealsPerDay') }}</dt>
                  <dd class="font-semibold text-ink-900" dir="ltr">{{ preferences()?.mealsPerDay ?? '—' }}</dd>
                </div>
                <div class="flex items-baseline justify-between gap-4">
                  <dt class="text-ink-500">{{ i18n.t('settings.maxCook') }}</dt>
                  <dd class="font-semibold text-ink-900" dir="ltr">
                    {{ preferences()?.maxCookMinutes ?? '—' }} min
                  </dd>
                </div>
              </dl>

              @if (preferences()?.dietaryPreferences?.length) {
                <div class="mt-5 flex flex-wrap gap-1.5 border-t border-sand-200/70 pt-4">
                  @for (tag of preferences()?.dietaryPreferences ?? []; track tag) {
                    <span
                      class="rounded-full bg-brand-50 px-2.5 py-1 text-[10px] font-semibold text-brand-700 ring-1 ring-brand-100 ring-inset"
                    >
                      {{ i18n.t('settings.diet.' + tag) }}
                    </span>
                  }
                </div>
              }
            </section>

            <section
              class="rise rise-delay-3 relative isolate overflow-hidden rounded-3xl bg-brand-800 p-6 text-white shadow-[0_20px_50px_-30px_rgba(31,42,36,0.6)]"
            >
              <div
                class="pointer-events-none absolute -top-16 end-[-4rem] -z-10 size-48 rounded-full bg-brand-400/25 blur-2xl"
                aria-hidden="true"
              ></div>
              <p class="text-[11px] font-bold tracking-[0.18em] text-brand-200 uppercase">
                {{ i18n.t('dashboard.budget') }}
              </p>
              @if (budget(); as b) {
                <h2 class="mt-2 text-2xl font-bold tracking-tight" dir="ltr">
                  {{ mad(b.amountCentimes) }} <span class="text-sm font-medium text-brand-100/75">{{ b.currency }}</span>
                </h2>
                <p class="mt-2 text-[13px] leading-relaxed text-brand-100/75">
                  {{ i18n.t('dashboard.budgetPeriod', { from: b.startsOn, to: b.endsOn }) }}
                  · {{ i18n.t('budget.remaining') }} <span dir="ltr">{{ mad(b.remaining) }} {{ b.currency }}</span>
                </p>
              } @else {
                <h2 class="mt-2 text-lg font-semibold tracking-tight">
                  {{ i18n.t('dashboard.budgetEmpty') }}
                </h2>
                <p class="mt-2 text-[13px] leading-relaxed text-brand-100/75">
                  {{ i18n.t('dashboard.next') }}
                </p>
              }
              <a
                [routerLink]="budget() ? '/app/planner' : '/app/budget'"
                class="mt-5 inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-[12px] font-semibold text-white ring-1 ring-white/20 transition hover:bg-white/15"
              >
                {{ i18n.t(budget() ? 'dashboard.toPlanner' : 'dashboard.toBudget') }}
                <svg viewBox="0 0 20 20" class="size-3.5 rtl:-scale-x-100" fill="none" aria-hidden="true">
                  <path
                    d="M4 10h11m-4-4 4 4-4 4"
                    stroke="currentColor"
                    stroke-width="1.7"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </a>
            </section>
          </div>
        </div>
      }
    </div>
  `,
})
export class DashboardPage implements OnInit {
  private readonly householdService = inject(HouseholdService);
  private readonly userService = inject(UserService);
  readonly auth = inject(AuthService);
  readonly i18n = inject(I18nService);

  readonly loading = signal(true);
  readonly failed = signal(false);
  readonly preferences = signal<Preferences | null>(null);
  readonly budget = signal<BudgetSummary | null>(null);
  private readonly budgetService = inject(BudgetService);

  readonly household = computed(
    () => this.householdService.detail()?.household ?? this.householdService.households()[0] ?? null,
  );
  readonly members = computed(() => this.householdService.detail()?.members ?? []);

  ngOnInit(): void {
    this.reload();
  }

  reload(): void {
    this.loading.set(true);
    this.failed.set(false);

    this.householdService.load().subscribe({
      next: () => {
        this.loading.set(false);
        this.loadBudget();
      },
      error: () => {
        this.loading.set(false);
        this.failed.set(true);
      },
    });

    this.userService.preferences().subscribe({
      next: (preferences) => this.preferences.set(preferences),
      error: () => this.preferences.set(null),
    });
  }

  /** Active budget with its summary; a 404 just means there is none yet. */
  private loadBudget(): void {
    const id = this.household()?.id;
    if (!id) return;
    this.budgetService.active(id).subscribe({
      next: (budget) =>
        this.budgetService.summary(budget.id).subscribe({
          next: (summary) => this.budget.set(summary),
          error: () => this.budget.set(null),
        }),
      error: () => this.budget.set(null),
    });
  }

  mad(centimes: number): string {
    return (centimes / 100).toLocaleString('fr-MA', { maximumFractionDigits: 2 });
  }

  isOwner(member: HouseholdMember): boolean {
    return member.userId !== null && member.userId === this.household()?.ownerId;
  }

  initials(name: string): string {
    return name
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
  }
}
