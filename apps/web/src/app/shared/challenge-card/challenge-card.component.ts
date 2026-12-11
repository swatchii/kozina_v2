import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Challenge } from '../../core/challenge/challenge.models';
import { formatMoney } from '../../core/api/money';
import { I18nService } from '../../core/i18n/i18n.service';

@Component({
  selector: 'app-challenge-card',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: ` <article class="challenge-card h-full">
    <div
      class="challenge-art"
      [class.challenge-art-warm]="challenge().id % 2 === 0"
      aria-hidden="true"
    >
      <svg viewBox="0 0 160 100" fill="none">
        <ellipse cx="80" cy="72" rx="60" ry="10" fill="currentColor" opacity=".08" />
        <path d="M32 47h96a48 38 0 0 1-96 0Z" fill="currentColor" opacity=".18" />
        <ellipse cx="80" cy="47" rx="48" ry="13" stroke="currentColor" stroke-width="2" />
        <path
          d="M60 30c-12-12 10-14 0-25M80 29c-12-12 10-14 0-25M100 30c-12-12 10-14 0-25"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
        /></svg
      ><span class="pill">{{ challenge().cookMinutes }} min</span>
    </div>
    <div class="flex flex-1 flex-col p-5">
      <p class="text-xs text-ink-700">
        {{ i18n.t('community.by', { name: challenge().authorName }) }}
      </p>
      <h2 class="mt-2 text-xl font-semibold tracking-tight">
        <a [routerLink]="['/app/challenges', challenge().id]" class="stretched-link">{{
          challenge().title
        }}</a>
      </h2>
      <p class="mt-2 line-clamp-2 text-sm leading-relaxed text-ink-700">
        {{ challenge().description }}
      </p>
      <div class="mt-5 grid grid-cols-2 gap-3 border-t border-sand-200 pt-4 text-xs">
        <div>
          <p class="text-ink-700">{{ i18n.t('community.target') }}</p>
          <p class="mt-1 text-base font-semibold" dir="ltr">
            {{ money(challenge().targetCostCentimes) }}
          </p>
          <p class="mt-1 text-ink-700">
            {{ challenge().servings }} {{ i18n.t('community.servings') }}
          </p>
        </div>
        <div>
          <p class="text-ink-700">{{ i18n.t('community.communityCost') }}</p>
          <p class="mt-1 text-base font-semibold" dir="ltr">
            {{
              challenge().averageCostPerServingCentimes === null
                ? '—'
                : money(challenge().averageCostPerServingCentimes!)
            }}
          </p>
          <p class="mt-1 text-ink-700">{{ i18n.t('community.perServing') }}</p>
        </div>
      </div>
      <div class="mt-auto flex items-center justify-between gap-2 pt-5 text-xs text-ink-700">
        <span>
          @if (challenge().averageRating !== null) {
            <span class="text-amber-700" aria-hidden="true">★</span>
            {{ challenge().averageRating!.toFixed(1) }} ·
            {{ i18n.t('community.trials', { n: challenge().trialCount }) }}
          } @else {
            {{ i18n.t('community.unrated') }}
          }
        </span>
        <span aria-hidden="true" class="text-xl text-brand-700 rtl:rotate-180">↗</span>
      </div>
    </div>
  </article>`,
})
export class ChallengeCardComponent {
  readonly challenge = input.required<Challenge>();
  readonly i18n = inject(I18nService);
  money(amount: number) {
    return formatMoney({ amount, currency: 'MAD' });
  }
}
