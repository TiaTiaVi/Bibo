# ============================================================
#  Bibo's Planting Diary - Voice Generator
#  Uses Windows' built-in text-to-speech (System.Speech / SAPI)
#  to create REAL spoken voice-over .wav files for the app.
#
#  Run by double-clicking generate_bibo_voice.bat
#  (or right-click this .ps1 -> Run with PowerShell)
#
#  To change wording or add new lines later, just edit the
#  $lines list below and run it again.
# ============================================================

Add-Type -AssemblyName System.Speech
$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer

# Prefer a clear, friendly voice if it's installed.
$prefs = 'Microsoft Zira Desktop', 'Microsoft David Desktop'
foreach ($v in $prefs) { try { $synth.SelectVoice($v); break } catch { } }

# Slightly slower + gentle pitch suits young children.
$synth.Rate = -1

$raw = Join-Path $PSScriptRoot 'app\src\main\res\raw'
if (-not (Test-Path $raw)) {
    Write-Host "ERROR: could not find $raw" -ForegroundColor Red
    Write-Host "Make sure this file sits in the Bibo project root folder."
    Read-Host "Press Enter to exit"
    exit 1
}

# resource_name = spoken line   (these match the lines in strings.xml)
$lines = [ordered]@{
    'vo_bibo_intro' = "Hi, I'm Bibo! This is Bibo's Planting Diary. So, let's go meet Bibo's uncle!"
    'vo_uncle_call' = "Bibo, come here! Look at my balsam plant - it has a flower now!"
}

foreach ($k in $lines.Keys) {
    $out = Join-Path $raw ($k + '.wav')
    $synth.SetOutputToWaveFile($out)
    $synth.Speak($lines[$k])
    Write-Host "Created $out" -ForegroundColor Green
}
$synth.Dispose()

# Remove the old placeholder "chime" versions so Android doesn't see
# two resources with the same name (vo_bibo_intro.ogg + vo_bibo_intro.wav).
Get-ChildItem $raw -Filter 'vo_*.ogg' -ErrorAction SilentlyContinue | Remove-Item -Force

Write-Host ""
Write-Host "Done! Bibo and Uncle now have real voices." -ForegroundColor Cyan
Write-Host "Rebuild / re-run the app in Android Studio to hear them."
Read-Host "Press Enter to close"
