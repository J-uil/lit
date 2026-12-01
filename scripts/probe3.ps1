$ErrorActionPreference = 'Continue'
$base = 'http://localhost:8080'
$lines = @()

$r = Invoke-WebRequest -Uri ($base + '/') -UseBasicParsing -TimeoutSec 30 -SkipHttpErrorCheck
$c = $r.Content
$lines += "status=$([int]$r.StatusCode) len=$($c.Length) endsHtml=$($c.TrimEnd().EndsWith('</html>')) hasCards=$($c.Contains('查看并接单')) hasFooter=$($c.Contains('校园接单平台'))"
$i = $c.IndexOf('hero-stats')
if ($i -gt 0) { $lines += 'HERO=' + $c.Substring($i, 420).Replace("`r",' ').Replace("`n",' ') }
$lines += 'TAIL=' + $c.Substring([Math]::Max(0, $c.Length - 300)).Replace("`r",' ').Replace("`n",' ')

[IO.File]::WriteAllLines("C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\probe4.txt", $lines)
