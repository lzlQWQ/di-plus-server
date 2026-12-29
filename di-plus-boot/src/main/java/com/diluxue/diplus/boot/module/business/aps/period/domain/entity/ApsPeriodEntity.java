package com.diluxue.diplus.boot.module.business.aps.period.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 排产档案生产周期持久化实体，映射表 {@code aps_period}。
 *
 * <p>集中维护生产周期主表持久化列及领域固定常量与枚举（禁用状态、子流程串并行方式、子项参与标志）；
 * 数据库虚拟生成列 {@code active_name} 由表结构自动计算，不作为可写属性映射，且全链路不设提前期字段。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aps_period")
public class ApsPeriodEntity extends BaseEntity {

    /** 主档字段权限与页面设计资源编码。 */
    public static final String RESOURCE = "apsPeriod";

    /** 周期节点参数明细子资源编码。 */
    public static final String RESOURCE_ROW = "apsPeriodRow";

    /** 周期子节点参数明细子资源编码。 */
    public static final String RESOURCE_CHILD = "apsPeriodChild";

    /** 操作权限码：查询/详情/候选/读取周期明细。 */
    public static final String PERM_QUERY = "aps:period:query";

    /** 操作权限码：新建生产周期。 */
    public static final String PERM_ADD = "aps:period:add";

    /** 操作权限码：编辑生产周期主档。 */
    public static final String PERM_UPDATE = "aps:period:update";

    /** 操作权限码：删除生产周期。 */
    public static final String PERM_DELETE = "aps:period:delete";

    /** 操作权限码：启用生产周期。 */
    public static final String PERM_ENABLE = "aps:period:enable";

    /** 操作权限码：停用/禁用生产周期。 */
    public static final String PERM_DISABLE = "aps:period:disable";

    /** 操作权限码：周期节点参数编辑。 */
    public static final String PERM_ROW_UPDATE = "aps:period:rowUpdate";

    /** 操作权限码：子流程节点参数与参与状态保存。 */
    public static final String PERM_CHILD_UPDATE = "aps:period:childUpdate";

    /** 操作权限码：导出周期节点列表与明细工作簿。 */
    public static final String PERM_EXPORT = "aps:period:export";

    /** 操作权限码：明细动态列工作簿导入预览。 */
    public static final String PERM_IMPORT = "aps:period:import";

    /** 生产订单选择排产方案操作权限码（供 {@code queryForOrder} 跨模块复核）。 */
    public static final String PERM_ORDER_APS_SELECT = "order:productionorder:apsSelect";

    /** 生产订单按交期排节点操作权限码（供 {@code queryForOrder} 预览与重排复核）。 */
    public static final String PERM_ORDER_MILESTONE_PREVIEW = "order:productionorder:milestonePreview";

    /** 款号分类查询权限码（校验新绑定款号分类与回显分类名称）。 */
    public static final String PERM_PRODUCT_CATEGORY_QUERY = "product:category:query";

    /** 款号分类资源编码（跨资源复用 {@code productCategory.name} 查看权）。 */
    public static final String RESOURCE_PRODUCT_CATEGORY = "productCategory";

    /** 普通节点默认准备周期（0 天）。 */
    public static final int DEFAULT_NORMAL_READY_DAYS = 0;

    /** 普通节点默认生产周期（1 天）。 */
    public static final int DEFAULT_NORMAL_PRODUCTION_DAYS = 1;

    /** 普通节点默认预警周期（0 天）。 */
    public static final int DEFAULT_NORMAL_WARNING_DAYS = 0;

    /** 子流程子节点默认准备/生产/预警周期（0 天）。 */
    public static final int DEFAULT_CHILD_DAYS = 0;

    /** 单次批量操作最大条数上限。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 单次跨页全量导出最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10000;

    /** 生产周期雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 周期名称（同公司未删除记录唯一，含禁用周期）。 */
    private String name;

    /** 关联生产流程主键 ID（须为含有效主排产节点的流程）。 */
    @SerializeAsString
    private Long workflowId;

    /** 机动周期天数（非负整数，默认 0）。 */
    private Integer flexibleDays;

    /** 面料入库预警天数（非负整数，可空）。 */
    private Integer fabricWarningDays;

    /** 辅料入库预警天数（非负整数，可空）。 */
    private Integer accessoryWarningDays;

    /** 到期提前/临期天数（非负整数，可空）。 */
    private Integer expiryLeadDays;

    /**
     * 禁用标志（0 启用、1 禁用）。
     *
     * @see DisabledFlag
     */
    private Integer disabledFlag;

    /** 建档部门主键 ID（由服务端从建档人固定写入，不随编辑改变）。 */
    @SerializeAsString
    private Long departmentId;

    /** 乐观锁版本号（初始 0，每次有效主档、关联、状态或明细变更递增 1）。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 正常、1 已删除）。 */
    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    /** 判断当前记录是否处于有效未删除状态。 */
    public boolean isActive() {
        return DeletedEnum.NOT_DELETED.equalsValue(this.deleted);
    }

    /** 判断当前周期是否已禁用。 */
    public boolean isDisabled() {
        return DisabledFlag.DISABLED.equalsValue(this.disabledFlag);
    }

    /**
     * 生产周期启用/禁用状态枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum DisabledFlag implements BaseEnum {
        ENABLED(0, "启用"),
        DISABLED(1, "禁用");

        /** 数据库存储整数编码。 */
        private final Integer value;

        /** 状态中文说明。 */
        private final String desc;

        DisabledFlag(Integer value, String desc) {
            this.value = value;
            this.desc = desc;
        }

        @Override
        public Integer getValue() {
            return value;
        }

        @Override
        public String getDesc() {
            return desc;
        }

        /** 按整数值查找对应枚举，不合法返回 {@code null}。 */
        public static DisabledFlag of(Integer value) {
            if (value == null) {
                return null;
            }
            for (DisabledFlag item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }
    }

    /**
     * 类型 7 子流程父行汇总串并行方式枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum ParallelFlag implements BaseEnum {
        SERIAL(0, "串行"),
        PARALLEL(1, "并行");

        /** 数据库存储整数编码。 */
        private final Integer value;

        /** 方式中文说明。 */
        private final String desc;

        ParallelFlag(Integer value, String desc) {
            this.value = value;
            this.desc = desc;
        }

        @Override
        public Integer getValue() {
            return value;
        }

        @Override
        public String getDesc() {
            return desc;
        }

        /** 按整数值查找对应枚举，不合法返回 {@code null}。 */
        public static ParallelFlag of(Integer value) {
            if (value == null) {
                return null;
            }
            for (ParallelFlag item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        /** 返回整数编码对应的中文描述，未知返回空串。 */
        public static String describe(Integer value) {
            ParallelFlag item = of(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 子流程子节点参与汇总计算标志枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum SelectedFlag implements BaseEnum {
        UNSELECTED(0, "不参与"),
        SELECTED(1, "参与");

        /** 数据库存储整数编码。 */
        private final Integer value;

        /** 标志中文说明。 */
        private final String desc;

        SelectedFlag(Integer value, String desc) {
            this.value = value;
            this.desc = desc;
        }

        @Override
        public Integer getValue() {
            return value;
        }

        @Override
        public String getDesc() {
            return desc;
        }

        /** 按整数值查找对应枚举，不合法返回 {@code null}。 */
        public static SelectedFlag of(Integer value) {
            if (value == null) {
                return null;
            }
            for (SelectedFlag item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }
    }
}
