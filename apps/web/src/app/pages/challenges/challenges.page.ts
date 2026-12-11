import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  BehaviorSubject,
  catchError,
  debounceTime,
  distinctUntilChanged,
  map,
  of,
  startWith,
  switchMap,
} from 'rxjs';
import { ChallengeService } from '../../core/challenge/challenge.service';
import { Challenge, Page } from '../../core/challenge/challenge.models';
import { I18nService } from '../../core/i18n/i18n.service';
import { ChallengeCardComponent } from '../../shared/challenge-card/challenge-card.component';

interface FeedState {
  loading: boolean;
  error: boolean;
  data: Page<Challenge> | null;
}
@Component({
  selector: 'app-challenges-page',
  imports: [RouterLink, ReactiveFormsModule, ChallengeCardComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <header class="page-heading">
      <div>
        <p class="eyebrow">{{ i18n.t('community.eyebrow') }}</p>
        <h1 class="display-title">{{ i18n.t('community.title') }}</h1>
        <p class="page-intro">{{ i18n.t('community.intro') }}</p>
      </div>
      <a routerLink="/app/challenges/new" class="btn-primary shrink-0"
        >＋ {{ i18n.t('community.new') }}</a
      >
    </header>
    <section class="kitchen-note mt-6">
      <span aria-hidden="true">✦</span>
      <p>{{ i18n.t('community.disclaimer') }}</p>
    </section>
    <form
      class="my-7 grid gap-4 sm:grid-cols-[1fr_14rem]"
      (submit)="$event.preventDefault()"
      role="search"
    >
      <div>
        <label for="challenge-search" class="field-label">{{ i18n.t('community.search') }}</label>
        <input
          id="challenge-search"
          type="search"
          class="field"
          maxlength="80"
          [formControl]="search"
          autocomplete="off"
        />
      </div>
      <div>
        <label for="challenge-budget" class="field-label">{{ i18n.t('community.budget') }}</label>
        <select id="challenge-budget" class="field" [formControl]="budget">
          <option value="">{{ i18n.t('community.all') }}</option>
          @for (n of [10, 20, 30, 50]; track n) {
            <option [value]="n * 100">{{ i18n.t('community.under', { n }) }}</option>
          }
        </select>
      </div>
    </form>
    <div aria-live="polite" [attr.aria-busy]="state().loading">
      @if (state().loading) {
        <p role="status" class="empty-state">{{ i18n.t('community.loading') }}</p>
      } @else if (state().error) {
        <div role="alert" class="empty-state">
          <p>{{ i18n.t('community.error') }}</p>
          <button type="button" class="btn-secondary mt-4" (click)="retry()">
            {{ i18n.t('community.retry') }}
          </button>
        </div>
      } @else if (state().data; as data) {
        @if (data.content.length) {
          <div class="grid gap-6 md:grid-cols-2 xl:grid-cols-3">
            @for (challenge of data.content; track challenge.id) {
              <app-challenge-card [challenge]="challenge" />
            }
          </div>
          @if (data.totalPages > 1) {
            <nav class="mt-8 flex items-center justify-between gap-3" aria-label="Pagination">
              <button
                class="btn-secondary"
                [disabled]="data.page === 0"
                (click)="setPage(data.page - 1)"
              >
                {{ i18n.t('community.prev') }}
              </button>
              <p class="text-sm">
                {{ i18n.t('community.page', { n: data.page + 1, total: data.totalPages }) }}
              </p>
              <button
                class="btn-secondary"
                [disabled]="data.page + 1 >= data.totalPages"
                (click)="setPage(data.page + 1)"
              >
                {{ i18n.t('community.next') }}
              </button>
            </nav>
          }
        } @else {
          <div class="empty-state">
            <span class="empty-icon" aria-hidden="true">✦</span>
            <h2 class="text-2xl font-semibold">{{ i18n.t('community.empty') }}</h2>
            <p class="mx-auto mt-3 max-w-md text-sm text-ink-700">
              {{ i18n.t('community.emptyBody') }}
            </p>
            <a routerLink="/app/challenges/new" class="btn-primary mt-6">{{
              i18n.t('community.new')
            }}</a>
          </div>
        }
      }
    </div>`,
})
export class ChallengesPage {
  readonly i18n = inject(I18nService);
  private readonly api = inject(ChallengeService);
  readonly search = new FormControl('', { nonNullable: true });
  readonly budget = new FormControl('', { nonNullable: true });
  private readonly query = new BehaviorSubject({ q: '', budget: '', page: 0 });
  readonly state = toSignal(
    this.query.pipe(
      switchMap(({ q, budget, page }) =>
        this.api.list(q, budget ? Number(budget) : null, page).pipe(
          map((data) => ({ data, loading: false, error: false }) as FeedState),
          startWith({ data: null, loading: true, error: false } as FeedState),
          catchError(() => of({ data: null, loading: false, error: true } as FeedState)),
        ),
      ),
    ),
    { initialValue: { data: null, loading: true, error: false } as FeedState },
  );
  constructor() {
    this.search.valueChanges
      .pipe(
        debounceTime(300),
        map((q) => q.trim()),
        distinctUntilChanged(),
        takeUntilDestroyed(),
      )
      .subscribe((q) => {
        this.query.next({ ...this.query.value, q, page: 0 });
      });
    this.budget.valueChanges
      .pipe(distinctUntilChanged(), takeUntilDestroyed())
      .subscribe((budget) => {
        this.query.next({ ...this.query.value, budget, page: 0 });
      });
  }
  setPage(page: number) {
    if (this.query.value.page !== page) this.query.next({ ...this.query.value, page });
  }
  retry() {
    this.query.next(this.query.value);
  }
}
