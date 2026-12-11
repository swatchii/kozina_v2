import { ChangeDetectionStrategy, Component, effect, input, signal } from '@angular/core';

/**
 * Recipe photo with a graceful fallback.
 *
 * <p>Images are vendored locally, decoded lazily and never stretched. If the file is missing or fails to load,
 * a neutral placeholder is shown instead of a broken-image icon. The caller owns the frame (size, rounding,
 * aspect ratio); this component only fills it.
 */
@Component({
  selector: 'app-recipe-photo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block h-full w-full' },
  template: `
    @if (src() && !failed()) {
      <img
        [src]="src()"
        [alt]="alt()"
        loading="lazy"
        decoding="async"
        class="h-full w-full object-cover"
        (error)="failed.set(true)"
      />
    } @else {
      <div
        class="grid h-full w-full place-items-center bg-gradient-to-br from-brand-50 via-sand-100 to-sand-200 text-brand-700/70"
        aria-hidden="true"
      >
        <svg viewBox="0 0 24 24" class="size-7" fill="none" stroke="currentColor" stroke-width="1.4">
          <path d="M4 11h16a8 8 0 0 1-16 0Z" stroke-linejoin="round" />
          <path d="M6 11c.4-2.8 2.6-5 5.4-5.4M12 19.5h3.5" stroke-linecap="round" />
        </svg>
      </div>
    }
  `,
})
export class RecipePhotoComponent {
  readonly src = input<string | null | undefined>(null);
  readonly alt = input.required<string>();
  readonly failed = signal(false);

  constructor() {
    // A new recipe can reuse the same component instance (detail modal), so clear the error state with the source.
    effect(() => {
      this.src();
      this.failed.set(false);
    });
  }
}
