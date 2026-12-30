package com.diluxue.diplus.sync;

import java.util.Map;

/**
 * 档案日志行。不存在的映像用空集合表示，列值保留空值和精确文本。
 *
 * @author lzl
 * @since 2026/12/29
 */
public record ArchiveRow(String table, String operation, Map<String, Object> before, Map<String, Object> after) {
    /** 流程：按变更类型校验前后值，缺失删除前值等异常不得当作空变更。 */
    public ArchiveRow {
        boolean valid = switch (operation) {
            case "INSERT" -> before.isEmpty() && !after.isEmpty();
            case "UPDATE" -> !before.isEmpty() && !after.isEmpty();
            case "DELETE" -> !before.isEmpty() && after.isEmpty();
            default -> false;
        };
        if (!valid) {
            throw new IllegalArgumentException("档案操作与行映像不一致");
        }
    }
}
