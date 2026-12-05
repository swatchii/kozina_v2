import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Locale } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { UserService } from '../../core/user/user.service';

const EQUIPMENT_OPTIONS = ['STOVETOP', 'OVEN', 'BLENDER', 'PRESSURE_COOKER'] as const;
const CUISINE_OPTIONS = [
  'MOROCCAN',
  'MEDITERRANEAN',
  'MIDDLE_EASTERN',
  'FRENCH',
  'ITALIAN',
  'ASIAN',
] as const;
const DIET_OPTIONS = [
  'VEGETARIAN',
  'VEGAN',
  'HALAL',
  'GLUTEN_FREE',
  'LACTOSE_FREE',
  'LOW_CARB',
] as const;

function toggleValue(current: ReadonlySet<string>, value: string): ReadonlySet<string> {
  const next = new Set(current);
  if (next.has(value)) {
    next.delete(value);
  } else {
    next.add(value);
  }
  return next;
}

@Component({
  selector: 'app-settings-page',
  imports: [ReactiveFormsModule],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.settings') }}</p>
        <h1 class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl">
          {{ i18n.t('settings.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('settings.sub') }}
        </p>
      </header>

      <div class="grid gap-5 xl:grid-cols-[0.82fr_1.18fr]">
        <section class="rise rise-delay-1 card self-start p-6">
          <div class="flex items-start gap-3">
            <span
              class="grid size-10 shrink-0 place-items-center rounded-2xl bg-brand-50 text-brand-600 ring-1 ring-brand-100"
              aria-hidden="true"
            >
              <svg viewBox="0 0 24 24" class="size-5" fill="none">
                <circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.6" />
                <path
                  d="M5 20c.8-3.6 3.5-5.5 7-5.5s6.2 1.9 7 5.5"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linecap="round"
                />
              </svg>
            </span>
            <div>
              <p class="eyebrow">{{ i18n.t('settings.profile') }}</p>
              <h2 class="mt-1 text-lg font-semibold tracking-tight text-ink-900">
                {{ auth.user()?.displayName }}
              </h2>
            </div>
          </div>

          <form class="mt-6 space-y-4" [formGroup]="profileForm" (ngSubmit)="saveProfile()" novalidate>
            <div>
              <label for="displayName" class="mb-1.5 block text-xs font-semibold text-ink-700">
                {{ i18n.t('settings.name') }}
              </label>
              <input
                id="displayName"
                type="text"
                class="field"
                formControlName="displayName"
                autocomplete="name"
                [attr.aria-invalid]="
                  profileForm.controls.displayName.touched && profileForm.controls.displayName.invalid
                "
              />
            </div>

            <div>
              <label for="email" class="mb-1.5 block text-xs font-semibold text-ink-700">
                {{ i18n.t('settings.email') }}
              </label>
              <input id="email" type="email" class="field bg-sand-50 text-ink-500" [value]="auth.user()?.email" disabled />
              <p class="mt-1.5 text-[11px] text-ink-500">{{ i18n.t('settings.readOnlyEmail') }}</p>
            </div>

            <div>
              <label for="locale" class="mb-1.5 block text-xs font-semibold text-ink-700">
                {{ i18n.t('settings.locale') }}
              </label>
              <select id="locale" class="field" formControlName="locale">
                @for (option of locales; track option) {
                  <option [value]="option">{{ i18n.t('locale.' + option) }}</option>
                }
              </select>
            </div>

            @if (profileError()) {
              <p role="alert" class="rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-[12px] font-medium text-red-700">
                {{ i18n.t('settings.error') }}
              </p>
            }
            @if (profileSaved()) {
              <p role="status" class="rounded-xl border border-brand-200 bg-brand-50 px-3.5 py-2.5 text-[12px] font-medium text-brand-700">
                {{ i18n.t('settings.savedProfile') }}
              </p>
            }

            <button type="submit" class="btn-primary w-full" [disabled]="profileSaving()">
              {{ profileSaving() ? i18n.t('common.loading') : i18n.t('settings.saveProfile') }}
            </button>
          </form>
        </section>

        <section class="rise rise-delay-2 card p-6">
          <div class="flex items-start gap-3">
            <span
              class="grid size-10 shrink-0 place-items-center rounded-2xl bg-brand-50 text-brand-600 ring-1 ring-brand-100"
              aria-hidden="true"
            >
              <svg viewBox="0 0 24 24" class="size-5" fill="none">
                <path
                  d="M5 5h14M5 12h14M5 19h8"
                  stroke="currentColor"
                  stroke-width="1.7"
                  stroke-linecap="round"
                />
              </svg>
            </span>
            <div>
              <p class="eyebrow">{{ i18n.t('dashboard.preferences') }}</p>
              <h2 class="mt-1 text-lg font-semibold tracking-tight text-ink-900">
                {{ i18n.t('settings.preferences') }}
              </h2>
              <p class="mt-1 text-[12px] leading-relaxed text-ink-500">
                {{ i18n.t('settings.preferencesHint') }}
              </p>
            </div>
          </div>

          @if (preferencesLoading()) {
            <div class="mt-6 space-y-3">
              <div class="h-12 animate-pulse rounded-2xl bg-sand-100"></div>
              <div class="h-12 animate-pulse rounded-2xl bg-sand-100"></div>
              <div class="h-24 animate-pulse rounded-2xl bg-sand-100"></div>
            </div>
          } @else {
            <form class="mt-6 space-y-6" [formGroup]="preferencesForm" (ngSubmit)="savePreferences()" novalidate>
              <div class="grid gap-4 sm:grid-cols-2">
                <div>
                  <label for="maxCookMinutes" class="mb-1.5 block text-xs font-semibold text-ink-700">
                    {{ i18n.t('settings.maxCook') }}
                  </label>
                  <input
                    id="maxCookMinutes"
                    type="number"
                    class="field"
                    formControlName="maxCookMinutes"
                    min="10"
                    max="180"
                    step="5"
                    inputmode="numeric"
                  />
                </div>
                <div>
                  <label for="mealsPerDay" class="mb-1.5 block text-xs font-semibold text-ink-700">
                    {{ i18n.t('settings.mealsPerDay') }}
                  </label>
                  <input
                    id="mealsPerDay"
                    type="number"
                    class="field"
                    formControlName="mealsPerDay"
                    min="1"
                    max="5"
                    step="1"
                    inputmode="numeric"
                  />
                </div>
              </div>

              <fieldset>
                <legend class="mb-2.5 text-xs font-semibold text-ink-700">
                  {{ i18n.t('settings.equipment') }}
                </legend>
                <div class="flex flex-wrap gap-2">
                  @for (option of equipmentOptions; track option) {
                    <button
                      type="button"
                      [class]="chipClass(selectedEquipment().has(option))"
                      [attr.aria-pressed]="selectedEquipment().has(option)"
                      (click)="toggleEquipment(option)"
                    >
                      {{ i18n.t('settings.equipment.' + option) }}
                    </button>
                  }
                </div>
              </fieldset>

              <fieldset>
                <legend class="mb-2.5 text-xs font-semibold text-ink-700">
                  {{ i18n.t('settings.cuisines') }}
                </legend>
                <div class="flex flex-wrap gap-2">
                  @for (option of cuisineOptions; track option) {
                    <button
                      type="button"
                      [class]="chipClass(selectedCuisines().has(option))"
                      [attr.aria-pressed]="selectedCuisines().has(option)"
                      (click)="toggleCuisine(option)"
                    >
                      {{ i18n.t('settings.cuisines.' + option) }}
                    </button>
                  }
                </div>
              </fieldset>

              <fieldset>
                <legend class="mb-2.5 text-xs font-semibold text-ink-700">
                  {{ i18n.t('settings.diet') }}
                </legend>
                <div class="grid gap-2 sm:grid-cols-2">
                  @for (option of dietOptions; track option) {
                    <button
                      type="button"
                      [class]="dietClass(selectedDiets().has(option))"
                      [attr.aria-pressed]="selectedDiets().has(option)"
                      (click)="toggleDiet(option)"
                    >
                      <span
                        class="grid size-4 shrink-0 place-items-center rounded-[5px] border"
                        [class]="
                          selectedDiets().has(option)
                            ? 'border-white/70 bg-white/20'
                            : 'border-sand-300 bg-white'
                        "
                        aria-hidden="true"
                      >
                        @if (selectedDiets().has(option)) {
                          <svg viewBox="0 0 16 16" class="size-2.5" fill="none">
                            <path
                              d="m3.5 8.5 3 3 6-7"
                              stroke="currentColor"
                              stroke-width="2"
                              stroke-linecap="round"
                              stroke-linejoin="round"
                            />
                          </svg>
                        }
                      </span>
                      {{ i18n.t('settings.diet.' + option) }}
                    </button>
                  }
                </div>
              </fieldset>

              @if (preferencesError()) {
                <p role="alert" class="rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-[12px] font-medium text-red-700">
                  {{ i18n.t('settings.error') }}
                </p>
              }
              @if (preferencesSaved()) {
                <p role="status" class="rounded-xl border border-brand-200 bg-brand-50 px-3.5 py-2.5 text-[12px] font-medium text-brand-700">
                  {{ i18n.t('settings.savedPreferences') }}
                </p>
              }

              <button type="submit" class="btn-primary w-full" [disabled]="preferencesSaving()">
                {{ preferencesSaving() ? i18n.t('common.loading') : i18n.t('settings.savePreferences') }}
              </button>
            </form>
          }
        </section>
      </div>
    </div>
  `,
})
export class SettingsPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly userService = inject(UserService);
  private readonly authService = inject(AuthService);
  readonly auth = this.authService;
  readonly i18n = inject(I18nService);

  readonly locales: Locale[] = ['fr', 'ar', 'en'];
  readonly equipmentOptions = EQUIPMENT_OPTIONS;
  readonly cuisineOptions = CUISINE_OPTIONS;
  readonly dietOptions = DIET_OPTIONS;

  readonly selectedEquipment = signal<ReadonlySet<string>>(new Set());
  readonly selectedCuisines = signal<ReadonlySet<string>>(new Set());
  readonly selectedDiets = signal<ReadonlySet<string>>(new Set());

  readonly preferencesLoading = signal(true);
  readonly profileSaving = signal(false);
  readonly preferencesSaving = signal(false);
  readonly profileSaved = signal(false);
  readonly preferencesSaved = signal(false);
  readonly profileError = signal(false);
  readonly preferencesError = signal(false);

  readonly profileForm = this.fb.nonNullable.group({
    displayName: [
      this.authService.user()?.displayName ?? '',
      [Validators.required, Validators.maxLength(80)],
    ],
    locale: this.fb.nonNullable.control<Locale>(
      this.authService.user()?.locale ?? this.i18n.locale(),
    ),
  });

  readonly preferencesForm = this.fb.nonNullable.group({
    maxCookMinutes: this.fb.nonNullable.control(45, [
      Validators.required,
      Validators.min(10),
      Validators.max(180),
    ]),
    mealsPerDay: this.fb.nonNullable.control(3, [
      Validators.required,
      Validators.min(1),
      Validators.max(5),
    ]),
  });

  ngOnInit(): void {
    this.userService.preferences().subscribe({
      next: (preferences) => {
        this.preferencesForm.patchValue({
          maxCookMinutes: preferences.maxCookMinutes,
          mealsPerDay: preferences.mealsPerDay,
        });
        this.selectedEquipment.set(new Set(preferences.equipment));
        this.selectedCuisines.set(new Set(preferences.preferredCuisines));
        this.selectedDiets.set(new Set(preferences.dietaryPreferences));
        this.preferencesLoading.set(false);
      },
      error: () => {
        this.preferencesLoading.set(false);
        this.preferencesError.set(true);
      },
    });
  }

  saveProfile(): void {
    if (this.profileSaving()) return;
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      this.profileError.set(true);
      return;
    }

    const value = this.profileForm.getRawValue();
    this.profileSaving.set(true);
    this.profileSaved.set(false);
    this.preferencesSaved.set(false);
    this.profileError.set(false);

    this.userService
      .updateProfile({ displayName: value.displayName.trim(), locale: value.locale })
      .subscribe({
        next: (user) => {
          this.profileSaving.set(false);
          this.profileSaved.set(true);
          this.i18n.setLocale(user.locale);
        },
        error: (_failure: HttpErrorResponse) => {
          this.profileSaving.set(false);
          this.profileError.set(true);
        },
      });
  }

  savePreferences(): void {
    if (this.preferencesSaving()) return;
    if (this.preferencesForm.invalid) {
      this.preferencesForm.markAllAsTouched();
      this.preferencesError.set(true);
      return;
    }

    const value = this.preferencesForm.getRawValue();
    this.preferencesSaving.set(true);
    this.preferencesSaved.set(false);
    this.profileSaved.set(false);
    this.preferencesError.set(false);

    this.userService
      .updatePreferences({
        maxCookMinutes: value.maxCookMinutes,
        mealsPerDay: value.mealsPerDay,
        equipment: [...this.selectedEquipment()],
        preferredCuisines: [...this.selectedCuisines()],
        dietaryPreferences: [...this.selectedDiets()],
      })
      .subscribe({
        next: () => {
          this.preferencesSaving.set(false);
          this.preferencesSaved.set(true);
        },
        error: (_failure: HttpErrorResponse) => {
          this.preferencesSaving.set(false);
          this.preferencesError.set(true);
        },
      });
  }

  toggleEquipment(value: string): void {
    this.selectedEquipment.update((current) => toggleValue(current, value));
  }

  toggleCuisine(value: string): void {
    this.selectedCuisines.update((current) => toggleValue(current, value));
  }

  toggleDiet(value: string): void {
    this.selectedDiets.update((current) => toggleValue(current, value));
  }

  chipClass(selected: boolean): string {
    const base =
      'inline-flex items-center rounded-full border px-3.5 py-1.5 text-[12px] font-semibold transition select-none';
    return selected
      ? `${base} border-brand-600 bg-brand-600 text-white shadow-sm`
      : `${base} border-sand-200 bg-white text-ink-700 hover:border-brand-300 hover:text-brand-700`;
  }

  dietClass(selected: boolean): string {
    const base =
      'flex items-center gap-2.5 rounded-2xl border px-3.5 py-2.5 text-start text-[13px] font-medium transition select-none';
    return selected
      ? `${base} border-brand-600 bg-brand-600 text-white shadow-sm`
      : `${base} border-sand-200 bg-white text-ink-700 hover:border-brand-300 hover:text-brand-700`;
  }
}
