$ErrorActionPreference = 'Continue'
$base = 'http://localhost:8080'
$s = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$lines = @()

try {
    Invoke-WebRequest -Uri ($base + '/login') -Method Post -Body @{username='student01';password='123456'} -WebSession $s -UseBasicParsing -TimeoutSec 30 -MaximumRedirection 0 | Out-Null
    $lines += 'login no-redirect-returned'
} catch {
    $lines += 'login redirect caught: ' + $_.Exception.Message
}

foreach ($path in @('/', '/?denied=false', '/orders', '/my/orders')) {
    $r = Invoke-WebRequest -Uri ($base + $path) -WebSession $s -UseBasicParsing -TimeoutSec 30 -SkipHttpErrorCheck
    $lines += "$path -> $([int]$r.StatusCode) len=$($r.Content.Length) indexHit=$($r.Content.Contains('最新待接需求')) errHit=$($r.Content.Contains('页面走丢了'))"
    [IO.File]::WriteAllText("C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\body-500.html", $r.Content)
}
[IO.File]::WriteAllLines("C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\probe5.txt", $lines)
