# 打包提交物（排除 node_modules / dist / target / 日志 / 离线镜像包），生成任务书要求的 zip
# 用法：.\make_zip.ps1 -Name "计科2301_第3组_group-purchase_张三"
param([string]$Name = "group-purchase_提交包")

$src = "D:\group-purchase"
$stage = Join-Path $env:TEMP ("gp_pack_" + [guid]::NewGuid().ToString("N").Substring(0, 6))
New-Item -ItemType Directory -Path $stage -Force | Out-Null

# /E 含子目录（含空目录），/XD 排除目录，/XF 排除文件（_ 开头的是调试用的临时文件）
# release/ 放的是 docker save 导出的镜像包（约 440MB），单独用 U 盘交付，不进提交 zip
robocopy $src $stage /E /NFL /NDL /NJH /NJS /NP `
    /XD node_modules dist target .git .idea __pycache__ release .run logs `
    /XF *.log jmeter.log *.zip *.tar *.tar.gz *.bak *备份*.docx _diag_*.png _v_*.png diag_search.cjs | Out-Null

$zip = Join-Path $src ($Name + ".zip")
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $stage "*") -DestinationPath $zip -CompressionLevel Optimal
Remove-Item $stage -Recurse -Force

$size = "{0:N1} MB" -f ((Get-Item $zip).Length / 1MB)
$files = (Get-ChildItem $src -Recurse -File | Where-Object {
    $_.FullName -notmatch '\\(node_modules|dist|target|\.git)\\' -and $_.Extension -ne '.log'
}).Count
"已打包：$zip（$size，约 $files 个文件）"
