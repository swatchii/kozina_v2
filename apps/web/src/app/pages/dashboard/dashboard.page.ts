import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BehaviorSubject, combineLatest, startWith, switchMap } from 'rxjs';
import { DashboardService } from '../../core/dashboard/dashboard.service';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { formatMoney } from '../../core/api/money';
import { RecipePhotoComponent } from '../../shared/recipe-photo/recipe-photo.component';
import { KitchenIllustrationComponent } from '../../shared/kitchen-illustration/kitchen-illustration.component';

@Component({
  selector: 'app-dashboard-page',
  imports: [RouterLink, RecipePhotoComponent, KitchenIllustrationComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <header>
      <p class="eyebrow">{{ i18n.t('home.eyebrow') }}</p>
      <h1 class="display-title">{{ i18n.t('home.title') }}</h1>
      <p class="page-intro">{{ i18n.t('home.intro') }}</p>
    </header>
    <a
      routerLink="/app/meals"
      class="card mt-6 flex items-center justify-between gap-4 p-5 text-brand-700"
      ><span class="font-semibold">{{ i18n.t('meal.intro') }}</span
      ><span aria-hidden="true">↗</span></a
    >
    @if (state(); as s) {
      @if (s.budget.failed || s.recipes.failed) {
        <div class="error-banner mt-5" role="alert">
          <p>{{ i18n.t('community.error') }}</p>
          <button class="mt-3 underline" (click)="retry()">{{ i18n.t('community.retry') }}</button>
        </div>
      }
      <section class="home-hero mt-8">
        <div class="relative z-10 py-3">
          <p class="eyebrow !text-brand-100">{{ i18n.t('home.budget') }}</p>
          @if (s.budget.data; as budget) {
            @if (budget.unconfirmedPurchases) {
              <p class="mt-3 text-sm">{{ i18n.t('spend.unknown') }}</p>
            }
            <p class="mt-5 text-4xl font-semibold tracking-tight sm:text-5xl" dir="ltr">
              {{ money(budget.remaining) }}
            </p>
            <p class="mt-2 text-brand-100">{{ i18n.t('home.remaining') }}</p>
            <p class="mt-5 text-sm text-brand-50">
              {{ i18n.t('home.daily') }}
              <strong dir="ltr">{{ money(budget.dailyAllowance) }}</strong>
            </p>
          } @else {
            <h2 class="mt-5 max-w-sm font-serif text-3xl leading-tight sm:text-4xl">
              {{ i18n.t('home.start') }}
            </h2>
            <p class="mt-4 max-w-sm text-sm leading-relaxed text-brand-100">
              {{ i18n.t('home.startBody') }}
            </p>
          }
          <a [routerLink]="s.budget.data ? '/app/planner' : '/app/budget'" class="btn-light mt-6"
            >{{ i18n.t(s.budget.data ? 'home.plan' : 'home.step1') }} ↗</a
          >
        </div>
        <app-kitchen-illustration class="home-hero-art" />
      </section>
      <section class="mt-7 grid gap-4 sm:grid-cols-3">
        @for (step of steps; track step.route; let index = $index) {
          <a [routerLink]="step.route" class="quick-action"
            ><span class="step-number">0{{ index + 1 }}</span
            ><span class="font-semibold">{{ i18n.t(step.key) }}</span
            ><span aria-hidden="true" class="ms-auto">↗</span></a
          >
        }
      </section>
      <section class="mt-12">
        <div class="page-heading">
          <h2 class="section-title">{{ i18n.t('home.discover') }}</h2>
          <a routerLink="/app/planner" class="back-link">{{ i18n.t('home.explore') }} ↗</a>
        </div>
        <div class="mt-6 grid gap-5 sm:grid-cols-3">
          @for (recipe of s.recipes.data; track recipe.id) {
            <article class="card overflow-hidden">
              <div class="aspect-[4/3]">
                <app-recipe-photo [src]="recipe.image?.url" [alt]="recipe.name" />
              </div>
              <div class="p-5">
                <p class="eyebrow">{{ recipe.totalMinutes }} min</p>
                <h3 class="mt-2 text-xl font-semibold">{{ recipe.name }}</h3>
                <p class="mt-3 text-sm text-ink-700">
                  {{
                    recipe.costPerServing
                      ? money(recipe.costPerServing!.amount)
                      : i18n.t('home.noPrice')
                  }}
                </p>
                @if (recipe.image; as image) {
                  <p class="mt-4 text-[10px] leading-relaxed text-ink-700">
                    <a [href]="image.sourceUrl" target="_blank" rel="noopener noreferrer">{{
                      image.credit
                    }}</a>
                    ·
                    <a [href]="image.licenseUrl" target="_blank" rel="noopener noreferrer">{{
                      image.license
                    }}</a>
                  </p>
                }
              </div>
            </article>
          }
        </div>
      </section>
    } @else {
      <p class="empty-state" role="status">{{ i18n.t('community.loading') }}</p>
    }
    <section class="community-banner mt-12">
      <div>
        <p class="eyebrow">{{ i18n.t('community.eyebrow') }}</p>
        <h2 class="mt-3 max-w-xl font-serif text-3xl leading-tight">
          {{ i18n.t('home.community') }}
        </h2>
        <p class="mt-4 max-w-xl text-sm leading-relaxed text-ink-700">
          {{ i18n.t('home.communityBody') }}
        </p>
        <a routerLink="/app/challenges" class="btn-primary mt-6"
          >{{ i18n.t('home.communityCta') }} ↗</a
        >
      </div>
      <span class="community-spark" aria-hidden="true">✦</span>
    </section>`,
})
export class DashboardPage {
  readonly auth = inject(AuthService);
  readonly i18n = inject(I18nService);
  private readonly api = inject(DashboardService);
  private readonly reload = new BehaviorSubject(0);
  readonly state = toSignal(
    combineLatest([toObservable(this.i18n.locale), this.reload]).pipe(
      switchMap(([locale]) => this.api.load(locale).pipe(startWith(null))),
    ),
  );
  readonly steps = [
    { key: 'home.step1', route: '/app/budget' },
    { key: 'home.step2', route: '/app/pantry' },
    { key: 'home.step3', route: '/app/shopping' },
  ];
  retry() {
    this.reload.next(this.reload.value + 1);
  }
  money(amount: number) {
    return formatMoney({ amount, currency: 'MAD' });
  }
}
