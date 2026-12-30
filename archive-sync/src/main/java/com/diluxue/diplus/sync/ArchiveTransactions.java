package com.diluxue.diplus.sync;

import com.diluxue.diplus.sync.ArchiveDecoder.Event;
import org.apache.flink.api.common.functions.RichFlatMapFunction;
import org.apache.flink.api.common.state.ListState;
import org.apache.flink.api.common.state.ListStateDescriptor;
import org.apache.flink.runtime.state.FunctionInitializationContext;
import org.apache.flink.runtime.state.FunctionSnapshotContext;
import org.apache.flink.streaming.api.checkpoint.CheckpointedFunction;
import org.apache.flink.util.Collector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.diluxue.diplus.sync.ArchiveDecoder.JSON;

/**
 * 收齐同一事务内的前后值，按日志顺序只发完整提交。
 *
 * @author lzl
 * @since 2026/12/29
 */
final class ArchiveTransactions extends RichFlatMapFunction<String, String> implements CheckpointedFunction {
    private static final Logger LOG = LoggerFactory.getLogger(ArchiveTransactions.class);
    private static final Pattern POSITION = Pattern.compile("file=([a-zA-Z0-9_.-]{1,128}),pos=([0-9]{1,20})");

    private final String prefix;
    private transient ListState<String> pending;
    private transient boolean restoring;
    private transient int received;
    private String currentId;
    private final List<ArchiveRow> rows = new ArrayList<>();

    record Batch(String key, List<ArchiveRow> rows) {}

    ArchiveTransactions(String database, String generation) {
        prefix = "binlog:" + database + ":" + generation + ":";
    }

    /** 流程：恢复事务标识 -> 重建已收行；恢复时不产生提交。 */
    @Override
    public void initializeState(FunctionInitializationContext context) throws Exception {
        pending = context.getOperatorStateStore().getListState(new ListStateDescriptor<>("pending", String.class));
        for (String item : pending.get()) {
            if (currentId == null) {
                currentId = item;
            } else {
                rows.add(JSON.readValue(item, ArchiveRow.class));
            }
        }
        restoring = currentId != null;
    }

    /** 流程：保存事务标识和所有未提交行，与源库位置一起恢复。 */
    @Override
    public void snapshotState(FunctionSnapshotContext context) throws Exception {
        pending.clear();
        if (currentId != null) {
            pending.add(currentId);
            for (ArchiveRow row : rows) {
                pending.add(JSON.writeValueAsString(row));
            }
        }
    }

    /** 流程：核对事务号和行序 -> 验证结束计数 -> 将含回执的完整事务交给档案范围规则核验。 */
    @Override
    public void flatMap(String input, Collector<String> out) throws Exception {
        Event event = JSON.readValue(input, Event.class);
        Matcher position = POSITION.matcher(event.id());
        if (!position.matches()) {
            throw new IllegalStateException("缺少可识别的日志文件和事务起点");
        }
        String key = prefix + position.group(1) + ":" + position.group(2);
        if ("BEGIN".equals(event.kind()) && (currentId == null || restoring && event.id().equals(currentId))) {
            currentId = event.id();
            restoring = false;
            received = 0;
            return;
        }
        if (!restoring && event.id().equals(currentId)) {
            switch (event.kind()) {
                case "ROW" -> {
                    if (event.order() == received + 1L) {
                        // 恢复中再次中断时仍保留最完整的前缀，按序号而非内容去重。
                        if (received == rows.size()) {
                            rows.add(event.row());
                        } else if (!Objects.equals(rows.get(received), event.row())) {
                            throw new IllegalStateException("恢复时档案行与检查点不一致：" + key);
                        }
                        received++;
                        return;
                    }
                }
                case "ROLLBACK" -> {
                    rows.clear();
                    currentId = null;
                    return;
                }
                case "END" -> {
                    if (event.order() == rows.size() && received == rows.size()) {
                        List<ArchiveRow> selected = ArchiveSource.trialRows(rows);
                        if (!selected.isEmpty()) {
                            out.collect(JSON.writeValueAsString(new Batch(key, selected)));
                        }
                        rows.clear();
                        currentId = null;
                        return;
                    }
                }
            }
        }
        LOG.error("档案事务不连续，当前事务={}，收到={}，已收行数={}，收到序号或计数={}",
                currentId, key, rows.size(), event.order());
        throw new IllegalStateException("事务边界、行序或数量不符：" + key);
    }
}
