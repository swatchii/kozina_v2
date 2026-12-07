# Recipe photo curation for Kouzina.
#
# Source: Openverse (https://openverse.org), which indexes openly licensed
# images from Wikimedia Commons, Flickr and other providers. Every downloaded
# file keeps its title, creator, licence and source page in
# infra/dev/recipe-images.json; the migration and the recipe detail screen show
# that attribution. Only CC BY, CC BY-SA, CC0 and public-domain images are used.
#
# Usage (from the repository root):
#   powershell -ExecutionPolicy Bypass -File infra/dev/fetch-recipe-images.ps1
#   powershell -ExecutionPolicy Bypass -File infra/dev/fetch-recipe-images.ps1 -Force
#
# The script needs network access and writes WebP/JPEG/PNG files into
# apps/web/public/recipes/. Run it again only when you intentionally want to
# refresh the photo set.

param(
    [switch]$Force,
    [string[]]$Only
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

function Normalize-Text([string]$text) {
    if (-not $text) { return '' }
    $formD = $text.Normalize([Text.NormalizationForm]::FormD)
    $sb = New-Object Text.StringBuilder
    foreach ($ch in $formD.ToCharArray()) {
        if ([Globalization.CharUnicodeInfo]::GetUnicodeCategory($ch) -ne [Globalization.UnicodeCategory]::NonSpacingMark) {
            [void]$sb.Append($ch)
        }
    }
    return ($sb.ToString().ToLowerInvariant() -replace '[^a-z0-9]+', ' ').Trim()
}

$userAgent = 'Kouzina/1.0 (https://github.com/swatchii/kozina_v2)'

function Save-Image([string]$url, [string]$path) {
    & curl.exe -L -s -S -A $userAgent --max-time 90 -o $path $url 2>$null
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $path)) { return $false }
    return (Get-Item $path).Length -gt 1000
}

function Get-ImageExtension([string]$path) {
    $bytes = [System.IO.File]::ReadAllBytes($path)
    if ($bytes.Length -gt 12 -and $bytes[0] -eq 0x52 -and $bytes[1] -eq 0x49 -and
        $bytes[2] -eq 0x46 -and $bytes[3] -eq 0x46 -and
        $bytes[8] -eq 0x57 -and $bytes[9] -eq 0x45 -and
        $bytes[10] -eq 0x42 -and $bytes[11] -eq 0x50) {
        return 'webp'
    }
    if ($bytes.Length -gt 3 -and $bytes[0] -eq 0xFF -and $bytes[1] -eq 0xD8 -and $bytes[2] -eq 0xFF) {
        return 'jpg'
    }
    if ($bytes.Length -gt 4 -and $bytes[0] -eq 0x89 -and $bytes[1] -eq 0x50 -and
        $bytes[2] -eq 0x4E -and $bytes[3] -eq 0x47) {
        return 'png'
    }
    if ($bytes.Length -gt 4 -and $bytes[0] -eq 0x47 -and $bytes[1] -eq 0x49 -and
        $bytes[2] -eq 0x46 -and $bytes[3] -eq 0x38) {
        return 'gif'
    }
    return $null
}

function Licence-Label($result) {
    switch ($result.license) {
        'cc0' { return 'CC0' }
        'pdm' { return 'Public domain' }
        'by' { return "CC BY $($result.version)" }
        'by-sa' { return "CC BY-SA $($result.version)" }
        default { return $result.license.ToUpperInvariant() }
    }
}

$queries = [ordered]@{
    'amlou-khobz'                    = @{ manual = @{
            url = 'https://upload.wikimedia.org/wikipedia/commons/0/0e/Moroccan_breakfast_with_khlii_eggs_tagine_amlou_olive_oil_and_tea.jpg'
            title = 'Moroccan breakfast with khlii eggs tagine, amlou, olive oil and tea'
            creator = 'Al-Hamazi'
            license = 'by-sa'
            version = '4.0'
            licenseUrl = 'https://creativecommons.org/licenses/by-sa/4.0/'
            sourceUrl = 'https://commons.wikimedia.org/wiki/File:Moroccan_breakfast_with_khlii_eggs_tagine_amlou_olive_oil_and_tea.jpg'
        } }
    'assida'                         = @{ q = 'asida'; pick = 'Asida - Tunisian Breakfast' }
    'baghrir'                        = @{ q = 'baghrir'; pick = 'Baghrir avec sucre' }
    'bakoula'                        = @{ q = 'spinach stew'; pick = 'Spinach stew, Turkish style' }
    'batbout-thon'                   = @{ q = 'batbout bread'; manual = @{
            url = 'https://commons.wikimedia.org/wiki/Special:FilePath/Batbout.jpg?width=1400'
            title = 'Batbout'
            creator = 'Mostafa Zerig'
            license = 'by-sa'
            version = '4.0'
            licenseUrl = 'https://creativecommons.org/licenses/by-sa/4.0/'
            sourceUrl = 'https://commons.wikimedia.org/wiki/File:Batbout.jpg'
        } }
    'bissara'                        = @{ q = 'bissara soup' }
    'chorba-poulet'                  = @{ q = 'chorba soup' }
    'couscous-legumes'               = @{ q = 'moroccan couscous vegetables'; pick = 'Vegetable Stew for Couscous Royale' }
    'couscous-poulet'                = @{ q = 'chicken couscous'; pick = 'Chicken couscous in Tangier' }
    'couscous-tfaya'                 = @{ q = 'couscous tfaya' }
    'crevettes-pil-pil'              = @{ q = 'shrimp pil pil' }
    'foie-chermoula'                 = @{ q = 'moroccan liver'; pick = 'Boulfaf 4' }
    'ftour-zitoune'                  = @{ q = 'moroccan breakfast'; pick = 'Oualidia' }
    'gratin-chou-fleur'              = @{ q = 'cauliflower gratin'; pick = 'Cauliflower Gratin'; pickUrl = '9921633305' }
    'harcha'                         = @{ q = 'harcha'; pick = 'Harcha (Homemade)' }
    'harira'                         = @{ q = 'harira soup' }
    'hssoua-belboula'                = @{ q = 'barley porridge'; pick = 'Barley Porridge' }
    'jben-olives-miel'               = @{ q = 'jben'; pickUrl = 'JBEN_N' }
    'kefta-pommes-de-terre'          = @{ q = 'kefta'; pick = 'Kefta'; pickUrl = '4971298135' }
    'kefta-riz'                      = @{ q = 'kefta rice' }
    'lentilles-marocaine'            = @{ q = 'lentil stew'; pick = 'lentil stew with harissa' }
    'loubia'                         = @{ q = 'loubia'; pick = 'Loubia, Maroc' }
    'maakouda'                       = @{ q = 'maakouda'; pick = 'Maakouda' }
    'msemen'                         = @{ q = 'msemmen'; pick = 'Msemmen'; pickUrl = 'Msemmen.jpg' }
    'oeufs-cumin-khobz'              = @{ q = 'boiled eggs'; pick = 'boiled eggs'; pickUrl = '8562009028' }
    'omelette-epinards'              = @{ q = 'spinach omelette' }
    'omelette-tomates'               = @{ q = 'tomato omelette' }
    'pates-thon'                     = @{ q = 'tuna pasta' }
    'pates-tomate'                   = @{ q = 'pasta tomato sauce' }
    'pois-chiches-epinards'          = @{ q = 'chickpea spinach stew'; pick = 'Chickpea and Spinach Stew' }
    'pois-chiches-harissa'           = @{ q = 'chickpeas harissa' }
    'poisson-chermoula-four'         = @{ q = 'moroccan fish'; pick = 'Moroccan fish dish' }
    'poulet-mhamer'                  = @{ q = 'roasted chicken potatoes'; pick = 'roasted chicken + potatoes' }
    'rfissa'                         = @{ q = 'rfissa' }
    'riz-crevettes'                  = @{ q = 'prawn rice'; pick = 'Japanese fried rice with prawns' }
    'riz-poulet-legumes'             = @{ q = 'chicken rice vegetables' }
    'riz-thon-legumes'               = @{ q = 'tuna rice'; pick = 'Tuna Rice'; pickUrl = '494820691' }
    'salade-lentilles'               = @{ q = 'lentil salad' }
    'salade-marocaine-oeufs'         = @{ q = 'moroccan tomato salad' }
    'sardines-farcies'               = @{ q = 'stuffed sardines'; pick = 'Sardines stuffed with pastirma' }
    'saumon-riz-epinards'            = @{ q = 'salmon spinach rice'; pick = 'Salmon, spinach, yellow squash, rice' }
    'seffa-poulet'                   = @{ q = 'seffa'; pick = 'Moroccan Seffa' }
    'soupe-legumes'                  = @{ q = 'vegetable soup bowl'; pick = 'Free clear vegetable soup bowl' }
    'soupe-lentilles'                = @{ q = 'lentil soup' }
    'tajine-agneau-petits-pois'      = @{ q = 'lamb tagine'; pick = 'lamb tagine'; pickUrl = '5972313844' }
    'tajine-boeuf-pruneaux'          = @{ q = 'beef tagine prunes' }
    'tajine-courgettes-pois-chiches' = @{ q = 'vegetable tagine'; pick = 'Vegetable Tagine'; pickUrl = 'Vegetable_Tagine.jpg' }
    'tajine-kefta'                   = @{ q = 'kefta tagine'; pick = 'Kefta Tagine' }
    'tajine-oeufs-legumes'           = @{ q = 'shakshuka'; pick = 'Shakshuka by Calliopejen1' }
    'tajine-poisson-legumes'         = @{ q = 'fish tagine'; pick = 'Moroccan fish tagine' }
    'tajine-poulet-citron'           = @{ q = 'chicken tagine lemon olives' }
    'tajine-poulet-legumes'          = @{ q = 'chicken tagine vegetables'; pick = 'Chicken Tagine - Marrakech, Morocco' }
    'tajine-sardines'                = @{ q = 'grilled sardines'; pick = 'grilled sardines with wild sauteed spinach' }
    'taktouka'                       = @{ q = 'matbucha'; pick = 'Matboha' }
    'tanjia'                         = @{ q = 'tanjia marrakech' }
    'tofu-saute-riz'                 = @{ q = 'tofu vegetables rice' }
    'tortilla-pommes-de-terre'       = @{ q = 'tortilla espanola'; pick = 'Tortilla Espanola'; pickUrl = '4908824795' }
    'yaourt-dattes-miel'             = @{ q = 'yogurt honey dates'; pick = 'Yogurt with dates, orange and honey' }
    'zaalouk'                        = @{ q = 'zaalouk'; pick = 'Zaalouk 01'; pickUrl = 'Zaalouk_01.jpg' }
}

$avoid = @('shop', 'market', 'pottery', 'restaurant', 'menu', 'logo', 'map', 'poster', 'label',
    'woman', 'man ', 'person', 'people', 'cooking', 'preparation', 'preparing', 'raw ', 'uncooked',
    'ingredient', 'field', 'plant', 'tree', 'animal', 'cat ', 'dog ', 'building', 'street', 'hotel')

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$imageDir = Join-Path $root 'apps\web\public\recipes'
$manifestPath = Join-Path $PSScriptRoot 'recipe-images.json'
New-Item -ItemType Directory -Force -Path $imageDir | Out-Null

$manifest = [ordered]@{}
if (Test-Path $manifestPath) {
    $existing = Get-Content -Raw -Encoding UTF8 $manifestPath | ConvertFrom-Json
    foreach ($property in $existing.PSObject.Properties) {
        $manifest[$property.Name] = $property.Value
    }
}
$failures = @()
$i = 0

foreach ($slug in $queries.Keys) {
    $i++
    if ($Only -and $slug -notin $Only) { continue }
    $spec = $queries[$slug]
    $uri = 'https://api.openverse.org/v1/images/?q=' + [Uri]::EscapeDataString($spec.q) +
        '&page_size=20&license=by,by-sa,cc0,pdm'

    $response = $null
    $jsonPath = Join-Path $env:TEMP ("kouzina-openverse-" + $slug + ".json")
    for ($attempt = 1; $attempt -le 4; $attempt++) {
        try {
            & curl.exe -L -s -S -A $userAgent --max-time 60 -o $jsonPath $uri 2>$null
            if ($LASTEXITCODE -ne 0) { throw "curl exited with $LASTEXITCODE" }
            $response = Get-Content $jsonPath -Raw -Encoding UTF8 | ConvertFrom-Json
            Remove-Item $jsonPath -Force -ErrorAction SilentlyContinue
            break
        } catch {
            if ($attempt -eq 4) { throw "Openverse failed for '$slug': $($_.Exception.Message)" }
            Start-Sleep -Seconds (2 * $attempt)
        }
    }

    $candidates = @()
    $index = 0
    foreach ($r in $response.results) {
        $index++
        if (-not $r.url -or -not $r.title -or -not $r.thumbnail) { continue }
        if ($r.license -notin @('by', 'by-sa', 'cc0', 'pdm')) { continue }
        if (-not $r.width -or -not $r.height) { continue }
        if ($r.width -lt 600 -or $r.height -lt 400) { continue }
        $aspect = [double]$r.width / [double]$r.height
        if ($aspect -lt 0.55 -or $aspect -gt 2.2) { continue }

        $title = Normalize-Text $r.title
        $desc = Normalize-Text ($r.description + ' ' + (($r.tags | ForEach-Object { $_.name }) -join ' '))
        $score = 0.0
        $tokens = (Normalize-Text $spec.q) -split ' ' | Where-Object { $_.Length -ge 4 -and $_ -notin @('with', 'and', 'the', 'style') }
        $matched = 0
        foreach ($token in $tokens) {
            if ($title -match ('\b' + [regex]::Escape($token) + '\b')) { $score += 8; $matched++ }
            elseif ($desc -match ('\b' + [regex]::Escape($token) + '\b')) { $score += 2; $matched++ }
        }
        if ($matched -eq 0) { $score -= 12 }
        if ($title -match '\bmorocc') { $score += 4 }
        foreach ($bad in $avoid) {
            if ($title -match ('\b' + [regex]::Escape($bad.Trim()) + '\b')) { $score -= 10 }
        }
        $foodTag = $r.tags | Where-Object { $_.name -eq 'food' } | Select-Object -First 1
        if ($foodTag -and $foodTag.accuracy -gt 0.8) { $score += 3 }
        $score += [Math]::Min($r.width, 2400) / 1600.0
        $score -= $index * 0.08

        $candidates += [pscustomobject]@{
            score     = [Math]::Round($score, 2)
            title     = $r.title
            license   = $r.license
            version   = $r.license_version
            licenseUrl = $r.license_url
            creator   = $r.creator
            landing   = $r.foreign_landing_url
            url       = $r.url
            thumb     = $r.thumbnail
            width     = $r.width
            height    = $r.height
        }
    }

    $ordered = @()
    if ($spec.manual) {
        $manual = $spec.manual
        $ordered += [pscustomobject]@{
            score = 1000
            title = $manual.title
            license = $manual.license
            version = $manual.version
            licenseUrl = $manual.licenseUrl
            creator = $manual.creator
            landing = $manual.sourceUrl
            url = $manual.url
            thumb = $null
            width = 1400
            height = 1000
        }
    }
    if ($spec.pick -or $spec.pickUrl) {
        $ordered += $candidates | Where-Object {
            (-not $spec.pick -or $_.title -like ('*' + $spec.pick + '*')) -and
            (-not $spec.pickUrl -or $_.url -like ('*' + $spec.pickUrl + '*'))
        } | Sort-Object score -Descending
    }
    $ordered += $candidates | Sort-Object score -Descending
    $ordered = $ordered | Group-Object url | ForEach-Object { $_.Group[0] }

    if (-not $ordered) {
        $failures += $slug
        Write-Host (("{0,2}. {1,-32} NO CANDIDATE" -f $i, $slug))
        Start-Sleep -Milliseconds 900
        continue
    }

    $temp = Join-Path $env:TEMP ("kouzina-recipe-" + $slug + ".bin")
    $pick = $null
    $extension = $null
    foreach ($candidate in $ordered) {
        foreach ($source in @($candidate.thumb, $candidate.url)) {
            if (-not $source) { continue }
            $sources = @()
            if ($source -match '^https://upload\.wikimedia\.org/.+/([^/]+)$') {
                $remoteName = [Uri]::UnescapeDataString($Matches[1])
                $sources += 'https://commons.wikimedia.org/wiki/Special:FilePath/' +
                    [Uri]::EscapeDataString($remoteName) + '?width=1400'
            }
            $sources += $source
            foreach ($candidateSource in $sources) {
                $extension = $null
                if (Save-Image $candidateSource $temp) {
                    $extension = Get-ImageExtension $temp
                }
                if ($extension) {
                    $pick = $candidate
                    break
                }
            }
            if ($pick) { break }
        }
        if ($pick) { break }
    }

    if (-not $pick) {
        Remove-Item $temp -Force -ErrorAction SilentlyContinue
        $failures += $slug
        Write-Host ("{0,2}. {1,-32} NO DOWNLOADABLE IMAGE" -f $i, $slug)
        Start-Sleep -Milliseconds 900
        continue
    }

    $fileName = "$slug.$extension"
    $destination = Join-Path $imageDir $fileName
    Get-ChildItem $imageDir -Filter "$slug.*" |
        Where-Object { $_.Name -ne $fileName } |
        Remove-Item -Force -ErrorAction SilentlyContinue
    Copy-Item -Path $temp -Destination $destination -Force
    Remove-Item $temp -Force -ErrorAction SilentlyContinue

    $licence = Licence-Label $pick
    $credit = $pick.title
    if ($pick.creator) { $credit += ' - ' + $pick.creator }
    $credit += ' (' + $licence + ')'

    $manifest[$slug] = [pscustomobject]@{
        file         = '/recipes/' + $fileName
        title        = $pick.title
        creator      = $pick.creator
        licence      = $licence
        licenceUrl   = $pick.licenseUrl
        credit       = $credit
        sourceUrl    = $pick.landing
        originalUrl  = $pick.url
        query        = $spec.q
    }
    Write-Host ("{0,2}. {1,-32} OK  {2} | {3}" -f $i, $slug, $licence, $pick.title)
    Start-Sleep -Milliseconds 900
}

$json = $manifest | ConvertTo-Json -Depth 6
[System.IO.File]::WriteAllText($manifestPath, $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Host ''
Write-Host ("Wrote {0} photos to {1}" -f $manifest.Count, $imageDir)
Write-Host ("Wrote attribution manifest to {0}" -f $manifestPath)
if ($failures.Count -gt 0) {
    Write-Host ("No candidate for: {0}" -f ($failures -join ', '))
    exit 1
}
