import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ChallengeService } from '../../core/challenge/challenge.service';
import { parseCentimes } from '../../core/challenge/challenge.models';
import { apiErrorMessage } from '../../core/api/api-error';
import { I18nService } from '../../core/i18n/i18n.service';

@Component({
  selector: 'app-challenge-editor',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <a routerLink="/app/challenges" class="back-link">← {{ i18n.t('community.back') }}</a>
    <header class="mt-6 max-w-2xl">
      <p class="eyebrow">{{ i18n.t('community.eyebrow') }}</p>
      <h1 class="display-title">{{ i18n.t('community.new') }}</h1>
      <p class="page-intro">{{ i18n.t('community.formHint') }}</p>
    </header>
    <form class="card mt-8 max-w-3xl space-y-6 p-5 sm:p-8" [formGroup]="form" (ngSubmit)="submit()">
      @if (error()) {
        <p role="alert" class="error-banner">{{ error() }}</p>
      }
      <div>
        <label for="recipe-title" class="field-label">{{ i18n.t('community.recipeTitle') }} *</label
        ><input
          id="recipe-title"
          formControlName="title"
          class="field"
          required
          minlength="3"
          maxlength="120"
        />
      </div>
      <div>
        <label for="recipe-description" class="field-label"
          >{{ i18n.t('community.description') }} *</label
        ><textarea
          id="recipe-description"
          formControlName="description"
          class="field"
          rows="3"
          maxlength="1000"
          required
        ></textarea>
      </div>
      <div class="grid gap-4 sm:grid-cols-3">
        <div>
          <label for="recipe-servings" class="field-label"
            >{{ i18n.t('community.servings') }} *</label
          ><input
            id="recipe-servings"
            formControlName="servings"
            type="number"
            class="field"
            min="1"
            max="24"
            required
          />
        </div>
        <div>
          <label for="recipe-minutes" class="field-label">{{ i18n.t('community.minutes') }} *</label
          ><input
            id="recipe-minutes"
            formControlName="cookMinutes"
            type="number"
            class="field"
            min="1"
            max="480"
            required
          />
        </div>
        <div>
          <label for="recipe-cost" class="field-label">{{ i18n.t('community.cost') }} *</label
          ><input
            id="recipe-cost"
            formControlName="cost"
            inputmode="decimal"
            class="field"
            maxlength="10"
            required
          />
        </div>
      </div>
      <div>
        <label for="recipe-ingredients" class="field-label"
          >{{ i18n.t('community.ingredients') }} *</label
        ><textarea
          id="recipe-ingredients"
          class="field"
          formControlName="ingredients"
          rows="5"
          maxlength="12039"
          aria-describedby="ingredients-hint"
          required
        ></textarea>
        <p id="ingredients-hint" class="field-hint">{{ i18n.t('community.lineHint') }}</p>
      </div>
      <div>
        <label for="recipe-steps" class="field-label">{{ i18n.t('community.steps') }} *</label
        ><textarea
          id="recipe-steps"
          class="field"
          formControlName="steps"
          rows="6"
          maxlength="18029"
          aria-describedby="steps-hint"
          required
        ></textarea>
        <p id="steps-hint" class="field-hint">{{ i18n.t('community.stepHint') }}</p>
      </div>
      <div>
        <label for="recipe-video" class="field-label">{{ i18n.t('community.video') }}</label
        ><input
          id="recipe-video"
          class="field"
          type="url"
          formControlName="videoUrl"
          maxlength="500"
          aria-describedby="video-hint"
        />
        <p id="video-hint" class="field-hint">{{ i18n.t('community.videoHint') }}</p>
      </div>
      <div class="flex flex-wrap gap-3">
        <button class="btn-primary" type="submit" [disabled]="busy()">
          {{ i18n.t(busy() ? 'community.saving' : 'community.publish') }}</button
        ><a routerLink="/app/challenges" class="btn-secondary">{{ i18n.t('community.cancel') }}</a>
      </div>
    </form>`,
})
export class ChallengeEditorPage {
  readonly i18n = inject(I18nService);
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(ChallengeService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(120)]],
    description: ['', [Validators.required, Validators.maxLength(1000)]],
    servings: [4, [Validators.required, Validators.min(1), Validators.max(24)]],
    cookMinutes: [30, [Validators.required, Validators.min(1), Validators.max(480)]],
    cost: ['', Validators.required],
    ingredients: ['', Validators.required],
    steps: ['', Validators.required],
    videoUrl: [''],
  });
  submit() {
    if (this.busy()) return;
    this.form.markAllAsTouched();
    const v = this.form.getRawValue();
    const cost = parseCentimes(v.cost);
    const ingredients = v.ingredients
      .split('\n')
      .map((s) => s.trim())
      .filter(Boolean);
    const steps = v.steps
      .split('\n')
      .map((s) => s.trim())
      .filter(Boolean);
    if (
      this.form.invalid ||
      cost === null ||
      !ingredients.length ||
      ingredients.length > 40 ||
      ingredients.some((s) => s.length > 300) ||
      !steps.length ||
      steps.length > 30 ||
      steps.some((s) => s.length > 600)
    ) {
      this.error.set(this.i18n.t('community.invalid'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.api
      .create({
        title: v.title,
        description: v.description,
        servings: v.servings,
        cookMinutes: v.cookMinutes,
        targetCostCentimes: cost,
        ingredients,
        steps,
        videoUrl: v.videoUrl.trim() || null,
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: (result) => void this.router.navigate(['/app/challenges', result.challenge.id]),
        error: (error) => this.error.set(apiErrorMessage(error, this.i18n.t('community.error'))),
      });
  }
}
