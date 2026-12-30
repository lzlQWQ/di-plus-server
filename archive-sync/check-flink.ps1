# 核对内网 Flink 管理端的证书和可用资源，只读。作者：lzl
param([string]$Config = (Join-Path $PSScriptRoot 'application-local.yaml'))

$ErrorActionPreference = 'Stop'
$settings = @{}
# 本地管理配置仅用一层双引号字符串，其他应用配置不参与检查。
$inFlink = $false
foreach ($line in Get-Content -Encoding UTF8 -LiteralPath $Config) {
    if ($line -match '^\S' -and !$line.StartsWith('#')) {
        $inFlink = $line -match '^flink:\s*$'
    } elseif ($inFlink -and $line -match '^  (url|username|password|certificate-sha256):\s*(".+")\s*$') {
        $settings[$Matches[1]] = ConvertFrom-Json -InputObject $Matches[2]
    }
}
if ($settings.Count -ne 4) { throw '请核对 flink 下的地址、账号、密码和证书指纹，值使用双引号。' }
$endpoint = [uri]::new([uri]$settings.url, 'overview')
$expected = $settings.'certificate-sha256'.Replace(':', '')
if ($endpoint.Scheme -ne 'https' -or $expected -notmatch '^[0-9a-fA-F]{64}$') {
    throw '请核对 HTTPS 地址和证书 SHA-256 指纹'
}
# 单独信任指定的服务器证书，不影响系统信任库，也不把密码传给跳转地址。
Add-Type -TypeDefinition @'
using System;
using System.Net.Http;
using System.Security.Cryptography;
public static class ArchiveFlinkProbe {
    public static HttpClient Open(string fingerprint) {
        var handler = new HttpClientHandler { AllowAutoRedirect = false, UseProxy = false };
        handler.ServerCertificateCustomValidationCallback = (req, cert, chain, errors) =>
            cert != null && String.Equals(fingerprint, cert.GetCertHashString(HashAlgorithmName.SHA256),
                StringComparison.OrdinalIgnoreCase);
        return new HttpClient(handler) { Timeout = TimeSpan.FromSeconds(10) };
    }
}
'@
$client = [ArchiveFlinkProbe]::Open($expected)
try {
    $auth = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($settings.username + ':' + $settings.password))
    $client.DefaultRequestHeaders.Authorization = [Net.Http.Headers.AuthenticationHeaderValue]::new('Basic', $auth)
    $overview = $client.GetStringAsync($endpoint).GetAwaiter().GetResult() | ConvertFrom-Json
    if (!$overview.'flink-version') { throw '管理端没有返回 Flink 版本' }
    $overview | Select-Object flink-version, taskmanagers, slots-total, slots-available
} finally {
    $client.Dispose()
}
