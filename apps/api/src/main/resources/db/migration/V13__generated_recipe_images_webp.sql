-- V13: point recipe images to local WebP files (FLUX-generated or converted) under /recipes/<slug>.webp.
-- Generated images are attributed as Kouzina v2 local generations; pre-existing stock images keep their
-- original attribution (only the URL is normalized to .webp where a .webp exists).

-- Normalize URLs to .webp for the two pre-existing images we kept/converted (keep original attribution).
update recipes set image_url = '/recipes/bissara.webp' where slug = 'bissara';
update recipes set image_url = '/recipes/bakoula.webp' where slug = 'bakoula';

-- For all other seeded recipes, switch to generated local WebP and record generated attribution.
update recipes set
    image_url         = '/recipes/' || slug || '.webp',
    image_credit      = 'Generated for Kouzina v2 (FLUX.2 Klein 4B, local ComfyUI)',
    image_source_url  = 'https://github.com/meggettoAlfredo/Kozina',
    image_license     = 'Kouzina generated asset',
    image_license_url = 'https://github.com/meggettoAlfredo/Kozina'
where source = 'SEED'
  and slug not in ('bissara', 'bakoula');

do $$
begin
    if exists (select 1 from recipes where source = 'SEED' and image_url is null) then
        raise exception 'Every seeded recipe must have an image';
    end if;
end $$;
