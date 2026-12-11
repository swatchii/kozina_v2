import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { ChallengeService } from '../../core/challenge/challenge.service';
import { ChallengeDetail, parseCentimes } from '../../core/challenge/challenge.models';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { apiErrorMessage } from '../../core/api/api-error';
import { formatMoney } from '../../core/api/money';

@Component({
  selector: 'app-challenge-detail',
  imports: [RouterLink, ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <a routerLink="/app/challenges" class="back-link">← {{ i18n.t('community.back') }}</a>
    @if (error()) {
      <p role="alert" class="error-banner mt-5">{{ error() }}</p>
    }
    @if (detail(); as d) {
      <header class="challenge-hero mt-6">
        <p class="eyebrow !text-brand-100">
          {{ i18n.t('community.by', { name: d.challenge.authorName }) }}
        </p>
        <h1 class="mt-4 max-w-3xl text-4xl font-semibold tracking-tight sm:text-5xl">
          {{ d.challenge.title }}
        </h1>
        <p class="mt-4 max-w-2xl whitespace-pre-line text-brand-50">
          {{ d.challenge.description }}
        </p>
        <div class="mt-7 flex flex-wrap gap-3 text-sm">
          <span class="pill">{{ d.challenge.cookMinutes }} min</span
          ><span class="pill">{{ d.challenge.servings }} {{ i18n.t('community.servings') }}</span
          ><span class="pill"
            >{{ i18n.t('community.target') }}: {{ money(d.challenge.targetCostCentimes) }}</span
          >
        </div>
      </header>
      <p class="kitchen-note my-6">{{ i18n.t('community.disclaimer') }}</p>
      <div class="grid items-start gap-6 lg:grid-cols-[.8fr_1.2fr]">
        <section class="card p-6">
          <h2 class="section-title">{{ i18n.t('community.ingredients') }}</h2>
          <ul class="mt-5 divide-y divide-sand-200">
            @for (line of d.ingredients; track $index) {
              <li class="whitespace-pre-line py-3 text-sm leading-relaxed">{{ line }}</li>
            }
          </ul>
        </section>
        <section class="card p-6">
          <h2 class="section-title">{{ i18n.t('community.steps') }}</h2>
          <ol class="mt-5 space-y-5">
            @for (step of d.steps; track $index) {
              <li class="flex gap-4">
                <span class="step-number">{{ $index + 1 }}</span>
                <p class="min-w-0 whitespace-pre-line text-sm leading-relaxed">{{ step }}</p>
              </li>
            }
          </ol>
          @if (d.challenge.videoUrl) {
            <a
              class="btn-secondary mt-6"
              [href]="d.challenge.videoUrl"
              target="_blank"
              rel="noopener noreferrer nofollow"
              >▶ {{ i18n.t('community.watch') }}</a
            >
          }
        </section>
      </div>
      <section class="my-7 grid gap-4 sm:grid-cols-2">
        <div class="metric-card">
          <p class="field-label">{{ i18n.t('community.communityCost') }}</p>
          <p class="text-3xl font-semibold">
            {{
              d.challenge.averageCostPerServingCentimes === null
                ? '—'
                : money(d.challenge.averageCostPerServingCentimes!)
            }}
          </p>
          <p class="field-hint">{{ i18n.t('community.perServing') }}</p>
        </div>
        <div class="metric-card">
          <p class="field-label">{{ i18n.t('community.trials', { n: d.challenge.trialCount }) }}</p>
          <p class="text-3xl font-semibold">
            {{
              d.challenge.averageRating === null
                ? '—'
                : '★ ' + d.challenge.averageRating!.toFixed(1) + ' / 5'
            }}
          </p>
        </div>
      </section>
      @if (d.challenge.authorId !== auth.user()?.id) {
        <section class="card p-5 sm:p-7">
          <h2 class="section-title">
            {{ i18n.t(d.myTrial ? 'community.update' : 'community.reportTitle') }}
          </h2>
          @if (saved()) {
            <p role="status" class="mt-4 text-brand-700">{{ i18n.t('community.saved') }}</p>
          }
          <form class="mt-5 space-y-5" [formGroup]="form" (ngSubmit)="save()">
            <div class="grid gap-4 sm:grid-cols-3">
              <div>
                <label for="trial-rating" class="field-label"
                  >{{ i18n.t('community.rating') }} *</label
                ><select id="trial-rating" class="field" formControlName="rating">
                  @for (n of [5, 4, 3, 2, 1]; track n) {
                    <option [ngValue]="n">{{ n }} / 5</option>
                  }
                </select>
              </div>
              <div>
                <label for="trial-cost" class="field-label"
                  >{{ i18n.t('community.reportCost') }} *</label
                ><input
                  id="trial-cost"
                  class="field"
                  inputmode="decimal"
                  formControlName="cost"
                  required
                  maxlength="10"
                />
              </div>
              <div>
                <label for="trial-servings" class="field-label"
                  >{{ i18n.t('community.servings') }} *</label
                ><input
                  id="trial-servings"
                  class="field"
                  type="number"
                  min="1"
                  max="24"
                  formControlName="servings"
                  required
                />
              </div>
            </div>
            <div>
              <label for="trial-note" class="field-label">{{ i18n.t('community.note') }} *</label
              ><textarea
                id="trial-note"
                class="field"
                rows="3"
                maxlength="1000"
                formControlName="note"
                required
              ></textarea>
            </div>
            <div>
              <label for="trial-video" class="field-label">{{ i18n.t('community.video') }}</label
              ><input
                id="trial-video"
                class="field"
                type="url"
                maxlength="500"
                formControlName="videoUrl"
              />
              <p class="field-hint">{{ i18n.t('community.videoHint') }}</p>
            </div>
            <button type="submit" class="btn-primary" [disabled]="busy()">
              {{ i18n.t(busy() ? 'community.saving' : 'community.saveReport') }}
            </button>
          </form>
        </section>
      } @else {
        <p class="kitchen-note">{{ i18n.t('community.own') }}</p>
      }
      <section class="mt-9">
        <h2 class="section-title">{{ i18n.t('community.reports') }}</h2>
        <div class="mt-5 grid gap-4 md:grid-cols-2">
          @for (trial of d.trials; track trial.id) {
            <article class="card p-5">
              <p class="font-semibold">
                {{ trial.authorName }}
                <span class="ms-2 text-sm text-amber-700">★ {{ trial.rating }}/5</span>
              </p>
              <p class="my-3 whitespace-pre-line text-sm leading-relaxed">{{ trial.note }}</p>
              <p class="text-sm font-semibold">
                {{ money(trial.costCentimes) }} · {{ trial.servings }}
                {{ i18n.t('community.servings') }}
              </p>
              @if (trial.videoUrl) {
                <a
                  class="back-link mt-3 inline-block"
                  [href]="trial.videoUrl"
                  target="_blank"
                  rel="noopener noreferrer nofollow"
                  >{{ i18n.t('community.watch') }} ↗</a
                >
              }
            </article>
          } @empty {
            <p class="text-sm text-ink-700">{{ i18n.t('community.noReports') }}</p>
          }
        </div>
        @if (d.trials.length < d.challenge.trialCount) {
          <button type="button" class="btn-secondary mt-5" (click)="more()" [disabled]="busy()">
            {{ i18n.t('community.more') }}
          </button>
        }
      </section>
      @if (d.challenge.authorId === auth.user()?.id || auth.user()?.role === 'ADMIN') {
        <button
          class="mt-10 text-sm font-semibold text-red-700 underline"
          type="button"
          [disabled]="busy()"
          (click)="remove()"
        >
          {{ i18n.t('community.remove') }}
        </button>
      }
    } @else if (!error()) {
      <p role="status" class="empty-state">{{ i18n.t('community.loading') }}</p>
    }`,
})
export class ChallengeDetailPage {
  readonly auth = inject(AuthService);
  readonly i18n = inject(I18nService);
  private readonly api = inject(ChallengeService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);
  readonly detail = signal<ChallengeDetail | null>(null);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly saved = signal(false);
  private trialPage = 0;
  readonly form = this.fb.nonNullable.group({
    rating: [5, [Validators.min(1), Validators.max(5)]],
    cost: ['', Validators.required],
    servings: [1, [Validators.required, Validators.min(1), Validators.max(24)]],
    note: ['', [Validators.required, Validators.maxLength(1000)]],
    videoUrl: [''],
  });
  constructor() {
    this.route.paramMap
      .pipe(
        switchMap((p) => this.api.detail(Number(p.get('id')))),
        takeUntilDestroyed(),
      )
      .subscribe({
        next: (d) => {
          this.detail.set(d);
          const mine = d.myTrial;
          if (mine)
            this.form.patchValue({
              ...mine,
              cost: (mine.costCentimes / 100).toFixed(2),
              videoUrl: mine.videoUrl ?? '',
            });
        },
        error: (e) => this.error.set(apiErrorMessage(e, this.i18n.t('community.error'))),
      });
  }
  money(amount: number) {
    return formatMoney({ amount, currency: 'MAD' });
  }
  save() {
    if (this.busy() || !this.detail()) return;
    this.form.markAllAsTouched();
    const v = this.form.getRawValue();
    const cost = parseCentimes(v.cost);
    if (this.form.invalid || cost === null) {
      this.error.set(this.i18n.t('community.invalid'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.saved.set(false);
    this.api
      .saveTrial(this.detail()!.challenge.id, {
        rating: v.rating,
        costCentimes: cost,
        servings: v.servings,
        note: v.note,
        videoUrl: v.videoUrl.trim() || null,
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (d) => {
          this.detail.set(d);
          this.trialPage = 0;
          this.saved.set(true);
        },
        error: (e) => this.error.set(apiErrorMessage(e, this.i18n.t('community.error'))),
      });
  }
  more() {
    if (this.busy() || !this.detail()) return;
    this.busy.set(true);
    this.api
      .trials(this.detail()!.challenge.id, this.trialPage + 1)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (page) => {
          this.trialPage++;
          this.detail.update((d) => (d ? { ...d, trials: [...d.trials, ...page.content] } : d));
        },
        error: (e) => this.error.set(apiErrorMessage(e, this.i18n.t('community.error'))),
      });
  }
  remove() {
    if (this.busy() || !this.detail() || !window.confirm(this.i18n.t('community.removeConfirm')))
      return;
    this.busy.set(true);
    this.api
      .remove(this.detail()!.challenge.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: () => void this.router.navigateByUrl('/app/challenges'),
        error: (e) => this.error.set(apiErrorMessage(e, this.i18n.t('community.error'))),
      });
  }
}
