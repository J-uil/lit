$ErrorActionPreference = 'Continue'
$base = 'http://localhost:8080'
$s = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$lines = @()

try {
    $login = Invoke-WebRequest -Uri ($base + '/login') -Method Post -Body @{username='student01';password='123456'} -WebSession $s -UseBasicParsing -TimeoutSec 30 -MaximumRedirection 5
    $lines += "login status=$($login.StatusCode) final=$($login.BaseResponse.RequestMessage.RequestUri) len=$($login.Content.Length)"
} catch {
    $lines += "login ERR: $($_.Exception.Message)"
    if ($_.Exception.Response) { $lines += "code=$([int]$_.Exception.Response.StatusCode)" }
}

try {
    $home = Invoke-WebRequest -Uri ($base + '/') -WebSession $s -UseBasicParsing -TimeoutSec 30
    $lines += "home status=$($home.StatusCode) len=$($home.Content.Length) indexHit=$($home.Content.Contains('最新待接需求')) errHit=$($home.Content.Contains('页面走丢了'))"
} catch {
    $lines += "home ERR: $($_.Exception.Message)"
}

$lines += "cookies=" + ($s.Cookies.GetCookies($base) | ForEach-Object { $_.Name })
[IO.File]::WriteAllLines("C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\probe2.txt", $lines)
