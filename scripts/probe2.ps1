$ErrorActionPreference = 'Continue'
$base = 'http://localhost:8080'
$s = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$lines = @()

$login = Invoke-WebRequest -Uri ($base + '/login') -Method Post -Body @{username='student01';password='123456'} -WebSession $s -UseBasicParsing -TimeoutSec 30 -SkipHttpErrorCheck -MaximumRedirection 0
$lines += "login status=$([int]$login.StatusCode) location=$($login.Headers.Location) len=$($login.Content.Length)"

$r2 = Invoke-WebRequest -Uri ($base + '/') -WebSession $s -UseBasicParsing -TimeoutSec 30 -SkipHttpErrorCheck
$idx = $r2.Content.IndexOf('最新待接需求')
$lines += "home status=$([int]$r2.StatusCode) len=$($r2.Content.Length) idxPos=$idx hasFooter=$($r2.Content.Contains('校园接单平台')) hasErr=$($r2.Content.Contains('页面走丢了')) hasUser=$($r2.Content.Contains('student01'))"
if ($idx -gt 0) { $lines += "snippet=" + $r2.Content.Substring([Math]::Max(0,$idx-200), 500).Replace("`r",' ').Replace("`n",' ') }

[IO.File]::WriteAllLines("C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\probe3.txt", $lines)
