# Re-encodes oversized vendored recipe photos so the web app stays light.
#
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File infra\dev\optimise-recipe-images.ps1
#        powershell -NoProfile -ExecutionPolicy Bypass -File infra\dev\optimise-recipe-images.ps1 -WhatIf
#
# Photos wider or taller than 1400 px (or heavier than 500 KB) are resized to a 1400 px longest side and
# re-encoded as JPEG quality 82. EXIF orientation is baked into the pixels before the metadata is dropped.
# Already-small files are left untouched, so running this twice is safe.

param(
    [string] $Directory,
    [int] $MaxSide = 1400,
    [int] $Quality = 82,
    [int] $MinBytes = 524288,
    [switch] $WhatIf
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

if (-not $Directory) {
    $Directory = Join-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) 'apps\web\public\recipes'
}
if (-not (Test-Path $Directory)) { throw "Recipe photo directory not found: $Directory" }

$codec = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() |
    Where-Object { $_.MimeType -eq 'image/jpeg' } | Select-Object -First 1
$encoder = [System.Drawing.Imaging.Encoder]::Quality
$parameters = New-Object System.Drawing.Imaging.EncoderParameters 1
$parameters.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter $encoder, $Quality

function Get-Orientation($image) {
    try {
        $item = $image.GetPropertyItem(0x0112)
        if ($item -and $item.Value.Length -ge 2) { return [int]$item.Value[0] }
    } catch {
        # Most stripped photos have no EXIF block; treat them as upright.
    }
    return 1
}

function Get-RotateFlip($orientation) {
    switch ($orientation) {
        2 { return [System.Drawing.RotateFlipType]::RotateNoneFlipX }
        3 { return [System.Drawing.RotateFlipType]::Rotate180FlipNone }
        4 { return [System.Drawing.RotateFlipType]::RotateNoneFlipY }
        5 { return [System.Drawing.RotateFlipType]::Rotate90FlipX }
        6 { return [System.Drawing.RotateFlipType]::Rotate90FlipNone }
        7 { return [System.Drawing.RotateFlipType]::Rotate270FlipX }
        8 { return [System.Drawing.RotateFlipType]::Rotate270FlipNone }
        default { return [System.Drawing.RotateFlipType]::RotateNoneFlipNone }
    }
}

$saved = 0
$updated = 0
foreach ($file in Get-ChildItem $Directory -File | Where-Object { $_.Extension -in @('.jpg', '.jpeg') }) {
    $image = $null
    try {
        $image = [System.Drawing.Image]::FromFile($file.FullName)
        $longest = [Math]::Max($image.Width, $image.Height)
        if ($longest -le $MaxSide -and $file.Length -le $MinBytes) { continue }

        $scale = [Math]::Min(1.0, $MaxSide / [double]$longest)
        $width = [Math]::Max(1, [int][Math]::Round($image.Width * $scale))
        $height = [Math]::Max(1, [int][Math]::Round($image.Height * $scale))

        $orientation = Get-Orientation $image
        $rotation = Get-RotateFlip $orientation
        if ($rotation -ne [System.Drawing.RotateFlipType]::RotateNoneFlipNone) { $image.RotateFlip($rotation) }

        $bitmap = New-Object System.Drawing.Bitmap $width, $height
        $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
        try {
            $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
            $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
            $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
            $graphics.DrawImage($image, 0, 0, $width, $height)
        } finally {
            $graphics.Dispose()
            # Release the source file before the rewritten copy replaces it on Windows.
            $image.Dispose()
            $image = $null
        }

        $before = $file.Length
        if ($WhatIf) {
            $bitmap.Dispose()
            Write-Output ("would resize {0}: {1}x{2} {3:N0} KB -> {4}x{5}" -f $file.Name, $image.Width, $image.Height, ($before / 1KB), $width, $height)
            continue
        }

        $temp = Join-Path $env:TEMP ('kouzina-photo-' + [Guid]::NewGuid().ToString('N') + '.jpg')
        try {
            $bitmap.Save($temp, $codec, $parameters)
            $bitmap.Dispose()
            $bitmap = $null
            $after = (Get-Item $temp).Length
            if ($after -lt $before) {
                Move-Item -LiteralPath $temp -Destination $file.FullName -Force
                $saved += ($before - $after)
                $updated++
                Write-Output ("resized {0}: {1:N0} KB -> {2:N0} KB" -f $file.Name, ($before / 1KB), ($after / 1KB))
            } else {
                Remove-Item -LiteralPath $temp -Force
                Write-Output ("kept   {0}: re-encode was not smaller" -f $file.Name)
            }
        } finally {
            if ($bitmap) { $bitmap.Dispose() }
            Remove-Item -LiteralPath $temp -Force -ErrorAction SilentlyContinue
        }
    } finally {
        if ($image) { $image.Dispose() }
    }
}

if (-not $WhatIf) {
    Write-Output ("Done: {0} file(s) rewritten, {1:N1} MB saved." -f $updated, ($saved / 1MB))
}
