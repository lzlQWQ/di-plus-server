<#
.SYNOPSIS
验证 Spring Boot 成品并返回独立的运行副本路径。重复启动同一版本时复用已校验的副本。
#>
[CmdletBinding()]
param(
    [string]$Source = (Join-Path $PSScriptRoot '../di-plus-boot/target/di-plus-boot-0.0.1.jar'),
    [string]$Directory = (Join-Path ([IO.Path]::GetTempPath()) 'di-plus-runtime')
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$inputFile = Get-Item -LiteralPath $Source
$hash = (Get-FileHash -LiteralPath $inputFile.FullName -Algorithm SHA256).Hash
$folder = [IO.Directory]::CreateDirectory([IO.Path]::GetFullPath($Directory))
$target = Join-Path $folder.FullName ('di-plus-boot-' + $hash.Substring(0,16) + '.jar')
$archive = [IO.Compression.ZipFile]::OpenRead($inputFile.FullName)
try {
    foreach ($entry in @('BOOT-INF/classes/com/diluxue/diplus/boot/DiPlusApplication.class',
                         'BOOT-INF/classes/com/diluxue/diplus/boot/module/business/product/item/constant/ProductItemDictionaries.class')) {
        if (!$archive.GetEntry($entry)) { throw "Incomplete Spring Boot package, missing $entry" }
    }
} finally {
    $archive.Dispose()
}
# 不覆盖已运行文件。构建中出现变动或复制不完整时拒绝启动。
if (!(Test-Path -LiteralPath $target)) {
    $temp = Join-Path $folder.FullName ([IO.Path]::GetRandomFileName())
    try {
        [IO.File]::Copy($inputFile.FullName, $temp)
        if ((Get-FileHash -LiteralPath $temp -Algorithm SHA256).Hash -ne $hash) { throw 'Package changed during copy.' }
        [IO.File]::Move($temp, $target)
    } finally {
        if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp }
    }
}
if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $hash) { throw 'Invalid runtime copy.' }
Write-Output $target
