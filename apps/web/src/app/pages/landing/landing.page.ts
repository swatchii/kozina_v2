import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { LocaleSwitcherComponent } from '../../shared/locale-switcher/locale-switcher.component';
import { LogoComponent } from '../../shared/logo/logo.component';
import { KitchenIllustrationComponent } from '../../shared/kitchen-illustration/kitchen-illustration.component';

@Component({
  selector: 'app-landing-page',
  imports: [RouterLink, LogoComponent, LocaleSwitcherComponent, KitchenIllustrationComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <a href="#landing-main" class="skip-link">{{ i18n.t('common.skip') }}</a>
    <div class="landing-wrap">
      <header class="mx-auto flex max-w-7xl flex-wrap items-center gap-3 px-5 py-6 sm:px-8">
        <app-logo />
        <div class="ms-auto flex items-center gap-3">
          <app-locale-switcher /><a
            routerLink="/auth/login"
            class="text-sm font-semibold text-brand-800"
            >{{ i18n.t('landing.login') }}</a
          >
        </div>
      </header>
      <main id="landing-main">
        <section
          class="mx-auto grid max-w-7xl items-center gap-5 px-5 pt-8 pb-12 sm:px-8 lg:grid-cols-2 lg:py-16"
        >
          <div class="rise">
            <p class="eyebrow">Maroc · MAD · FR / AR / EN</p>
            <h1 class="hero-title mt-5">{{ i18n.t('landing.newTitle') }}</h1>
            <p class="mt-6 max-w-xl text-lg leading-relaxed text-ink-700">
              {{ i18n.t('landing.newBody') }}
            </p>
            <div class="mt-8 flex flex-wrap gap-3">
              <a routerLink="/auth/register" class="btn-primary"
                >{{ i18n.t('home.plan') }} <span aria-hidden="true">↗</span></a
              >
              <a href="#community" class="btn-secondary">{{ i18n.t('nav.challenges') }}</a>
            </div>
            <p class="mt-6 max-w-md text-sm leading-relaxed text-ink-700">
              {{ i18n.t('landing.f1Body') }}
            </p>
          </div>
          <div class="relative mx-auto w-full max-w-lg">
            <app-kitchen-illustration />
            <div class="illustration-note">
              <span aria-hidden="true">✦</span> {{ i18n.t('landing.mealCouscous') }}
            </div>
          </div>
        </section>
        <section class="border-y border-sand-200 bg-white/60">
          <div class="mx-auto max-w-7xl px-5 py-10 sm:px-8">
            <h2 class="section-title">{{ i18n.t('landing.how') }}</h2>
            <ol class="mt-6 grid gap-6 md:grid-cols-3">
              @for (step of steps; track step.key; let index = $index) {
                <li class="flex items-center gap-4">
                  <span class="step-number">0{{ index + 1 }}</span>
                  <p class="font-medium">{{ i18n.t(step.key) }}</p>
                </li>
              }
            </ol>
          </div>
        </section>
        <section
          id="community"
          class="mx-auto grid max-w-7xl gap-8 px-5 py-16 sm:px-8 lg:grid-cols-[.9fr_1.1fr]"
        >
          <div>
            <p class="eyebrow">{{ i18n.t('community.eyebrow') }}</p>
            <h2 class="mt-4 font-serif text-4xl leading-tight tracking-tight">
              {{ i18n.t('landing.community') }}
            </h2>
            <p class="mt-5 leading-relaxed text-ink-700">{{ i18n.t('landing.communityBody') }}</p>
            <a routerLink="/auth/register" class="btn-primary mt-7"
              >{{ i18n.t('home.communityCta') }} ↗</a
            >
          </div>
          <div class="community-preview" aria-hidden="true">
            <span class="community-preview-mark">✦</span>
            <p class="text-sm uppercase tracking-[.2em]">{{ i18n.t('community.target') }}</p>
            <p class="mt-4 font-serif text-4xl">{{ i18n.t('landing.mealHarira') }}</p>
            <div class="mt-7 grid grid-cols-2 gap-4 border-t border-white/20 pt-5 text-sm">
              <p>
                {{ i18n.t('community.rating') }}<br /><span class="mt-2 block text-2xl"
                  >☆ ☆ ☆ ☆ ☆</span
                >
              </p>
              <p>
                {{ i18n.t('community.communityCost') }}<br /><span class="mt-2 block text-2xl"
                  >— MAD</span
                >
              </p>
            </div>
          </div>
        </section>
        <section class="mx-auto grid max-w-7xl gap-6 px-5 pb-16 sm:px-8 md:grid-cols-2">
          <article class="card p-7">
            <span class="empty-icon !size-12 !text-xl" aria-hidden="true">✓</span>
            <h2 class="section-title mt-5">{{ i18n.t('landing.trust') }}</h2>
            <p class="mt-3 leading-relaxed text-ink-700">{{ i18n.t('landing.trustBody') }}</p>
          </article>
          <article class="card p-7">
            <span class="empty-icon !size-12 !text-xl" aria-hidden="true">↗</span>
            <h2 class="section-title mt-5">{{ i18n.t('landing.webMobile') }}</h2>
            <p class="mt-3 leading-relaxed text-ink-700">{{ i18n.t('landing.webMobileBody') }}</p>
          </article>
        </section>
      </main>
      <footer class="border-t border-sand-200 px-5 py-7 text-center text-sm text-ink-700">
        {{ i18n.t('landing.footer') }}
      </footer>
    </div>`,
})
export class LandingPage {
  readonly i18n = inject(I18nService);
  readonly steps = [{ key: 'home.step1' }, { key: 'home.step2' }, { key: 'home.step3' }];
}
