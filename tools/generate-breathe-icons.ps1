# Generates the Breathe Weather launcher icons (legacy PNGs) for res_fork.
# The adaptive icon (API 26+) is described by XML vectors:
#   drawable/ic_launcher_background.xml, drawable-v24/ic_launcher_foreground.xml,
#   drawable-v24/ic_launcher_monochrome.xml
# Run:  powershell -ExecutionPolicy Bypass -File tools\generate-breathe-icons.ps1

Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent $PSScriptRoot
$resDir = Join-Path $root "app\src\res_fork"
$densities = [ordered]@{ "mdpi" = 48; "hdpi" = 72; "xhdpi" = 96; "xxhdpi" = 144; "xxxhdpi" = 192 }

function New-RoundedPath([double]$x, [double]$y, [double]$w, [double]$h, [double]$r) {
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $path.AddArc([float]$x, [float]$y, [float]$d, [float]$d, 180, 90)
    $path.AddArc([float]($x + $w - $d), [float]$y, [float]$d, [float]$d, 270, 90)
    $path.AddArc([float]($x + $w - $d), [float]($y + $h - $d), [float]$d, [float]$d, 0, 90)
    $path.AddArc([float]$x, [float]($y + $h - $d), [float]$d, [float]$d, 90, 90)
    $path.CloseFigure()
    return $path
}

function New-BreatheIcon([int]$size, [bool]$round, [string]$file) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.Clear([System.Drawing.Color]::Transparent)

    $rect = New-Object System.Drawing.Rectangle(0, 0, $size, $size)
    if ($round) {
        $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
        $clip.AddEllipse($rect)
    } else {
        $clip = New-RoundedPath 0 0 $size $size ($size * 0.22)
    }
    $g.SetClip($clip)

    $gradient = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        $rect,
        [System.Drawing.Color]::FromArgb(255, 31, 111, 224),
        [System.Drawing.Color]::FromArgb(255, 111, 184, 240),
        90
    )
    $g.FillRectangle($gradient, $rect)


    $u = $size / 108.0

    # sun
    $sun = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 212, 134))
    $sunR = 10.5 * $u
    $g.FillEllipse($sun, [float]((74 * $u) - $sunR), [float]((36 * $u) - $sunR), [float]($sunR * 2), [float]($sunR * 2))

    # cloud: three puffs + rounded base
    $white = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
    $g.FillEllipse($white, [float]((44 * $u) - (12 * $u)), [float]((59 * $u) - (12 * $u)), [float](24 * $u), [float](24 * $u))
    $g.FillEllipse($white, [float]((57 * $u) - (15 * $u)), [float]((53 * $u) - (15 * $u)), [float](30 * $u), [float](30 * $u))
    $g.FillEllipse($white, [float]((70 * $u) - (11 * $u)), [float]((59 * $u) - (11 * $u)), [float](22 * $u), [float](22 * $u))
    $base = New-RoundedPath (30 * $u) (57 * $u) (52 * $u) (17 * $u) (8.5 * $u)
    $g.FillPath($white, $base)

    $g.ResetClip()
    $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)

    $g.Dispose()
    $bmp.Dispose()
    $gradient.Dispose()
    $sun.Dispose()
    $white.Dispose()
    $base.Dispose()
    $clip.Dispose()
    Write-Output "  $file"
}

foreach ($density in $densities.Keys) {
    $size = $densities[$density]
    $dir = Join-Path $resDir "mipmap-$density"
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
    New-BreatheIcon $size $false (Join-Path $dir "ic_launcher.png")
    New-BreatheIcon $size $true (Join-Path $dir "ic_launcher_round.png")
}

# Logo used on the "About" screen (R.drawable.ic_launcher_round)
$aboutDir = Join-Path $resDir "drawable-xxhdpi"
if (-not (Test-Path $aboutDir)) { New-Item -ItemType Directory -Path $aboutDir | Out-Null }
New-BreatheIcon 512 $true (Join-Path $aboutDir "ic_launcher_round.png")

Write-Output "Done."
