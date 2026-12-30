# 档案双向同步作业

衣智测试租户 171 与 DiPlus 测试库 `di_plus_coop_qa` 之间，每方向只运行一个增量作业。先在本目录运行 `mvn verify`，提交 `target/archive-sync-1.0.0.jar`，主类 `com.diluxue.diplus.sync.ArchiveSyncJob`，并行度 1。不要提交 `original-*.jar`。作业不依赖 DiPlus 服务端的类路径。

命令行、清单目录和事件键使用系统标识 `cy` 和 `di_plus`。首次切到迪加测试库时，两端重新核对存量，使用新批次和日志世代，不复用开发库的清单、日志位置或检查点。

Java 17、Flink 2.4.0，MySQL CDC 3.7.0-2.2（Debezium 1.9.8.Final），MySQL Connector/J 9.5.0。CDC 引用的 Guava 31 与集群提供的 Guava 33 包名不同，构建时仅补入前者。CDC 官方适配版本不含 2.4；本地能组装作业图、解码连接器事件，不能代替[指定集群的隔离联调](../../docs/requirements/261229-新旧系统档案互通/technical-design.md#联调环境与接入条件)。[订阅清单](src/main/resources/archive-tables.json)描述读取范围，实际能交付的种类还须核对两端映射、权限、关联和文件。先验证客户与地址，未经验证的其他档案不能据此视为已接通。

## 本机检查 Flink 管理入口

在本目录用 PowerShell 7 运行 `./check-flink.ps1`，读取本机的 `application-local.yaml`，核对证书后只读查询版本和可用任务槽。配置位于独立作业根目录，Git 已忽略，不进 JAR。格式如下，值为双引号字符串：

```yaml
flink:
  url: "https://内网地址:端口/"
  username: "管理账号"
  password: "管理密码"
  certificate-sha256: "管理端证书的 SHA-256 指纹"
```

检查脚本只读 `flink` 节。登录[服务器](../迪加系统测试环境.md#flink-lab-服务器)使用同一文件的 `ssh` 节。将执行节点能访问的 DiPlus 接收地址填入下方 `ARCHIVE_API_BASE`。作业按配置使用 HTTP 或 HTTPS，使用 HTTPS 时执行节点须信任服务端证书。管理账号不能代替作业的数据库账号或开放接口应用。

## 试运行订阅范围

[字段清单](src/main/resources/archive-tables.json)覆盖档案管理的候选表，实际增量由 [ArchiveSource.trialTables](src/main/java/com/diluxue/diplus/sync/ArchiveSource.java) 限定。修改候选清单不会自动扩大订阅。每个方向都读本库的 `archive_sync_receipt`，由接收规则核对来源和企业后阻止整笔回传。

| 源库 | 实际可交付的业务变化 | 同时读取、用于防止漏传的表 |
| --- | --- | --- |
| 衣智 `cy`，租户 171 | `ba_customer`（含品牌列）、`ba_customer_address`、`ba_sku` 的价格更新、`ba_mate` 和 `ba_mate_models` 的新增及部分修改、`ba_mate_colors` 颜色增改删和排序 | `ba_warehouse`、物料换算、成分、条码、供应商历史等明细 |
| DiPlus `di_plus_coop_qa` | `customer_archive`、`customer_address`、`customer_brand`、`product_sku` 的价格更新、`material_item`（含颜色行）和 `material_item_spec` 的新增及部分修改 | `basic_warehouse`、其他物料明细、`support_page_value` 的客户及物料值、`archive_sync_action` |

款号规格只接收已对应、符合审核条件的 `tag_price`、`out_price`、`cost_price` 更新，发起页面不限。单独改其他规格字段或维护仓库不交付。价格与未接入的业务字段混改、客户同笔建仓、未接入的客户动态值或操作标记会阻止该方向越过该笔提交，不能拆出一部分当作成功。

物料校验分类树和类型、采购及工艺单位、同企业关联、规格归属、排序和金额精度。入库中新增面料和从档案页面新增面料共用一条处理路径，入库单不在订阅范围。单位换算、条码、成分明细、图片和其他未接通的资料随同写入时，整笔停下核对。客户、物料可按下文导出存量。其他档案需先核实历史对照，不能直接以空白对照接收旧记录的修改。

MySQL 按订阅表提供变更，租户和字段由作业按前后值判断。范围外行只留行序，先核对连接器给出的完整事务计数，再交付范围内的行。切换订阅范围前，应停写并核对基线、未完成事务和回执，不能用其他范围的检查点直接恢复。

物料颜色按 [升级说明](../sql/mysql/README.md#物料颜色升级)先迁移 DiPlus 旧色号数组，再准备基线。衣智只取租户 171 的有效颜色行，按所属物料、来源行号、序号和名称核对，停用按移除处理，恢复复用原编号。颜色名里的逗号是原文。衣智色号上限 40、颜色名上限 50，超出时停止并核对，不裁短。颜色的单价、外文译名等衣智专用内容留在原行。

## 节点配置

管理节点和执行节点按实际读写需要注入环境变量。不要把凭据放进包、作业参数、提交记录或日志。管理入口的 HTTPS 证书指纹、登录与专用应用的认证分开核对。

当前 [Flink Lab](../迪加系统测试环境.md#flink-lab-服务器) 由 systemd 管理 JobManager 和 TaskManager。两个服务的启动脚本都会加载 `/opt/flink/service/common.env`。在该文件中引用限制读取权限的作业环境文件，更新后重启两个服务。作业通过 `System.getenv` 读取下列变量，单独写入 Flink 的 `config.yaml` 不会生效。

在迪加[开放平台](../docs/03-开放平台/开放平台接入指南.md#档案互通)给作业使用的应用授权，将其 ID 和密钥填入下方节点配置。首轮新增客户使用的应用需可写，至少授权 `POST /openapi/archive-sync/apply`、`GET /openapi/archive-sync/receipt`、`POST /openapi/customer` 和 `PUT /openapi/customer/status`，并核实专用账号的操作、数据范围与字段权限。

`archive-sync.env` 模板（部署时填好所有空值）：

```dotenv
# 衣智测试库作业账号。操作员须属于租户 171、已启用、非移动端且具备操作权限。
ARCHIVE_CY_JDBC_URL=jdbc:mysql://192.168.1.243:3308/cy
ARCHIVE_CY_USER=
ARCHIVE_CY_PASSWORD=
ARCHIVE_CY_OPERATOR_ID=

# 迪加测试库作业账号。强制 TLS，两库地址均不带附加参数。
ARCHIVE_DI_PLUS_JDBC_URL=jdbc:mysql://192.168.1.243:3306/di_plus_coop_qa
ARCHIVE_DI_PLUS_USER=
ARCHIVE_DI_PLUS_PASSWORD=

# 迪加接收接口和专用应用。填 http://内网地址/openapi/archive-sync 或对应的 HTTPS 地址，末尾不加斜杠。
ARCHIVE_API_BASE=
ARCHIVE_API_APP_ID=
ARCHIVE_API_APP_KEY=
```

正常运行不设置 `ARCHIVE_API_ATTEMPT`，确认未提交后的人工补办见[中断恢复](#中断恢复)。

核实两端 MySQL 8.4 的 `log_bin=ON`、`binlog_format=ROW`、`binlog_row_image=FULL`、`gtid_mode=OFF`，确认源库复制权限、两端业务表与同步表版本、日志保留期。为每方向分配未占用的复制编号（1～9 位正整数）。配置 Flink 持久化检查点目录，限制目录和快照清单访问权限，保留可恢复的外部检查点。不要与其他作业共用恢复路径或复制编号。

## 首次接通

### 导出客户及物料存量

先停写两端相关档案和引用，备份并核实两边既有客户、地址和客户品牌的对应关系；已从另一端导入的资料先在接收库登记。此项确认是 `--baseline-verified` 的前提，不能用同码、同名或登录人猜来源。在**任何一端开始接收前**，先分别运行下面两个有界作业（一次读完即结束）。使用本包和同一主类，在 Flink 提交页填写程序参数：

```text
export cy <批次> <衣智日志世代> <受限输出目录绝对路径> --baseline-verified
export di_plus <批次> <迪加测试库日志世代> <受限输出目录绝对路径> --baseline-verified
```

先验证客户时使用上面两条命令。需要接续物料时，在两个方向的参数末尾都增加 `--include-materials`，使用新批次。此时按同一日志起点生成 `archives.jsonl`，先列客户，再按物料主键每批 500 份读取主档和已订阅的各类明细，排除本地已有接收对照的物料。颜色按物料、排序号和行号读取，完整保留有逗号的名称。导出成功仅表示生成了核对清单，导入前先处理[存量问题](../../docs/requirements/261229-新旧系统档案互通/technical-design.md#物料颜色存量核对)、已接收记录、单位和分类对照；有未接通的关联时不能绕过该行或当成整档已传。

执行节点需能写入已有的专用目录，仅允许作业账号和核对人员访问。导出只读源库，要求账号有查询二进制日志位置和对应表的权限。先后两次读取日志位置夹住首次一致性读取；期间有提交则停止，重新核查停写窗口。只读取配置中的主档及明细列，衣智限定 171，本地接收登记及其客户下的明细不回传。母公司优先，再按客户编号顺序，每组主档在前、地址随后；衣智品牌保留在主档，DiPlus 品牌跟在地址后。衣智地址按主键，DiPlus 明细按排序号及主键。停用和删除标记原样保留，已删资料不得作为有效新档导入。未核实的归属、母公司、品牌、文件和其他引用必须先核对，不能用本地编号替代目标编号。

仅使用状态为 FINISHED 的作业产物。输出目录 `<系统标识>-<批次>/` 下的 `customers.jsonl` 或 `archives.jsonl` 为原始档案清单，`checkpoint.json` 的 `manifest` 指明清单文件名，并保存系统标识 `database`、实际库名 `schema`、批次、日志世代、文件、位置、分组数和清单 SHA-256。作业不会覆盖已有目录。若中断，先隔离不完整产物，核实无接收写入后再重新导出。核对双方分组、主键、明细和历史对应，封存两份清单及接续信息，改以只读方式挂载。后续 `snapshot` 使用同一批次和清单摘要，`binlog` 使用同一源库记录的 `generation`、`file`、`position`。不能改用导入后的日志位置。

### 导入与增量

1. [停写并核对历史对应](../../docs/requirements/261229-新旧系统档案互通/technical-design.md#从存量到增量)。两库都要在首次接收写入前保存原建档案快照与同一时点的日志坐标（MySQL 8.4 的 `SHOW BINARY LOG STATUS` 中 File、Position），记录实例、源库、日志世代、批次和恢复点。日志世代与批次只用英文字母、数字、下划线或短横线，最长 32 位。
2. 两端分别准备已核对归属的 UTF-8 JSONL 清单，按基础资料、主档、明细和关联的顺序固定分组，同一次写入的多行放入同一组。每行一个 JSON 对象，`type` 为稳定种类编码，`rows` 为非空数组，只含 INSERT；`before` 为空对象，`after` 填完整原始列值，非空标量为字符串，空值为 JSON null。勿混入历史操作、回执和对照。用 SHA-256 核对清单，按只读文件挂载到执行节点。作业只读已冻结的文件，不自行从正在变化的业务库拼快照。
3. 在已核对的集群上传作业包，先按下表逐次填写对应的程序参数。尖括号内容换成记录的真实值。两边存量均完成并核对业务、对照与回执后，再从各自原始坐标启动增量。

| 方向 | 程序参数 |
| --- | --- |
| 衣智存量 → DiPlus | `snapshot cy <批次> <清单绝对路径> <小写SHA256>` |
| DiPlus 存量 → 衣智 | `snapshot di_plus <批次> <清单绝对路径> <小写SHA256>` |
| 衣智增量 → DiPlus | `binlog cy <日志世代> <复制编号> <File> <Position>` |
| DiPlus 增量 → 衣智 | `binlog di_plus <日志世代> <复制编号> <File> <Position>` |

4. 记录各自作业编号、包摘要、程序参数与恢复路径。待两端追平、各完成检查点、验证接收事务没有反向提交，且多表保存、回滚、无主键关系、故障恢复均核对通过，再恢复业务写入。恢复窗口内不要变更表结构、订阅规则或业务主键。

## 中断恢复

- 增量每 30 秒触发一次检查点，记录源位置与未收齐事务。作业不自动重启。停在异常处时，先核对失败事件、两端业务数据、对照和目标回执。排除故障后从**同方向最近成功的检查点或保存点**恢复，使用原包、原参数和原日志世代，不允许忽略未恢复状态。若尚未有检查点，核对原始坐标仍在后才能从原起点重读。源日志已过期、实例更换或日志重建时，暂停双向写入，重新对账、核查中断期间的操作和存量，不跳到最新位置。
- 增量事件键为 `binlog:源库:日志世代:文件:事务起点`。事务中途恢复会重读该事务，核对检查点已保存的前缀和结束行数。已提交但尚未进入检查点的事务可能重达，接收端按原键核对回执。存量事件键为 `snapshot:源库:批次:类型:行号`（从 1 起），中断后复用原批次与原清单，从首行恢复，不能重排、增删或替换同批清单。
- DiPlus 写请求号为 SHA-256（事件键 + `=` + 序号），默认序号 0。提交结果未明时先查询原回执及处理状态，不更换序号。仅确认原请求未提交且已排除失败原因后，才可为该事件设置 `ARCHIVE_API_ATTEMPT=完整事件键=正整数序号`（1～9 位）后恢复，其他事件仍用 0。衣智写回直接查同库回执，不使用此参数。
