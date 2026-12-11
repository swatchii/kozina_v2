import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [guestGuard],
    title: 'Kouzina — Votre budget courses, maîtrisé',
    loadComponent: () => import('./pages/landing/landing.page').then((m) => m.LandingPage),
  },
  {
    path: 'auth/login',
    canActivate: [guestGuard],
    title: 'Connexion — Kouzina',
    loadComponent: () => import('./pages/auth/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'auth/register',
    canActivate: [guestGuard],
    title: 'Créer un compte — Kouzina',
    loadComponent: () => import('./pages/auth/register.page').then((m) => m.RegisterPage),
  },
  {
    path: 'app',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/app-shell.component').then((m) => m.AppShellComponent),
    children: [
      {
        path: 'meals',
        title: 'Choisir un repas — Kouzina',
        loadComponent: () => import('./pages/meals/meals.page').then((m) => m.MealsPage),
      },
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'challenges',
        title: 'Cuisine ensemble — Kouzina',
        loadComponent: () =>
          import('./pages/challenges/challenges.page').then((m) => m.ChallengesPage),
      },
      {
        path: 'challenges/new',
        title: 'Partager une recette — Kouzina',
        loadComponent: () =>
          import('./pages/challenges/challenge-editor.page').then((m) => m.ChallengeEditorPage),
      },
      {
        path: 'challenges/:id',
        title: 'Défi cuisine — Kouzina',
        loadComponent: () =>
          import('./pages/challenges/challenge-detail.page').then((m) => m.ChallengeDetailPage),
      },
      {
        path: 'dashboard',
        title: 'Tableau de bord — Kouzina',
        loadComponent: () =>
          import('./pages/dashboard/dashboard.page').then((m) => m.DashboardPage),
      },
      {
        path: 'catalog',
        title: 'Catalogue — Kouzina',
        loadComponent: () => import('./pages/catalog/catalog.page').then((m) => m.CatalogPage),
      },
      {
        path: 'planner',
        title: 'Plan de repas — Kouzina',
        loadComponent: () => import('./pages/planner/planner.page').then((m) => m.PlannerPage),
      },
      {
        path: 'groceries',
        title: 'Courses — Kouzina',
        loadComponent: () => import('./pages/groceries/groceries.page').then((m) => m.GroceriesPage),
      },
      {
        path: 'shopping',
        title: 'Liste de courses — Kouzina',
        loadComponent: () => import('./pages/shopping/shopping.page').then((m) => m.ShoppingPage),
      },
      {
        path: 'pantry',
        title: 'Garde-manger — Kouzina',
        loadComponent: () => import('./pages/pantry/pantry.page').then((m) => m.PantryPage),
      },
      {
        path: 'budget',
        title: 'Budget — Kouzina',
        loadComponent: () => import('./pages/budget/budget.page').then((m) => m.BudgetPage),
      },
      {
        path: 'admin/prices',
        canActivate: [adminGuard],
        title: 'Relevé des prix — Kouzina',
        loadComponent: () =>
          import('./pages/admin/admin-prices.page').then((m) => m.AdminPricesPage),
      },
      {
        path: 'settings',
        title: 'Réglages — Kouzina',
        loadComponent: () => import('./pages/settings/settings.page').then((m) => m.SettingsPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
