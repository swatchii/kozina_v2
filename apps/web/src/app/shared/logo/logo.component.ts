import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-logo',
  imports: [RouterLink],
  template: `
    <a routerLink="/" class="group inline-flex items-center gap-2.5" aria-label="Kouzina">
      <span
        class="grid size-10 place-items-center rounded-2xl bg-brand-600 text-white shadow-[0_10px_22px_-14px_rgba(44,107,75,0.9)] transition group-hover:-rotate-3"
      >
        <svg viewBox="0 0 24 24" class="size-5" fill="none" aria-hidden="true">
          <path
            d="M12 20c4.2 0 7-2.9 7-6.6 0-2.5-1.2-4.6-3.1-6.3C14.4 5.7 13.4 4.3 13 3c-.7 1.7-.7 3.2.2 4.6-2.3.2-4.3 1.2-5.7 3C5.8 12.5 5 14.3 5 16c0 2.3 2.9 4 7 4Z"
            stroke="currentColor"
            stroke-width="1.6"
            stroke-linejoin="round"
          />
          <path d="M9 16c1.4-2.6 3.4-4.5 6-5.8" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
        </svg>
      </span>
      <span class="text-[20px] font-bold tracking-[-0.03em] text-ink-900">Kouzina</span>
    </a>
  `,
})
export class LogoComponent {}
