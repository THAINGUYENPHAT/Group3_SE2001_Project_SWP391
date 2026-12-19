param([int]$MinimumBytes = 153600)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$project = Split-Path -Parent $PSScriptRoot
$web = Join-Path $project 'src/main/webapp'
$imageRoot = Join-Path $web 'assets/images'
$output = Join-Path $imageRoot 'optimized'
[IO.Directory]::CreateDirectory($output) | Out-Null
$encoder = [Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() |
    Where-Object { $_.MimeType -eq 'image/jpeg' } | Select-Object -First 1
$entries = New-Object 'System.Collections.Generic.List[string]'
foreach ($folder in @('sku_images', 'product_gallery', 'products')) {
    $source = Join-Path $imageRoot $folder
    if (-not (Test-Path -LiteralPath $source)) { continue }
    foreach ($file in Get-ChildItem -LiteralPath $source -Recurse -File |
        Where-Object { $_.Extension -match '^\.(jpg|jpeg|png)$' -and $_.Length -gt $MinimumBytes }) {
        $relative = $file.FullName.Substring($web.Length + 1).Replace('\', '/')
        $targetBase = Join-Path $output $file.FullName.Substring($imageRoot.Length + 1)
        [IO.Directory]::CreateDirectory((Split-Path -Parent $targetBase)) | Out-Null
        try {
            $image = [Drawing.Image]::FromFile($file.FullName)
        } catch {
            Write-Warning ("Skipping unsupported image: " + $relative)
            continue
        }
        try {
            foreach ($size in @(@('display', 1000, 85L), @('thumb', 240, 78L))) {
                $scale = [Math]::Min(1.0, $size[1] / [double][Math]::Max($image.Width, $image.Height))
                $width = [Math]::Max(1, [int][Math]::Round($image.Width * $scale))
                $height = [Math]::Max(1, [int][Math]::Round($image.Height * $scale))
                $bitmap = New-Object Drawing.Bitmap($width, $height)
                $graphics = [Drawing.Graphics]::FromImage($bitmap)
                $parameters = New-Object Drawing.Imaging.EncoderParameters(1)
                try {
                    $graphics.Clear([Drawing.Color]::White)
                    $graphics.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
                    $graphics.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::HighQuality
                    $graphics.DrawImage($image, 0, 0, $width, $height)
                    $parameters.Param[0] = New-Object Drawing.Imaging.EncoderParameter(
                        [Drawing.Imaging.Encoder]::Quality, [long]$size[2])
                    $bitmap.Save($targetBase + '.' + $size[0] + '.jpg', $encoder, $parameters)
                } finally {
                    $parameters.Dispose()
                    $graphics.Dispose()
                    $bitmap.Dispose()
                }
            }
            $entries.Add($relative)
        } finally {
            $image.Dispose()
        }
    }
}
Write-Output ("Optimized {0} product images" -f $entries.Count)
