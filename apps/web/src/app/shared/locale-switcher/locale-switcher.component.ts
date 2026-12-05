import { Component, inject } from '@angular/core';
import { Locale } from '../../core/auth/auth.models';
import { I18nService } from '../../core/i18n/i18n.service';

@Component({
  selector: 'app-locale-switcher',
  template: `
    <div
      class="inline-flex items-center rounded-full border border-sand-200 bg-white/85 p-1 shadow-sm backdrop-blur"
      role="group"
      [attr.aria-label]="i18n.t('common.language')"
    >
      @for (option of options; track option.code) {
        <button
          type="button"
          class="rounded-full px-2.5 py-1 text-[11px] font-bold tracking-wide transition"
          [class]="i18n.locale() === option.code ? 'bg-brand-600 text-white shadow-sm' : 'text-ink-500 hover:text-brand-700'"
          [attr.aria-pressed]="i18n.locale() === option.code"
          [attr.aria-label]="i18n.t('locale.' + option.code)"
          (click)="i18n.setLocale(option.code)"
        >
          {{ option.label }}
        </button>
      }
    </div>
  `,
})
export class LocaleSwitcherComponent {
  readonly i18n = inject(I18nService);
  readonly options: { code: Locale; label: string }[] = [
    { code: 'fr', label: 'FR' },
    { code: 'ar', label: 'AR' },
    { code: 'en', label: 'EN' },
  ];
}
