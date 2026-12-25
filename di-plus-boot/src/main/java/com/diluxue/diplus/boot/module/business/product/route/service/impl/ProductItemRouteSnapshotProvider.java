package com.diluxue.diplus.boot.module.business.product.route.service.impl;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteHeaderDao;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteHeaderEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 款工艺路线数据变更审计快照提供器（业务类型编码 107）。
 *
 * <p>按款号聚合读取审核头及全部有序未删除工艺路线明细行，文件仅记录文件 ID 列表，
 * 供统一数据变更日志框架在需要时按款号读取最新完整快照。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductItemRouteSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductItemRouteHeaderDao productItemRouteHeaderDao;
    private final ProductItemRouteDao productItemRouteDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 核对业务类型编码是否等于款工艺路线常量 107。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 107 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_ROUTE_VALUE;
    }

    /**
     * 按款号主键只读查询款工艺路线聚合审计快照。
     *
     * <p>执行流程：步骤一 -> 款号主键为空返回 null ->
     * 步骤二 -> 读取审核头与全部有序未删除路线行 ->
     * 步骤三 -> 头表与路线均不存在时返回 null，否则组装带中文标签的聚合快照返回。</p>
     *
     * @param targetDataId 所属款号主键 ID
     * @return 款工艺路线聚合快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 只读查询审核头与有序未删除路线明细，避免触发权限副作用或写入动作
        ProductItemRouteHeaderEntity header = productItemRouteHeaderDao.selectById(targetDataId);
        List<ProductItemRouteEntity> routes = productItemRouteDao.selectByItemId(targetDataId);
        if (header == null && (routes == null || routes.isEmpty())) {
            return null;
        }
        RouteAggregateSnapshot snapshot = new RouteAggregateSnapshot();
        snapshot.setItemId(targetDataId);
        if (header != null) {
            snapshot.setCheckState(header.getCheckState());
            snapshot.setCheckBy(header.getCheckBy());
            snapshot.setCheckTime(header.getCheckTime());
            snapshot.setHeaderVersion(header.getVersion());
        }
        List<RouteRowSnapshot> rowSnapshots = new ArrayList<>();
        if (routes != null) {
            for (ProductItemRouteEntity route : routes) {
                RouteRowSnapshot item = new RouteRowSnapshot();
                item.setId(route.getId());
                item.setSubItemId(route.getSubItemId());
                item.setSortOrder(route.getSortOrder());
                item.setOutsourceId(route.getOutsourceId());
                item.setFactoryId(route.getFactoryId());
                item.setPartId(route.getPartId());
                item.setPatternCode(route.getPatternCode());
                item.setPatternName(route.getPatternName());
                item.setCurrencyId(route.getCurrencyId());
                item.setExchangeRate(route.getExchangeRate());
                item.setOriginalPrice(route.getOriginalPrice());
                item.setPrice(route.getPrice());
                item.setOtherCost(route.getOtherCost());
                item.setColorIds(route.getColorIds());
                item.setCraftRemark(route.getCraftRemark());
                item.setRemark(route.getRemark());
                item.setImageFileIds(route.getImageFileIds());
                item.setColorImageFileIds(route.getColorImageFileIds());
                item.setPositionImageFileIds(route.getPositionImageFileIds());
                item.setAttachmentFileIds(route.getAttachmentFileIds());
                item.setVersion(route.getVersion());
                rowSnapshots.add(item);
            }
        }
        snapshot.setRoutes(rowSnapshots);
        return snapshot;
    }

    /**
     * 款工艺路线聚合审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class RouteAggregateSnapshot {

        /** 所属款号 ID。 */
        @DataChangeLogFieldLabel("所属款号")
        private Long itemId;

        /** 审核状态。 */
        @DataChangeLogFieldLabel("审核状态")
        private Integer checkState;

        /** 审核人 ID。 */
        @DataChangeLogFieldLabel("审核人")
        private Long checkBy;

        /** 审核时间。 */
        @DataChangeLogFieldLabel("审核时间")
        private LocalDateTime checkTime;

        /** 审核头版本号。 */
        @DataChangeLogFieldLabel("审核头版本号")
        private Integer headerVersion;

        /** 工艺路线行快照列表。 */
        @DataChangeLogFieldLabel("工艺路线明细")
        private List<RouteRowSnapshot> routes;
    }

    /**
     * 单条工艺路线结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class RouteRowSnapshot {

        /** 路线主键 ID。 */
        @DataChangeLogFieldLabel("路线主键")
        private Long id;

        /** 子款号 ID。 */
        @DataChangeLogFieldLabel("子款号")
        private Long subItemId;

        /** 序号。 */
        @DataChangeLogFieldLabel("序号")
        private Integer sortOrder;

        /** 外发工序 ID。 */
        @DataChangeLogFieldLabel("外发工序")
        private Long outsourceId;

        /** 加工厂 ID。 */
        @DataChangeLogFieldLabel("加工厂")
        private Long factoryId;

        /** 工序部位 ID。 */
        @DataChangeLogFieldLabel("工序部位")
        private Long partId;

        /** 花型编码。 */
        @DataChangeLogFieldLabel("花型编码")
        private String patternCode;

        /** 花型名称。 */
        @DataChangeLogFieldLabel("花型名称")
        private String patternName;

        /** 币种 ID。 */
        @DataChangeLogFieldLabel("币种")
        private Long currencyId;

        /** 汇率。 */
        @DataChangeLogFieldLabel("汇率")
        private BigDecimal exchangeRate;

        /** 原币单价。 */
        @DataChangeLogFieldLabel("原币单价")
        private BigDecimal originalPrice;

        /** 工价。 */
        @DataChangeLogFieldLabel("工价")
        private BigDecimal price;

        /** 其他费用。 */
        @DataChangeLogFieldLabel("其他费用")
        private BigDecimal otherCost;

        /** 成衣颜色 ID 列表。 */
        @DataChangeLogFieldLabel("成衣颜色")
        private List<Long> colorIds;

        /** 工艺说明。 */
        @DataChangeLogFieldLabel("工艺说明")
        private String craftRemark;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 工艺图文件 ID 列表。 */
        @DataChangeLogFieldLabel("工艺图")
        private List<Long> imageFileIds;

        /** 颜色图示文件 ID 列表。 */
        @DataChangeLogFieldLabel("颜色图示")
        private List<Long> colorImageFileIds;

        /** 位置图文件 ID 列表。 */
        @DataChangeLogFieldLabel("位置图")
        private List<Long> positionImageFileIds;

        /** 附件文件 ID 列表。 */
        @DataChangeLogFieldLabel("附件")
        private List<Long> attachmentFileIds;

        /** 行版本号。 */
        @DataChangeLogFieldLabel("行版本号")
        private Integer version;
    }
}
