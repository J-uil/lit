# 冒烟测试：学生端 + 管理端主要页面
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'

function Check($path, $sess, $mustContain) {
    try {
        $r = Invoke-WebRequest -Uri ($base + $path) -WebSession $sess -UseBasicParsing -TimeoutSec 30
        $ok = 'OK '
        if ($mustContain) {
            if ($r.Content -like "*$mustContain*") { $ok = 'OK ' } else { $ok = 'MISS(' + $mustContain + ') ' }
        }
        return $ok + $r.StatusCode + ' ' + $path + ' len=' + $r.Content.Length
    } catch {
        return 'ERR ' + $path + ' ' + $_.Exception.Message
    }
}

function Login($user, $pwd) {
    $s = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $r = Invoke-WebRequest -Uri ($base + '/login') -Method Post -Body @{ username = $user; password = $pwd } -WebSession $s -UseBasicParsing -TimeoutSec 30 -MaximumRedirection 5
    Write-Output ("LOGIN $user -> " + $r.StatusCode + ' ' + $r.BaseResponse.RequestMessage.RequestUri)
    return $s
}

# 未登录访问
$anon = New-Object Microsoft.PowerShell.Commands.WebRequestSession
Check '/' $anon '校园' | Write-Output
Check '/orders' $anon '订单大厅' | Write-Output
Check '/announcements' $anon '公告' | Write-Output
Check '/orders/1' $anon '接单' | Write-Output
Check '/my/orders' $anon '' | Write-Output

# 学生登录
$stu = Login 'student01' '123456'
Check '/' $stu '首页' | Write-Output
Check '/orders' $stu '订单大厅' | Write-Output
Check '/orders/new' $stu '发布需求' | Write-Output
Check '/orders/1' $stu '操作日志' | Write-Output
Check '/my/orders' $stu '我的订单' | Write-Output
Check '/my/history' $stu '浏览' | Write-Output
Check '/my/auth' $stu '实名认证' | Write-Output
Check '/my/profile' $stu '个人中心' | Write-Output
Check '/announcements/1' $stu '' | Write-Output

# 管理员登录
$adm = Login 'admin' 'admin123'
Check '/admin/dashboard' $adm '数据看板' | Write-Output
Check '/admin/users' $adm '用户管理' | Write-Output
Check '/admin/auths' $adm '实名认证审核' | Write-Output
Check '/admin/orders' $adm '订单监管' | Write-Output
Check '/admin/orders/1' $adm '订单详情' | Write-Output
Check '/admin/violations' $adm '违约' | Write-Output
Check '/admin/reports' $adm '举报' | Write-Output
Check '/admin/browse' $adm '浏览' | Write-Output
Check '/admin/announcements' $adm '公告' | Write-Output
