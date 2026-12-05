import { Component, inject } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { LocaleSwitcherComponent } from '../../shared/locale-switcher/locale-switcher.component';
import { LogoComponent } from '../../shared/logo/logo.component';

@Component({
  selector: 'app-auth-shell',
  imports: [LogoComponent, LocaleSwitcherComponent],
  template: `
    <div class="grid min-h-dvh lg:grid-cols-[0.92fr_1.08fr]">
      <aside
        class="relative isolate hidden overflow-hidden bg-brand-800 px-12 py-12 text-white lg:flex lg:flex-col"
      >
        <div
          class="pointer-events-none absolute inset-0 -z-10 bg-[radial-gradient(circle_at_20%_15%,rgba(139,194,161,0.28),transparent_42%),radial-gradient(circle_at_85%_85%,rgba(224,154,104,0.22),transparent_45%)]"
          aria-hidden="true"
        ></div>

        <div class="flex items-center gap-2.5">
          <span class="grid size-10 place-items-center rounded-2xl bg-white/10 ring-1 ring-white/20">
            <svg viewBox="0 0 24 24" class="size-5" fill="none" aria-hidden="true">
              <path
                d="M12 20c4.2 0 7-2.9 7-6.6 0-2.5-1.2-4.6-3.1-6.3C14.4 5.7 13.4 4.3 13 3c-.7 1.7-.7 3.2.2 4.6-2.3.2-4.3 1.2-5.7 3C5.8 12.5 5 14.3 5 16c0 2.3 2.9 4 7 4Z"
                stroke="currentColor"
                stroke-width="1.6"
                stroke-linejoin="round"
              />
              <path
                d="M9 16c1.4-2.6 3.4-4.5 6-5.8"
                stroke="currentColor"
                stroke-width="1.6"
                stroke-linecap="round"
              />
            </svg>
          </span>
          <span class="text-xl font-bold tracking-[-0.03em]">Kouzina</span>
        </div>

        <div class="my-auto max-w-md py-14">
          <p class="text-[11px] font-bold tracking-[0.2em] text-brand-200 uppercase">
            {{ i18n.t('landing.eyebrow') }}
          </p>
          <h2 class="mt-4 text-[2.35rem] leading-[1.08] font-bold tracking-[-0.04em] text-balance">
            {{ i18n.t('landing.title') }}
          </h2>

          <ul class="mt-10 space-y-5">
            @for (point of points; track point.titleKey) {
              <li class="flex gap-3.5">
                <span
                  class="mt-0.5 grid size-6 shrink-0 place-items-center rounded-full bg-white/10 text-brand-200 ring-1 ring-white/15"
                  aria-hidden="true"
                >
                  <svg viewBox="0 0 16 16" class="size-3" fill="none">
                    <path
                      d="m3.5 8.5 3 3 6-7"
                      stroke="currentColor"
                      stroke-width="1.8"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  </svg>
                </span>
                <div>
                  <p class="text-sm font-semibold text-white">{{ i18n.t(point.titleKey) }}</p>
                  <p class="mt-1 text-[13px] leading-relaxed text-brand-100/75">
                    {{ i18n.t(point.bodyKey) }}
                  </p>
                </div>
              </li>
            }
          </ul>
        </div>

        <div class="rounded-2xl border border-white/10 bg-white/[0.06] px-5 py-4 backdrop-blur">
          <div class="flex flex-wrap items-baseline gap-x-6 gap-y-1 text-[13px] text-brand-100/80">
            <span>{{ i18n.t('landing.budget') }} · <span class="font-bold text-white" dir="ltr">1 000 MAD</span></span>
            <span>{{ i18n.t('landing.days') }} · <span class="font-bold text-white" dir="ltr">7</span></span>
            <span>{{ i18n.t('landing.people') }} · <span class="font-bold text-white" dir="ltr">2</span></span>
          </div>
        </div>
      </aside>

      <main class="flex flex-col px-5 py-6 sm:px-8 lg:px-12">
        <div class="flex items-center justify-between gap-4 lg:justify-end">
          <div class="lg:hidden">
            <app-logo />
          </div>
          <app-locale-switcher />
        </div>

        <div class="my-auto flex w-full justify-center py-10">
          <div class="w-full max-w-[26rem]">
            <ng-content />
          </div>
        </div>

        <p class="text-center text-[11px] text-ink-500">{{ i18n.t('landing.footer') }}</p>
      </main>
    </div>
  `,
})
export class AuthShellComponent {
  readonly i18n = inject(I18nService);

  readonly points = [
    { titleKey: 'landing.f1Title', bodyKey: 'landing.f1Body' },
    { titleKey: 'landing.f2Title', bodyKey: 'landing.f2Body' },
    { titleKey: 'landing.f3Title', bodyKey: 'landing.f3Body' },
  ];
}
