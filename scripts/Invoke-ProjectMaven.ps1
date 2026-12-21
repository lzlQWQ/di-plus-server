<#
.SYNOPSIS
解析当前 Maven 环境并单次执行工程构建；指定测试时核验本轮实际断言。
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('package', 'test', 'verify')][string]$Goal,
    [string]$Tests,
    [switch]$Clean,
    [switch]$SkipTests,
    [switch]$Acceptance
)
$ErrorActionPreference = 'Stop'

# 只接受环境中已明确指定的安装路径，避免调用 PATH 中的其他 Maven。
$homes = @(@($env:MAVEN_HOME, $env:M2_HOME) | Where-Object { ![string]::IsNullOrWhiteSpace($_) } |
    ForEach-Object { [IO.Path]::GetFullPath($_).TrimEnd('\', '/') } | Select-Object -Unique)
if ($homes.Count -ne 1) { throw '请明确配置一致的 MAVEN_HOME / M2_HOME。' }
$mavenExecutable = Join-Path $homes[0] 'bin/mvn.cmd'
if (!(Test-Path -LiteralPath $mavenExecutable -PathType Leaf)) { throw 'Maven 安装目录缺少 bin/mvn.cmd。' }
$mavenSettings = if ($env:MAVEN_SETTINGS_PATH) { $env:MAVEN_SETTINGS_PATH } else { Join-Path $homes[0] 'conf/settings.xml' }
if (!(Test-Path -LiteralPath $mavenSettings -PathType Leaf)) { throw 'Maven settings 文件不存在。' }
$mavenSettings = (Resolve-Path -LiteralPath $mavenSettings).Path
# 仅读取本地仓库字段，不输出 settings 中的认证配置。
[xml]$settings = Get-Content -LiteralPath $mavenSettings -Raw
$repositoryNode = $settings.SelectSingleNode('/*[local-name()="settings"]/*[local-name()="localRepository"]')
$mavenRepository = if ($env:MAVEN_REPO_LOCAL) { $env:MAVEN_REPO_LOCAL } elseif ($repositoryNode) { $repositoryNode.InnerText.Trim() } else { '' }
$mavenRepository = [regex]::Replace($mavenRepository, '\$\{env\.([^}]+)\}', {
    param($match)
    $value = [Environment]::GetEnvironmentVariable($match.Groups[1].Value)
    if (!$value) { throw 'Maven 本地仓库引用了未设置的环境变量。' }
    return $value
})
if (!$mavenRepository -or $mavenRepository.Contains('${') -or ![IO.Path]::IsPathRooted($mavenRepository)) {
    throw '请明确配置可解析的 Maven 本地仓库绝对路径。'
}
if (!(Test-Path -LiteralPath $mavenRepository -PathType Container)) { throw 'Maven 本地仓库目录不存在。' }
$mavenRepository = (Resolve-Path -LiteralPath $mavenRepository).Path
$projectRoot = Split-Path -Parent $PSScriptRoot
# 拒绝能覆盖已解析路径的启动选项；不打印可能带凭据的原始值。
$optionSources = @($env:MAVEN_ARGS, $env:MAVEN_OPTS)
foreach ($configName in @('maven.config', 'jvm.config')) {
    $configPath = Join-Path $projectRoot ".mvn/$configName"
    if (Test-Path -LiteralPath $configPath) { $optionSources += Get-Content -LiteralPath $configPath -Raw }
}
foreach ($options in $optionSources) {
    if ($options -match '(?i)(maven\.repo\.local|(?:^|\s)(?:-s(?:\s|=|$)|--settings|-gs(?:\s|=|$)|--global-settings)|maven\.multiModuleProjectDirectory)') {
        throw 'MAVEN_ARGS、MAVEN_OPTS 或 .mvn 配置覆盖了 Maven 路径，请先统一配置。'
    }
}
if ($SkipTests -and ($Goal -ne 'package' -or $Tests -or $Acceptance)) { throw '-SkipTests 仅用于工程打包。' }
if ($Acceptance) {
    # 验收测试可直接读取已确认的现有 YAML；目标库和 Redis 逻辑库由测试入口严格核对。
    $runtimeConfig = Join-Path $projectRoot 'di-plus-boot/src/main/resources/application.yaml'
    if (!(Test-Path -LiteralPath $runtimeConfig -PathType Leaf)) { throw '验收运行配置不存在。' }
}
$arguments = @('-s', $mavenSettings, "-Dmaven.repo.local=$mavenRepository")
if ($Clean) {
    # 干净构建只允许清理本聚合工程的标准 target；保留的验收产物须先归档。
    foreach ($module in @('', 'di-plus-base', 'di-plus-boot')) {
        $moduleRoot = Join-Path $projectRoot $module
        [xml]$modulePom = Get-Content -LiteralPath (Join-Path $moduleRoot 'pom.xml') -Raw
        if ($modulePom.SelectSingleNode('//*[local-name()="build"]/*[local-name()="directory"]')) {
            throw '干净构建不接受自定义 build.directory，请先核对清理范围。'
        }
        $buildOutput = Join-Path $moduleRoot 'target'
        if ((Test-Path -LiteralPath $buildOutput) -and
                ((Get-Item -LiteralPath $buildOutput).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
            throw '干净构建不接受链接形式的 target，请先核对清理范围。'
        }
        $acceptanceOutput = Join-Path $moduleRoot 'target/framework-acceptance'
        if (Test-Path -LiteralPath $acceptanceOutput) { throw '请先归档 target/framework-acceptance 后再执行干净构建。' }
    }
    $arguments += 'clean'
}
$arguments += $Goal
if ($SkipTests) { $arguments += '-DskipTests' }
if ($Tests) {
    $arguments += "-Dtest=$Tests"
    # 聚合工程允许无匹配的上游模块，结束后逐个选择器核验实际结果。
    $arguments += '-Dsurefire.failIfNoSpecifiedTests=false'
    $arguments += '-DfailIfNoTests=false'
}
if ($Acceptance) { $arguments += '-Pframework-acceptance' }
Write-Output "Maven: $mavenExecutable"
Write-Output "settings: $mavenSettings"
Write-Output "本地仓库: $mavenRepository"
# 保存已有报告状态以排除上轮结果，避免零执行被误判为通过。
$existingReports = @{}
Get-ChildItem -Path "$projectRoot/*/target/surefire-reports/TEST-*.xml" -ErrorAction SilentlyContinue | ForEach-Object {
    $existingReports[$_.FullName] = $_.LastWriteTimeUtc.Ticks
}
Push-Location -LiteralPath $projectRoot
try {
    # 每次调用只启动一次 Maven，原始非零退出码直接传出。
    & $mavenExecutable @arguments
    $mavenExitCode = $LASTEXITCODE
    if ($mavenExitCode -ne 0) { exit $mavenExitCode }
    if (!$SkipTests) {
        $testCases = @()
        $skippedCount = 0
        Get-ChildItem -Path "$projectRoot/*/target/surefire-reports/TEST-*.xml" -ErrorAction SilentlyContinue | ForEach-Object {
            if (!$existingReports.ContainsKey($_.FullName) -or $_.LastWriteTimeUtc.Ticks -ne $existingReports[$_.FullName]) {
                [xml]$report = Get-Content -LiteralPath $_.FullName -Raw
                foreach ($case in $report.SelectNodes('//testcase')) {
                    if ($case.SelectSingleNode('skipped')) { $skippedCount++ }
                    else { $testCases += $case }
                }
            }
        }
        if ($testCases.Count -eq 0) { throw '本轮没有实际执行的测试断言。' }
        if ($Acceptance -and $skippedCount -gt 0) { throw '验收批次含跳过测试，不能作为通过证据。' }
        foreach ($selector in @($Tests -split ',' | Where-Object { $_ })) {
            # Surefire 的 + 表示同一类中的多个方法模式，每个模式都必须有本轮实际执行结果。
            $parts = $selector.Split('#', 2)
            $methodPatterns = if ($parts.Count -eq 1) { @('*') } else { @($parts[1].Split('+')) }
            foreach ($methodPattern in $methodPatterns) {
                $matches = @($testCases | Where-Object {
                    ($_.classname -like $parts[0] -or ($_.classname -split '\.')[-1] -like $parts[0]) -and
                    $_.name -like $methodPattern
                })
                if ($matches.Count -eq 0) { throw "请求的测试未执行：$($parts[0])#$methodPattern" }
                foreach ($case in $matches) {
                    # 检查目标测试有独立断言入口，排除空测试方法被计为验收成功。
                    $simpleName = ($case.classname -split '\.')[-1] -replace '\$.*$', ''
                    $sources = @(Get-ChildItem -Path "$projectRoot/*/src/test" -Filter "$simpleName.java" -Recurse -ErrorAction SilentlyContinue)
                    if ($sources.Count -eq 0 -or !(($sources | ForEach-Object { Get-Content -LiteralPath $_.FullName -Raw }) -match '\b(assert\w*|verify|fail)\s*\(')) {
                        throw "目标测试缺少可核对的独立断言：$simpleName"
                    }
                }
            }
        }
        Write-Output "本轮实际执行 $($testCases.Count) 项测试，跳过 $skippedCount 项。"
    }
    exit 0
} finally {
    Pop-Location
}
