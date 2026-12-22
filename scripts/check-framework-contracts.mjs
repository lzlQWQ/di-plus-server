import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

// 从脚本位置定位双工程，调用目录不影响检查结果。
const server = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const root = path.dirname(server);
const admin = path.join(root, 'di-plus-admin');
const mode = process.argv[2] || 'all';
const read = (file) => fs.readFileSync(file, 'utf8');
const json = (file) => JSON.parse(read(file));

/** 按缩进读取本工程 YAML 标量；仅用字段名报告失败，保护运行配置。 */
function yamlValues(source) {
  const values = new Map();
  const stack = [];
  for (const line of source.split(/\r?\n/)) {
    const match = /^( *)([\w-]+):\s*(.*)$/.exec(line);
    if (!match) continue;
    while (stack.length && stack.at(-1).indent >= match[1].length) stack.pop();
    const key = [...stack.map((entry) => entry.key), match[2]].join('.');
    values.set(key, match[3]);
    if (!match[3]) stack.push({ indent: match[1].length, key: match[2] });
  }
  return values;
}

/** 只遍历正式源码与配置，生成目录及独立仓库元数据不参与身份检查。 */
function files(directory) {
  const excluded = new Set(['.git', '.agents', '.superpowers', '.idea', 'node_modules', 'target', 'dist']);
  return fs.readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    if (excluded.has(entry.name)) return [];
    const file = path.join(directory, entry.name);
    return entry.isDirectory() ? files(file) : [file];
  });
}

/** 检查模块、包、生成器、端口与基础配置。 */
function structure() {
  const pom = read(path.join(server, 'pom.xml'));
  assert.match(pom, /<groupId>com\.diluxue\.diplus<\/groupId>/, '根 Maven 坐标');
  assert.match(pom, /<java\.version>21<\/java\.version>/, 'Java 21 版本配置');
  const modules = [...pom.matchAll(/<module>([^<]+)<\/module>/g)].map((match) => match[1]);
  assert.deepEqual(modules, ['di-plus-base', 'di-plus-boot'], '聚合模块');
  for (const name of modules) {
    const child = read(path.join(server, name, 'pom.xml'));
    assert.match(child, /<groupId>com\.diluxue\.diplus<\/groupId>/, `${name} 父坐标`);
    assert.ok(child.includes(`<artifactId>${name}</artifactId>`), `${name} 模块坐标`);
    for (const file of files(path.join(server, name, 'src')).filter((file) => file.endsWith('.java'))) {
      const declaration = /^package\s+([\w.]+);/m.exec(read(file));
      if (!declaration) continue;
      const expected = declaration[1].replaceAll('.', path.sep) + path.sep + path.basename(file);
      assert.ok(file.endsWith(expected), `源码包目录：${path.relative(server, file)}`);
    }
  }
  const entry = read(path.join(server, 'di-plus-boot/src/main/java/com/diluxue/diplus/boot/DiPlusApplication.java'));
  for (const required of ['COMPONENT_SCAN = "com.diluxue.diplus"', '@EnableAspectJAutoProxy', '@MapperScan', 'LogVariableListener', 'Ip2RegionListener']) {
    assert.ok(entry.includes(required), `启动装配：${required}`);
  }
  const configPath = path.join(server, 'di-plus-boot/src/main/resources');
  for (const name of ['application.yaml', 'application-test.yaml']) {
    const values = yamlValues(read(path.join(configPath, name)));
    assert.ok(/mysql:\/\/[^/]+\/(?:di_plus|heying_health)(?:\?|$)/.test(values.get('spring.datasource.url')), `${name} 数据库名`);
    assert.ok(!read(path.join(configPath, name)).includes('${HY_'), `${name} 配置入口`);
  }
  const values = yamlValues(read(path.join(configPath, 'application.yaml')));
  assert.ok(values.get('spring.application.name') === 'di-plus-server', '应用身份');
  if (fs.existsSync(path.join(admin, 'package.json'))) {
    const adminPackage = json(path.join(admin, 'package.json'));
    assert.equal(adminPackage.name, 'di-plus-admin');
  }
  const generator = read(path.join(server, 'di-plus-base/src/main/resources/code-generator-template/java/controller/Controller.java.vm'));
  assert.ok(generator.includes('type = "admin"'), '生成器管理域');
  for (const file of files(server).filter((file) => /\.(java|xml|vm|yaml|yml|properties)$/.test(file) && !file.includes(`${path.sep}src${path.sep}test${path.sep}`))) {
    const source = read(file);
    const activeSource = file.endsWith('.xml') ? source.replace(/<!--[\s\S]*?-->/g, '') : source;
    assert.ok(!/com\.heying\.|com\.hy\.ncr|heying-health-(?:base|boot)|HeyingHealthApplication/.test(activeSource), `工程身份：${path.relative(server, file)}`);
  }
  console.log('结构契约通过：双模块、Java 21、包目录、启动装配、生成器与基础配置。');
}

/** 核对支撑入口、领域依赖、完整模型结构和初始化 SQL。 */
function support() {
  const boot = path.join(server, 'di-plus-boot/src/main');
  const base = path.join(server, 'di-plus-base/src/main');
  for (const file of [...files(boot), ...files(base)].filter((file) => /\.(java|xml)$/.test(file))) {
    const source = read(file);
    if (file.startsWith(base)) assert.ok(!source.includes('@RestController'), `基础模块 HTTP 装配：${path.basename(file)}`);
  }
  const sql = read(path.join(server, 'sql/mysql/di_plus.sql'));
  let endpoints = 0;
  for (const file of files(path.join(boot, 'java/com/diluxue/diplus/boot/module/support')).filter((file) => file.endsWith('Controller.java'))) {
    const source = read(file);
    assert.ok(source.includes('.controller.admin;'), `支撑包：${path.basename(file)}`);
    const prefix = /@RequestMapping\("([^"]+)"\)/.exec(source)?.[1];
    assert.ok(prefix?.startsWith('/admin/support/'), `支撑域：${path.basename(file)}`);
    assert.ok(!source.includes('@NoNeedLogin'), `支撑管理授权：${path.basename(file)}`);
    for (const mapping of source.matchAll(/@(Get|Post|Put|Delete|Patch)Mapping(?:\(([^\n]*)\))?/g)) {
      const start = Math.max(0, mapping.index - 400);
      const end = source.indexOf('    public ', mapping.index);
      const annotation = source.slice(start, end > mapping.index ? end : mapping.index + 300);
      const permission = /@SaCheckPermission\([^)]*type\s*=\s*"admin"[^)]*\)/.exec(annotation)?.[0];
      assert.ok(permission, `显式权限：${path.basename(file)}`);
      endpoints++;
    }
  }
  assert.ok(endpoints > 40, '支撑接口覆盖');
  const tables = [...sql.matchAll(/CREATE TABLE `([^`]+)`[\s\S]*?\) ENGINE[^\n]*;/g)];
  assert.equal(tables.length, 37, '完整结构表数');
  for (const [, name] of tables) {
    const ddl = tables.find((entry) => entry[1] === name)[0];
    assert.ok(!/AUTO_INCREMENT/.test(ddl), `${name} 主键策略`);
    assert.ok(/COMMENT\s*=\s*'[^']+'/.test(ddl), `${name} 表注释`);
    for (const column of ['create_by', 'create_time', 'update_by', 'update_time']) assert.ok(ddl.includes(column), `${name} 审计列`);
  }
  const columns = new Map(tables.map((entry) => [entry[1], new Set([...entry[0].matchAll(/^\s*`?([a-z][a-z0-9_]*)`?\s+(?:bigint|int|tinyint|smallint|varchar|char|text|longtext|mediumtext|json|datetime|date|decimal|double|float|bit)/gm)].map((match) => match[1]))]));
  for (const insert of sql.matchAll(/INSERT INTO `([^`]+)`\s*\(([^)]+)\)/g)) {
    assert.ok(columns.has(insert[1]), `种子表：${insert[1]}`);
    for (const column of insert[2].replaceAll('`', '').split(',').map((value) => value.trim())) {
      assert.ok(columns.get(insert[1]).has(column), `种子字段：${insert[1]}.${column}`);
    }
  }
  for (const file of [...files(boot), ...files(base)].filter((file) => file.endsWith('.java'))) {
    const source = read(file);
    const table = /@TableName\((?:value\s*=\s*)?"([^"]+)"/.exec(source)?.[1]?.replaceAll('`', '');
    if (!table) continue;
    assert.ok(columns.has(table), `模型表：${table}`);
    for (const field of source.matchAll(/private\s+(?!static\b|final\b)[\w<>,? ]+\s+(\w+)\s*(?:=[^;]*)?;/g)) {
      const previous = Math.max(source.lastIndexOf(';', field.index - 1), source.lastIndexOf('{', field.index - 1));
      const annotations = source.slice(previous + 1, field.index);
      if (/@TableField\([^)]*exist\s*=\s*false/.test(annotations)) continue;
      const explicit = /@Table(?:Field|Id)\((?:value\s*=\s*)?"([^"]+)"/.exec(annotations)?.[1];
      const column = explicit || field[1].replace(/[A-Z]/g, (value) => '_' + value.toLowerCase());
      assert.ok(columns.get(table).has(column), `模型字段：${table}.${column}`);
    }
  }
  for (const name of ['level3_protect_config', 'system:department:query', 'system:user:permission:update', 'system:role:field:update']) {
    assert.ok(sql.includes(name), `必要种子：${name}`);
  }
  const incrementalSchemaSql = read(path.join(server, 'sql/mysql/261221_字段级权限.sql'));
  const incrementalMenuSql = read(path.join(server, 'sql/mysql/261221_字段级权限_菜单.sql'));
  for (const tableName of ['user_direct_permission', 'role_field_permission']) {
    assert.ok(columns.has(tableName), `新增授权表：${tableName}`);
    assert.ok(incrementalSchemaSql.includes(`CREATE TABLE \`${tableName}\``), `存量建表脚本：${tableName}`);
  }
  for (const perm of ['system:user:permission:update', 'system:role:field:update']) {
    assert.ok(incrementalMenuSql.includes(`'${perm}'`), `存量菜单脚本：${perm}`);
  }
  const incrementalMenuStatements = incrementalMenuSql.replace(/^--.*$/gm, '');
  assert.ok(!incrementalMenuStatements.includes('role_menu'), '存量菜单脚本禁止预授 role_menu');
  console.log(`支撑契约通过：${endpoints} 个支撑管理入口、37 张正式表与实体字段映射一致。`);
}

try {
  assert.ok(['structure', 'support', 'all'].includes(mode), '支持 structure / support / all 契约模式。');
  if (mode === 'all') { structure(); support(); }
  else if (mode === 'structure') structure();
  else support();
} catch (error) {
  console.error(`契约失败：${error.message.split('\n')[0]}`);
  process.exitCode = 1;
}
