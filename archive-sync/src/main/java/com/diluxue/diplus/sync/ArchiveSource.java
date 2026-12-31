package com.diluxue.diplus.sync;

import org.apache.flink.api.connector.source.Boundedness;
import org.apache.flink.api.connector.source.Source;
import org.apache.flink.api.connector.source.SourceReader;
import org.apache.flink.api.connector.source.SourceReaderContext;
import org.apache.flink.api.connector.source.SplitEnumerator;
import org.apache.flink.api.connector.source.SplitEnumeratorContext;
import org.apache.flink.cdc.connectors.mysql.source.MySqlSource;
import org.apache.flink.cdc.connectors.mysql.source.assigners.state.PendingSplitsState;
import org.apache.flink.cdc.connectors.mysql.source.assigners.state.PendingSplitsStateSerializer;
import org.apache.flink.cdc.connectors.mysql.source.offset.BinlogOffset;
import org.apache.flink.cdc.connectors.mysql.source.split.MySqlBinlogSplit;
import org.apache.flink.cdc.connectors.mysql.source.split.MySqlSplit;
import org.apache.flink.cdc.connectors.mysql.source.split.MySqlSplitSerializer;
import org.apache.flink.cdc.connectors.mysql.table.StartupOptions;
import org.apache.flink.core.io.SimpleVersionedSerializer;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 只把非敏感订阅参数放进作业图。管理节点和执行节点各自创建连接器，凭据不随作业传输。
 *
 * @author lzl
 * @since 2026/12/29
 */
record ArchiveSource(String database, Set<String> tables, String serverId, String file, long position)
        implements Source<String, MySqlSplit, PendingSplitsState> {
    /** 两方向使用相同的产品目录；缺失配置时禁止启动。 */
    private static final ArchiveCatalog PRODUCTS = products();

    private static ArchiveCatalog products() {
        try {
            return new ArchiveCatalog();
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }
    private static final Set<String> CUSTOMERS = Set.of("ba_customer", "ba_customer_address",
            "customer_archive", "customer_address", "customer_brand");
    /** 仅检查已接入主档的扩展值。 */
    private static final Set<String> RESOURCES = Set.of("customer", "materialItem", "materialAccessory");

    /** 流程：从客户、面辅料、款号及产品选表 -> 同时确认回执及不能拆开的关联表。 */
    static Set<String> trialTables(String database, Set<String> catalog) {
        Set<String> required = switch (database) {
            case "cy" -> Set.of("ba_customer", "ba_customer_address", "ba_sku", "ba_warehouse",
                    "ba_mate", "ba_mate_colors", "ba_mate_info",
                    "ba_mate_models", "wms_barcode", "ba_mate_element",
                    "ba_mate_picture", "ba_mate_location", "ba_mate_riskassess",
                    "ba_mate_season", "ba_mate_provider_list_history", "ba_mate_units",
                    ArchiveCatalog.RECEIPT);
            case "di_plus" -> Set.of("customer_archive", "customer_address", "customer_brand", "product_sku",
                    "basic_warehouse", "support_page_value", ArchiveCatalog.ACTION, ArchiveCatalog.RECEIPT,
                    "material_item", "material_item_attribute", "material_item_spec",
                    "material_item_barcode", "material_item_customer", "material_item_element",
                    "material_item_file_note", "material_item_location", "material_item_risk",
                    "material_item_season", "material_item_supplier_history", "material_item_unit");
            default -> throw new IllegalArgumentException("非联调库");
        };
        required = new java.util.HashSet<>(required);
        required.addAll(PRODUCTS.productTables(database).keySet());
        if (!catalog.containsAll(required)) {
            throw new IllegalStateException("缺少试运行必需的档案表、关联表或控制表");
        }
        return Set.copyOf(required);
    }

    /** 流程：先保留原行序和计数，范围外的行只交序号，不把其他企业的行值放入检查点。 */
    static ArchiveRow trialRow(String database, ArchiveRow row) {
        String table = row.table();
        if ("cy".equals(database) && !ArchiveCatalog.RECEIPT.equals(table)) {
            Object tenant = (row.before().isEmpty() ? row.after() : row.before()).get("tenant_id");
            if (tenant == null || "UPDATE".equals(row.operation()) && !tenant.equals(row.after().get("tenant_id"))) {
                throw new IllegalStateException("衣智档案缺失企业或跨企业变更：" + table);
            }
            if (!ArchiveCatalog.TENANT.equals(tenant.toString())) {
                return null;
            }
        }
        // 规格新增、条码、审价和停用与三价共用一行；实际变更列由目录统一裁剪。
        if ("support_page_value".equals(table) && !RESOURCES.contains(Objects.toString(row.before().get("resource_code"), ""))
                && !RESOURCES.contains(Objects.toString(row.after().get("resource_code"), ""))) {
            return null;
        }
        return row;
    }

    /** 单独维护仓库不在试运行范围。客户同笔建仓时保留仓库行，让交付端整笔拒绝。 */
    static List<ArchiveRow> trialRows(List<ArchiveRow> rows) {
        boolean customer = rows.stream().anyMatch(row -> row != null && CUSTOMERS.contains(row.table()));
        return rows.stream().filter(Objects::nonNull).filter(row -> customer
                || !("ba_warehouse".equals(row.table()) || "basic_warehouse".equals(row.table()))).toList();
    }

    ArchiveSource {
        if (!tables.contains(ArchiveCatalog.RECEIPT) || !serverId.matches("[1-9][0-9]{0,8}")
                || !file.matches("[a-zA-Z0-9_.-]{1,128}") || position < 4) {
            throw new IllegalArgumentException("须订阅回执并提供独立复制编号和明确的日志起点");
        }
    }

    /** 流程：在节点核对源库 -> 读取作业账号 -> 从指定位置读取事务及结构事件。 */
    private MySqlSource<String> source() {
        ArchiveSyncJob.Endpoint endpoint = ArchiveSyncJob.endpoint(database);
        return build(endpoint, endpoint.setting("USER"), endpoint.setting("PASSWORD"));
    }

    MySqlSource<String> build(ArchiveSyncJob.Endpoint endpoint, String user, String password) {
        Properties options = new Properties();
        options.setProperty("decimal.handling.mode", "precise");
        options.setProperty("time.precision.mode", "adaptive_time_microseconds");
        options.setProperty("database.ssl.mode", endpoint.requireTls() ? "required" : "preferred");
        options.setProperty("tombstones.on.delete", "false");
        options.setProperty("event.processing.failure.handling.mode", "fail");
        // CDC 使用正则匹配，库表名内的点和元字符不能匹配其他库表。
        String[] subscriptions = tables.stream().sorted()
                .map(table -> Pattern.quote(endpoint.schema() + "." + table)).toArray(String[]::new);
        return MySqlSource.<String>builder()
                .hostname(endpoint.host()).port(endpoint.port()).username(user).password(password)
                .databaseList(endpoint.schema()).tableList(subscriptions).serverId(serverId)
                .serverTimeZone("Asia/Shanghai").jdbcProperties(endpoint.properties()).debeziumProperties(options)
                .includeTransactionMetadataEvents(true).includeSchemaChanges(true)
                .startupOptions(StartupOptions.specificOffset(file, position))
                .deserializer(new ArchiveDecoder(database, endpoint.schema(), tables)).build();
    }

    @Override
    public Boundedness getBoundedness() {
        return Boundedness.CONTINUOUS_UNBOUNDED;
    }

    @Override
    public SourceReader<String, MySqlSplit> createReader(SourceReaderContext context) throws Exception {
        return source().createReader(context);
    }

    @Override
    public SplitEnumerator<MySqlSplit, PendingSplitsState> createEnumerator(SplitEnumeratorContext<MySqlSplit> context) {
        return source().createEnumerator(context);
    }

    @Override
    public SplitEnumerator<MySqlSplit, PendingSplitsState> restoreEnumerator(
            SplitEnumeratorContext<MySqlSplit> context, PendingSplitsState checkpoint) {
        return source().restoreEnumerator(context, checkpoint);
    }

    @Override
    public SimpleVersionedSerializer<MySqlSplit> getSplitSerializer() {
        return new SimpleVersionedSerializer<>() {
            @Override
            public int getVersion() {
                return MySqlSplitSerializer.INSTANCE.getVersion();
            }

            @Override
            public byte[] serialize(MySqlSplit split) throws IOException {
                return MySqlSplitSerializer.INSTANCE.serialize(split);
            }

            /** 流程：保留原检查点位置 -> 恢复时从未完事务的 BEGIN 重读，避免跳行后总序号从 1 重算。 */
            @Override
            public MySqlSplit deserialize(int version, byte[] bytes) throws IOException {
                MySqlBinlogSplit split = MySqlSplitSerializer.INSTANCE.deserialize(version, bytes).asBinlogSplit();
                BinlogOffset offset = split.getStartingOffset();
                if (offset.getRestartSkipRows() == 0 && offset.getRestartSkipEvents() == 0) {
                    return split;
                }
                // 本作业仅允许非 GTID 的指定坐标增量。Debezium 位置为事务起点加待跳过的事件和行数。
                BinlogOffset begin = BinlogOffset.ofBinlogFilePosition(offset.getFilename(), offset.getPosition());
                return new MySqlBinlogSplit(split.splitId(), begin, split.getEndingOffset(),
                        split.getFinishedSnapshotSplitInfos(), split.getTableSchemas(),
                        split.getTotalFinishedSplitSize(), split.isSuspended());
            }
        };
    }

    @Override
    public SimpleVersionedSerializer<PendingSplitsState> getEnumeratorCheckpointSerializer() {
        // 仅增量读取，不释放快照元数据，沿用连接器默认的检查点格式。
        return new PendingSplitsStateSerializer(getSplitSerializer(), false);
    }
}
