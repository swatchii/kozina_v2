import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DestroyRef } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  PurchaseBody,
  PurchaseContext,
  SpendingService,
} from '../../core/spending/spending.service';
@Component({
  selector: 'app-purchase-entry',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<dialog
    #dialog
    class="m-auto w-[min(94vw,32rem)] rounded-3xl border border-sand-200 bg-white p-6 text-ink-900 shadow-xl backdrop:bg-black/40"
    (cancel)="closed.emit()"
    aria-labelledby="purchase-title"
  >
    <h2 id="purchase-title" class="section-title">{{ i18n.t('spend.record') }}</h2>
    <p class="mt-3 font-semibold">{{ context().label }}</p>
    <p class="mt-3 text-sm text-ink-700">{{ i18n.t('spend.note') }}</p>
    <form class="mt-5 space-y-4" [formGroup]="form" (ngSubmit)="submit()">
      <fieldset class="space-y-4" [disabled]="pending()">
        <label class="field-label block" for="purchase-amount"
          >{{ i18n.t('spend.amount')
          }}<input
            id="purchase-amount"
            class="field mt-2"
            type="number"
            min="0"
            max="10000000"
            step="0.01"
            formControlName="amount"
            required
            autofocus
        /></label>
        <label class="field-label block" for="purchase-quantity"
          >{{ i18n.t('spend.quantity') }} ({{ context().unit }})<input
            id="purchase-quantity"
            class="field mt-2"
            type="number"
            min="0.001"
            max="999999999"
            step="0.001"
            formControlName="quantity"
            required
        /></label>
        <label class="field-label block" for="purchase-date"
          >{{ i18n.t('spend.date')
          }}<input
            id="purchase-date"
            class="field mt-2"
            type="date"
            min="2000-01-01"
            [max]="today"
            formControlName="date"
            required
        /></label>
      </fieldset>
      @if (error()) {
        <p class="error-banner" role="alert">{{ i18n.t('spend.error') }}</p>
      }
      <div class="flex flex-wrap gap-3">
        <button class="btn-primary" type="submit" [disabled]="busy() || !calendarReady()">
          {{
            i18n.t(busy() ? 'spend.saving' : pending() ? 'spend.retry' : 'spend.save')
          }}</button><button
          class="btn-secondary"
          type="button"
          [disabled]="busy()"
          (click)="closed.emit()"
        >
          {{ i18n.t('spend.cancel') }}
        </button>
      </div>
    </form>
  </dialog>`,
})
export class PurchaseEntryComponent {
  readonly context = input.required<PurchaseContext>();
  readonly closed = output<void>();
  readonly saved = output<void>();
  readonly i18n = inject(I18nService);
  private readonly api = inject(SpendingService);
  private readonly destroy = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  today = '';
  readonly calendarReady = signal(false);
  readonly form = inject(FormBuilder).nonNullable.group({
    amount: [0, [Validators.required, Validators.min(0), Validators.max(10000000)]],
    quantity: [1, [Validators.required, Validators.min(0.001), Validators.max(999999999)]],
    date: [this.today, Validators.required],
  });
  readonly busy = signal(false);
  readonly error = signal(false);
  readonly pending = signal(false);
  private body: PurchaseBody | null = null;
  constructor() {
    this.api
      .context()
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (context) => {
          this.today = context.today;
          this.form.controls.date.setValue(context.today);
          this.calendarReady.set(true);
        },
        error: () => this.error.set(true),
      });
    afterNextRender(() => {
      this.form.patchValue({
        amount: this.context().estimatedCentimes / 100,
        quantity: this.context().quantity || 1,
      });
      this.dialog().nativeElement.showModal();
    });
  }
  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy() || !this.calendarReady()) return;
    const value = this.form.getRawValue();
    this.body ??= {
      idempotencyKey: crypto.randomUUID(),
      totalCentimes: Math.round(value.amount * 100),
      quantity: value.quantity,
      occurredOn: value.date,
    };
    this.busy.set(true);
    this.pending.set(true);
    this.error.set(false);
    this.api
      .record(this.context(), this.body)
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.saved.emit();
        },
        error: () => {
          this.busy.set(false);
          this.error.set(true);
        },
      });
  }
}
