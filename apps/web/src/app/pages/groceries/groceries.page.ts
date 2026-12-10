import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DecimalPipe } from '@angular/common';
import { I18nService } from '../../core/i18n/i18n.service';
import { Money } from '../../core/api/money';
import { GroceryBasket, GroceryBasketItem, GroceryBasketService } from '../../core/groceries/grocery-basket.service';

@Component({
  selector: 'app-groceries-page',
  imports: [FormsModule],
  template: `
    <div class="space-y-6">
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p class="text-[11px] font-bold tracking-[0.15em] text-ink-500 uppercase">Courses / Groceries</p>
          <h1 class="mt-2 font-display text-3xl text-ink-950">Planificateur de courses</h1>
          <p class="mt-2 max-w-2xl text-sm text-ink-600">Entrez votre budget en MAD. Kouzina compose un panier de courses abordable avec des prix réels approuvés, sans plan repas.</p>
        </div>
        @if (baskets().length > 0) {
          <label class="text-sm text-ink-700">
            <span class="mr-2 font-semibold">Paniers enregistrés</span>
            <select class="rounded-full border border-sand-300 bg-white px-3 py-2 text-sm" [ngModel]="basket()?.id ?? ''" (ngModelChange)="openSaved($event)">
              <option value="">— Choisir —</option>
              @for (b of baskets(); track b.id) { <option [value]="b.id">{{ b.name }} ({{ money(b.budget) }})</option> }
            </select>
          </label>
        }
      </div>

      <section class="rounded-[28px] border border-sand-200 bg-white/90 p-5 shadow-soft">
        <div class="mt-4 grid gap-4 sm:grid-cols-[220px_1fr] sm:items-end">
          <label class="block">
            <span class="text-[12px] font-semibold text-ink-700">Budget total (MAD)</span>
            <input type="number" min="10" step="10" class="mt-1 w-full rounded-2xl border border-sand-300 bg-white px-3 py-2.5 text-sm" [(ngModel)]="budgetMad" />
          </label>
          <div class="space-y-3">
            <div class="flex flex-wrap gap-2" id="budget-presets">
              @for (q of quick; track q) {
                <button type="button" class="rounded-full border px-4 py-2 text-sm font-semibold" [class.bg-moss-700]="budgetMad===q" [class.text-white]="budgetMad===q" [class.border-moss-700]="budgetMad===q" [class.border-sand-300]="budgetMad!==q" [class.bg-white]="budgetMad!==q" [class.text-ink-800]="budgetMad!==q" (click)="budgetMad=q">{{ q }} MAD</button>
              }
            </div>
            <button type="button" id="generate-basket-btn" data-testid="generate-basket" class="w-full rounded-full bg-green-700 px-6 py-3.5 text-base font-semibold !text-white shadow-soft hover:bg-green-800 disabled:cursor-not-allowed disabled:!bg-green-700/50 disabled:!text-white/80 sm:w-auto sm:min-w-[240px]" style="background-color:#15803D;color:#FFFFFF;border:none;" [disabled]="busy()" (click)="generate()">{{ busy() ? 'Génération...' : 'Générer le panier' }}</button>
          </div>
        </div>
        <p class="mt-3 text-xs text-ink-500">Le budget est le montant total du panier. Aucun dépassement silencieux.</p>
      </section>

      @if (error()) { <div class="rounded-2xl border border-clay-100 bg-clay-50 px-4 py-3 text-sm text-clay-700">{{ error() }}</div> }

      @if (basket()) {
        <div class="grid gap-4 md:grid-cols-5">
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft"><p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">Budget</p><p class="mt-2 font-display text-2xl text-ink-950" dir="ltr">{{ money(basket()!.budget) }}</p></div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft"><p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">Total panier</p><p class="mt-2 font-display text-2xl text-ink-950" dir="ltr">{{ money(basket()!.estimatedTotal) }}</p></div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft"><p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">Reste</p><p class="mt-2 font-display text-2xl" [class.text-clay-700]="basket()!.remaining.amount < 0" [class.text-moss-700]="basket()!.remaining.amount >= 0" dir="ltr">{{ money(basket()!.remaining) }}</p></div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft"><p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">Produits</p><p class="mt-2 font-display text-2xl text-ink-950">{{ basket()!.itemCount }}</p></div>
          <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 shadow-soft"><p class="text-[11px] font-bold tracking-[0.12em] text-ink-500 uppercase">Catégories</p><p class="mt-2 font-display text-2xl text-ink-950">{{ basket()!.categoryCount }}</p></div>
        </div>

        <div class="flex flex-wrap items-center gap-3">
          <input class="rounded-2xl border border-sand-300 bg-white px-3 py-2 text-sm" placeholder="Rechercher un produit" [(ngModel)]="search" />
          <select class="rounded-2xl border border-sand-300 bg-white px-3 py-2 text-sm" [(ngModel)]="categoryFilter">
            <option value="">Toutes catégories</option>
            @for (c of categories(); track c) { <option [value]="c">{{ labelCat(c) }}</option> }
          </select>
          <select class="rounded-2xl border border-sand-300 bg-white px-3 py-2 text-sm" [(ngModel)]="sortBy">
            <option value="category">Tri: catégorie</option>
            <option value="price">Tri: prix</option>
            <option value="name">Tri: nom</option>
          </select>
          <button type="button" class="rounded-full border border-sand-300 px-4 py-2 text-sm font-semibold text-ink-800 hover:bg-sand-100" (click)="showCatalog.set(!showCatalog())">{{ showCatalog() ? 'Fermer catalogue' : 'Ajouter un produit' }}</button>
        </div>

        @if (showCatalog()) {
          <div class="rounded-[24px] border border-sand-200 bg-sand-50/60 p-4">
            <p class="text-sm font-semibold text-ink-900">Catalogue (prix approuvés)</p>
            <div class="mt-3 grid gap-2 md:grid-cols-2 xl:grid-cols-3">
              @for (p of catalogItems(); track p.productId) {
                <button type="button" class="flex items-center justify-between gap-3 rounded-2xl border border-sand-200 bg-white px-3 py-2 text-left hover:bg-sand-50" (click)="addCatalog(p)">
                  <span class="min-w-0"><span class="block truncate text-sm font-semibold text-ink-900">{{ p.name }}</span><span class="text-[11px] text-ink-500">{{ labelCat(p.category) }} · {{ p.packSize }} {{ p.unit }}</span></span>
                  <span class="shrink-0 text-sm font-semibold text-moss-700" dir="ltr">{{ money(p.lineTotal) }}</span>
                </button>
              }
            </div>
          </div>
        }

        <div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          @for (item of visibleItems(); track item.id) {
            <article class="overflow-hidden rounded-[28px] border border-sand-200 bg-white/90 shadow-soft">
              <div class="flex h-40 items-center justify-center bg-gradient-to-br from-sand-100 to-brand-50">
                <img [src]="imageSrc(item)" [alt]="item.name" class="h-full w-full object-cover" (error)="onImgError($event)" />
              </div>
              <div class="space-y-3 p-4">
                <div class="flex items-start justify-between gap-3">
                  <div>
                    <p class="font-display text-lg text-ink-950">{{ item.name }}</p>
                    <p class="text-[11px] font-semibold uppercase tracking-[0.12em] text-ink-500">{{ labelCat(item.category) }}</p>
                  </div>
                  <label class="flex items-center gap-1 text-[11px] text-ink-600"><input type="checkbox" class="accent-moss-700" [checked]="item.purchased" (change)="togglePurchased(item)" /> Acheté</label>
                </div>
                <div class="text-sm text-ink-700">
                  <div class="flex justify-between"><span>Prix paquet</span><span dir="ltr">{{ money(item.lineTotal) }}</span></div>
                  <div class="flex justify-between text-xs text-ink-500"><span>Paquet</span><span>{{ item.packSize }} {{ item.unit }}</span></div>
                  <div class="flex justify-between text-xs text-ink-500"><span>Achat</span><span>{{ item.purchaseQty }} {{ item.unit }} ({{ item.packs }} paquet(s))</span></div>
                  @if (item.estimatedPrice) { <p class="mt-1 text-[11px] text-amber-700">Prix estimé</p> }
                </div>
                <div class="flex flex-wrap items-center gap-2">
                  <button type="button" class="h-9 w-9 rounded-full border border-sand-300 text-sm font-bold" (click)="changePacks(item, -1)">−</button>
                  <span class="min-w-8 text-center text-sm font-semibold">{{ item.packs }}</span>
                  <button type="button" class="h-9 w-9 rounded-full border border-sand-300 text-sm font-bold" (click)="changePacks(item, 1)">+</button>
                  <button type="button" class="ml-auto text-xs font-semibold text-moss-700 underline" (click)="replace(item)">Remplacer</button>
                  <button type="button" class="text-xs font-semibold text-clay-700 underline" (click)="remove(item)">Retirer</button>
                </div>
              </div>
            </article>
          }
        </div>

        <div class="rounded-[24px] border border-sand-200 bg-white/90 p-5 text-sm text-ink-700">
          <p><span class="font-semibold">Acheté:</span> <span dir="ltr">{{ money(purchasedTotal()) }}</span> · <span class="font-semibold">Reste à acheter:</span> <span dir="ltr">{{ money(remainingToBuy()) }}</span></p>
          <p class="mt-2 text-xs text-ink-500">Prix source: prix produits approuvés en base (certains marqués estimés). Aucun prix fabriqué.</p>
        </div>
      } @else {
        <div class="rounded-[28px] border border-dashed border-sand-300 bg-sand-50/50 p-10 text-center">
          <p class="font-display text-2xl text-ink-900">Votre panier apparaîtra ici</p>
          <p class="mt-2 text-sm text-ink-600">Choisissez un budget et générez un panier de courses.</p>
        </div>
      }
    </div>
  `,
})
export class GroceriesPage {
  private readonly api = inject(GroceryBasketService);
  readonly i18n = inject(I18nService);
  readonly quick = [50, 100, 150, 200, 300];
  budgetMad = 100;
  search = '';
  categoryFilter = '';
  sortBy: 'category' | 'price' | 'name' = 'category';
  readonly busy = signal(false);
  readonly error = signal('');
  readonly basket = signal<GroceryBasket | null>(null);
  readonly baskets = signal<GroceryBasket[]>([]);
  readonly showCatalog = signal(false);
  readonly catalogItems = signal<GroceryBasketItem[]>([]);

  readonly categories = computed(() => [...new Set((this.basket()?.items ?? []).map(i => i.category))]);
  readonly visibleItems = computed(() => {
    const q = this.search.toLowerCase().trim();
    let items = (this.basket()?.items ?? []).filter(i => (!q || i.name.toLowerCase().includes(q)) && (!this.categoryFilter || i.category === this.categoryFilter));
    items = [...items].sort((a,b) => this.sortBy==='price' ? a.lineTotal.amount-b.lineTotal.amount : this.sortBy==='name' ? a.name.localeCompare(b.name) : a.category.localeCompare(b.category) || a.name.localeCompare(b.name));
    return items;
  });
  readonly purchasedTotal = computed(() => ({ amount: (this.basket()?.items ?? []).filter(i=>i.purchased).reduce((s,i)=>s+i.lineTotal.amount,0), currency: 'MAD' as const }));
  readonly remainingToBuy = computed(() => ({ amount: (this.basket()?.items ?? []).filter(i=>!i.purchased).reduce((s,i)=>s+i.lineTotal.amount,0), currency: 'MAD' as const }));

  constructor() { this.reloadList(); this.loadCatalog(); }

  reloadList(): void { this.api.list().subscribe({ next: b => this.baskets.set(b), error: () => {} }); }
  loadCatalog(): void { this.api.catalog().subscribe({ next: c => this.catalogItems.set(c), error: () => {} }); }

  generate(): void {
    this.busy.set(true); this.error.set('');
    this.api.generate(Math.round(this.budgetMad * 100), `Panier ${this.budgetMad} MAD`).subscribe({
      next: b => { this.basket.set(b); this.busy.set(false); this.reloadList(); },
      error: e => { this.error.set(e?.error?.message ?? e?.message ?? 'Erreur'); this.busy.set(false); }
    });
  }
  openSaved(id: any): void { const n = Number(id); if (!n) return; this.api.get(n).subscribe({ next: b => this.basket.set(b), error: e => this.error.set(e?.error?.message ?? 'Erreur') }); }
  togglePurchased(item: GroceryBasketItem): void { const b=this.basket(); if(!b||item.id==null) return; this.mutate(this.api.updateItem(b.id, item.id, { purchased: !item.purchased })); }
  changePacks(item: GroceryBasketItem, delta: number): void { const b=this.basket(); if(!b||item.id==null) return; const packs = Math.max(1, item.packs + delta); if (packs === item.packs) return; this.mutate(this.api.updateItem(b.id, item.id, { packs })); }
  remove(item: GroceryBasketItem): void { const b=this.basket(); if(!b||item.id==null) return; this.mutate(this.api.deleteItem(b.id, item.id)); }
  replace(item: GroceryBasketItem): void { const b=this.basket(); if(!b||item.id==null) return; this.mutate(this.api.replaceItem(b.id, item.id)); }
  addCatalog(p: GroceryBasketItem): void { const b=this.basket(); if(!b||p.productId==null) return; this.mutate(this.api.addItem(b.id, p.productId, 1)); }
  private mutate(obs: import('rxjs').Observable<GroceryBasket>) { this.busy.set(true); this.error.set(''); obs.subscribe({ next: b => { this.basket.set(b); this.busy.set(false); this.reloadList(); }, error: e => { this.error.set(e?.error?.message ?? e?.message ?? 'Erreur'); this.busy.set(false); } }); }

  money(m: Money | { amount: number; currency: string }): string {
    return new Intl.NumberFormat(this.i18n.locale(), { style: 'currency', currency: m.currency || 'MAD', maximumFractionDigits: 2 }).format((m.amount || 0) / 100);
  }
  private readonly placeholder = 'data:image/svg+xml;utf8,' + encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" width="400" height="300"><rect width="100%" height="100%" fill="#f6f1e8"/><text x="50%" y="52%" dominant-baseline="middle" text-anchor="middle" fill="#7a6a52" font-family="Arial" font-size="22">Grocery</text></svg>');
  imageSrc(item: GroceryBasketItem): string { return item.imageSlug ? `/groceries/${item.imageSlug}.png` : this.placeholder; }
  onImgError(ev: Event): void { const img = ev.target as HTMLImageElement; if (img.dataset['fallback']) return; img.dataset['fallback']='1'; img.src='data:image/svg+xml;utf8,' + encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" width="400" height="300"><rect width="100%" height="100%" fill="#f6f1e8"/><text x="50%" y="52%" dominant-baseline="middle" text-anchor="middle" fill="#7a6a52" font-family="Arial" font-size="22">Grocery</text></svg>'); }
  labelCat(cat: string): string {
    const m: Record<string,string> = { VEGETABLE:'Légumes', FRUIT:'Fruits', PROTEIN:'Viandes/Poisson', DAIRY:'Produits laitiers', GRAIN:'Céréales', LEGUME:'Légumineuses', SPICE:'Épices/Condiments', BREAD:'Boulangerie', OTHER:'Autres' };
    return m[cat] ?? cat;
  }
}
