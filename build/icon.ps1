# Regenerate both launcher icons from the vector mark used in ui/src/brand/kite.svg.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName PresentationCore,WindowsBase
$root = Split-Path -Parent $PSScriptRoot
$svg = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'ui\src\brand\kite.svg')
$shapes = [regex]::Matches($svg, ' d="([^"]+)"') | ForEach-Object { $_.Groups[1].Value }
$colors = [regex]::Matches($svg, 'fill="(#[a-fA-F0-9]{6})"') | ForEach-Object { $_.Groups[1].Value }
if ($shapes.Count -ne 5 -or $colors.Count -ne 5) { throw "Unexpected brand drawing" }
$cream = '#FFF4DE'
$android = @(
    '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">',
    ('    <path android:fillColor="'+$cream+'" android:pathData="M0 0H108V108H0Z"/>'),
    '    <group android:scaleX="0.735" android:scaleY="0.735" android:translateX="17.25" android:translateY="17.25">'
)
function New-InkBrush([string]$color) {
    return [System.Windows.Media.SolidColorBrush]::new([System.Windows.Media.ColorConverter]::ConvertFromString($color))
}
for ($i=0; $i -lt $shapes.Count; $i++) {
    $color = $colors[$i]
    $android += ('        <path android:fillColor="'+$color+'" android:pathData="'+$shapes[$i]+'"/>')
}
$android += @('    </group>', '</vector>')
[IO.File]::WriteAllLines((Join-Path $root 'android\res\drawable\ic_shelf.xml'), [string[]]$android, [Text.UTF8Encoding]::new($false))
# A centred 50 dp silhouette leaves room for Android adaptive masks.
$ink = $android | Where-Object { $_ -notmatch 'M0 0H108V108H0Z' } | ForEach-Object { $_.Replace('0.735','0.504').Replace('17.25','28.80') }
[IO.File]::WriteAllLines((Join-Path $root 'android\res\drawable\kite_ink.xml'), [string[]]$ink, [Text.UTF8Encoding]::new($false))
[IO.File]::WriteAllText((Join-Path $root 'android\res\values\kite.xml'), ('<resources><color name="kite_paper">'+$cream+'</color></resources>' + [Environment]::NewLine), [Text.UTF8Encoding]::new($false))
$frames = @()
$sizes = 16,20,24,32,40,48,64,96,128,256
foreach ($n in $sizes) {
    $visual = [System.Windows.Media.DrawingVisual]::new()
    $d = $visual.RenderOpen()
    $k = $n/124.0
    $d.PushTransform([System.Windows.Media.ScaleTransform]::new($k,$k))
    $d.DrawRoundedRectangle((New-InkBrush $cream),$null,[Windows.Rect]::new(1,1,122,122),24,24)
    $d.PushTransform([System.Windows.Media.TranslateTransform]::new(12,12))
    for ($i=0; $i -lt $shapes.Count; $i++) {
        $color = $colors[$i]
        $d.DrawGeometry((New-InkBrush $color),$null,[System.Windows.Media.Geometry]::Parse($shapes[$i]))
    }
    $d.Pop()
    $d.Pop()
    $d.Close()
    $bitmap = [System.Windows.Media.Imaging.RenderTargetBitmap]::new($n,$n,96,96,[System.Windows.Media.PixelFormats]::Pbgra32)
    $bitmap.Render($visual)
    $encoder = [System.Windows.Media.Imaging.PngBitmapEncoder]::new()
    $encoder.Frames.Add([System.Windows.Media.Imaging.BitmapFrame]::Create($bitmap))
    $buffer = [IO.MemoryStream]::new()
    $encoder.Save($buffer)
    $frames += ,$buffer.ToArray()
    $buffer.Dispose()
}
$builder = [IO.MemoryStream]::new()
$encoded = [IO.BinaryWriter]::new($builder)
$encoded.Write([uint16]0)
$encoded.Write([uint16]1)
$encoded.Write([uint16]$frames.Length)
$pos = 6+16*$frames.Length
for ($i=0; $i -lt $frames.Length; $i++) {
    $encoded.Write([byte]($sizes[$i]%256))
    $encoded.Write([byte]($sizes[$i]%256))
    $encoded.Write([uint16]0)
    $encoded.Write([uint16]1)
    $encoded.Write([uint16]32)
    $encoded.Write([int]$frames[$i].Length)
    $encoded.Write([int]$pos)
    $pos += $frames[$i].Length
}
foreach ($frame in $frames) { $encoded.Write([byte[]]$frame) }
[IO.File]::WriteAllBytes((Join-Path $root 'windows\shelf.ico'), $builder.ToArray())
$encoded.Dispose()
$builder.Dispose()
