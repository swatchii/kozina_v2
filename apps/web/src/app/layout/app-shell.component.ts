import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { PwaService } from '../core/pwa/pwa.service';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { I18nService } from '../core/i18n/i18n.service';
import { LocaleSwitcherComponent } from '../shared/locale-switcher/locale-switcher.component';
import { LogoComponent } from '../shared/logo/logo.component';

interface NavItem {
  labelKey: string;
  route: string;
  ready: boolean;
  paths: string[];
}

@Component({
  selector: 'app-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LogoComponent, LocaleSwitcherComponent],
  template: `
    <div class="min-h-dvh lg:grid lg:grid-cols-[17rem_1fr]">
      <a href="#main-content" class="skip-link">{{ i18n.t('common.skip') }}</a>
      <aside
        class="hidden border-e border-sand-200/80 bg-white/70 px-4 py-6 backdrop-blur lg:sticky lg:top-0 lg:flex lg:h-dvh lg:flex-col"
      >
        <div class="px-2">
          <app-logo />
        </div>

        <nav class="mt-8 space-y-1" [attr.aria-label]="i18n.t('nav.menu')">
          @for (item of desktopNav(); track item.route) {
            @if (item.ready) {
              <a
                [routerLink]="item.route"
                routerLinkActive="bg-brand-50 text-brand-700"
                [routerLinkActiveOptions]="{ exact: item.route === '/app/dashboard' }"
                ariaCurrentWhenActive="page"
                class="group flex items-center gap-3 rounded-2xl px-3 py-2.5 text-sm font-medium text-ink-700 transition hover:bg-sand-100"
              >
                <svg viewBox="0 0 24 24" class="size-5 shrink-0" fill="none" aria-hidden="true">
                  @for (path of item.paths; track path) {
                    <path
                      [attr.d]="path"
                      stroke="currentColor"
                      stroke-width="1.6"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  }
                </svg>
                {{ i18n.t(item.labelKey) }}
              </a>
            } @else {
              <div
                class="flex items-center gap-3 rounded-2xl px-3 py-2.5 text-sm font-medium text-ink-500/70"
                aria-disabled="true"
              >
                <svg viewBox="0 0 24 24" class="size-5 shrink-0" fill="none" aria-hidden="true">
                  @for (path of item.paths; track path) {
                    <path
                      [attr.d]="path"
                      stroke="currentColor"
                      stroke-width="1.6"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  }
                </svg>
                <span class="truncate">{{ i18n.t(item.labelKey) }}</span>
                <span
                  class="ms-auto rounded-full bg-sand-100 px-1.5 py-0.5 text-[9px] font-bold tracking-wide text-ink-500 uppercase"
                >
                  {{ i18n.t('common.soon') }}
                </span>
              </div>
            }
          }
        </nav>

        <div class="mt-auto space-y-3 pt-6">
          @if (pwa.installable()) {
            <button class="btn-secondary w-full" (click)="pwa.install()">
              {{ i18n.t('home.install') }}
            </button>
          }
          <details class="px-2 text-xs leading-relaxed text-ink-700">
            <summary class="cursor-pointer py-2">{{ i18n.t('home.install') }}</summary>
            <p>{{ i18n.t('home.installHint') }}</p>
          </details>
          <app-locale-switcher />
          <div class="rounded-2xl border border-sand-200/80 bg-sand-50/80 p-3">
            <div class="flex items-center gap-2.5">
              <span
                class="grid size-9 shrink-0 place-items-center rounded-full bg-brand-600 text-xs font-bold text-white"
                aria-hidden="true"
              >
                {{ auth.initials() }}
              </span>
              <div class="min-w-0">
                <p class="truncate text-[13px] font-semibold text-ink-900">
                  {{ auth.user()?.displayName }}
                </p>
                <p class="truncate text-[11px] text-ink-500">{{ auth.user()?.email }}</p>
              </div>
            </div>
            <button
              type="button"
              class="mt-3 inline-flex w-full items-center justify-center gap-2 rounded-xl border border-sand-200 bg-white px-3 py-2 text-[12px] font-semibold text-ink-700 transition hover:border-brand-200 hover:text-brand-700"
              (click)="logout()"
            >
              <svg
                viewBox="0 0 24 24"
                class="size-4 rtl:-scale-x-100"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M15 5H7a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h8m2-4 3-3-3-3m3 3h-8"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
              {{ i18n.t('nav.logout') }}
            </button>
          </div>
        </div>
      </aside>

      <div class="flex min-h-dvh flex-col">
        <header
          class="sticky top-0 z-20 flex items-center gap-3 border-b border-sand-200/70 bg-sand-50/85 px-4 py-3 backdrop-blur lg:hidden"
        >
          <app-logo />
          <div class="ms-auto flex items-center gap-2">
            <button
              type="button"
              class="btn-secondary !px-3 !py-2"
              [attr.aria-expanded]="menuOpen()"
              aria-controls="mobile-menu"
              (click)="menuOpen.set(!menuOpen())"
            >
              ☰ <span class="sr-only">{{ i18n.t('nav.menu') }}</span>
            </button>
            <app-locale-switcher class="hidden sm:block" />
            <button
              type="button"
              class="grid size-9 place-items-center rounded-full border border-sand-200 bg-white text-ink-700 transition hover:text-brand-700"
              [attr.aria-label]="i18n.t('nav.logout')"
              (click)="logout()"
            >
              <svg
                viewBox="0 0 24 24"
                class="size-4 rtl:-scale-x-100"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M15 5H7a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h8m2-4 3-3-3-3m3 3h-8"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
            </button>
          </div>
        </header>
        @if (menuOpen()) {
          <nav
            id="mobile-menu"
            class="border-b border-sand-200 bg-white px-4 py-3 lg:hidden"
            [attr.aria-label]="i18n.t('nav.menu')"
          >
            <app-locale-switcher />
            @for (item of desktopNav(); track item.route) {
              @if (item.ready) {
                <a
                  class="block rounded-xl px-3 py-3 text-sm font-semibold text-brand-800 hover:bg-brand-50"
                  [routerLink]="item.route"
                  (click)="menuOpen.set(false)"
                  >{{ i18n.t(item.labelKey) }}</a
                >
              }
            }
            @if (pwa.installable()) {
              <button class="btn-secondary my-3" (click)="pwa.install()">
                {{ i18n.t('home.install') }}
              </button>
            }
            <p class="px-3 py-3 text-xs leading-relaxed text-ink-700">
              {{ i18n.t('home.installHint') }}
            </p>
          </nav>
        }

        @if (!pwa.online()) {
          <p role="status" class="kitchen-note mx-4 mt-4">{{ i18n.t('home.offline') }}</p>
        }
        <main
          id="main-content"
          class="mx-auto w-full max-w-6xl flex-1 px-4 pt-6 pb-28 sm:px-6 lg:px-10 lg:pt-10 lg:pb-14"
        >
          <router-outlet />
        </main>

        <nav
          class="fixed inset-x-0 bottom-0 z-20 border-t border-sand-200/80 bg-white/90 px-3 pt-1.5 pb-[max(0.5rem,env(safe-area-inset-bottom))] backdrop-blur lg:hidden"
          [attr.aria-label]="i18n.t('nav.menu')"
        >
          <div class="mx-auto flex max-w-md items-stretch justify-around">
            @for (item of mobileNav; track item.route) {
              <a
                [routerLink]="item.route"
                routerLinkActive="text-brand-700"
                [routerLinkActiveOptions]="{ exact: item.route === '/app/dashboard' }"
                ariaCurrentWhenActive="page"
                class="flex min-w-0 flex-1 flex-col items-center gap-1 rounded-xl px-1 py-2 text-center text-[10px] leading-tight font-semibold text-ink-500 transition hover:text-brand-700"
              >
                <svg viewBox="0 0 24 24" class="size-5" fill="none" aria-hidden="true">
                  @for (path of item.paths; track path) {
                    <path
                      [attr.d]="path"
                      stroke="currentColor"
                      stroke-width="1.7"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  }
                </svg>
                {{ i18n.t(item.labelKey) }}
              </a>
            }
          </div>
        </nav>
      </div>
    </div>
  `,
})
export class AppShellComponent {
  private readonly router = inject(Router);
  readonly auth = inject(AuthService);
  readonly i18n = inject(I18nService);
  readonly pwa = inject(PwaService);
  readonly menuOpen = signal(false);

  readonly navItems: NavItem[] = [
    {
      labelKey: 'nav.meals',
      route: '/app/meals',
      ready: true,
      paths: ['M4 10h16a8 8 0 0 1-16 0Z', 'M8 6V3m4 3V2m4 4V3'],
    },
    {
      labelKey: 'nav.challenges',
      route: '/app/challenges',
      ready: true,
      paths: ['M4 10h16a8 8 0 0 1-16 0Z', 'M8 6V3m4 3V2m4 4V3'],
    },
    {
      labelKey: 'nav.dashboard',
      route: '/app/dashboard',
      ready: true,
      paths: ['M4 10.5 12 3l8 7.5', 'M6 9.5V21h12V9.5', 'M10 21v-5h4v5'],
    },
    {
      labelKey: 'nav.catalog',
      route: '/app/catalog',
      ready: true,
      paths: ['M12 5h13M12 12h13M12 19h13', 'M3 12h18'],
    },
    {
      labelKey: 'nav.budget',
      route: '/app/budget',
      ready: true,
      paths: [
        'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Zm0 3a6 6 0 1 0 0 12 6 6 0 0 0 0-12Z',
        'M12 7v5l3 2',
      ],
    },
    {
      labelKey: 'nav.planner',
      route: '/app/planner',
      ready: true,
      paths: ['M4 6h16v15H4z', 'M8 3v4m8-4v4', 'M4 10h16', 'M9 15h3'],
    },
    {
      labelKey: 'nav.groceries',
      route: '/app/groceries',
      ready: true,
      paths: [
        'M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4Z',
        'M3 6h18',
        'M16 10a4 4 0 0 1-8 0',
      ],
    },
    {
      labelKey: 'nav.shopping',
      route: '/app/shopping',
      ready: true,
      paths: ['M4 5h2l2.2 10.2a2 2 0 0 0 2 1.6h7.6a2 2 0 0 0 2-1.6L21 8H7', 'M10 21h.01M18 21h.01'],
    },
    {
      labelKey: 'nav.pantry',
      route: '/app/pantry',
      ready: true,
      paths: ['M5 8h14v12H5z', 'M5 8l2-4h10l2 4', 'M9 12h6'],
    },
    {
      labelKey: 'nav.analytics',
      route: '/app/analytics',
      ready: false,
      paths: ['M4 20V4', 'M4 20h16', 'M8 17v-5m4 5V8m4 9v-8'],
    },
    {
      labelKey: 'nav.settings',
      route: '/app/settings',
      ready: true,
      paths: [
        'M12 15.2a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4Z',
        'M19.4 13.5a7.7 7.7 0 0 0 0-3l2-1.5-2-3.4-2.3 1a8 8 0 0 0-2.6-1.5L14.2 2h-4.4l-.3 2.6A8 8 0 0 0 6.9 6L4.6 5 2.6 8.4l2 1.5a7.7 7.7 0 0 0 0 3l-2 1.5 2 3.4 2.3-1a8 8 0 0 0 2.6 1.5l.3 2.7h4.4l.3-2.7a8 8 0 0 0 2.6-1.5l2.3 1 2-3.4Z',
      ],
    },
  ];

  private readonly adminItems: NavItem[] = [
    {
      labelKey: 'nav.prices',
      route: '/app/admin/prices',
      ready: true,
      paths: ['M3 12V4h8l10 10-8 8L3 12Z', 'M7.5 7.5h.01'],
    },
  ];

  /** Admin tools appear only for admins; the API enforces the role either way. */
  readonly desktopNav = computed(() =>
    this.auth.user()?.role === 'ADMIN' ? [...this.navItems, ...this.adminItems] : this.navItems,
  );

  /** Settings is left out of the bottom bar: the dashboard links to it. */
  private static readonly MOBILE_ROUTES = [
    '/app/dashboard',
    '/app/planner',
    '/app/shopping',
    '/app/meals',
    '/app/challenges',
  ];

  readonly mobileNav = AppShellComponent.MOBILE_ROUTES.map((route) =>
    this.navItems.find((item) => item.route === route)!,
  );

  logout(): void {
    this.auth.logout().subscribe({
      next: () => void this.router.navigateByUrl('/auth/login'),
      error: () => void this.router.navigateByUrl('/auth/login'),
    });
  }
}
