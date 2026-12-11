import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, of, switchMap } from 'rxjs';
import { I18nService } from '../../core/i18n/i18n.service';
import { Money } from '../../core/api/money';
import { SpendingService, Receipt } from '../../core/spending/spending.service';
import { DestroyRef } from '@angular/core';
@Component({
  selector: 'app-dining-purchases',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <section class="card mt-6 p-5">
    <h2 class="section-title">
      {{ i18n.t('spend.receipts') }} · {{ i18n.t('meal.mode.PREPARED') }}
    </h2>
    @if (error()) {
      <p class="error-banner mt-3" role="alert">{{ i18n.t('spend.error') }}</p>
    }
    @for (receipt of receipts(); track receipt.id) {
      <div
        class="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-sand-200 pt-4"
      >
        <div>
          <p class="font-semibold">{{ receipt.description }} · {{ money(receipt.total) }}</p>
          <p class="mt-2 text-sm">{{ receipt.quantity }} · {{ receipt.occurredOn }}</p>
        </div>
        <button type="button" class="back-link" [disabled]="busy()" (click)="voidReceipt(receipt)">
          {{ i18n.t('spend.void') }}
        </button>
      </div>
    }
  </section>`,
})
export class DiningPurchasesComponent {
  readonly planId = input.required<number>();
  readonly revision = input(0);
  readonly i18n = inject(I18nService);
  private readonly service = inject(SpendingService);
  private readonly destroy = inject(DestroyRef);
  private readonly refresh = signal(0);
  readonly busy = signal(false);
  readonly error = signal(false);
  private readonly selection = computed(() => ({
    id: this.planId(),
    revision: this.revision(),
    refresh: this.refresh(),
  }));
  readonly receipts = toSignal(
    toObservable(this.selection).pipe(
      switchMap((s) =>
        this.service.dining(s.id).pipe(
          catchError(() => {
            this.error.set(true);
            return of([] as Receipt[]);
          }),
        ),
      ),
    ),
    { initialValue: [] as Receipt[] },
  );
  voidReceipt(receipt: Receipt) {
    this.busy.set(true);
    this.error.set(false);
    this.service
      .void(receipt.id)
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.refresh.update((v) => v + 1);
        },
        error: () => {
          this.busy.set(false);
          this.error.set(true);
        },
      });
  }
  money(m: Money) {
    return new Intl.NumberFormat(this.i18n.locale(), {
      style: 'currency',
      currency: m.currency,
    }).format(m.amount / 100);
  }
}
