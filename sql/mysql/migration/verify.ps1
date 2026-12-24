# 只连接本次新建的 MySQL 容器。迁移文件复制到 target，测试不会修改仓库中的脚本。
$ErrorActionPreference = 'Stop'
$source = (Get-Item -LiteralPath "$PSScriptRoot/..").FullName
$work = Join-Path $PSScriptRoot ('target/verify-' + [guid]::NewGuid().ToString('N'))
$null = New-Item -ItemType Directory -Path "$work/migration/versions" -Force
Copy-Item -Path "$source/26122*.sql" -Destination $work
Copy-Item -LiteralPath "$PSScriptRoot/pom.xml", "$PSScriptRoot/src", "$PSScriptRoot/compatibility" -Destination "$work/migration" -Recurse
$full = Get-Content -LiteralPath "$source/di_plus.sql" -Raw -Encoding utf8
$base = ($full -split '-- 产品领域 · 仅供新库初始化')[0]
# 旧底座尚无字典键索引，当前全量快照包含它。构造历史样本时还原该差异。
$base += "`nALTER TABLE dict_data DROP INDEX uk_dict_active_value;`n"
# 只将全量快照已包含的版本放入历史样本，后续版本在末尾单独验证。
$versions = @(Get-ChildItem -LiteralPath "$PSScriptRoot/versions" -File | Where-Object { $_.Name -match '^V[0-9]' })
$versions | Where-Object { $_.Name.Substring(1, 11) -le '20261223.07' } | Copy-Item -Destination "$work/migration/versions"
if (($base -split 'CREATE TABLE ').Count -ne 38) { throw '底座脚本已变化，请核对测试基线' }
foreach ($name in '261222_款号管理.sql','261222_款号管理_字典.sql','261222_款号管理_菜单.sql') {
    $a = [IO.File]::ReadAllText("$source/$name").Replace("`r`n", "`n")
    $b = [IO.File]::ReadAllText("$source/../../docs/02-业务领域/产品领域/$name").Replace("`r`n", "`n")
    if ($a -cne $b) { throw "产品分册脚本不一致 $name" }
}
function Invoke-FixtureSql([string]$sql) {
    $lines = $sql | docker exec -i $container sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql --default-character-set=utf8mb4 -uroot -BN'
    if ($LASTEXITCODE) { throw '隔离库 SQL 执行失败' }
    return ($lines -join "`n")
}
function Test-MigrationCommand([string]$action, [string]$expected, [string]$version = '', [switch]$Reject) {
    $params = @("-Dmigration.action=$action")
    if ($version) { $params += "-Dmigration.version=$version" }
    $output = mvn -B -ntp -f "$work/migration/pom.xml" compile exec:java @params 2>&1
    if (($LASTEXITCODE -ne 0) -ne $Reject.IsPresent -or ($output -join "`n") -notmatch $expected) {
        $output | Select-Object -Last 18 | Write-Host
        throw "迁移测试未通过 $action $version ($expected)"
    }
    Write-Host "PASS $action $expected"
}
function Get-GrantDigest {
    Invoke-FixtureSql 'USE di_plus; SELECT id,role_id,menu_id,deleted FROM role_menu ORDER BY id;'
}
$previous = @{}
foreach ($key in 'MYSQL_ROOT_PASSWORD','DIPLUS_MIGRATION_USER','DIPLUS_MIGRATION_URL','DIPLUS_MIGRATION_PASSWORD') {
    $previous[$key] = [Environment]::GetEnvironmentVariable($key)
}
$container = $null
try {
    $env:MYSQL_ROOT_PASSWORD = [guid]::NewGuid().ToString('N')
    $container = docker run --rm -d -p 127.0.0.1::3306 -e MYSQL_ROOT_PASSWORD mysql:8.4
    if ($LASTEXITCODE -or $container -notmatch '^[0-9a-f]{64}$') { throw '隔离库创建失败' }
    $binding = docker port $container 3306/tcp
    if ($binding -notmatch '^127\.0\.0\.1:(\d+)$') { throw '测试端口绑定错误' }
    $env:DIPLUS_MIGRATION_URL = "jdbc:mysql://127.0.0.1:$($Matches[1])/di_plus?sslMode=DISABLED&allowPublicKeyRetrieval=true"
    $env:DIPLUS_MIGRATION_USER = 'root'
    $env:DIPLUS_MIGRATION_PASSWORD = $env:MYSQL_ROOT_PASSWORD
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        docker exec $container sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -h127.0.0.1 -uroot -e "SELECT 1"' 2>$null | Out-Null
        if (!$LASTEXITCODE) { break }
        Start-Sleep -Seconds 1
    }
    if ($LASTEXITCODE) { throw '隔离库启动超时' }
    $null = Invoke-FixtureSql $full
    Test-MigrationCommand status '存量结构对应版本 20261223.07'
    Test-MigrationCommand up '必须先核实备份' -Reject
    Test-MigrationCommand baseline '必须先核实备份' '20261221.02' -Reject
    if ((Invoke-FixtureSql "USE di_plus; SHOW TABLES LIKE 'flyway_schema_history';") -ne '') { throw '检查时不应建历史表' }
    Test-MigrationCommand baseline '已登记基线' '20261223.07'
    Test-MigrationCommand up '本次执行版本数 0'
    Test-MigrationCommand baseline '禁止重新登记基线' '20261223.07' -Reject

    # 模拟字段权限已安装的存量库，以及只完成第一张表的中断状态。
    $null = Invoke-FixtureSql ("DROP DATABASE di_plus;`n" + $base)
    $grants = Get-GrantDigest
    Test-MigrationCommand baseline '已登记基线' '20261221.02'
    $first = ([IO.File]::ReadAllText("$work/261222_款号管理.sql") -split 'CREATE TABLE `product_style`')[0]
    $null = Invoke-FixtureSql ("USE di_plus;`n" + $first)
    Test-MigrationCommand up '仅完成 1/17' -Reject
    $null = Invoke-FixtureSql 'USE di_plus; DROP TABLE product_category;'
    Test-MigrationCommand up '本次执行版本数 13'
    Test-MigrationCommand up '本次执行版本数 0'
    if ($grants -cne (Get-GrantDigest)) { throw '原有授权发生变化' }
    $installed = Invoke-FixtureSql "USE di_plus; SELECT COUNT(*) FROM dict WHERE dict_code='product_theme' AND deleted=0; SELECT COUNT(*) FROM menu WHERE api_perms='product:item:option:add' AND deleted=0;"
    if (($installed -join '').Replace("`n", '').Trim() -ne '11') { throw '主题分类或新增操作不完整' }
    $probe = "$work/migration/versions/V20261224.01__probe.sql"
    [IO.File]::WriteAllText($probe, 'SELECT 123;')
    Test-MigrationCommand up '本次执行版本数 1'
    [IO.File]::WriteAllText($probe, 'SELECT 456;')
    Test-MigrationCommand validate 'checksum mismatch' -Reject
    Test-MigrationCommand up 'checksum mismatch' -Reject
    Remove-Item -LiteralPath $probe

    $null = Invoke-FixtureSql ("DROP DATABASE di_plus;`n" + $base + "`nDROP TABLE role_field_permission,user_direct_permission; DELETE FROM menu WHERE id IN (517,518);")
    Test-MigrationCommand baseline '已登记基线' '0'
    Test-MigrationCommand up '本次执行版本数 15'
    Test-MigrationCommand validate 'BUILD SUCCESS'
    Test-MigrationCommand up '本次执行版本数 0'
    if ($grants -cne (Get-GrantDigest)) { throw '原有授权发生变化' }
    Test-MigrationCommand status '20261223.07 +SUCCESS'
    # 在历史版本验证后执行仓库中实际新增的版本，再检查幂等性。
    $next = @($versions | Where-Object { $_.Name.Substring(1, 11) -gt '20261223.07' })
    if ($next.Count) {
        $next | Copy-Item -Destination "$work/migration/versions"
        Test-MigrationCommand up "本次执行版本数 $($next.Count)\b"
        Test-MigrationCommand up '本次执行版本数 0'
    }
    # 同号的两个已知历史必须合流，且不改写原成功记录。以下只操作临时副本。
    $checkSupplier = @"
USE di_plus;
SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE()
  AND table_name='material_item' AND index_name='idx_material_supplier' AND column_name='supplier_id';
SELECT COUNT(*) FROM menu WHERE api_perms='partner:supplier:rows' AND deleted=1 AND disabled_flag=1 AND visible_flag=0;
"@
    if ((Invoke-FixtureSql $checkSupplier) -ne "1`n1") { throw '主线供应商结构或菜单异常' }
    $null = Invoke-FixtureSql ("DROP DATABASE di_plus;`n" + $full)
    Test-MigrationCommand baseline '已登记基线' '20261223.07'
    $tempVersions = "$work/migration/versions"
    $published = 'V20261223.11__remove_partner_supplier_inline_edit_menu.sql'
    $prior = 'V20261223.11__material_supplier_reference.sql'
    $later = @($next | Where-Object { $_.Name.Substring(1, 11) -gt '20261223.15' })
    foreach ($name in @($published) + $later.Name) {
        Move-Item -LiteralPath "$tempVersions/$name" -Destination $work
    }
    Copy-Item -LiteralPath "$work/migration/compatibility/$prior" -Destination $tempVersions
    Test-MigrationCommand up '本次执行版本数 8'
    Remove-Item -LiteralPath "$tempVersions/$prior"
    foreach ($name in @($published) + $later.Name) {
        Move-Item -LiteralPath "$work/$name" -Destination $tempVersions
    }
    Test-MigrationCommand up "本次执行版本数 $($later.Count)\b"
    Test-MigrationCommand up '本次执行版本数 0'
    if ((Invoke-FixtureSql $checkSupplier) -ne "1`n1") { throw '历史供应商结构或菜单异常' }
    if ((Invoke-FixtureSql "USE di_plus; SELECT checksum FROM flyway_schema_history WHERE version='20261223.11' AND script='$prior';") -ne '1264952937') {
        throw '旧版 .11 成功记录发生变化'
    }
    # 工序领域增量（V20261223.22/.23）结构、唯一索引、菜单权限与既有授权未变断言。
    # 注：当前分支已移除独立迁移运行工程，隔离库实际验证可按 sql/mysql/README.md 使用原生 mysql 客户端顺序执行后复用以下 SQL 断言。
    $checkProcess = @"
USE di_plus;
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
  AND table_name IN ('process_group','process_category','process_operation','process_operation_part','process_part','process_outsource');
SELECT COUNT(*) FROM (
  SELECT DISTINCT table_name, index_name FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND non_unique=0
    AND (
      (table_name='process_group' AND index_name IN ('uk_active_code','uk_active_name'))
      OR (table_name='process_category' AND index_name IN ('uk_active_code','uk_active_parent_name'))
      OR (table_name='process_operation' AND index_name IN ('uk_active_code','uk_active_group_last'))
      OR (table_name='process_operation_part' AND index_name='uk_active_rel')
      OR (table_name='process_part' AND index_name IN ('uk_active_type_code','uk_active_type_parent_name'))
      OR (table_name='process_outsource' AND index_name='uk_active_type_code')
    )
) t;
SELECT COUNT(*) FROM menu WHERE menu_no IN ('ARCHIVE_ROOT','ARCHIVE_PROCESS_ROOT') AND menu_type=1 AND deleted=0;
SELECT COUNT(*) FROM menu WHERE menu_no IN ('PROCESS_GROUP','PROCESS_OPERATION','PROCESS_OUTSOURCE','PROCESS_PART') AND menu_type=2 AND deleted=0;
SELECT COUNT(*) FROM menu WHERE menu_type=3 AND deleted=0 AND api_perms LIKE 'process:%' AND api_perms=web_perms AND parent_id=context_menu_id;
"@
    if ((Invoke-FixtureSql $checkProcess) -ne "6`n10`n2`n4`n44") { throw '工序领域表结构、唯一索引或菜单权限断言未通过' }
    if ($grants -cne (Get-GrantDigest)) { throw '工序领域增量导致原有角色授权发生变化' }
} finally {
    if ($container -match '^[0-9a-f]{64}$') { docker stop -t 5 $container | Out-Null }
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key, $previous[$key]) }
    $parent = [IO.Path]::GetFullPath("$PSScriptRoot/target")
    $folder = Get-Item -LiteralPath $work
    if ($folder.Parent.FullName -eq $parent -and $folder.Name -match '^verify-[a-f0-9]{32}$' -and !$folder.LinkType) {
        Remove-Item -LiteralPath $folder.FullName -Recurse -Force
    }
}
