import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { AuthShellComponent } from './auth-shell.component';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink, AuthShellComponent],
  template: `
    <app-auth-shell>
      <h1 class="text-[2rem] leading-tight font-bold tracking-[-0.035em] text-ink-900">
        {{ i18n.t('auth.loginTitle') }}
      </h1>
      <p class="mt-2 text-sm leading-relaxed text-ink-700/80">{{ i18n.t('auth.loginSub') }}</p>

      <form class="mt-8 space-y-4" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div>
          <label for="email" class="mb-1.5 block text-xs font-semibold text-ink-700">
            {{ i18n.t('auth.email') }}
          </label>
          <input
            id="email"
            type="email"
            class="field"
            formControlName="email"
            autocomplete="email"
            inputmode="email"
            autofocus
            [attr.aria-invalid]="form.controls.email.touched && form.controls.email.invalid"
          />
        </div>

        <div>
          <label for="password" class="mb-1.5 block text-xs font-semibold text-ink-700">
            {{ i18n.t('auth.password') }}
          </label>
          <input
            id="password"
            type="password"
            class="field"
            formControlName="password"
            autocomplete="current-password"
            [attr.aria-invalid]="form.controls.password.touched && form.controls.password.invalid"
          />
        </div>

        @if (error()) {
          <p
            role="alert"
            class="rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-[13px] font-medium text-red-700"
          >
            {{ error() }}
          </p>
        }

        <button type="submit" class="btn-primary w-full !py-3.5" [disabled]="loading()">
          @if (loading()) {
            <svg class="size-4 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="2.5" opacity="0.25" />
              <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" />
            </svg>
            {{ i18n.t('auth.loading') }}
          } @else {
            {{ i18n.t('auth.signIn') }}
          }
        </button>
      </form>

      <p class="mt-7 text-center text-[13px] text-ink-500">
        {{ i18n.t('auth.noAccount') }}
        <a routerLink="/auth/register" class="font-semibold text-brand-700 hover:text-brand-800 hover:underline">
          {{ i18n.t('auth.signupLink') }}
        </a>
      </p>
    </app-auth-shell>
  `,
})
export class LoginPage {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  readonly i18n = inject(I18nService);

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(320)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  submit(): void {
    if (this.loading()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error.set(this.i18n.t('auth.validation'));
      return;
    }

    this.loading.set(true);
    this.error.set(null);
    this.auth.login(this.form.getRawValue()).subscribe({
      next: () => {
        void this.router.navigateByUrl('/app/dashboard');
      },
      error: (failure: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(
          failure.status === 401 ? this.i18n.t('auth.invalid') : this.i18n.t('common.error'),
        );
      },
    });
  }
}
