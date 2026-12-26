# The shipped PNGs are the original art. Do not regenerate them from the old portrait designs.
param([string]$OutDir, [string]$Sheet)
$ErrorActionPreference = 'Stop'
$source = (Get-Item -LiteralPath (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\primordial\textures\gui\bossbar')).FullName
$bars = @(Get-ChildItem -LiteralPath $source -File -Filter '*.png' | Sort-Object Name)
if (!$bars.Count) { throw "No boss bars in $source" }

if ($Sheet) {
    Add-Type -AssemblyName System.Drawing
    $path = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Sheet)
    if ([IO.Path]::GetDirectoryName($path) -eq $source) { throw 'Save the preview outside the boss bar textures directory.' }
    # Each logical pixel occupies 4x4 texels. Preview at native texture resolution.
    $scale = 4
    $rowHeight = 34 * $scale
    $canvas = [Drawing.Bitmap]::new((256 * $scale), ($bars.Count * $rowHeight))
    $g = [Drawing.Graphics]::FromImage($canvas)
    try {
        $g.Clear([Drawing.Color]::FromArgb(15, 19, 29))
        $g.InterpolationMode = 'NearestNeighbor'
        $g.PixelOffsetMode = 'Half'
        for ($i = 0; $i -lt $bars.Count; $i++) {
            $image = [Drawing.Image]::FromFile($bars[$i].FullName)
            try {
                if ($image.Width -ne 1024 -or $image.Height -ne 256) { throw "Expected 1024x256: $($bars[$i].Name)" }
                $y = $i * $rowHeight
                # Empty track, 70% fill, then the transparent frame.
                foreach ($layer in @(@(37,14,44,182,6), @(37,14,36,127,6), @(0,0,0,256,34))) {
                    $x, $dy, $v, $w, $h = $layer
                    $rect = [Drawing.Rectangle]::new(($x*$scale), ($y+$dy*$scale), ($w*$scale), ($h*$scale))
                    $g.DrawImage($image, $rect, 0, ($v*$scale), $rect.Width, $rect.Height, [Drawing.GraphicsUnit]::Pixel)
                }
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
    if ($target -ne $source) {
        Copy-Item -LiteralPath $bars.FullName -Destination $target
    }
}
