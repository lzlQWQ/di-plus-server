package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * 供给单据分页，固定检验条件与动态条件在分页前求交。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers(resource = "supplySchedule", value = {"number", "status", "bizDate", "quantity",
        "capacity", "scheduleLocked", "remark", "createTime", "updateTime"})
public class SupplyQueryDTO extends ExtensionQuery {
    /** 单据编号或基础档案名称。 */
    @Size(max = 100)
    private String keyword;
    /** 当前操作状态。 */
    @Size(max = 20)
    private String status;
    /** 面辅料检验来源，见 {@link InspectionSource}。 */
    private InspectionSource sourceType;
    /** 面辅料检验方式，见 {@link InspectionType}。 */
    private InspectionType inspectionType;
    /** 生产排产起日，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    /** 生产排产止日，含当日。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
    /** 是否锁定，仅用于排产页面。 */
    private Boolean scheduleLocked;
    /** 从订单进度进入时携带的生产订单主键，仍须复核来源。 */
    @Positive
    @SerializeAsString
    private Long orderId;

    /** 只在生产排产业务入口调用 -> 按已授权字段匹配原表列 -> 加入固定排序前的主排序。 */
    public void applyScheduleHeaders(LambdaQueryWrapper<SupplyRecord> query) {
        // 不能以生产线 ID、工厂 ID 或未经来源校验的单号作排序替代可见标签。
        var columns = Map.<String, SFunction<SupplyRecord, ?>>of("number", SupplyRecord::getNumber,
                "status", SupplyRecord::getStatus, "bizDate", SupplyRecord::getBizDate,
                "quantity", SupplyRecord::getQuantity, "capacity", SupplyRecord::getCapacity,
                "scheduleLocked", SupplyRecord::getScheduleLocked, "remark", SupplyRecord::getRemark,
                "createTime", SupplyRecord::getCreateTime, "updateTime", SupplyRecord::getUpdateTime);
        // 复用表头白名单和查看权检查。
        PageUtil.applyHeaders(this, query, columns);
    }
}
