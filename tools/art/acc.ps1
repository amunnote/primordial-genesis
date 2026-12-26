# The tracked strips are the source art. Export copies only, never regenerate from the legacy C# designs.
param(
    [string]$OutDir,
    [string]$Sheet,
    [ValidateRange(0, 7)][int]$Frame = 0
)
$ErrorActionPreference = 'Stop'
$items = (Get-Item -LiteralPath (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\primordial\textures\item')).FullName
$icons = @(Get-ChildItem -LiteralPath $items -Filter '*_accessory.png' -File | Sort-Object Name)
if (!$icons.Count) { throw "No accessory strips in $items" }

if ($Sheet) {
    Add-Type -AssemblyName System.Drawing
    $path = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Sheet)
    if ([IO.Path]::GetDirectoryName($path) -eq $items) { throw 'Save the preview outside the item textures directory.' }
    $cols = 8
    $cell = 100
    $rows = [int][Math]::Ceiling($icons.Count / $cols)
    $canvas = [Drawing.Bitmap]::new($cols * $cell, $rows * $cell)
    $g = [Drawing.Graphics]::FromImage($canvas)
    try {
        $g.Clear([Drawing.Color]::FromArgb(21, 25, 34))
        $g.InterpolationMode = 'NearestNeighbor'
        $g.PixelOffsetMode = 'Half'
        for ($i = 0; $i -lt $icons.Count; $i++) {
            $image = [Drawing.Image]::FromFile($icons[$i].FullName)
            try {
                if ($image.Width -ne 16 -or $image.Height -ne 128) { throw "Expected 16x128: $($icons[$i].Name)" }
                $x = ($i % $cols) * $cell + 2
                $y = [int][Math]::Floor($i / $cols) * $cell + 2
                $rect = [Drawing.Rectangle]::new($x, $y, 96, 96)
                $g.DrawImage($image, $rect, 0, (16 * $Frame), 16, 16, [Drawing.GraphicsUnit]::Pixel)
            } finally { $image.Dispose() }
        }
        $canvas.Save($path, [Drawing.Imaging.ImageFormat]::Png)
    } finally {
        $g.Dispose()
        $canvas.Dispose()
    }
}

if ($OutDir) {
    $target = (New-Item -Path $OutDir -ItemType Directory -Force).FullName.TrimEnd('\','/')
    if ($target -ne $items) {
        foreach ($icon in $icons) {
            Copy-Item -LiteralPath $icon.FullName, "$($icon.FullName).mcmeta" -Destination $target
        }
    }
}
