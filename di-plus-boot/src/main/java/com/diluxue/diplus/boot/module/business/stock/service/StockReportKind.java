package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import java.util.List;

/**
 * 只读库存报表目录。每张报表分别限定可申请的查询、导出与字段权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public enum StockReportKind {
    /** 工具批次及其流水。 */
    tool("工具库存台账", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 易耗品批次及其流水。 */
    consume("易耗品库存台账", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 成品库存台账。 */
    finished("成品库存台账", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 库存汇总。 */
    summary("库存汇总", "balance reserved available lastInboundTime lastOutboundTime ageDays"),
    /** 收发存报表。 */
    report("收发存报表", "opening inbound outbound closing"),
    /** 库存预警。 */
    warning("库存预警", "balance reserved available lowerQuantity upperQuantity warningStatus materialBarcode");

    /** 指定物料类型字典值 -> 专属台账只读匹配类型，其他报表沿用原聚合范围。 */
    public String materialKind() {
        return switch (this) {
            case tool -> "工具";
            case consume -> "易耗品";
            default -> null;
        };
    }

    /**
     * 专用入口按物料类型字典值找分类 -> 正向使用只取启用分类 -> 仅返回真实匹配的分类主键。
     * @param dictionary 普通字典查询服务
     * @param categories 公司物料分类
     * @param active 新增或正向操作标记，历史及冲销保留停用分类
     * @return 可用分类，字典失效时返回空且调用方不得退回全部辅料
     */
    List<Long> categoryIds(DictService dictionary, MaterialCategoryService categories, boolean active) {
        // 类型由字典稳定业务值确定，不依赖分类名称和自增编号。
        var item = dictionary.getDictData("material_kind", materialKind());
        if (item == null || item.getId() == null || active && (Boolean.TRUE.equals(item.getDisabledFlag())
                || Boolean.TRUE.equals(item.getDictDisabledFlag()))) return List.of();
        // 选料之前按分类过滤，防止先截取候选导致真实可用物料缺失。
        return categories.list(Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .select(MaterialCategoryEntity::getId).eq(MaterialCategoryEntity::getKindId, item.getId())
                .eq(active, MaterialCategoryEntity::getDisabledFlag, false))
                .stream().map(MaterialCategoryEntity::getId).toList();
    }

    /** 菜单标题与工作簿名称。 */
    public final String title;
    /** 每张报表独立的字段权限资源。 */
    public final String resource;
    /** 查询和导出权限码前缀，含末尾分隔符。 */
    public final String permission;
    /** 该入口全部可展示列，含下钻列，业务层进一步按视图及权限裁剪。 */
    public final List<String> columns;
    /** 下钻到批次流水时独立复核的字段。 */
    public final List<String> eventFields = List.of("eventTime", "actionName", "delta", "runningBalance");

    /** 执行流程：生成专属权限标识 -> 合并商品维度与报表专属指标 -> 固化列顺序。 */
    StockReportKind(String title, String metrics) {
        this.title = title;
        resource = "stock" + Character.toUpperCase(name().charAt(0)) + name().substring(1);
        permission = "stock:" + name() + ":";
        String dimensions = "warehouseName category itemCode itemName skuId brandName subItemCode subItemName unit po color size spec binName batch";
        // 制单属批次来源，汇总视图不使用任意一笔制单代替多批。
        if ("finished".equals(name())) dimensions += " mpsNo";
        // 专属台账没有成品规格、品牌、尺码和 PO。
        if ("tool".equals(name()) || "consume".equals(name())) dimensions = "warehouseName category itemCode itemName unit color spec binName batch";
        columns = List.of((dimensions + " " + metrics).split(" "));
    }
}
