package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import com.diluxue.diplus.base.common.exception.BusinessException;
import org.springframework.format.annotation.DateTimeFormat;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.Setter;

/**
 * 供给单据分页，固定检验条件与动态条件在分页前求交。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers({"number", "status", "bizDate", "quantity", "capacity", "scheduleLocked", "remark",
        "inboundMode", "financeChecked", "materialBarcode", "inspectedQuantity", "inspectedRolls", "countNumber",
        "createTime", "updateTime", "name", "category", "batch", "supplierNo", "rollNumber", "grossWeight",
        "netWeight", "deliveryBarcode", "giftQuantity", "signed", "dueDate", "price", "amount", "rejected", "reason", "defect", "inspectionItems",
        "sampleQuantity", "samplingLevel", "qualityLevel", "aqlSample", "aqlAc", "aqlRe", "aqlResult",
        "sourceType", "inspectionType", "accepted", "result", "submitted", "scoreResult", "unit", "spec", "color", "party", "currency",
        "balance", "available", "sourceId", "purchaseId", "materialId", "warehouseId", "binId", "inspectorId",
        "demand", "mpsId", "reservationId", "productionId", "mpsLineId", "styleId", "originalId", "processId",
        "factoryId", "lineId", "subjectId", "accountId"})
public class SupplyQueryDTO extends ExtensionQuery {
    /** 单据编号或基础档案名称。 */
    @Size(max = 100, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 当前操作状态。 */
    @Size(max = 20, groups = {Default.class, Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 面辅料检验来源，见 {@link InspectionSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private InspectionSource sourceType;
    /** 面辅料检验方式，见 {@link InspectionType}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private InspectionType inspectionType;
    /** 排产或检验起日，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate startDate;
    /** 排产或检验止日，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate endDate;
    /** 是否锁定，仅用于排产页面。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean scheduleLocked;
    /** 从订单进度进入时携带的生产订单主键，仍须复核来源。 */
    @Positive(groups = {Default.class, Filter.class})
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long orderId;


    /** 固定的展示文案与历史空来源兼容，不拼接客户端字段或文本。 */
    private static final Map<String, String> EXPRESSIONS = Map.of(
            "inboundMode", "(CASE inbound_mode WHEN 'UNTESTED' THEN '未检收货' WHEN 'DEVIATION' THEN '不合格特采'"
                    + " WHEN 'FRAME' THEN '辅料整框' WHEN 'REENTRY' THEN '退货红单回引' ELSE '合格入库' END)",
            "financeChecked", "(CASE WHEN finance_checked=1 THEN '已财审' ELSE '未财审' END)",
            "status", "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'POSTED' THEN '已过账'"
                    + " WHEN 'VOID' THEN '已作废' WHEN 'REVERSED' THEN '已冲销' WHEN 'DISABLED' THEN '已停用' ELSE status END)",
            "sourceType", "(CASE COALESCE(source_type,'RECEIPT') WHEN 'RECEIPT' THEN '收货检验' WHEN 'PURCHASE' THEN '采购前置检验'"
                    + " WHEN 'DELIVERY' THEN '送货前置检验' WHEN 'MATERIAL' THEN '物料前置检验' WHEN 'INBOUND' THEN '入库复检' END)",
            "inspectionType", "(CASE inspection_type WHEN 'FULL' THEN '全检' WHEN 'SAMPLE' THEN '抽检' WHEN 'EXEMPT' THEN '免检' END)",
            "scheduleLocked", "(CASE WHEN schedule_locked = 1 THEN '已锁排' ELSE '未锁排' END)");

    /**
     * 验证协议 -> 按入口逐列复核查看权 -> 固定列交给数据库，关联与计算列留给已授权的页面投影。
     * @param query 当前入口的查询条件
     * @param visible 当前单据字段查看权，不使用其他单据的授权
     * @param inputs 当前入口直接维护的字段，仅原始批次和工价允许直接使用表列
     * @return 需按显示值处理的条件，未请求时返回空
     */
    public SupplyQueryDTO applyHeaders(LambdaQueryWrapper<SupplyRecord> query, Predicate<String> visible, List<String> inputs) {
        if ((getHeaderFilters() == null || getHeaderFilters().isEmpty()) && getHeaderSort() == null) return null;
        PageUtil.validateHeaders(this);
        // 固定字段只允许通过实体引用绑定，不能拿来源标识、继承批次或受上游授权约束的价格代替可见值。
        Map<String, SFunction<SupplyRecord, ?>> columns = new HashMap<>();
        columns.put("number", SupplyRecord::getNumber);
        columns.put("createTime", SupplyRecord::getCreateTime);
        columns.put("updateTime", SupplyRecord::getUpdateTime);
        columns.put("bizDate", SupplyRecord::getBizDate);
        columns.put("name", SupplyRecord::getName);
        columns.put("category", SupplyRecord::getCategory);
        columns.put("remark", SupplyRecord::getRemark);
        // 替代料的系数随目标物料授权裁剪，不能由原始列泄露。
        if (!inputs.contains("originalId")) columns.put("quantity", SupplyRecord::getQuantity);
        columns.put("capacity", SupplyRecord::getCapacity);
        columns.put("supplierNo", SupplyRecord::getSupplierNo);
        columns.put("rollNumber", SupplyRecord::getRollNumber);
        // 下游赠量仅以来源权限裁剪后的投影参与筛选。
        if (inputs.contains("deliveryImages")) {
            columns.put("deliveryBarcode", SupplyRecord::getDeliveryBarcode);
            columns.put("giftQuantity", SupplyRecord::getGiftQuantity);
        }
        columns.put("grossWeight", SupplyRecord::getGrossWeight);
        columns.put("netWeight", SupplyRecord::getNetWeight);
        columns.put("dueDate", SupplyRecord::getDueDate);
        columns.put("reason", SupplyRecord::getReason);
        columns.put("rejected", SupplyRecord::getRejected);
        columns.put("defect", SupplyRecord::getDefect);
        columns.put("inspectionItems", SupplyRecord::getInspectionItems);
        columns.put("sampleQuantity", SupplyRecord::getSampleQuantity);
        // 提交状态还受公司配置影响，使用授权投影筛选；扣分判定已按审核时口径持久化。
        if (inputs.contains("rolls")) columns.put("scoreResult", SupplyRecord::getScoreResult);
        columns.put("samplingLevel", SupplyRecord::getSamplingLevel);
        columns.put("qualityLevel", SupplyRecord::getQualityLevel);
        if (inputs.contains("batch")) columns.put("batch", SupplyRecord::getBatch);
        if (inputs.contains("price")) columns.put("price", SupplyRecord::getPrice);
        // 保留原始查询，供逐页导出复用；同一列可同时参与筛选和排序。
        var direct = new SupplyQueryDTO();
        var displayed = new SupplyQueryDTO();
        direct.setHeaderFilters(new ArrayList<>());
        displayed.setHeaderFilters(new ArrayList<>());
        Predicate<String> database = field -> {
            if (!visible.test(field)) throw new BusinessException("表头字段不可用，请重置筛选条件");
            return columns.containsKey(field) || EXPRESSIONS.containsKey(field);
        };
        if (getHeaderFilters() != null) {
            for (var filter : getHeaderFilters()) {
                (database.test(filter.getField()) ? direct : displayed).getHeaderFilters().add(filter);
            }
        }
        if (getHeaderSort() != null) {
            (database.test(getHeaderSort().getField()) ? direct : displayed).setHeaderSort(getHeaderSort());
        }
        PageUtil.applyHeaders(direct, query, columns, EXPRESSIONS);
        return displayed.getHeaderFilters().isEmpty() && displayed.getHeaderSort() == null ? null : displayed;
    }
}
