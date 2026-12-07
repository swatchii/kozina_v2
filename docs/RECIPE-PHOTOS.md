# Recipe photos

Every seeded recipe ships with a real, openly licensed photograph. The app never invents imagery, never hotlinks a
third-party file, and never shows a photo without its attribution.

## What is stored

Flyway `V12__recipe_images.sql` adds four attribution columns next to the existing `image_url`:

| Column | Content |
|---|---|
| `image_url` | Local path, e.g. `/recipes/harira.jpg`, served from `apps/web/public/recipes` |
| `image_credit` | Photo title and author, e.g. `Harira - Liat Portal for Foodie Disorder` |
| `image_source_url` | Page where the photo was published (Flickr, Wikimedia Commons, …) |
| `image_license` | Human-readable licence, e.g. `CC BY-SA 4.0` |
| `image_license_url` | Licence deed |

A check constraint (`ck_recipes_image_attribution`) rejects an `image_url` that is not accompanied by a credit, source,
licence and licence URL. The API exposes the same data as a nested `image` object on recipe summary/detail and as
`recipe.imageUrl` inside a plan meal.

## Licensing rules

Accepted: **CC BY**, **CC BY-SA**, **CC0** and **public domain**. Rejected: all-rights-reserved, non-commercial or
no-derivatives licences, and any file whose author or source page cannot be established.

Photos are vendored so the product does not depend on a third-party CDN and does not leak user requests to it. The
attribution link in the recipe dialog points back to the original page, as the licences require.

## Refreshing or adding a photo

Prerequisites: PowerShell 5.1+ and `curl.exe` (bundled with Windows 10+).

```powershell
# 1. Download curated photos (Openverse API + hand-picked Wikimedia Commons files).
#    Writes apps/web/public/recipes/<slug>.<ext> and infra/dev/recipe-images.json.
powershell -NoProfile -ExecutionPolicy Bypass -File infra/dev/fetch-recipe-images.ps1

# Re-do only some recipes:
powershell -NoProfile -ExecutionPolicy Bypass -File infra/dev/fetch-recipe-images.ps1 -Only harira,msemen

# 2. Resize anything wider/taller than 1400 px or heavier than 500 KB (JPEG quality 82, EXIF orientation baked in).
powershell -NoProfile -ExecutionPolicy Bypass -File infra/dev/optimise-recipe-images.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File infra/dev/optimise-recipe-images.ps1 -WhatIf   # dry run

# 3. Emit the SQL that points recipes at the new files (paste into a new migration, never edit an applied one).
powershell -NoProfile -ExecutionPolicy Bypass -File infra/dev/recipe-images-to-sql.ps1
```

The fetch script keeps a curated query and, where the first result is unreliable, an exact `pick` or a `manual`
Wikimedia Commons file per slug. Add a recipe to the `$recipes` map when you add a seed recipe; the script reports any
slug it could not source and exits non-zero, so a missing photo is never silently skipped.

## Current set

`infra/dev/recipe-images.json` is the source of truth for what was downloaded: file, title, creator, licence, licence
URL, source page and original URL, keyed by recipe slug. `V12__recipe_images.sql` is generated from it, so the manifest
and the database stay in step.

The photos illustrate the dishes; they are not shot by the project and must not be presented as original work. Keep the
attribution line visible wherever a photo is shown.
