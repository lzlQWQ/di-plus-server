package com.diluxue.diplus.boot.module.business.supply.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 当前批次的一笔实存流水。仅在管理端逐级校验单号时读取来源键和类型。
 *
 * @param recordId 原流水的供货记录或库存明细主键，禁止作为前端展示值
 * @param sourceKind 候选单据类型，不能替代单据鉴权
 * @param action 原始记账动作，保留与冲销的对应关系
 * @param delta 本次实存增减，沿用台账文本精度
 * @param time 原流水发生时间，不使用单头最后更新时间
 * @author DiPlus
 * @since 2026/12/31
 */
public record MaterialMovementBO(@JsonIgnore Long recordId, @JsonIgnore String sourceKind,
                                 String action, String delta, String time) {
    /** 关联档案和原单按同一上限分段，历史流水本身不截断。 */
    public static final int LOOKUP_SIZE = 100;

    /**
     * 执行流程：按实际业务种类取已鉴权单号 -> 按原行键匹配 -> 以原流水顺序输出。
     * @param labels 已按原业务和原行复核的完整标签
     * @return 只有合法来源才含额外的单号
     */
    public Map<String, Object> display(Map<String, Map<Long, String>> labels) {
        // 联表未命中时保留原始动作，不用空键访问不可变映射或回退到其他业务。
        var documents = sourceKind == null ? null : labels.get(sourceKind);
        return project(documents == null || recordId == null ? null : documents.get(recordId));
    }

    /**
     * 沿用原流水三列，只有调用方已核对对应来源后才补充可见的业务名称和单号。
     * @param label 类型及单号，缺权、歧义或断链时为空
     * @return 仅含授权展示列的流水，绝不复制内部来源键
     */
    private Map<String, Object> project(String label) {
        // 显式列出展示字段，避免数据库结果中的辅助键进入开放返回或审计。
        var row = new LinkedHashMap<String, Object>();
        row.put("action", action);
        row.put("delta", delta);
        row.put("time", time);
        if (label != null && !label.isBlank()) row.put("movementSource", label);
        return row;
    }
}
