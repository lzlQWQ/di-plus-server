package com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity;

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
 * 排产档案生产流程持久化实体，映射表 {@code aps_workflow}。
 *
 * <p>集中维护生产流程主表持久化列与生产流程领域固定枚举（适用订单类型、正反推依据、开始日期算法、
 * 单据标签、汇报方式、延期天数口径、排产类型、流程行多选用途、推算起点类别与推算方式），
 * 数据库生成列 {@code active_name} 由表结构自动计算，不作为可写属性映射。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aps_workflow")
public class ApsWorkflowEntity extends BaseEntity {

    /** 主档字段权限与页面设计资源编码。 */
    public static final String RESOURCE = "apsWorkflow";

    /** 流程节点明细子资源编码。 */
    public static final String RESOURCE_ROW = "apsWorkflowRow";

    /** 流程子节点明细子资源编码。 */
    public static final String RESOURCE_CHILD = "apsWorkflowChild";

    /** 推算目标明细子资源编码。 */
    public static final String RESOURCE_CALC = "apsWorkflowCalc";

    /** 推算参与项明细子资源编码。 */
    public static final String RESOURCE_TERM = "apsWorkflowTerm";

    /** 操作权限码：查询/详情/候选/读取行与推算。 */
    public static final String PERM_QUERY = "aps:workflow:query";

    /** 操作权限码：新建主档。 */
    public static final String PERM_ADD = "aps:workflow:add";

    /** 操作权限码：编辑主档。 */
    public static final String PERM_UPDATE = "aps:workflow:update";

    /** 操作权限码：删除主档。 */
    public static final String PERM_DELETE = "aps:workflow:delete";

    /** 操作权限码：导出流程节点与动态列工作簿。 */
    public static final String PERM_EXPORT = "aps:workflow:export";

    /** 操作权限码：明细动态列工作簿导入预览。 */
    public static final String PERM_IMPORT = "aps:workflow:import";

    /** 操作权限码：流程节点新增。 */
    public static final String PERM_ROW_ADD = "aps:workflow:rowAdd";

    /** 操作权限码：流程节点编辑（含行内切换排产类型）。 */
    public static final String PERM_ROW_UPDATE = "aps:workflow:rowUpdate";

    /** 操作权限码：流程节点删除。 */
    public static final String PERM_ROW_DELETE = "aps:workflow:rowDelete";

    /** 操作权限码：流程节点上下移排序。 */
    public static final String PERM_ROW_SORT = "aps:workflow:rowSort";

    /** 操作权限码：子流程节点新增。 */
    public static final String PERM_CHILD_ADD = "aps:workflow:childAdd";

    /** 操作权限码：子流程节点编辑。 */
    public static final String PERM_CHILD_UPDATE = "aps:workflow:childUpdate";

    /** 操作权限码：子流程节点删除。 */
    public static final String PERM_CHILD_DELETE = "aps:workflow:childDelete";

    /** 操作权限码：推算目标或参与项新增。 */
    public static final String PERM_CALC_ADD = "aps:workflow:calcAdd";

    /** 操作权限码：推算目标或参与项编辑。 */
    public static final String PERM_CALC_UPDATE = "aps:workflow:calcUpdate";

    /** 操作权限码：推算目标或参与项删除。 */
    public static final String PERM_CALC_DELETE = "aps:workflow:calcDelete";

    /** 操作权限码：生成默认推算。 */
    public static final String PERM_CALC_DEFAULT = "aps:workflow:calcDefault";

    /** 订单类别字典编码。 */
    public static final String DICT_ORDER_CLASS = "order_class";

    /** 布尔开关整型值：否。 */
    public static final int FLAG_NO = 0;

    /** 布尔开关整型值：是。 */
    public static final int FLAG_YES = 1;

    /** 单次批量操作最大条数上限。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 单次跨页全量导出最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10000;

    /** 上下移方向常量：上移。 */
    public static final String DIRECTION_UP = "UP";

    /** 上下移方向常量：下移。 */
    public static final String DIRECTION_DOWN = "DOWN";

    /** 生产流程主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 流程名称（同公司未删除记录唯一）。 */
    private String name;

    /**
     * 适用订单类型（0 大货、1 样板、2 面料生产订单）。
     *
     * @see OrderType
     */
    private Integer orderType;

    /**
     * 倒排依据（0 出厂日期、1 交货日期）。
     *
     * @see ReverseDateType
     */
    private Integer reverseDateType;

    /**
     * 开始日期算法（0 完成日期减准备周期和生产周期、1 完成日期减准备周期）。
     *
     * @see StartDateCalc
     */
    private Integer startDateCalc;

    /** 订单类别（关联字典 {@code order_class}，允许留空）。 */
    private String orderClass;

    /**
     * 单据标签（0 首单、1 返单，允许留空）。
     *
     * @see BillTag
     */
    private Integer billTag;

    /**
     * 汇报方式（1 按节点顺序、2 不限顺序）。
     *
     * @see ReportType
     */
    private Integer reportType;

    /**
     * 正排依据（1 开单日期、2 预计上线日、3 审核时间）。
     *
     * @see ForwardDateType
     */
    private Integer forwardDateType;

    /**
     * 延期天数口径（1 最新日期、2 最早日期）。
     *
     * @see DelayDayType
     */
    private Integer delayDayType;

    /** 建档部门主键 ID（由服务端从建档人固定写入，不随编辑改变）。 */
    @SerializeAsString
    private Long departmentId;

    /** 乐观锁版本号（初始 0，每次有效主档或明细变更递增 1）。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 正常、1 已删除）。 */
    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    /** 判断当前记录是否处于有效未删除状态。 */
    public boolean isActive() {
        return DeletedEnum.NOT_DELETED.equalsValue(this.deleted);
    }

    /**
     * 流程适用订单类型枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum OrderType implements BaseEnum {
        BULK(0, "订单流程"),
        SAMPLE(1, "样板流程"),
        FABRIC(2, "面料生产订单流程");

        private final Integer value;
        private final String desc;

        OrderType(Integer value, String desc) {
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

        public static OrderType of(Integer value) {
            if (value == null) {
                return null;
            }
            for (OrderType item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        public static String describe(Integer value) {
            OrderType item = of(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 反推日期依据枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum ReverseDateType implements BaseEnum {
        EX_FACTORY(0, "出厂日期"),
        DELIVERY(1, "交货日期");

        private final Integer value;
        private final String desc;

        ReverseDateType(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (ReverseDateType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 开始日期算法枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum StartDateCalc implements BaseEnum {
        END_MINUS_READY_AND_PROD(0, "完成日期减准备周期和生产周期"),
        END_MINUS_READY(1, "完成日期减准备周期");

        private final Integer value;
        private final String desc;

        StartDateCalc(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (StartDateCalc item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 单据标签枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum BillTag implements BaseEnum {
        FIRST(0, "首单"),
        REORDER(1, "返单");

        private final Integer value;
        private final String desc;

        BillTag(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (BillTag item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 上报方式枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum ReportType implements BaseEnum {
        IN_ORDER(1, "按节点顺序"),
        ANY_ORDER(2, "不限顺序");

        private final Integer value;
        private final String desc;

        ReportType(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (ReportType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 顺推日期依据枚举（含 3 审核时间）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum ForwardDateType implements BaseEnum {
        ORDER_DATE(1, "开单日期"),
        PLANNED_ONLINE(2, "预计上线日"),
        AUDIT_TIME(3, "审核时间");

        private final Integer value;
        private final String desc;

        ForwardDateType(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (ForwardDateType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 延期天数口径枚举。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum DelayDayType implements BaseEnum {
        LATEST_DATE(1, "最新日期"),
        EARLIEST_DATE(2, "最早日期");

        private final Integer value;
        private final String desc;

        DelayDayType(Integer value, String desc) {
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

        public static String describe(Integer value) {
            for (DelayDayType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /**
     * 流程节点排产类型枚举（子流程节点仅允许 2 次要排产、3 不排产）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum ScheduleType implements BaseEnum {
        MAIN(1, "主排产"),
        SECONDARY(2, "次要排产"),
        NONE(3, "不排产");

        private final Integer value;
        private final String desc;

        ScheduleType(Integer value, String desc) {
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

        public static ScheduleType of(Integer value) {
            if (value == null) {
                return null;
            }
            for (ScheduleType item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        public static String describe(Integer value) {
            ScheduleType item = of(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 流程行多选关联用途枚举（映射 {@code aps_workflow_row_ref.ref_type}）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum RowRefType implements BaseEnum {
        PROCESS_GROUP(1, "工序组"),
        DEPARTMENT(2, "指定部门");

        private final Integer value;
        private final String desc;

        RowRefType(Integer value, String desc) {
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
    }

    /**
     * 推算起点类别枚举（映射 {@code aps_workflow_calc.start_type}）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum CalcStartType implements BaseEnum {
        ROW(1, "流程节点"),
        ORDER_DATE(2, "开单日期"),
        REVERSE_BASE(3, "倒排基准日期");

        private final Integer value;
        private final String desc;

        CalcStartType(Integer value, String desc) {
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

        public static CalcStartType of(Integer value) {
            if (value == null) {
                return null;
            }
            for (CalcStartType item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        public static String describe(Integer value) {
            CalcStartType item = of(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 参与推算的周期节点计算方式枚举（映射 {@code aps_workflow_term.mode}）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    public enum CalcTermMode implements BaseEnum {
        ADD(1, "加周期"),
        SUBTRACT(2, "减周期");

        private final Integer value;
        private final String desc;

        CalcTermMode(Integer value, String desc) {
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

        public static CalcTermMode of(Integer value) {
            if (value == null) {
                return null;
            }
            for (CalcTermMode item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        public static String describe(Integer value) {
            CalcTermMode item = of(value);
            return item == null ? "" : item.desc;
        }
    }
}
