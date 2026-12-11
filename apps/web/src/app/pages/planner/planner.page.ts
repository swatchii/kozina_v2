import { DiningPurchasesComponent } from '../../shared/dining-purchases/dining-purchases.component';
import { PurchaseEntryComponent } from '../../shared/purchase-entry/purchase-entry.component';
import { PurchaseContext } from '../../core/spending/spending.service';
import { Component, OnInit, computed, inject, signal } from '@angular/core';

import { RouterLink, ActivatedRoute } from '@angular/router';
import { Observable } from 'rxjs';
import { apiErrorMessage } from '../../core/api/api-error';
import { formatMoney } from '../../core/api/money';
import { HouseholdService } from '../../core/household/household.service';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  ALL_SLOTS,
  MealSlot,
  Plan,
  PlanMeal,
  PlanShortfallOption,
  PlanSummary,
  PlanSubstitution,
  RecipeDetail,
  RestaurantSuggestion,
} from '../../core/plan/plan.models';
import { PlanService } from '../../core/plan/plan.service';
import { RecipePhotoComponent } from '../../shared/recipe-photo/recipe-photo.component';

interface DayColumn {
  date: string;
  meals: (PlanMeal | null)[];
}

@Component({
  selector: 'app-planner-page',
  imports: [RouterLink, RecipePhotoComponent, PurchaseEntryComponent, DiningPurchasesComponent],
  template: `
    <div class="space-y-6">
      <header class="rise">
        <p class="eyebrow">{{ i18n.t('nav.planner') }}</p>
        <h1
          class="mt-1.5 text-[1.9rem] leading-tight font-bold tracking-[-0.035em] text-ink-900 sm:text-4xl"
        >
          {{ i18n.t('plan.title') }}
        </h1>
        <p class="mt-2 max-w-2xl text-sm leading-relaxed text-ink-700/80">
          {{ i18n.t('plan.sub') }}
        </p>
      </header>

      @if (error()) {
        <div
          role="alert"
          class="rounded-2xl border border-red-200 bg-red-50 px-5 py-4 text-[13px] font-medium text-red-700"
        >
          {{ error() }}
        </div>
      }

      <!-- Generator -->
      <section class="card space-y-4 p-6">
        <h2 class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
          {{ i18n.t('plan.new') }}
        </h2>

        <div class="rounded-2xl border border-brand-200 bg-brand-50/40 p-4">
          <label class="flex items-start gap-2.5 text-sm">
            <input
              type="checkbox"
              class="mt-0.5"
              [checked]="studentMode()"
              (change)="setStudentMode($any($event.target).checked)"
            />
            <span>
              <span class="font-semibold text-ink-900">Mode Budget Ã‰tudiant</span>
              <span class="mt-0.5 block text-[12px] leading-relaxed text-ink-600"
                >Plan court (1â€“3 jours) avec budget total fixe. Le budget ne se multiplie jamais
                par le nombre de jours.</span
              >
            </span>
          </label>
          @if (studentMode()) {
            <div class="mt-4 grid gap-3 sm:grid-cols-3">
              <label class="block text-sm">
                <span class="text-[12px] font-semibold text-ink-700">DurÃ©e</span>
                <select
                  class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                  [value]="days()"
                  (change)="days.set(+$any($event.target).value)"
                >
                  <option [value]="1">1 jour</option>
                  <option [value]="2">2 jours</option>
                  <option [value]="3">3 jours</option>
                </select>
              </label>
              <label class="block text-sm">
                <span class="text-[12px] font-semibold text-ink-700">Budget total (MAD)</span>
                <select
                  class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                  [value]="studentBudgetPreset()"
                  (change)="setStudentBudgetPreset($any($event.target).value)"
                >
                  <option value="100">100 MAD (total)</option>
                  <option value="150">150 MAD (total)</option>
                  <option value="custom">PersonnalisÃ©</option>
                </select>
              </label>
              <label class="block text-sm">
                <span class="text-[12px] font-semibold text-ink-700">Budget personnalisÃ©</span>
                <input
                  type="number"
                  min="20"
                  max="1000"
                  step="5"
                  class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
                  [disabled]="studentBudgetPreset() !== 'custom'"
                  [value]="studentBudgetMad()"
                  (input)="studentBudgetMad.set(+$any($event.target).value)"
                />
              </label>
            </div>
            <p class="mt-3 text-[12px] text-ink-600">
              Budget sÃ©lectionnÃ© :
              <strong dir="ltr">{{ effectiveStudentBudget() }} MAD</strong> total pour
              {{ days() }} jour(s), {{ servings() }} personne(s).
            </p>
          }
        </div>

        <div class="grid gap-4 sm:grid-cols-4">
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.start') }}</span>
            <input
              type="date"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="startsOn()"
              (input)="startsOn.set($any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.days') }}</span>
            <input
              type="number"
              min="1"
              [max]="studentMode() ? 3 : 31"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="days()"
              (input)="days.set(+$any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">Personnes</span>
            <input
              type="number"
              min="1"
              max="20"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="servings()"
              (input)="servings.set(+$any($event.target).value)"
            />
          </label>
          <label class="block text-sm">
            <span class="text-[12px] font-semibold text-ink-700">{{
              i18n.t('plan.maxMinutes')
            }}</span>
            <input
              type="number"
              min="10"
              max="180"
              step="5"
              class="mt-1 w-full rounded-xl border border-sand-200 bg-white px-3 py-2"
              [value]="maxMinutes()"
              (input)="maxMinutes.set(+$any($event.target).value)"
            />
          </label>
        </div>
        <fieldset>
          <legend class="text-[12px] font-semibold text-ink-700">{{ i18n.t('plan.slots') }}</legend>
          <div class="mt-2 flex flex-wrap gap-2">
            @for (slot of allSlots; track slot) {
              <button
                type="button"
                class="rounded-full border px-3 py-1.5 text-xs font-semibold transition"
                [class.border-brand-300]="slots().includes(slot)"
                [class.bg-brand-50]="slots().includes(slot)"
                [class.text-brand-700]="slots().includes(slot)"
                [class.border-sand-200]="!slots().includes(slot)"
                [class.text-ink-600]="!slots().includes(slot)"
                [attr.aria-pressed]="slots().includes(slot)"
                (click)="toggleSlot(slot)"
              >
                {{ i18n.t('slot.' + slot) }}
              </button>
            }
          </div>
        </fieldset>
        <div class="rounded-2xl bg-sand-50 px-4 py-3">
          <label class="flex items-start gap-2.5 text-sm">
            <input
              type="checkbox"
              class="mt-0.5"
              [checked]="singleStore()"
              (change)="singleStore.set($any($event.target).checked)"
            />
            <span>
              <span class="font-semibold text-ink-800">{{ i18n.t('plan.singleStore') }}</span>
              <span class="mt-0.5 block text-[12px] leading-relaxed text-ink-600">{{
                i18n.t('plan.singleStoreHint')
              }}</span>
            </span>
          </label>
        </div>
        <label class="block mt-2">
          <span class="text-xs font-semibold tracking-wide text-ink-700 uppercase"
            >Repas au restaurant / semaine (optionnel)</span
          >
          <input
            class="input-field mt-1.5 !max-w-[10rem]"
            type="number"
            min="0"
            max="7"
            [value]="restaurantMealsPerWeek()"
            (input)="restaurantMealsPerWeek.set(+$any($event.target).value || 0)"
          />
          <span class="mt-1 block text-[12px] text-ink-500"
            >0 = tout maison. Les crÃ©neaux resto sont rÃ©servÃ©s (Ã  choisir), sans restaurant/prix
            inventÃ©.</span
          >
        </label>
        <button
          type="button"
          class="rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:opacity-60"
          [disabled]="busy() || slots().length === 0"
          (click)="generate()"
        >
          {{ busy() ? i18n.t('plan.generating') : i18n.t('plan.generate') }}
        </button>
      </section>

      <!-- History -->
      @if (history().length > 0) {
        <section class="card flex flex-wrap items-center gap-3 p-4">
          <label class="text-[12px] font-semibold text-ink-700" for="plan-select">{{
            i18n.t('plan.history')
          }}</label>
          <select
            id="plan-select"
            class="min-w-0 flex-1 rounded-xl border border-sand-200 bg-white px-3 py-2 text-sm"
            [value]="plan()?.id ?? ''"
            (change)="open(+$any($event.target).value)"
          >
            @for (p of history(); track p.id) {
              <option [value]="p.id">
                {{ p.name }} Â· {{ p.startsOn }} â†’ {{ p.endsOn }} Â· {{ money(p.estimatedTotal)
                }}{{ p.status === 'ACTIVE' ? ' â˜…' : '' }}
              </option>
            }
          </select>
        </section>
      }

      @if (plan(); as p) {
        <!-- Totals -->
        <section class="card space-y-4 p-6">
          <div class="flex flex-wrap items-center gap-3">
            <h2 class="text-lg font-bold text-ink-900">{{ p.name }}</h2>
            <span
              class="rounded-full px-3 py-1 text-[11px] font-semibold"
              [class.bg-green-50]="p.feasibility === 'FEASIBLE'"
              [class.text-green-700]="p.feasibility === 'FEASIBLE'"
              [class.bg-amber-50]="p.feasibility === 'FEASIBLE_WITH_WARNINGS'"
              [class.text-amber-700]="p.feasibility === 'FEASIBLE_WITH_WARNINGS'"
              [class.bg-red-50]="p.feasibility === 'INFEASIBLE'"
              [class.text-red-700]="p.feasibility === 'INFEASIBLE'"
            >
              {{ i18n.t('plan.feas.' + p.feasibility) }}
            </span>
            @if (p.status === 'ACTIVE') {
              <span
                class="rounded-full bg-brand-50 px-3 py-1 text-[11px] font-semibold text-brand-700"
                >{{ i18n.t('plan.active') }}</span
              >
            }
            <div class="ms-auto flex flex-wrap gap-2">
              @if (p.status !== 'ACTIVE') {
                <button
                  type="button"
                  class="rounded-xl border border-sand-200 bg-white px-3 py-1.5 text-xs font-semibold text-ink-700 hover:border-brand-200"
                  [disabled]="busy()"
                  (click)="run(planService.activate(p.id))"
                >
                  {{ i18n.t('plan.activate') }}
                </button>
              }
              <button
                type="button"
                class="rounded-xl border border-sand-200 bg-white px-3 py-1.5 text-xs font-semibold text-ink-700 hover:border-brand-200"
                [disabled]="busy()"
                (click)="run(planService.regenerate(p.id))"
              >
                {{ i18n.t('plan.regenerate') }}
              </button>
              <a
                class="rounded-xl bg-brand-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-700"
                [routerLink]="['/app/shopping']"
                [queryParams]="{ planId: p.id }"
                >{{ i18n.t('plan.shopping') }}</a
              >
            </div>
          </div>

          <dl class="grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
            @for (row of totals(p); track row.key) {
              <div class="rounded-2xl bg-sand-50 px-4 py-3">
                <dt class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                  {{ i18n.t(row.key) }}
                </dt>
                <dd class="mt-1 font-semibold text-ink-900" dir="ltr">{{ row.value }}</dd>
              </div>
            }
          </dl>
          <p class="text-[11px] leading-relaxed text-ink-500">{{ i18n.t('plan.totalHint') }}</p>

          @if (p.shortfall; as shortfall) {
            <div class="rounded-2xl border border-red-200 bg-red-50/70 p-4">
              <h3 class="text-sm font-bold text-red-800">{{ i18n.t('plan.shortfall') }}</h3>
              <p class="mt-1 text-[12px] text-red-700">
                {{ i18n.t('plan.shortfall.increase', { amount: money(shortfall.gap) }) }} Â·
                {{ i18n.t('plan.total') }} {{ money(shortfall.plan) }} /
                {{ i18n.t('plan.available') }} {{ money(shortfall.available) }}
              </p>
              <p class="mt-1 text-[11px] text-red-700/80">{{ i18n.t('plan.shortfallHint') }}</p>
              <ul class="mt-2 space-y-1.5">
                @for (option of shortfall.options; track $index) {
                  <li class="rounded-xl bg-white/70 px-3 py-2 text-[12px] text-red-800">
                    {{ shortfallText(option) }}
                  </li>
                }
              </ul>
            </div>
          }

          @if (p.substitutions.length > 0) {
            <div class="rounded-2xl border border-brand-200 bg-brand-50/60 p-4">
              <h3 class="text-sm font-bold text-brand-800">{{ i18n.t('plan.substitutions') }}</h3>
              <ul class="mt-2 space-y-1 text-[12px] text-brand-800">
                @for (s of p.substitutions; track $index) {
                  <li>{{ substitutionText(s) }}</li>
                }
              </ul>
            </div>
          }

          @if (p.warnings.length > 0) {
            <ul class="space-y-1.5">
              @for (w of p.warnings; track w.code) {
                <li class="rounded-xl bg-amber-50 px-3 py-2 text-[12px] text-amber-800">
                  {{ warnText(w) }}
                </li>
              }
            </ul>
          }
        </section>

        <!-- Week grid -->
        <section
          class="grid gap-4 md:grid-cols-2 xl:grid-cols-3"
          [attr.aria-label]="i18n.t('plan.grid')"
        >
          @for (day of grid(); track day.date) {
            <article class="card space-y-3 p-4">
              <h3 class="text-sm font-bold text-ink-900">{{ dayLabel(day.date) }}</h3>
              @for (meal of day.meals; track $index) {
                @if (meal) {
                  <div
                    class="overflow-hidden rounded-2xl border border-sand-200/80 bg-white"
                    [class.border-brand-300]="meal.locked"
                  >
                    @if (meal.mealType === 'DINING_OUT' && meal.diningOut) {
                      <div
                        class="flex aspect-[16/9] w-full items-center justify-center bg-sand-100 text-xs font-semibold tracking-widest text-ink-500 uppercase"
                      >
                        Restaurant
                      </div>
                    } @else {
                      <button
                        type="button"
                        class="block aspect-[16/9] w-full"
                        [attr.aria-label]="
                          i18n.t('recipe.view') + ' : ' + (meal.recipe?.name || '')
                        "
                        (click)="showRecipe(meal)"
                      >
                        <app-recipe-photo
                          [src]="meal.recipe?.imageUrl || null"
                          [alt]="i18n.t('recipe.photoAlt', { name: meal.recipe?.name || '' })"
                        />
                      </button>
                    }
                    <div class="p-3">
                      <p class="text-[10px] font-bold tracking-[0.12em] text-ink-500 uppercase">
                        {{ i18n.t('slot.' + meal.slot) }}
                      </p>
                      @if (meal.mealType === 'DINING_OUT' && meal.diningOut) {
                        <p class="mt-0.5 text-sm font-semibold text-ink-900">
                          {{ meal.diningOut.name || 'Restaurant Ã  choisir' }}
                        </p>
                        <p class="mt-0.5 text-[11px] text-ink-500">
                          {{
                            meal.diningOut.cuisine ||
                              (meal.diningOut.name
                                ? 'Restaurant'
                                : 'CrÃ©neau rÃ©servÃ© Â· sÃ©lectionnez un restaurant')
                          }}
                          @if (meal.diningOut.address) {
                            Â· {{ meal.diningOut.address }}
                          }
                        </p>
                        <p class="mt-0.5 text-[11px] text-ink-600">
                          @if (meal.diningOut.name) {
                            Manger dehors Â· <span dir="ltr">{{ money(meal.estimatedCost) }}</span>
                          } @else {
                            Ã€ confirmer (budget mis Ã  jour aprÃ¨s choix)
                          }
                          @if (meal.recipe) {
                            <span class="text-ink-400">(vs {{ meal.recipe.name }})</span>
                          }
                        </p>
                      } @else {
                        <button
                          type="button"
                          class="mt-0.5 text-start text-sm font-semibold text-ink-900 hover:text-brand-700"
                          (click)="showRecipe(meal)"
                        >
                          {{ meal.recipe?.name }}
                        </button>
                        <p class="mt-0.5 text-[11px] text-ink-500">
                          {{ meal.recipe?.totalMinutes }} {{ i18n.t('plan.min') }} Â·
                          <span dir="ltr">{{ money(meal.estimatedCost) }}</span>
                        </p>
                      }
                      <div class="mt-2 flex flex-wrap items-center gap-1.5">
                        <div
                          class="flex items-center rounded-lg border border-sand-200"
                          [attr.aria-label]="i18n.t('plan.servings')"
                        >
                          <button
                            type="button"
                            class="px-2 py-0.5 text-sm"
                            [disabled]="busy() || meal.servings <= 1"
                            [attr.aria-label]="i18n.t('plan.fewer')"
                            (click)="run(planService.setServings(p.id, meal.id, meal.servings - 1))"
                          >
                            âˆ’
                          </button>
                          <span class="px-1.5 text-xs font-semibold">{{ meal.servings }}</span>
                          <button
                            type="button"
                            class="px-2 py-0.5 text-sm"
                            [disabled]="busy() || meal.servings >= 20"
                            [attr.aria-label]="i18n.t('plan.more')"
                            data-testid="increase-meal-servings"
                            [attr.aria-label]="i18n.t('groceries.portions') + ' +1'"
                            (click)="run(planService.setServings(p.id, meal.id, meal.servings + 1))"
                          >
                            +
                          </button>
                        </div>
                        <button
                          type="button"
                          class="rounded-lg border border-sand-200 px-2 py-0.5 text-[11px] font-semibold text-ink-700"
                          [disabled]="busy()"
                          [attr.aria-pressed]="meal.locked"
                          (click)="run(planService.lockMeal(p.id, meal.id, !meal.locked))"
                        >
                          {{ meal.locked ? i18n.t('plan.unlock') : i18n.t('plan.lock') }}
                        </button>
                        @if (!meal.locked) {
                          <button
                            type="button"
                            class="rounded-lg border border-sand-200 px-2 py-0.5 text-[11px] font-semibold text-ink-700"
                            [disabled]="busy()"
                            (click)="run(planService.replaceMeal(p.id, meal.id))"
                          >
                            {{ i18n.t('plan.replace') }}
                          </button>
                        }
                        @if (meal.mealType === 'DINING_OUT') {
                          <button
                            type="button"
                            class="btn-secondary !px-2 !py-1 !text-xs"
                            (click)="recordDining(meal)"
                          >
                            {{ i18n.t('spend.record') }}
                          </button>
                          @if (meal.diningOut?.name) {
                            <button
                              type="button"
                              class="rounded-lg border border-amber-300 bg-amber-50 px-2 py-0.5 text-[11px] font-semibold text-amber-800"
                              [disabled]="busy()"
                              (click)="undoEatOut(meal)"
                            >
                              Annuler
                            </button>
                          } @else {
                            <button
                              type="button"
                              class="rounded-lg border border-brand-300 bg-brand-50 px-2 py-0.5 text-[11px] font-semibold text-brand-800"
                              [disabled]="busy()"
                              (click)="openRestaurants(meal)"
                            >
                              Choisir un restaurant
                            </button>
                          }
                        } @else {
                          <button
                            type="button"
                            class="rounded-lg border border-sand-200 px-2 py-0.5 text-[11px] font-semibold text-ink-700"
                            [disabled]="busy()"
                            (click)="openRestaurants(meal)"
                          >
                            Manger dehors
                          </button>
                        }
                      </div>
                    </div>
                  </div>
                }
              }
            </article>
          }
        </section>
      } @else if (!loading() && history().length === 0) {
        <p class="card p-6 text-sm text-ink-500">{{ i18n.t('plan.empty') }}</p>
      }

      <!-- Recipe detail -->
      @if (restaurantMeal(); as rm) {
        <div
          class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4"
          (click)="closeRestaurants()"
        >
          <section
            role="dialog"
            aria-modal="true"
            class="flex max-h-[88vh] w-full max-w-3xl flex-col overflow-hidden rounded-3xl bg-white"
            (click)="$event.stopPropagation()"
          >
            <div class="flex items-start justify-between gap-3 border-b border-sand-200 p-5">
              <div>
                <p class="text-[10px] font-bold tracking-[0.14em] text-ink-500 uppercase">
                  MANGER DEHORS
                </p>
                <h2 class="mt-1 font-display text-xl text-ink-900">
                  {{ rm.recipe?.name || 'Repas' }}
                </h2>
                <p class="mt-1 text-sm text-ink-600">
                  Restaurants rÃ©els (OpenStreetMap). Notes/photos/prix souvent indisponibles,
                  jamais inventÃ©s.
                </p>
              </div>
              <button
                type="button"
                class="rounded-lg border border-sand-200 px-2 py-1 text-xs font-semibold text-ink-600"
                (click)="closeRestaurants()"
              >
                Ã—
              </button>
            </div>
            <div class="space-y-4 overflow-y-auto p-5">
              <div class="rounded-xl border border-sand-200 bg-sand-50 p-3">
                <p class="text-xs font-semibold text-ink-800">Lieu</p>
                <div class="mt-2 flex flex-wrap gap-2">
                  <button
                    type="button"
                    class="btn-secondary !px-3 !py-1.5 !text-xs"
                    [class.!bg-brand-50]="locationMode() === 'city'"
                    (click)="setLocationMode('city')"
                  >
                    Ville / quartier
                  </button>
                  <button
                    type="button"
                    class="btn-secondary !px-3 !py-1.5 !text-xs"
                    [class.!bg-brand-50]="locationMode() === 'geo'"
                    (click)="useMyLocation()"
                    [disabled]="restaurantsLoading()"
                  >
                    Utiliser ma position
                  </button>
                  <button
                    type="button"
                    class="btn-secondary !px-3 !py-1.5 !text-xs"
                    [class.!bg-brand-50]="locationMode() === 'manual'"
                    (click)="setLocationMode('manual')"
                  >
                    Lat/Lon (avancÃ©)
                  </button>
                </div>
                @if (locationMode() === 'city') {
                  <div class="mt-3 flex flex-wrap gap-2">
                    @for (c of presetCities; track c) {
                      <button
                        type="button"
                        class="rounded-full border border-sand-300 px-2.5 py-1 text-xs text-ink-700 hover:bg-white"
                        (click)="pickPresetCity(c)"
                      >
                        {{ c }}
                      </button>
                    }
                  </div>
                  <div class="mt-3 flex flex-wrap gap-2">
                    <input
                      class="input-field !max-w-sm"
                      type="text"
                      placeholder="Ville ou quartier (ex: Safi, Maarif Casablanca)"
                      [value]="cityQuery()"
                      (input)="cityQuery.set($any($event.target).value)"
                    />
                    <button
                      type="button"
                      class="btn-primary"
                      (click)="geocodeCity()"
                      [disabled]="restaurantsLoading()"
                    >
                      Rechercher le lieu
                    </button>
                  </div>
                  @if (geocodeResults().length > 0) {
                    <div class="mt-2 space-y-1">
                      @for (g of geocodeResults(); track g.displayName) {
                        <button
                          type="button"
                          class="block w-full rounded-lg border border-sand-200 bg-white px-3 py-2 text-left text-xs text-ink-700 hover:border-brand-300"
                          (click)="selectGeocodedLocation(g)"
                        >
                          {{ g.displayName }}
                        </button>
                      }
                    </div>
                  }
                }
                @if (locationMode() === 'manual') {
                  <div class="mt-3 flex flex-wrap gap-2">
                    <input
                      class="input-field !w-36"
                      type="text"
                      placeholder="Latitude"
                      [value]="manualLat()"
                      (input)="manualLat.set($any($event.target).value)"
                    />
                    <input
                      class="input-field !w-36"
                      type="text"
                      placeholder="Longitude"
                      [value]="manualLon()"
                      (input)="manualLon.set($any($event.target).value)"
                    />
                    <button
                      type="button"
                      class="btn-primary"
                      (click)="searchRestaurantsByManual()"
                      [disabled]="restaurantsLoading()"
                    >
                      Chercher
                    </button>
                  </div>
                }
                @if (selectedLocationLabel()) {
                  <p class="mt-2 text-xs text-ink-600">
                    Lieu sÃ©lectionnÃ© :
                    <span class="font-semibold">{{ selectedLocationLabel() }}</span>
                  </p>
                }
              </div>

              <div class="flex flex-wrap gap-2 items-center">
                <input
                  class="input-field !max-w-xs"
                  type="text"
                  placeholder="Filtre nom/cuisine"
                  [value]="restaurantQuery()"
                  (input)="restaurantQuery.set($any($event.target).value)"
                />
                <input
                  class="input-field !max-w-xs"
                  type="text"
                  placeholder="Cuisine (ex: moroccan)"
                  [value]="restaurantCuisine()"
                  (input)="restaurantCuisine.set($any($event.target).value)"
                />
                <button
                  type="button"
                  class="btn-secondary"
                  (click)="retryRestaurantSearch()"
                  [disabled]="restaurantsLoading()"
                >
                  Actualiser
                </button>
                <div class="ml-auto flex rounded-lg border border-sand-200 overflow-hidden">
                  <button
                    type="button"
                    class="px-3 py-1.5 text-xs font-semibold"
                    [class.bg-brand-600]="restaurantView() === 'list'"
                    [class.text-white]="restaurantView() === 'list'"
                    (click)="setRestaurantView('list')"
                  >
                    Liste
                  </button>
                  <button
                    type="button"
                    class="px-3 py-1.5 text-xs font-semibold"
                    [class.bg-brand-600]="restaurantView() === 'map'"
                    [class.text-white]="restaurantView() === 'map'"
                    (click)="setRestaurantView('map')"
                  >
                    Carte
                  </button>
                </div>
              </div>
              @if (restaurantView() === 'map') {
                <div class="rounded-xl border border-sand-200 overflow-hidden">
                  <div class="relative">
                    <div id="kouzina-resto-map" style="height: 280px; width: 100%;"></div>
                    @if (mapError()) {
                      <div
                        class="absolute inset-0 flex flex-col items-center justify-center gap-2 bg-sand-50 px-6 text-center"
                      >
                        <p class="text-sm font-semibold text-ink-900">Carte indisponible</p>
                        <p class="text-xs text-ink-600">{{ mapError() }}</p>
                        <button
                          type="button"
                          class="btn-secondary !px-3 !py-1.5 !text-xs"
                          (click)="retryMap()"
                        >
                          RÃ©essayer la carte
                        </button>
                        <p class="text-[11px] text-ink-500">
                          La liste des restaurants reste disponible.
                        </p>
                      </div>
                    } @else if (mapLoading()) {
                      <div class="absolute inset-0 flex items-center justify-center bg-sand-50/70">
                        <p class="text-xs font-semibold text-ink-600">Chargement de la carte...</p>
                      </div>
                    }
                  </div>
                  <p class="px-3 py-2 text-[11px] text-ink-500">
                    Carte OpenStreetMap (rÃ©elle) Â· lieu :
                    {{ selectedLocationLabel() || 'non dÃ©fini' }} Â· rayon : 3 km Â·
                    {{ restaurants().length }} rÃ©sultat(s). Cliquez un marqueur pour mettre en
                    Ã©vidence le restaurant.
                  </p>
                  @if (mapTileNotice()) {
                    <p
                      class="border-t border-amber-200 bg-amber-50 px-3 py-2 text-[11px] text-amber-800"
                    >
                      {{ mapTileNotice() }}
                    </p>
                  }
                </div>
              }

              <div class="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-ink-800">
                <p>
                  <span class="font-semibold">CoÃ»t maison estimÃ© :</span>
                  <span dir="ltr">{{ money(rm.estimatedCost) }}</span> ({{ rm.servings }} pers.).
                </p>
                <div class="mt-2 flex flex-wrap items-center gap-2">
                  <label class="text-xs font-semibold text-ink-700"
                    >CoÃ»t resto estimÃ© / personne (MAD)</label
                  >
                  <input
                    class="input-field !w-32"
                    type="number"
                    min="0"
                    step="1"
                    [value]="eatOutPerPerson()"
                    (input)="eatOutPerPerson.set($any($event.target).value)"
                  />
                  <span class="text-xs text-ink-600"
                    >Total = {{ (+(eatOutPerPerson() || '0') * (rm.servings || 1)).toFixed(2) }} MAD
                    (estimÃ©, Ã  confirmer)</span
                  >
                </div>
                <p class="mt-1 text-[11px] text-ink-500">
                  Le prix rÃ©el du restaurant n'est pas fourni par OSM. Saisissez votre estimation
                  avant de confirmer.
                </p>
              </div>

              @if (restaurantsNotice()) {
                <div
                  class="rounded-lg border border-sand-200 bg-sand-50 px-3 py-2 text-sm text-ink-700 flex flex-wrap items-center gap-2"
                >
                  <span>{{ restaurantsNotice() }}</span>
                  <button
                    type="button"
                    class="underline font-semibold"
                    (click)="retryRestaurantSearch()"
                  >
                    RÃ©essayer
                  </button>
                </div>
              }
              @if (restaurantsLoading()) {
                <p class="text-sm text-ink-500">Chargement...</p>
              }
              @for (r of restaurants(); track r.externalId) {
                <article
                  class="rounded-2xl border p-4 cursor-pointer"
                  [attr.data-restaurant-id]="r.externalId"
                  [class.border-brand-500]="highlightedRestaurantId() === r.externalId"
                  [class.bg-brand-50]="highlightedRestaurantId() === r.externalId"
                  [class.border-sand-200]="highlightedRestaurantId() !== r.externalId"
                  (click)="highlightRestaurant(r.externalId)"
                >
                  <div class="flex flex-wrap items-start justify-between gap-3">
                    <div class="flex gap-3">
                      @if (r.photoUrl) {
                        <img
                          [src]="r.photoUrl"
                          alt="Photo restaurant"
                          class="h-20 w-20 rounded-xl object-cover border border-sand-200"
                          loading="lazy"
                        />
                      } @else {
                        <div
                          class="flex h-20 w-20 items-center justify-center rounded-xl border border-sand-200 bg-sand-50 px-1 text-center text-[10px] font-semibold text-ink-400"
                          title="Aucune photo rÃ©elle disponible"
                        >
                          Sans photo
                        </div>
                      }
                      <div>
                        <p class="font-semibold text-ink-900">{{ r.name }}</p>
                        <p class="mt-0.5 text-xs text-ink-500">
                          {{ r.cuisine || 'Cuisine non prÃ©cisÃ©e' }}
                          @if (r.distanceMeters != null) {
                            Â· {{ ((r.distanceMeters || 0) / 1000).toFixed(1) }} km
                          }
                          @if (r.openingHours) {
                            Â· {{ r.openingHours }}
                          }
                        </p>
                        @if (r.address) {
                          <p class="mt-1 text-xs text-ink-600">{{ r.address }}</p>
                        }
                        @if (r.phone) {
                          <p class="mt-1 text-xs text-ink-600">{{ r.phone }}</p>
                        }
                        <p class="mt-1 text-[11px] text-ink-400">
                          Source : {{ r.source }} (donnÃ©es rÃ©elles) Â· note/photo/prix : non
                          fournis sauf source
                        </p>
                      </div>
                    </div>
                    <div class="flex flex-wrap gap-2">
                      <a
                        class="btn-secondary !px-3 !py-1.5 !text-xs"
                        [href]="mapsLink(r)"
                        target="_blank"
                        rel="noopener"
                        >ItinÃ©raire</a
                      >
                      <button
                        type="button"
                        class="btn-secondary !px-3 !py-1.5 !text-xs"
                        (click)="favorite(r)"
                      >
                        Favori
                      </button>
                      <button
                        type="button"
                        class="btn-primary !px-3 !py-1.5 !text-xs"
                        [disabled]="busy()"
                        (click)="eatOut(r)"
                      >
                        Confirmer manger dehors
                      </button>
                    </div>
                  </div>
                </article>
              }
            </div>
          </section>
        </div>
      }

      @if (recipe(); as r) {
        <div
          class="fixed inset-0 z-30 flex items-end justify-center bg-ink-900/30 p-4 sm:items-center"
          (click)="recipe.set(null)"
        >
          <section
            role="dialog"
            aria-modal="true"
            [attr.aria-label]="r.name"
            class="card max-h-[85dvh] w-full max-w-lg overflow-y-auto p-6"
            (click)="$event.stopPropagation()"
          >
            @if (r.image; as image) {
              <figure class="mb-4 overflow-hidden rounded-xl border border-sand-200/60">
                <div class="aspect-[16/9]">
                  <app-recipe-photo
                    [src]="image.url"
                    [alt]="i18n.t('recipe.photoAlt', { name: r.name })"
                  />
                </div>
                <figcaption class="bg-sand-50 px-3 py-2 text-[10px] leading-snug text-ink-500">
                  {{ i18n.t('recipe.photoCredit') }}
                  <a
                    [href]="image.sourceUrl"
                    target="_blank"
                    rel="noopener noreferrer nofollow"
                    class="underline decoration-dotted underline-offset-2 hover:text-brand-700"
                    >{{ image.credit }}</a
                  >
                  Â·
                  <a
                    [href]="image.licenseUrl"
                    target="_blank"
                    rel="noopener noreferrer nofollow"
                    class="underline decoration-dotted underline-offset-2 hover:text-brand-700"
                    >{{ image.license }}</a
                  >
                </figcaption>
              </figure>
            }
            <div class="flex items-start gap-3">
              <div>
                <h2 class="text-lg font-bold text-ink-900">{{ r.name }}</h2>
                <p class="mt-1 text-[12px] text-ink-500">
                  {{ r.totalMinutes }} {{ i18n.t('plan.min') }} Â· {{ r.dietaryTags.join(', ') }}
                </p>
              </div>
              <button
                type="button"
                class="ms-auto rounded-lg border border-sand-200 px-2 py-1 text-xs"
                (click)="recipe.set(null)"
              >
                {{ i18n.t('common.close') }}
              </button>
            </div>
            @if (r.description) {
              <p class="mt-3 text-sm text-ink-700">{{ r.description }}</p>
            }
            <p class="mt-3 text-[12px] font-semibold text-ink-700">
              {{ i18n.t('recipe.costPerServing') }}:
              <span dir="ltr">{{
                r.costPerServing ? money(r.costPerServing) : i18n.t('recipe.noPrice')
              }}</span>
            </p>
            <h3 class="mt-4 text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
              {{ i18n.t('recipe.ingredients') }} ({{ i18n.t('recipe.perServing') }})
            </h3>
            <ul class="mt-2 space-y-1 text-sm">
              @for (ing of r.ingredients; track ing.ingredientId) {
                <li class="flex justify-between gap-3">
                  <span
                    >{{ ing.name }}
                    @if (!ing.priced) {
                      <span class="text-[10px] text-amber-700">
                        Â· {{ i18n.t('recipe.noPrice') }}</span
                      >
                    }
                  </span>
                  <span class="text-ink-500" dir="ltr">{{ ing.quantity }} {{ ing.unit }}</span>
                </li>
              }
            </ul>
            <h3 class="mt-4 text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">
              {{ i18n.t('recipe.steps') }}
            </h3>
            <ol class="mt-2 list-decimal space-y-1.5 ps-5 text-sm text-ink-700">
              @for (step of r.steps; track step.position) {
                <li>{{ step.instruction }}</li>
              }
            </ol>
          </section>
        </div>
      }
    </div>
    @if (plan(); as receiptsPlan) {
      <app-dining-purchases [planId]="receiptsPlan.id" [revision]="receiptRevision()" />
    }
    @if (purchaseContext(); as context) {
      <app-purchase-entry
        [context]="context"
        (closed)="purchaseContext.set(null)"
        (saved)="diningPurchaseSaved()"
      />
    }
  `,
})
export class PlannerPage implements OnInit {
  readonly receiptRevision = signal(0);
  diningPurchaseSaved() {
    this.purchaseContext.set(null);
    this.receiptRevision.update((v) => v + 1);
  }
  readonly purchaseContext = signal<PurchaseContext | null>(null);
  recordDining(meal: PlanMeal) {
    const plan = this.plan();
    if (plan)
      this.purchaseContext.set({
        kind: 'DINING',
        planId: plan.id,
        mealId: meal.id,
        label: meal.diningOut?.name || 'Restaurant',
        quantity: meal.servings,
        unit: 'PIECE',
        estimatedCentimes: meal.estimatedCost.amount,
      });
  }
  readonly planService = inject(PlanService);
  private readonly households = inject(HouseholdService);
  readonly i18n = inject(I18nService);

  readonly allSlots = ALL_SLOTS;
  readonly startsOn = signal(new Date().toISOString().slice(0, 10));
  readonly days = signal(7);
  readonly maxMinutes = signal(45);
  readonly servings = signal(1);
  readonly singleStore = signal(false);
  readonly restaurantMealsPerWeek = signal(0);
  readonly slots = signal<MealSlot[]>(['BREAKFAST', 'LUNCH', 'DINNER']);
  readonly studentMode = signal(false);
  readonly studentBudgetPreset = signal<'100' | '150' | 'custom'>('100');
  readonly studentBudgetMad = signal(100);

  readonly history = signal<PlanSummary[]>([]);
  readonly plan = signal<Plan | null>(null);
  readonly recipe = signal<RecipeDetail | null>(null);
  readonly loading = signal(false);
  readonly busy = signal(false);
  readonly error = signal<string | null>(null);

  // Restaurant suggestions (real OSM data)
  readonly restaurantMeal = signal<PlanMeal | null>(null);
  readonly restaurants = signal<RestaurantSuggestion[]>([]);
  readonly restaurantsNotice = signal<string | null>(null);
  readonly restaurantsLoading = signal(false);
  readonly restaurantQuery = signal('');
  readonly restaurantCuisine = signal('');
  readonly manualLat = signal('');
  readonly manualLon = signal('');
  readonly locationMode = signal<'city' | 'manual' | 'geo'>(
    (localStorage.getItem('kouzina.locationMode') as any) || 'city',
  );
  readonly cityQuery = signal(localStorage.getItem('kouzina.cityQuery') || 'Casablanca');
  readonly geocodeResults = signal<
    Array<{ displayName: string; lat: number; lon: number; type?: string }>
  >([]);
  readonly selectedLocationLabel = signal(localStorage.getItem('kouzina.locationLabel') || '');
  readonly eatOutPerPerson = signal<string>('');
  readonly selectedRestaurant = signal<RestaurantSuggestion | null>(null);
  readonly restaurantView = signal<'list' | 'map'>('list');
  readonly highlightedRestaurantId = signal<string | null>(null);
  readonly mapLoading = signal(false);
  readonly mapError = signal<string | null>(null);
  readonly mapTileNotice = signal<string | null>(null);
  readonly presetCities = [
    'Safi',
    'Casablanca',
    'Rabat',
    'Marrakech',
    'Agadir',
    'Fes',
    'Tanger',
    'Meknes',
    'Oujda',
    'Tetouan',
  ];
  private leafletMap: any = null;
  private leafletMarkers: Map<string, any> = new Map();

  /** Pinned Leaflet version, with a second CDN as fallback. */
  private static readonly LEAFLET_CSS = [
    'https://unpkg.com/leaflet@1.9.4/dist/leaflet.css',
    'https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.css',
  ];
  private static readonly LEAFLET_JS = [
    'https://unpkg.com/leaflet@1.9.4/dist/leaflet.js',
    'https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js',
  ];

  private readonly householdId = computed(
    () => this.households.detail()?.household?.id ?? this.households.households()[0]?.id ?? 0,
  );

  /** One column per day; one row per plan slot. */
  readonly grid = computed<DayColumn[]>(() => {
    const p = this.plan();
    if (!p) return [];
    const byDate = new Map<string, (PlanMeal | null)[]>();
    for (const meal of p.meals) {
      const row = byDate.get(meal.date) ?? p.slots.map(() => null);
      row[p.slots.indexOf(meal.slot)] = meal;
      byDate.set(meal.date, row);
    }
    return [...byDate.entries()].map(([date, meals]) => ({ date, meals }));
  });

  warnText(w: { code: string; message: string }): string {
    const labels: Record<string, { fr: string; en: string }> = {
      BUDGET_SHORTFALL: { fr: 'Budget insuffisant', en: 'Insufficient budget' },
      STUDENT_BUDGET_INSUFFICIENT: {
        fr: 'Budget étudiant insuffisant',
        en: 'Student budget insufficient',
      },
      VARIETY_RELAXED: { fr: 'Variété limitée', en: 'Limited variety' },
      SUBSTITUTION: { fr: 'Substitution', en: 'Substitution' },
      PANTRY_APPLIED: { fr: 'Garde-manger utilisé', en: 'Pantry applied' },
    };
    const loc = this.i18n.locale().startsWith('en') ? 'en' : 'fr';
    const label = labels[w.code]?.[loc];
    return label ? label + ' â€” ' + w.message : w.message;
  }

  private readonly route = inject(ActivatedRoute);
  ngOnInit(): void {
    const requested = Number(
      this.route.snapshot.queryParamMap.get('planId') ||
        this.route.snapshot.queryParamMap.get('plan'),
    );
    const load = () => {
      this.loadHistory(!requested);
      if (requested > 0) this.open(requested);
    };
    if (this.householdId()) {
      load();
    } else {
      this.loading.set(true);
      this.households.load().subscribe({
        next: () => load(),
        error: () => {
          this.loading.set(false);
          this.error.set(this.i18n.t('common.error'));
        },
      });
    }
  }

  toggleSlot(slot: MealSlot): void {
    const current = this.slots();
    this.slots.set(current.includes(slot) ? current.filter((s) => s !== slot) : [...current, slot]);
  }

  setStudentMode(on: boolean): void {
    this.studentMode.set(on);
    if (on) {
      this.days.set(Math.min(3, Math.max(1, this.days())));
      if (this.slots().length === 0) {
        this.slots.set(['BREAKFAST', 'LUNCH', 'DINNER']);
      }
      this.servings.set(Math.max(1, this.servings()));
      if (this.studentBudgetPreset() === 'custom') {
        this.studentBudgetMad.set(Math.max(20, this.studentBudgetMad() || 100));
      } else {
        this.studentBudgetMad.set(Number(this.studentBudgetPreset()));
      }
    }
  }

  setStudentBudgetPreset(value: string): void {
    if (value === '150') {
      this.studentBudgetPreset.set('150');
      this.studentBudgetMad.set(150);
    } else if (value === 'custom') {
      this.studentBudgetPreset.set('custom');
    } else {
      this.studentBudgetPreset.set('100');
      this.studentBudgetMad.set(100);
    }
  }

  effectiveStudentBudget(): number {
    const preset = this.studentBudgetPreset();
    if (preset === '100') return 100;
    if (preset === '150') return 150;
    return Math.max(20, Number(this.studentBudgetMad() || 100));
  }

  generate(): void {
    const start = this.startsOn();
    const maxDays = this.studentMode() ? 3 : 31;
    const days = Math.min(Math.max(this.days() || 1, 1), maxDays);
    this.days.set(days);
    const end = new Date(`${start}T00:00:00Z`);
    end.setUTCDate(end.getUTCDate() + days - 1);
    const payload: any = {
      startsOn: start,
      endsOn: end.toISOString().slice(0, 10),
      slots: ALL_SLOTS.filter((s) => this.slots().includes(s)),
      maxCookMinutes: this.maxMinutes(),
      servings: Math.min(Math.max(this.servings() || 1, 1), 20),
      singleStore: this.singleStore(),
      restaurantMealsPerWeek: this.restaurantMealsPerWeek(),
      planningMode: this.studentMode() ? 'STUDENT' : 'STANDARD',
    };
    if (this.studentMode()) {
      payload.budgetCentimes = Math.round(this.effectiveStudentBudget() * 100);
      payload.reservePercent = 0;
      payload.restaurantMealsPerWeek = 0;
    }
    this.run(this.planService.generate(this.householdId(), payload), true);
  }

  open(planId: number): void {
    if (!planId) return;
    this.run(this.planService.get(planId));
  }

  /** Runs a plan mutation and shows the server's recomputed plan. */
  run(request: Observable<Plan>, refreshHistory = false): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (plan) => {
        this.plan.set(plan);
        this.busy.set(false);
        if (refreshHistory || plan.status === 'ACTIVE') this.loadHistory(false);
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(apiErrorMessage(err, this.i18n.t('common.error')));
      },
    });
  }

  showRecipe(meal: PlanMeal): void {
    if (!meal.recipe) return;
    this.planService.recipe(meal.recipe.id, this.i18n.locale()).subscribe({
      next: (r) => this.recipe.set(r),
      error: (err) => this.error.set(apiErrorMessage(err, this.i18n.t('common.error'))),
    });
  }

  totals(p: Plan): { key: string; value: string }[] {
    const rows = [
      { key: 'plan.budget', value: this.money(p.budget) },
      { key: 'plan.reserve', value: this.money(p.reserve) },
      { key: 'plan.available', value: this.money(p.available) },
      { key: 'plan.total', value: this.money(p.estimatedTotal) },
      { key: 'plan.remaining', value: this.money(p.remaining) },
      { key: 'plan.waste', value: `${this.money(p.waste)} (${p.wastePercent}%)` },
    ];
    if (p.storeName) {
      rows.push({ key: 'plan.store', value: p.storeName });
    }
    if (p.seasonalScore > 0) {
      rows.push({ key: 'plan.seasonal', value: `${p.seasonalScore}` });
    }
    return rows;
  }

  shortfallText(option: PlanShortfallOption): string {
    if (option.code === 'INCREASE_BUDGET') {
      return this.i18n.t('plan.shortfall.increase', { amount: this.money(option.saves) });
    }
    if (option.code === 'REMOVE_MEALS') {
      return this.i18n.t('plan.shortfall.remove', {
        count: option.mealCount ?? 0,
        slot: option.slot ? this.i18n.t('slot.' + option.slot) : '',
        amount: this.money(option.saves),
      });
    }
    return this.i18n.t('plan.shortfall.swap', {
      from: option.fromCode ?? '',
      to: option.toCode ?? '',
      amount: this.money(option.saves),
    });
  }

  substitutionText(s: PlanSubstitution): string {
    return (
      `${s.date} Â· ${this.i18n.t('slot.' + s.slot)} â€” ` +
      this.i18n.t('plan.substitutionLine', {
        from: s.fromCode,
        to: s.toCode,
        amount: this.money(s.saved),
      })
    );
  }

  dayLabel(date: string): string {
    const locale = { fr: 'fr-MA', ar: 'ar-MA', en: 'en-GB' }[this.i18n.locale()];
    return new Date(`${date}T00:00:00Z`).toLocaleDateString(locale, {
      weekday: 'long',
      day: 'numeric',
      month: 'short',
      timeZone: 'UTC',
    });
  }

  money = formatMoney;

  openRestaurants(meal: PlanMeal): void {
    this.restaurantMeal.set(meal);
    this.restaurants.set([]);
    this.restaurantsNotice.set(null);
    this.selectedRestaurant.set(null);
    const home = (meal.estimatedCost?.amount ?? 0) / 100;
    const perPerson = meal.servings > 0 ? home / meal.servings : home;
    this.eatOutPerPerson.set(perPerson.toFixed(2));
    // restore last coords
    const lat = localStorage.getItem('kouzina.locationLat');
    const lon = localStorage.getItem('kouzina.locationLon');
    if (lat) this.manualLat.set(lat);
    if (lon) this.manualLon.set(lon);
    // Reopening discovery with a saved location should show results right away instead of an empty list.
    const savedLat = lat == null ? NaN : parseFloat(lat);
    const savedLon = lon == null ? NaN : parseFloat(lon);
    if (!Number.isNaN(savedLat) && !Number.isNaN(savedLon)) {
      this.fetchRestaurants(savedLat, savedLon, meal);
    }
  }
  closeRestaurants(): void {
    this.restaurantMeal.set(null);
    this.selectedRestaurant.set(null);
    this.restaurantView.set('list');
    this.highlightedRestaurantId.set(null);
    this.mapLoading.set(false);
    this.mapError.set(null);
    this.mapTileNotice.set(null);
    if (this.leafletMap) {
      try {
        this.leafletMap.remove();
      } catch {}
      this.leafletMap = null;
      this.leafletMarkers.clear();
    }
  }

  setLocationMode(mode: 'city' | 'manual' | 'geo'): void {
    this.locationMode.set(mode);
    localStorage.setItem('kouzina.locationMode', mode);
  }

  pickPresetCity(city: string): void {
    this.cityQuery.set(city);
    this.geocodeCity(city);
  }

  geocodeCity(q?: string): void {
    const query = (q ?? this.cityQuery()).trim();
    if (!query) return;
    this.restaurantsLoading.set(true);
    this.restaurantsNotice.set(null);
    this.planService.geocodeRestaurants(query).subscribe({
      next: (results) => {
        this.geocodeResults.set(results || []);
        this.restaurantsLoading.set(false);
        if (!results || results.length === 0) {
          this.restaurantsNotice.set(
            'Aucun lieu trouvÃ©. Essayez un autre nom (ex : Safi, Maarif Casablanca).',
          );
        }
      },
      error: () => {
        this.restaurantsLoading.set(false);
        this.restaurantsNotice.set('GÃ©ocodage indisponible. Utilisez latitude/longitude.');
      },
    });
  }

  selectGeocodedLocation(loc: { displayName: string; lat: number; lon: number }): void {
    this.manualLat.set(String(loc.lat));
    this.manualLon.set(String(loc.lon));
    this.selectedLocationLabel.set(loc.displayName);
    localStorage.setItem('kouzina.locationLat', String(loc.lat));
    localStorage.setItem('kouzina.locationLon', String(loc.lon));
    localStorage.setItem('kouzina.locationLabel', loc.displayName);
    localStorage.setItem('kouzina.cityQuery', this.cityQuery());
    this.geocodeResults.set([]);
    const meal = this.restaurantMeal();
    if (meal) this.fetchRestaurants(loc.lat, loc.lon, meal);
  }

  useMyLocation(): void {
    const meal = this.restaurantMeal();
    if (!meal) return;
    if (!navigator.geolocation) {
      this.restaurantsNotice.set(
        'GÃ©olocalisation non disponible. Utilisez la recherche par ville ou latitude/longitude.',
      );
      return;
    }
    this.restaurantsLoading.set(true);
    this.setLocationMode('geo');
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        this.manualLat.set(String(pos.coords.latitude));
        this.manualLon.set(String(pos.coords.longitude));
        this.selectedLocationLabel.set('Ma position');
        localStorage.setItem('kouzina.locationLat', String(pos.coords.latitude));
        localStorage.setItem('kouzina.locationLon', String(pos.coords.longitude));
        localStorage.setItem('kouzina.locationLabel', 'Ma position');
        this.fetchRestaurants(pos.coords.latitude, pos.coords.longitude, meal);
      },
      () => {
        this.restaurantsLoading.set(false);
        this.restaurantsNotice.set(
          'Permission localisation refusÃ©e. Utilisez la recherche par ville ou latitude/longitude.',
        );
      },
      { enableHighAccuracy: false, timeout: 8000 },
    );
  }

  searchRestaurantsByManual(): void {
    const meal = this.restaurantMeal();
    const lat = parseFloat(this.manualLat());
    const lon = parseFloat(this.manualLon());
    if (!meal || Number.isNaN(lat) || Number.isNaN(lon)) {
      this.restaurantsNotice.set('Latitude/longitude invalides.');
      return;
    }
    localStorage.setItem('kouzina.locationLat', String(lat));
    localStorage.setItem('kouzina.locationLon', String(lon));
    localStorage.setItem(
      'kouzina.locationLabel',
      `CoordonnÃ©es ${lat.toFixed(4)}, ${lon.toFixed(4)}`,
    );
    this.selectedLocationLabel.set(`CoordonnÃ©es ${lat.toFixed(4)}, ${lon.toFixed(4)}`);
    this.fetchRestaurants(lat, lon, meal);
  }

  setRestaurantView(view: 'list' | 'map'): void {
    this.restaurantView.set(view);
    if (view === 'map') {
      setTimeout(() => this.ensureMap(), 50);
    }
  }

  highlightRestaurant(id: string, scrollCard = false): void {
    this.highlightedRestaurantId.set(id);
    const m = this.leafletMarkers.get(id);
    if (m && this.leafletMap) {
      try {
        this.leafletMap.panTo(m.getLatLng());
        m.openPopup?.();
      } catch {}
    }
    if (scrollCard) {
      setTimeout(() => {
        try {
          const card = document.querySelector(`[data-restaurant-id="${id}"]`);
          card?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
        } catch {}
      }, 0);
    }
  }

  retryMap(): void {
    const w = window as any;
    w.__kouzinaLeafletLoading = null;
    this.mapError.set(null);
    this.mapTileNotice.set(null);
    if (this.leafletMap) {
      try {
        this.leafletMap.remove();
      } catch {}
      this.leafletMap = null;
      this.leafletMarkers.clear();
    }
    setTimeout(() => this.ensureMap(), 30);
  }

  private async ensureMap(): Promise<void> {
    const container = document.getElementById('kouzina-resto-map');
    if (!container) return;
    this.mapLoading.set(true);
    this.mapError.set(null);
    const loaded = await this.loadLeaflet();
    const L = (window as any).L;
    if (!loaded || !L) {
      this.mapLoading.set(false);
      this.mapError.set(
        'Impossible de charger Leaflet depuis le CDN. VÃ©rifiez votre connexion puis rÃ©essayez, ou utilisez la liste.',
      );
      return;
    }
    const lat = parseFloat(this.manualLat());
    const lon = parseFloat(this.manualLon());
    const center = Number.isFinite(lat) && Number.isFinite(lon) ? [lat, lon] : [33.5731, -7.5898];
    try {
      if (!this.leafletMap) {
        this.leafletMap = L.map(container).setView(center, 13);
        this.addTiles(L);
      } else {
        // if container was recreated, reinit
        const current = this.leafletMap.getContainer?.();
        if (current !== container) {
          try {
            this.leafletMap.remove();
          } catch {}
          this.leafletMap = L.map(container).setView(center, 13);
          this.addTiles(L);
        } else {
          this.leafletMap.setView(center, 13);
        }
      }
      setTimeout(() => {
        try {
          this.leafletMap?.invalidateSize();
        } catch {}
      }, 60);
      this.renderMarkers();
    } catch {
      try {
        this.leafletMap?.remove();
      } catch {}
      this.leafletMap = null;
      this.leafletMarkers.clear();
      this.mapError.set(
        'La carte nâ€™a pas pu Ãªtre initialisÃ©e. RÃ©essayez ou utilisez la liste.',
      );
    } finally {
      this.mapLoading.set(false);
    }
  }

  private addTiles(L: any): void {
    this.mapTileNotice.set(null);
    let tilesLoaded = false;
    const tiles = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors',
    });
    tiles.on('tileload', () => {
      if (!tilesLoaded) {
        tilesLoaded = true;
        this.mapTileNotice.set(null);
      }
    });
    tiles.on('tileerror', () => {
      if (!tilesLoaded) {
        this.mapTileNotice.set(
          'Certaines tuiles OpenStreetMap ne chargent pas. VÃ©rifiez la connexion ; les marqueurs restent visibles.',
        );
      }
    });
    tiles.addTo(this.leafletMap);
  }

  private renderMarkers(): void {
    const L = (window as any).L;
    if (!L || !this.leafletMap) return;
    this.leafletMarkers.forEach((m) => {
      try {
        this.leafletMap.removeLayer(m);
      } catch {}
    });
    this.leafletMarkers.clear();
    const lat = parseFloat(this.manualLat());
    const lon = parseFloat(this.manualLon());
    if (Number.isFinite(lat) && Number.isFinite(lon)) {
      const centerMarker = L.circleMarker([lat, lon], {
        radius: 7,
        color: '#0f766e',
        fillColor: '#14b8a6',
        fillOpacity: 0.9,
      }).addTo(this.leafletMap);
      centerMarker.bindPopup('Lieu sÃ©lectionnÃ©');
      this.leafletMarkers.set('__center__', centerMarker);
      const radius = 3000;
      const circle = L.circle([lat, lon], {
        radius,
        color: '#0f766e',
        fill: false,
        weight: 1,
      }).addTo(this.leafletMap);
      this.leafletMarkers.set('__radius__', circle);
    }
    for (const r of this.restaurants()) {
      if (r.lat == null || r.lon == null) continue;
      const marker = L.marker([r.lat, r.lon]).addTo(this.leafletMap);
      marker.bindPopup(
        `<strong>${(r.name || '').replace(/</g, '&lt;')}</strong><br/>${(r.cuisine || '').replace(/</g, '&lt;')}`,
      );
      marker.on('click', () => this.highlightRestaurant(r.externalId, true));
      this.leafletMarkers.set(r.externalId, marker);
    }
  }

  private loadLeaflet(): Promise<boolean> {
    const w = window as any;
    if (w.L) return Promise.resolve(true);
    if (w.__kouzinaLeafletLoading) return w.__kouzinaLeafletLoading;
    w.__kouzinaLeafletLoading = this.injectLeaflet(0);
    return w.__kouzinaLeafletLoading;
  }

  /** Injects one pinned CDN at a time; retries the next CDN on failure without duplicate tags. */
  private injectLeaflet(index: number): Promise<boolean> {
    const w = window as any;
    if (w.L) return Promise.resolve(true);
    if (index >= PlannerPage.LEAFLET_JS.length) {
      w.__kouzinaLeafletLoading = null;
      return Promise.resolve(false);
    }
    return new Promise<boolean>((resolve) => {
      document.querySelectorAll('[data-kouzina-leaflet]').forEach((el) => el.remove());
      const css = document.createElement('link');
      css.rel = 'stylesheet';
      css.href = PlannerPage.LEAFLET_CSS[index];
      css.setAttribute('data-kouzina-leaflet', 'css');
      document.head.appendChild(css);
      const script = document.createElement('script');
      script.src = PlannerPage.LEAFLET_JS[index];
      script.async = true;
      script.setAttribute('data-kouzina-leaflet', 'js');
      let settled = false;
      const finish = (ok: boolean) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        if (ok && w.L) {
          resolve(true);
          return;
        }
        script.remove();
        css.remove();
        this.injectLeaflet(index + 1).then(resolve);
      };
      const timer = setTimeout(() => finish(false), 9000);
      script.onload = () => finish(!!w.L);
      script.onerror = () => finish(false);
      document.head.appendChild(script);
    });
  }

  retryRestaurantSearch(): void {
    const meal = this.restaurantMeal();
    const lat = parseFloat(this.manualLat());
    const lon = parseFloat(this.manualLon());
    if (!meal || Number.isNaN(lat) || Number.isNaN(lon)) {
      this.restaurantsNotice.set('Choisissez d abord un lieu.');
      return;
    }
    this.fetchRestaurants(lat, lon, meal);
  }

  private fetchRestaurants(lat: number, lon: number, meal: PlanMeal): void {
    this.restaurantsLoading.set(true);
    this.restaurantsNotice.set(null);
    this.restaurants.set([]);
    this.planService
      .searchRestaurants({
        lat,
        lon,
        radiusMeters: 3000,
        q: this.restaurantQuery() || undefined,
        cuisine: this.restaurantCuisine() || undefined,
        mealType: meal.slot,
      })
      .subscribe({
        next: (res) => {
          this.restaurants.set(res.items || []);
          this.restaurantsNotice.set(
            res.notice ||
              ((res.items || []).length === 0
                ? 'Aucun restaurant trouvÃ© pour cette zone/ce filtre.'
                : null),
          );
          this.restaurantsLoading.set(false);
          if (this.restaurantView() === 'map') setTimeout(() => this.ensureMap(), 50);
        },
        error: () => {
          this.restaurantsLoading.set(false);
          this.restaurantsNotice.set(
            'Impossible de charger les restaurants. VÃ©rifiez la connexion puis rÃ©essayez.',
          );
        },
      });
  }

  confirmEatOut(restaurant: RestaurantSuggestion): void {
    this.selectedRestaurant.set(restaurant);
  }

  eatOut(restaurant: RestaurantSuggestion): void {
    const p = this.plan();
    const meal = this.restaurantMeal();
    if (!p || !meal) return;
    const perPerson = parseFloat(this.eatOutPerPerson());
    if (Number.isNaN(perPerson) || perPerson < 0) {
      this.restaurantsNotice.set('Saisissez un coÃ»t estimÃ© par personne valide.');
      return;
    }
    const estimated = Math.round(perPerson * Math.max(1, meal.servings) * 100);
    this.busy.set(true);
    this.planService
      .setDiningOut(p.id, meal.id, {
        externalId: restaurant.externalId,
        source: restaurant.source,
        name: restaurant.name,
        cuisine: restaurant.cuisine ?? null,
        address: restaurant.address ?? null,
        lat: restaurant.lat ?? null,
        lon: restaurant.lon ?? null,
        url: restaurant.mapsUrl || restaurant.website || null,
        estimatedCostCentimes: estimated,
      })
      .subscribe({
        next: (plan) => {
          this.plan.set(plan);
          this.busy.set(false);
          this.closeRestaurants();
          this.loadHistory(false);
        },
        error: () => {
          this.busy.set(false);
          this.error.set(this.i18n.t('common.error'));
        },
      });
  }

  undoEatOut(meal: PlanMeal): void {
    const p = this.plan();
    if (!p) return;
    this.busy.set(true);
    this.planService.clearDiningOut(p.id, meal.id).subscribe({
      next: (plan) => {
        this.plan.set(plan);
        this.busy.set(false);
        this.loadHistory(false);
      },
      error: () => {
        this.busy.set(false);
        this.error.set(this.i18n.t('common.error'));
      },
    });
  }

  favorite(restaurant: RestaurantSuggestion): void {
    this.planService.addFavorite(restaurant).subscribe({ next: () => {}, error: () => {} });
  }

  mapsLink(r: RestaurantSuggestion): string {
    if (r.mapsUrl) return r.mapsUrl;
    if (r.lat != null && r.lon != null)
      return `https://www.openstreetmap.org/?mlat=${r.lat}&mlon=${r.lon}#map=18/${r.lat}/${r.lon}`;
    return 'https://www.openstreetmap.org/';
  }

  private loadHistory(openLatest = true): void {
    const id = this.householdId();
    if (!id) {
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.planService.list(id).subscribe({
      next: (plans) => {
        this.history.set(plans);
        this.loading.set(false);
        if (openLatest && !this.plan() && plans.length > 0) {
          const preferred = plans.find((p) => p.status === 'ACTIVE') ?? plans[0];
          this.open(preferred.id);
        }
      },
      error: () => {
        this.loading.set(false);
        this.error.set(this.i18n.t('common.error'));
      },
    });
  }
}
