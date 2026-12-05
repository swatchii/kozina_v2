# User journeys

## J1 — First plan (primary path)

```
Landing → Sign up → Onboarding wizard → Dashboard → Plan generated → Grocery list
```

1. **Sign up** (email + password, locale) → household auto-created with one member.
2. **Wizard** (4 steps, progress saved locally until finish):
   - budget: amount, weekly/monthly/custom, reserve
   - household: members, meals per day
   - food rules: diet, allergies (hard), dislikes (soft), cuisines
   - kitchen: max cook time, equipment, pantry items
3. **Generate** → `POST /households/{id}/plans`.
4. **Result screen**: feasibility badge, total vs budget, reserve, warnings; meals grouped by day.
5. **Grocery list** available immediately; totals reconcile with the plan.

Failure states: over budget → shortfall + concrete options; missing prices → explicit list, never a silent guess.

## J2 — Swap one dinner

Plan → tap a meal → "Remplacer" → alternatives list (cost delta shown) → confirm.

- Server keeps the meal's date/slot/servings, re-costs the whole basket (pack rounding changes), returns new totals.
- Locked meals never move. If the swap breaks feasibility, it is either blocked or shown with the exact overage.

## J3 — Shopping mode (mobile)

Shopping list → "Commencer les courses" → check items as bought → enter actual price → live remaining budget.

- Offline-tolerant: local queue of checks/actual prices, flushed on reconnect (`PATCH` per item, idempotent).
- Progress ring: purchased / total, estimated vs actual.
- On finish: comparison screen by category + "what changed" (price rises flagged).

## J4 — Use up the pantry

Pantry → "Bientôt périmé" → suggestions using expiring items → add meal to active plan.

- Pantry quantities already reduce the shopping list; expired items are excluded and flagged.
- Adding a meal recalculates required quantities and may reduce purchases to zero for that ingredient.

## J5 — Community price report

Product page / shopping item → "Signaler un prix" → amount, store, date → pending.

- Rate-limited; appears in admin moderation queue.
- Approved reports become `COMMUNITY` prices (never labelled "verified"); they can change future plans but never silently rewrite an existing plan's estimate.

## J6 — Admin moderation

Admin → Price queue → review source/date/store → approve/reject with note.

- Every decision audited with actor + timestamp.
- Rejections keep the row for traceability.

## J7 — AI unavailable

Any AI action while the provider is down → banner "Suggestions IA indisponibles, plan calculé localement" → deterministic plan still produced.

- No blocking spinner; no partial/inconsistent plan state.
