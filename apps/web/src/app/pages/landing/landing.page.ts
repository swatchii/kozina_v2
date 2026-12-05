import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { LocaleSwitcherComponent } from '../../shared/locale-switcher/locale-switcher.component';
import { LogoComponent } from '../../shared/logo/logo.component';

type PriceSource = 'verified' | 'community' | 'estimated';

interface SampleMeal {
  key: string;
  source: PriceSource;
}

@Component({
  selector: 'app-landing-page',
  imports: [RouterLink, LogoComponent, LocaleSwitcherComponent],
  template: `
    <div class="relative isolate min-h-dvh overflow-hidden">
      <div
        class="pointer-events-none absolute -top-40 end-[-12rem] -z-10 size-[34rem] rounded-full bg-brand-200/45 blur-3xl"
        aria-hidden="true"
      ></div>
      <div
        class="pointer-events-none absolute top-[28rem] start-[-14rem] -z-10 size-[30rem] rounded-full bg-clay-400/15 blur-3xl"
        aria-hidden="true"
      ></div>

      <header class="mx-auto flex w-full max-w-6xl items-center gap-4 px-5 py-6 sm:px-8">
        <app-logo />
        <div class="ms-auto flex items-center gap-2 sm:gap-3">
          <app-locale-switcher />
          <a
            routerLink="/auth/login"
            class="hidden rounded-2xl px-4 py-2 text-sm font-semibold text-ink-700 transition hover:bg-white/70 hover:text-brand-700 sm:inline-flex"
          >
            {{ i18n.t('landing.login') }}
          </a>
          <a
            routerLink="/auth/register"
            class="btn-primary !px-4 !py-2.5 text-[13px] sm:!px-5"
          >
            {{ i18n.t('landing.cta') }}
          </a>
        </div>
      </header>

      <main>
        <section
          class="mx-auto grid w-full max-w-6xl items-center gap-14 px-5 pt-8 pb-16 sm:px-8 lg:grid-cols-[1.04fr_0.96fr] lg:gap-16 lg:pt-16 lg:pb-24"
        >
          <div class="rise max-w-xl">
            <p
              class="inline-flex items-center gap-2 rounded-full border border-brand-200/70 bg-white/70 px-3.5 py-1.5 text-[11px] font-bold tracking-[0.16em] text-brand-700 uppercase backdrop-blur"
            >
              <span class="size-1.5 rounded-full bg-brand-500" aria-hidden="true"></span>
              {{ i18n.t('landing.eyebrow') }}
            </p>

            <h1
              class="mt-6 text-[2.6rem] leading-[1.04] font-bold tracking-[-0.045em] text-ink-900 text-balance sm:text-6xl"
            >
              {{ i18n.t('landing.title') }}
            </h1>

            <p class="mt-6 max-w-lg text-[17px] leading-relaxed text-ink-700/90">
              {{ i18n.t('landing.sub') }}
            </p>

            <div class="mt-8 flex flex-col gap-3 sm:flex-row sm:items-center">
              <a routerLink="/auth/register" class="btn-primary group !px-6 !py-3.5 text-[15px]">
                {{ i18n.t('landing.cta') }}
                <svg
                  viewBox="0 0 20 20"
                  class="size-4 transition group-hover:translate-x-0.5 rtl:-scale-x-100"
                  fill="none"
                  aria-hidden="true"
                >
                  <path
                    d="M4 10h11m-4.5-4.5L15 10l-4.5 4.5"
                    stroke="currentColor"
                    stroke-width="1.7"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </a>
              <a routerLink="/auth/login" class="btn-secondary !px-6 !py-3.5 text-[15px] sm:hidden">
                {{ i18n.t('landing.login') }}
              </a>
            </div>

            <dl class="mt-10 grid max-w-md grid-cols-3 gap-3">
              @for (stat of stats; track stat.labelKey) {
                <div class="rounded-2xl border border-sand-200/70 bg-white/55 px-3.5 py-3 backdrop-blur">
                  <dt class="text-[10px] font-bold tracking-[0.14em] text-ink-500 uppercase">
                    {{ i18n.t(stat.labelKey) }}
                  </dt>
                  <dd class="mt-1 text-sm font-semibold text-ink-900" dir="ltr">{{ stat.value }}</dd>
                </div>
              }
            </dl>
          </div>

          <div class="rise rise-delay-1 relative mx-auto w-full max-w-md lg:max-w-none">
            <div
              class="absolute -inset-3 -z-10 rounded-[2.4rem] bg-gradient-to-br from-brand-200/60 via-sand-200/40 to-clay-400/20 blur-xl"
              aria-hidden="true"
            ></div>

            <article class="card overflow-hidden">
              <div class="border-b border-sand-200/80 bg-white/80 px-6 py-5">
                <div class="flex items-start justify-between gap-4">
                  <div>
                    <p class="eyebrow">{{ i18n.t('landing.previewLabel') }}</p>
                    <h2 class="mt-1 text-lg font-semibold tracking-tight text-ink-900">
                      {{ i18n.t('landing.samplePlan') }}
                    </h2>
                  </div>
                  <span
                    class="inline-flex items-center gap-1.5 rounded-full bg-brand-600/10 px-2.5 py-1 text-[10px] font-bold tracking-wide text-brand-700 uppercase"
                  >
                    <span class="size-1.5 rounded-full bg-brand-500" aria-hidden="true"></span>
                    MAD
                  </span>
                </div>

                <div class="mt-5 grid grid-cols-3 gap-2 text-center">
                  <div class="rounded-2xl bg-sand-100/80 px-2 py-2.5">
                    <p class="text-[10px] font-semibold tracking-wide text-ink-500 uppercase">
                      {{ i18n.t('landing.budget') }}
                    </p>
                    <p class="mt-0.5 text-sm font-bold text-ink-900" dir="ltr">1 000 MAD</p>
                  </div>
                  <div class="rounded-2xl bg-sand-100/80 px-2 py-2.5">
                    <p class="text-[10px] font-semibold tracking-wide text-ink-500 uppercase">
                      {{ i18n.t('landing.days') }}
                    </p>
                    <p class="mt-0.5 text-sm font-bold text-ink-900" dir="ltr">7</p>
                  </div>
                  <div class="rounded-2xl bg-sand-100/80 px-2 py-2.5">
                    <p class="text-[10px] font-semibold tracking-wide text-ink-500 uppercase">
                      {{ i18n.t('landing.people') }}
                    </p>
                    <p class="mt-0.5 text-sm font-bold text-ink-900" dir="ltr">2</p>
                  </div>
                </div>
              </div>

              <ul class="divide-y divide-sand-200/70">
                @for (meal of meals; track meal.key) {
                  <li class="flex items-center gap-3 px-6 py-3.5">
                    <span
                      class="grid size-9 shrink-0 place-items-center rounded-xl bg-brand-50 text-brand-600"
                      aria-hidden="true"
                    >
                      <svg viewBox="0 0 24 24" class="size-4.5" fill="none">
                        <path
                          d="M4 11h16M6 11a6 6 0 0 0 12 0M12 5v2M8 4l1 3m7-3-1 3"
                          stroke="currentColor"
                          stroke-width="1.5"
                          stroke-linecap="round"
                          stroke-linejoin="round"
                        />
                      </svg>
                    </span>
                    <span class="min-w-0 flex-1 truncate text-sm font-medium text-ink-900">
                      {{ i18n.t(meal.key) }}
                    </span>
                    <span
                      class="shrink-0 rounded-full px-2 py-0.5 text-[9.5px] font-bold tracking-wide uppercase ring-1 ring-inset"
                      [class]="badgeClass(meal.source)"
                    >
                      {{ i18n.t('landing.source' + sourceSuffix(meal.source)) }}
                    </span>
                  </li>
                }
              </ul>

              <div class="bg-sand-50/90 px-6 py-5">
                <div class="flex items-baseline justify-between gap-3">
                  <span class="text-xs font-semibold text-ink-500">{{ i18n.t('landing.estimated') }}</span>
                  <span class="text-base font-bold text-ink-900" dir="ltr">842 MAD</span>
                </div>
                <div class="mt-2 h-2 overflow-hidden rounded-full bg-sand-200">
                  <div class="h-full w-[84%] rounded-full bg-gradient-to-r from-brand-500 to-brand-400"></div>
                </div>
                <div class="mt-3 flex items-center justify-between text-[11px] text-ink-500">
                  <span>{{ i18n.t('landing.reserve') }} · <span dir="ltr">84 MAD</span></span>
                  <span class="font-semibold text-brand-700"
                    >{{ i18n.t('landing.remaining') }} · <span dir="ltr">74 MAD</span></span
                  >
                </div>
                <p class="mt-4 border-t border-sand-200/80 pt-3 text-[10.5px] leading-relaxed text-ink-500">
                  {{ i18n.t('landing.illustrative') }}
                </p>
              </div>
            </article>
          </div>
        </section>

        <section class="mx-auto w-full max-w-6xl px-5 pb-16 sm:px-8 lg:pb-24">
          <div class="grid gap-4 md:grid-cols-3">
            @for (feature of features; track feature.titleKey; let index = $index) {
              <article
                class="rise card p-6"
                [class.rise-delay-1]="index === 0"
                [class.rise-delay-2]="index === 1"
                [class.rise-delay-3]="index === 2"
              >
                <span
                  class="grid size-11 place-items-center rounded-2xl bg-brand-50 text-brand-600 ring-1 ring-brand-100"
                  aria-hidden="true"
                >
                  @switch (feature.icon) {
                    @case ('price') {
                      <svg viewBox="0 0 24 24" class="size-5" fill="none">
                        <path
                          d="M12 3v18M8.5 6.5h5.2a2.8 2.8 0 0 1 0 5.6H9.8a2.9 2.9 0 0 0 0 5.8h5.7"
                          stroke="currentColor"
                          stroke-width="1.6"
                          stroke-linecap="round"
                        />
                      </svg>
                    }
                    @case ('lock') {
                      <svg viewBox="0 0 24 24" class="size-5" fill="none">
                        <rect
                          x="5"
                          y="10"
                          width="14"
                          height="10"
                          rx="2.5"
                          stroke="currentColor"
                          stroke-width="1.6"
                        />
                        <path
                          d="M8.5 10V7.8a3.5 3.5 0 0 1 7 0V10"
                          stroke="currentColor"
                          stroke-width="1.6"
                          stroke-linecap="round"
                        />
                      </svg>
                    }
                    @default {
                      <svg viewBox="0 0 24 24" class="size-5" fill="none">
                        <path
                          d="M12 20c4.2 0 7-2.9 7-6.6 0-2.5-1.2-4.6-3.1-6.3C14.4 5.7 13.4 4.3 13 3c-.7 1.7-.7 3.2.2 4.6-2.3.2-4.3 1.2-5.7 3C5.8 12.5 5 14.3 5 16c0 2.3 2.9 4 7 4Z"
                          stroke="currentColor"
                          stroke-width="1.5"
                          stroke-linejoin="round"
                        />
                        <path
                          d="M9 16c1.4-2.6 3.4-4.5 6-5.8"
                          stroke="currentColor"
                          stroke-width="1.5"
                          stroke-linecap="round"
                        />
                      </svg>
                    }
                  }
                </span>
                <h3 class="mt-4 text-[15px] font-semibold tracking-tight text-ink-900">
                  {{ i18n.t(feature.titleKey) }}
                </h3>
                <p class="mt-2 text-sm leading-relaxed text-ink-700/80">
                  {{ i18n.t(feature.bodyKey) }}
                </p>
              </article>
            }
          </div>
        </section>
      </main>

      <footer class="border-t border-sand-200/70 bg-white/40">
        <div
          class="mx-auto flex w-full max-w-6xl flex-col items-center justify-between gap-3 px-5 py-6 text-xs text-ink-500 sm:flex-row sm:px-8"
        >
          <app-logo />
          <p class="text-center">{{ i18n.t('landing.footer') }}</p>
        </div>
      </footer>
    </div>
  `,
})
export class LandingPage {
  readonly i18n = inject(I18nService);

  readonly stats = [
    { labelKey: 'landing.budget', value: '100% MAD' },
    { labelKey: 'landing.days', value: '7 / 7' },
    { labelKey: 'landing.people', value: '2' },
  ];

  readonly meals: SampleMeal[] = [
    { key: 'landing.mealTajine', source: 'verified' },
    { key: 'landing.mealHarira', source: 'community' },
    { key: 'landing.mealCouscous', source: 'verified' },
    { key: 'landing.mealMsemen', source: 'estimated' },
  ];

  readonly features = [
    { icon: 'price', titleKey: 'landing.f1Title', bodyKey: 'landing.f1Body' },
    { icon: 'lock', titleKey: 'landing.f2Title', bodyKey: 'landing.f2Body' },
    { icon: 'leaf', titleKey: 'landing.f3Title', bodyKey: 'landing.f3Body' },
  ] as const;

  sourceSuffix(source: PriceSource): string {
    return source === 'verified' ? 'Verified' : source === 'community' ? 'Community' : 'Estimated';
  }

  badgeClass(source: PriceSource): string {
    switch (source) {
      case 'verified':
        return 'bg-brand-50 text-brand-700 ring-brand-200';
      case 'community':
        return 'bg-amber-50 text-amber-700 ring-amber-200';
      default:
        return 'bg-sand-100 text-ink-500 ring-sand-200';
    }
  }
}
