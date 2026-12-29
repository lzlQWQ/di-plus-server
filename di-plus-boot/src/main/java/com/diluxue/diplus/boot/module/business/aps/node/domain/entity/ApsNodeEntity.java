package com.diluxue.diplus.boot.module.business.aps.node.domain.entity;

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

import java.math.BigDecimal;
import java.util.Set;

/**
 * 排产档案生产节点持久化实体，映射表 {@code aps_node}。
 *
 * <p>集中维护节点主表持久化列与生产节点领域固定枚举（53 种数据来源及取数规则元数据），
 * 数据库生成列 {@code active_name} 由表结构自动计算，不作为可写属性映射。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("aps_node")
public class ApsNodeEntity extends BaseEntity {

    /** 字段权限与页面设计资源编码。 */
    public static final String RESOURCE = "apsNode";

    /** 操作权限码：查询/详情/候选。 */
    public static final String PERM_QUERY = "aps:node:query";

    /** 操作权限码：新建。 */
    public static final String PERM_ADD = "aps:node:add";

    /** 操作权限码：编辑。 */
    public static final String PERM_UPDATE = "aps:node:update";

    /** 操作权限码：删除。 */
    public static final String PERM_DELETE = "aps:node:delete";

    /** 操作权限码：排序。 */
    public static final String PERM_SORT = "aps:node:sort";

    /** 操作权限码：导出。 */
    public static final String PERM_EXPORT = "aps:node:export";

    /** 订单进度上报节点字典编码。 */
    public static final String DICT_ORDER_REPORT_NODE = "order_report_node";

    /** 样板上报节点字典编码。 */
    public static final String DICT_SAMPLE_NODE = "sample_node";

    /** 订单进度上报排除的历史保留编码（009）。 */
    public static final String EXCLUDED_ORDER_REPORT_CODE = "009";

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

    /** 达成率最小值（0.00）。 */
    public static final BigDecimal MIN_REACH_RATE = BigDecimal.ZERO;

    /** 达成率最大值（100.00）。 */
    public static final BigDecimal MAX_REACH_RATE = new BigDecimal("100");

    /** 产量录入与车间交接允许引用的外发工序交接点集合（2 裁片加工、4 外发加工）。 */
    public static final Set<Integer> HANDOVER_ALLOWED_OUTSOURCE_SEND_TYPES = Set.of(2, 4);

    /** 生产节点主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 节点名称（未删除记录公司内唯一）。 */
    private String name;

    /** 节点简称。 */
    private String shortName;

    /** 外部ID（普通整数，允许负值，不作主键、唯一键或关联键）。 */
    private Integer externalId;

    /**
     * 节点类型（可空；仅 7 子流程允许配置子项）。
     *
     * @see NodeType
     */
    private Integer nodeType;

    /**
     * 适用订单类型（NULL 通用、0 订单、1 板单）。
     *
     * @see OrderType
     */
    private Integer orderType;

    /** 列表排序号（非负整数，升序排列）。 */
    private Integer sortOrder;

    /** 备注。 */
    private String remark;

    /**
     * 数据来源（53 种来源编码：1～51、1401、1402）。
     *
     * @see SourceType
     */
    private Integer sourceType;

    /**
     * 日期类型（1 最早、2 最晚默认、6 明细日期仅限来源 23）。
     *
     * @see DateType
     */
    private Integer dateType;

    /**
     * 日期来源（1～12，受数据来源允许集合约束）。
     *
     * @see DateSource
     */
    private Integer dateSource;

    /**
     * 期限类型（1 前期物料、2 中期物料、3 后期物料）。
     *
     * @see TermType
     */
    private Integer termType;

    /**
     * 物料来源（1 采购、3 客供）。
     *
     * @see MaterialSource
     */
    private Integer materialSource;

    /**
     * 主料范围（仅来源 11/12/13/14：0 全部、1 主料）。
     *
     * @see MainMaterialFlag
     */
    private Integer mainMaterialFlag;

    /**
     * 待办结案取需求数量标志（仅来源 11/12：0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer closeNeedQtyFlag;

    /**
     * 工序组类型（仅来源 3：1 裁床、2 车缝、3 尾部）。
     *
     * @see ProcessGroupType
     */
    private Integer processGroupType;

    /** 工序组主键 ID（仅来源 3）。 */
    @SerializeAsString
    private Long processGroupId;

    /**
     * 车间交接点（仅来源 4：1～7）。
     *
     * @see SendType
     */
    private Integer sendType;

    /** 单选加工工序主键 ID（外发工序，仅来源 3/4/6/18/20/21）。 */
    @SerializeAsString
    private Long externalProcessId;

    /** 生产工序主键 ID（仅来源 3/32，来源 3 时与上线工序互斥）。 */
    @SerializeAsString
    private Long processId;

    /**
     * 生产工序匹配方式（仅来源 3/32：0 编号、1 名称）。
     *
     * @see ProcessMatchType
     */
    private Integer processMatchType;

    /**
     * 上线工序标志（0 否、1 是；仅来源 3 允许为 1 且与生产工序互斥）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer onlineFlag;

    /** 订单进度上报或样板上报节点字典编码（来源 19 取 order_report_node，来源 20 取 sample_node）。 */
    private String reportNodeCode;

    /** 达成率百分比（0～100 含两端，最多 2 位小数）。 */
    private BigDecimal reachRate;

    /** 当天产能全算的占比下限（非负，最多 4 位小数）。 */
    private BigDecimal fullCapacityRate;

    /** 产能计入前一天的占比上限（非负，最多 4 位小数）。 */
    private BigDecimal previousDayRate;

    /**
     * 实际完成率类型（0 订单数、1 裁剪数、2 成品入库数、3 成品出库数）。
     *
     * @see FinishPercentType
     */
    private Integer finishPercentType;

    /**
     * 数量来源（仅来源 40：0～7）。
     *
     * @see QtySource
     */
    private Integer qtySource;

    /**
     * 实际达成率类型（仅来源 5/17：1 订单数、2 裁剪数）。
     *
     * @see ActualRateType
     */
    private Integer actualRateType;

    /**
     * 交接数量口径（仅来源 4：0 片数、1 件数）。
     *
     * @see HandoverQtyType
     */
    private Integer handoverQtyType;

    /**
     * 手填完成数标志（0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer manualFinishFlag;

    /**
     * 订单结案标志（0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer orderClosedFlag;

    /**
     * 按款/单合并标志（0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer mergeFlag;

    /**
     * 当前进度是否考虑完工数量标志（0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer byFinishQtyFlag;

    /**
     * 采集时分秒标志（0 否、1 是）。
     *
     * @see #FLAG_NO
     * @see #FLAG_YES
     */
    private Integer preciseTimeFlag;

    /**
     * 库存释放方式（0 面辅料、1 面料、2 辅料）。
     *
     * @see ReleaseStockType
     */
    private Integer releaseStockType;

    /** 建档部门主键 ID（新建时由当前登录人部门固定，后续编辑不变）。 */
    @SerializeAsString
    private Long departmentId;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态（0 有效、1 已删除）。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;

    /** 节点类型枚举（可空，仅 7 子流程允许下挂子项）。 */
    public enum NodeType implements BaseEnum {
        /** 其他类型节点。 */
        OTHER(0, "其他"),
        /** 工艺节点。 */
        CRAFT(1, "工艺"),
        /** 关键事项节点。 */
        KEY_EVENT(2, "关键事项"),
        /** 自购主料齐料节点。 */
        SELF_MAIN_MATERIAL(3, "自购主料齐料"),
        /** 客供主料齐料节点。 */
        CUSTOMER_MAIN_MATERIAL(4, "客供主料齐料"),
        /** 自购辅料齐料节点。 */
        SELF_ACCESSORY(5, "自购辅料齐料"),
        /** 客供辅料齐料节点。 */
        CUSTOMER_ACCESSORY(6, "客供辅料齐料"),
        /** 子流程节点（唯一允许维护子流程明细的节点类型）。 */
        SUB_PROCESS(7, "子流程"),
        /** 洗水厂节点。 */
        WASHING_FACTORY(8, "洗水厂");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        NodeType(Integer value, String desc) {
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

        /** 按编码返回中文描述，未命中返回空串。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (NodeType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 节点适用订单类型枚举（NULL 表示通用）。 */
    public enum OrderType implements BaseEnum {
        /** 订单（大货）。 */
        ORDER(0, "订单"),
        /** 板单（样板）。 */
        SAMPLE(1, "板单");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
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

        /** 按编码返回中文描述，空值返回通用。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "通用";
            }
            for (OrderType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 外发工序引用模式枚举（驱动保存校验与来源切换清除判定）。 */
    public enum ExternalProcessMode {
        /** 不支持外发工序。 */
        NONE,
        /** 单选且限制交接点为 2 或 4（来源 3、4）。 */
        SINGLE_HANDOVER_2_4,
        /** 单选且限制加工类型为 6 面料加工（来源 6、18）。 */
        SINGLE_FABRIC_6,
        /** 单选不限加工类型与交接点（来源 20、21）。 */
        SINGLE_ANY,
        /** 多选不限加工类型与交接点（来源 40 工艺路线）。 */
        MULTI_ANY
    }

    /** 物料分类引用模式枚举（驱动面料与辅料分类严格隔离）。 */
    public enum MaterialCategoryMode {
        /** 不支持物料分类。 */
        NONE,
        /** 仅面料分类（ref_type = 4，来源 13、36）。 */
        FABRIC,
        /** 仅辅料分类（ref_type = 5，来源 14、37）。 */
        ACCESSORY
    }

    /** 上报节点字典模式枚举（驱动 19 与 20 切换清除判定）。 */
    public enum ReportNodeMode {
        /** 不支持上报节点编码。 */
        NONE,
        /** 订单进度上报字典（order_report_node，排除 009）。 */
        ORDER_REPORT,
        /** 样板上报字典（sample_node）。 */
        SAMPLE_REPORT
    }

    /**
     * 生产节点 53 种数据来源枚举，统一承载每种来源允许的日期来源及条件归属元数据。
     */
    public enum SourceType implements BaseEnum {
        /** 1 生产制单。 */
        MPS(1, "生产制单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 2 裁床单。 */
        CUT(2, "裁床单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 3 产量录入单。 */
        PRODUCE_RECORD(3, "产量录入单", DateGroup.STANDARD, false, false, ExternalProcessMode.SINGLE_HANDOVER_2_4, true, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 4 车间交接单。 */
        WORKSHOP_HANDOVER(4, "车间交接单", DateGroup.STANDARD, false, false, ExternalProcessMode.SINGLE_HANDOVER_2_4, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 5 成品入库。 */
        FINISHED_IN(5, "成品入库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 6 产量上报单。 */
        OUTPUT_REPORT(6, "产量上报单", DateGroup.STANDARD, false, false, ExternalProcessMode.SINGLE_FABRIC_6, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 7 上线单。 */
        ONLINE(7, "上线单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 8 下线单-车缝。 */
        OFFLINE_SEW(8, "下线单-车缝", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 9 下线单-尾部。 */
        OFFLINE_TAIL(9, "下线单-尾部", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 10 外协入库。 */
        OUTSOURCE_IN(10, "外协入库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 11 面料采购。 */
        FABRIC_PURCHASE(11, "面料采购", DateGroup.STANDARD, true, true, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 12 辅料采购。 */
        ACCESSORY_PURCHASE(12, "辅料采购", DateGroup.STANDARD, true, true, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 13 面料入库。 */
        FABRIC_IN(13, "面料入库", DateGroup.STANDARD, true, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.FABRIC, ReportNodeMode.NONE),
        /** 14 辅料入库。 */
        ACCESSORY_IN(14, "辅料入库", DateGroup.STANDARD, true, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.ACCESSORY, ReportNodeMode.NONE),
        /** 1401 车缝辅料入库。 */
        SEW_ACCESSORY_IN(1401, "车缝辅料入库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 1402 包装辅料入库。 */
        PACK_ACCESSORY_IN(1402, "包装辅料入库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 15 面料出库。 */
        FABRIC_OUT(15, "面料出库", DateGroup.CONFIRM, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 16 辅料出库。 */
        ACCESSORY_OUT(16, "辅料出库", DateGroup.CONFIRM, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 17 成品出库。 */
        FINISHED_OUT(17, "成品出库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 18 物料加工单（按入库）。 */
        MATERIAL_PROCESS_IN(18, "物料加工单（按入库）", DateGroup.STANDARD, false, false, ExternalProcessMode.SINGLE_FABRIC_6, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 19 订单进度上报。 */
        ORDER_PROGRESS_REPORT(19, "订单进度上报", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.ORDER_REPORT),
        /** 20 样板上报。 */
        SAMPLE_REPORT(20, "样板上报", DateGroup.REPORT_RANGE, false, false, ExternalProcessMode.SINGLE_ANY, false, MaterialCategoryMode.NONE, ReportNodeMode.SAMPLE_REPORT),
        /** 21 外协加工。 */
        OUTSOURCE_PROCESS(21, "外协加工", DateGroup.STANDARD, false, false, ExternalProcessMode.SINGLE_ANY, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 22 样板收客资料。 */
        SAMPLE_RECEIVE_CUSTOMER(22, "样板收客资料", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 23 生产订单。 */
        PRODUCTION_ORDER(23, "生产订单", DateGroup.PRODUCTION_ORDER, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 24 款号档案。 */
        PRODUCT_ITEM(24, "款号档案", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 25 样品订单。 */
        SAMPLE_ORDER(25, "样品订单", DateGroup.ORDER_COMMON, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 26 成品装箱。 */
        FINISHED_PACKING(26, "成品装箱", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 27 加工领面料。 */
        PROCESS_FABRIC_PICK(27, "加工领面料", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 28 加工领辅料。 */
        PROCESS_ACCESSORY_PICK(28, "加工领辅料", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 29 加工面料入库单。 */
        PROCESS_FABRIC_IN(29, "加工面料入库单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 30 加工辅料入库单。 */
        PROCESS_ACCESSORY_IN(30, "加工辅料入库单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 31 报价单。 */
        QUOTE(31, "报价单", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 32 成品质检。 */
        FINISHED_QC(32, "成品质检", DateGroup.NONE, false, false, ExternalProcessMode.NONE, true, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 33 样衣入库。 */
        SAMPLE_IN(33, "样衣入库", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 34 样衣出库。 */
        SAMPLE_OUT(34, "样衣出库", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 35 样衣评审。 */
        SAMPLE_REVIEW(35, "样衣评审", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 36 面料BOM。 */
        FABRIC_BOM(36, "面料BOM", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.FABRIC, ReportNodeMode.NONE),
        /** 37 辅料BOM。 */
        ACCESSORY_BOM(37, "辅料BOM", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.ACCESSORY, ReportNodeMode.NONE),
        /** 38 面料送货单。 */
        FABRIC_DELIVERY(38, "面料送货单", DateGroup.RECEIVING, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 39 辅料送货单。 */
        ACCESSORY_DELIVERY(39, "辅料送货单", DateGroup.RECEIVING, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 40 工艺路线。 */
        PROCESS_ROUTE(40, "工艺路线", DateGroup.NONE, false, false, ExternalProcessMode.MULTI_ANY, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 41 应收对账单。 */
        RECEIVABLE_STATEMENT(41, "应收对账单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 42 应收收款单。 */
        RECEIVABLE_RECEIPT(42, "应收收款单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 43 预收款单。 */
        ADVANCE_RECEIPT(43, "预收款单", DateGroup.ORDER_COMMON, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 44 预约入库。 */
        APPOINTMENT_IN(44, "预约入库", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 45 车间计划。 */
        WORKSHOP_PLAN(45, "车间计划", DateGroup.STANDARD, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 46 样品销售订单。 */
        SAMPLE_SALES_ORDER(46, "样品销售订单", DateGroup.SAMPLE_SALES, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 47 物料加工单。 */
        MATERIAL_PROCESS(47, "物料加工单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 48 外协领面料通知单。 */
        OUTSOURCE_FABRIC_PICK_NOTICE(48, "外协领面料通知单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 49 外协领辅料通知单。 */
        OUTSOURCE_ACCESSORY_PICK_NOTICE(49, "外协领辅料通知单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 50 外协领面料单。 */
        OUTSOURCE_FABRIC_PICK(50, "外协领面料单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE),
        /** 51 外协领辅料单。 */
        OUTSOURCE_ACCESSORY_PICK(51, "外协领辅料单", DateGroup.NONE, false, false, ExternalProcessMode.NONE, false, MaterialCategoryMode.NONE, ReportNodeMode.NONE);

        /** 持久化编码。 */
        private final Integer value;

        /** 中文名称。 */
        private final String desc;

        /** 允许的日期来源分组。 */
        private final DateGroup dateGroup;

        /** 是否适用主料范围（11/12/13/14）。 */
        private final boolean mainMaterialSupported;

        /** 是否适用待办结案取需求数量（11/12）。 */
        private final boolean closeNeedQtySupported;

        /** 加工工序（外发工序）引用模式。 */
        private final ExternalProcessMode externalProcessMode;

        /** 是否适用生产工序及匹配方式（3/32）。 */
        private final boolean processSupported;

        /** 物料分类引用模式（13/36 面料、14/37 辅料）。 */
        private final MaterialCategoryMode materialCategoryMode;

        /** 上报节点字典模式（19 订单上报、20 样板上报）。 */
        private final ReportNodeMode reportNodeMode;

        SourceType(Integer value,
                   String desc,
                   DateGroup dateGroup,
                   boolean mainMaterialSupported,
                   boolean closeNeedQtySupported,
                   ExternalProcessMode externalProcessMode,
                   boolean processSupported,
                   MaterialCategoryMode materialCategoryMode,
                   ReportNodeMode reportNodeMode) {
            this.value = value;
            this.desc = desc;
            this.dateGroup = dateGroup;
            this.mainMaterialSupported = mainMaterialSupported;
            this.closeNeedQtySupported = closeNeedQtySupported;
            this.externalProcessMode = externalProcessMode;
            this.processSupported = processSupported;
            this.materialCategoryMode = materialCategoryMode;
            this.reportNodeMode = reportNodeMode;
        }

        @Override
        public Integer getValue() {
            return value;
        }

        @Override
        public String getDesc() {
            return desc;
        }

        /** 返回当前来源允许的日期来源编码集合。 */
        public Set<Integer> allowedDateSources() {
            return dateGroup.allowedCodes;
        }

        /** 是否允许选择日期来源。 */
        public boolean supportsDateSource() {
            return !dateGroup.allowedCodes.isEmpty();
        }

        /** 是否允许设置明细日期（dateType = 6，仅限生产订单 23）。 */
        public boolean supportsDetailDateType() {
            return this == PRODUCTION_ORDER;
        }

        /** 是否适用主料范围开关。 */
        public boolean supportsMainMaterial() {
            return mainMaterialSupported;
        }

        /** 是否适用结案取需求数量开关。 */
        public boolean supportsCloseNeedQty() {
            return closeNeedQtySupported;
        }

        /** 是否适用工序组类型、工序组与上线工序（仅来源 3）。 */
        public boolean supportsProduceRecordExtra() {
            return this == PRODUCE_RECORD;
        }

        /** 是否适用车间交接专属字段（交接点、发出/接收部门、交接数量口径，仅来源 4）。 */
        public boolean supportsHandoverExtra() {
            return this == WORKSHOP_HANDOVER;
        }

        /** 返回外发工序引用模式。 */
        public ExternalProcessMode externalProcessMode() {
            return externalProcessMode;
        }

        /** 是否适用单选外发工序。 */
        public boolean supportsSingleExternalProcess() {
            return externalProcessMode == ExternalProcessMode.SINGLE_HANDOVER_2_4
                    || externalProcessMode == ExternalProcessMode.SINGLE_FABRIC_6
                    || externalProcessMode == ExternalProcessMode.SINGLE_ANY;
        }

        /** 是否适用多选外发工序（仅工艺路线 40）。 */
        public boolean supportsMultiExternalProcess() {
            return externalProcessMode == ExternalProcessMode.MULTI_ANY;
        }

        /** 是否适用生产工序及匹配方式（3、32）。 */
        public boolean supportsProcess() {
            return processSupported;
        }

        /** 返回物料分类引用模式。 */
        public MaterialCategoryMode materialCategoryMode() {
            return materialCategoryMode;
        }

        /** 返回上报节点字典模式。 */
        public ReportNodeMode reportNodeMode() {
            return reportNodeMode;
        }

        /** 是否适用数量来源（仅工艺路线 40）。 */
        public boolean supportsQtySource() {
            return this == PROCESS_ROUTE;
        }

        /** 是否适用实际达成率类型（仅成品入库 5、成品出库 17）。 */
        public boolean supportsActualRateType() {
            return this == FINISHED_IN || this == FINISHED_OUT;
        }

        /** 按编码解析枚举，未命中返回 null。 */
        public static SourceType fromValue(Integer value) {
            if (value == null) {
                return null;
            }
            for (SourceType item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        /** 按编码返回中文描述，未命中返回空串。 */
        public static String describe(Integer value) {
            SourceType found = fromValue(value);
            return found == null ? "" : found.desc;
        }

        /** 日期来源允许分组定义。 */
        private enum DateGroup {
            /** 不适用日期来源。 */
            NONE(Set.of()),
            /** 常规日期：开单日期(1)、审核日期(6)。 */
            STANDARD(Set.of(1, 6)),
            /** 生产订单：开单(1)、交货(2)、工厂交货(3)、加工分配(4)、出厂(5)、审核(6)、财审(11)、结案(12)。 */
            PRODUCTION_ORDER(Set.of(1, 2, 3, 4, 5, 6, 11, 12)),
            /** 样品订单/预收款单：开单(1)、交货(2)、工厂交货(3)、加工分配(4)、出厂(5)、审核(6)。 */
            ORDER_COMMON(Set.of(1, 2, 3, 4, 5, 6)),
            /** 样品销售订单：开单(1)、审核(6)、财审(11)。 */
            SAMPLE_SALES(Set.of(1, 6, 11)),
            /** 样板上报：上报开始(7)、上报结束(8)。 */
            REPORT_RANGE(Set.of(7, 8)),
            /** 面辅料出库：开单(1)、审核(6)、确认日期(9)。 */
            CONFIRM(Set.of(1, 6, 9)),
            /** 面辅料送货单：开单(1)、审核(6)、收料日期(10)。 */
            RECEIVING(Set.of(1, 6, 10));

            /** 该分组允许的日期来源编码集合。 */
            private final Set<Integer> allowedCodes;

            DateGroup(Set<Integer> allowedCodes) {
                this.allowedCodes = allowedCodes;
            }
        }
    }

    /** 日期类型枚举（1 最早、2 最晚默认、6 明细日期仅限来源 23）。 */
    public enum DateType implements BaseEnum {
        /** 最早日期。 */
        EARLIEST(1, "最早"),
        /** 最晚日期（默认）。 */
        LATEST(2, "最晚"),
        /** 明细日期（仅生产订单 23 可用）。 */
        DETAIL(6, "明细日期");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        DateType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (DateType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 日期来源枚举（1～12）。 */
    public enum DateSource implements BaseEnum {
        /** 1 开单日期。 */
        BILL_DATE(1, "开单日期"),
        /** 2 交货日期。 */
        DELIVERY_DATE(2, "交货日期"),
        /** 3 指定加工厂交货日期。 */
        FACTORY_DELIVERY_DATE(3, "指定加工厂交货日期"),
        /** 4 指定加工厂日期。 */
        FACTORY_ASSIGN_DATE(4, "指定加工厂日期"),
        /** 5 出厂日期。 */
        EX_FACTORY_DATE(5, "出厂日期"),
        /** 6 审核日期。 */
        AUDIT_DATE(6, "审核日期"),
        /** 7 上报开始。 */
        REPORT_BEGIN(7, "上报开始"),
        /** 8 上报结束。 */
        REPORT_END(8, "上报结束"),
        /** 9 确认日期。 */
        CONFIRM_DATE(9, "确认日期"),
        /** 10 收料日期。 */
        RECEIVE_DATE(10, "收料日期"),
        /** 11 财审日期。 */
        FINANCE_AUDIT_DATE(11, "财审日期"),
        /** 12 结案日期（仅来源 23）。 */
        CLOSE_DATE(12, "结案日期");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        DateSource(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (DateSource item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 期限类型枚举（1 前期物料、2 中期物料、3 后期物料）。 */
    public enum TermType implements BaseEnum {
        /** 前期物料。 */
        EARLY(1, "前期物料"),
        /** 中期物料。 */
        MIDDLE(2, "中期物料"),
        /** 后期物料。 */
        LATE(3, "后期物料");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        TermType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (TermType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 物料来源枚举（1 采购、3 客供）。 */
    public enum MaterialSource implements BaseEnum {
        /** 采购（自购）。 */
        PURCHASE(1, "采购"),
        /** 客供。 */
        CUSTOMER(3, "客供");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        MaterialSource(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (MaterialSource item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 主料范围枚举（0 全部、1 主料）。 */
    public enum MainMaterialFlag implements BaseEnum {
        /** 全部物料。 */
        ALL(0, "全部"),
        /** 仅主料。 */
        MAIN_ONLY(1, "主料");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        MainMaterialFlag(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (MainMaterialFlag item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 工序组类型枚举（仅来源 3：1 裁床、2 车缝、3 尾部）。 */
    public enum ProcessGroupType implements BaseEnum {
        /** 裁床。 */
        CUT(1, "裁床"),
        /** 车缝。 */
        SEW(2, "车缝"),
        /** 尾部。 */
        TAIL(3, "尾部");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        ProcessGroupType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (ProcessGroupType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 车间交接点枚举（仅来源 4：1～7，不与加工厂交接点按数字互转）。 */
    public enum SendType implements BaseEnum {
        /** 1 裁床。 */
        CUT(1, "裁床"),
        /** 2 裁片加工-收。 */
        CUT_PROCESS_RECEIVE(2, "裁片加工-收"),
        /** 3 车缝。 */
        SEW(3, "车缝"),
        /** 4 外发加工-收。 */
        OUTSOURCE_RECEIVE(4, "外发加工-收"),
        /** 5 尾部。 */
        TAIL(5, "尾部"),
        /** 6 裁片加工-发。 */
        CUT_PROCESS_SEND(6, "裁片加工-发"),
        /** 7 外发加工-发。 */
        OUTSOURCE_SEND(7, "外发加工-发");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        SendType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (SendType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 生产工序匹配方式枚举（仅来源 3/32：0 编号、1 名称）。 */
    public enum ProcessMatchType implements BaseEnum {
        /** 按工序编号匹配（默认）。 */
        BY_CODE(0, "按编号"),
        /** 按工序名称匹配。 */
        BY_NAME(1, "按名称");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        ProcessMatchType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (ProcessMatchType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 实际完成率类型枚举（0 订单数、1 裁剪数、2 成品入库数、3 成品出库数）。 */
    public enum FinishPercentType implements BaseEnum {
        /** 订单数（默认）。 */
        ORDER_QTY(0, "订单数"),
        /** 裁剪数。 */
        CUT_QTY(1, "裁剪数"),
        /** 成品入库数。 */
        FINISHED_IN_QTY(2, "成品入库数"),
        /** 成品出库数。 */
        FINISHED_OUT_QTY(3, "成品出库数");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        FinishPercentType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (FinishPercentType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 工艺路线数量来源枚举（仅来源 40：0～7）。 */
    public enum QtySource implements BaseEnum {
        /** 0 工艺正品数。 */
        GOOD_QTY(0, "工艺正品数"),
        /** 1 转出最早。 */
        OUT_EARLIEST(1, "转出最早"),
        /** 2 转出最晚。 */
        OUT_LATEST(2, "转出最晚"),
        /** 3 转入最早。 */
        IN_EARLIEST(3, "转入最早"),
        /** 4 转入最晚。 */
        IN_LATEST(4, "转入最晚"),
        /** 5 转出累计。 */
        OUT_TOTAL(5, "转出累计"),
        /** 6 转入累计。 */
        IN_TOTAL(6, "转入累计"),
        /** 7 最小序号转出累计。 */
        MIN_SEQ_OUT_TOTAL(7, "最小序号转出累计");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        QtySource(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (QtySource item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 实际达成率类型枚举（仅来源 5/17：1 订单数、2 裁剪数）。 */
    public enum ActualRateType implements BaseEnum {
        /** 订单数。 */
        ORDER_QTY(1, "订单数"),
        /** 裁剪数。 */
        CUT_QTY(2, "裁剪数");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        ActualRateType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (ActualRateType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 交接数量口径枚举（仅来源 4：0 片数、1 件数）。 */
    public enum HandoverQtyType implements BaseEnum {
        /** 片数。 */
        SLICE(0, "片数"),
        /** 件数。 */
        PIECE(1, "件数");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        HandoverQtyType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (HandoverQtyType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 库存释放方式枚举（0 面辅料、1 面料、2 辅料）。 */
    public enum ReleaseStockType implements BaseEnum {
        /** 面辅料。 */
        BOTH(0, "面辅料"),
        /** 面料。 */
        FABRIC(1, "面料"),
        /** 辅料。 */
        ACCESSORY(2, "辅料");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        ReleaseStockType(Integer value, String desc) {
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

        /** 按编码返回中文描述。 */
        public static String describe(Integer value) {
            if (value == null) {
                return "";
            }
            for (ReleaseStockType item : values()) {
                if (item.value.equals(value)) {
                    return item.desc;
                }
            }
            return "";
        }
    }

    /** 节点多选条件关联表 {@code aps_node_ref} 用途枚举（1～6）。 */
    public enum RefType implements BaseEnum {
        /** 1 发出部门（加工厂，仅来源 4）。 */
        SEND_FACTORY(1, "发出部门"),
        /** 2 接收部门（加工厂，仅来源 4）。 */
        RECEIVE_FACTORY(2, "接收部门"),
        /** 3 归属部门（加工厂，通用）。 */
        BELONG_FACTORY(3, "归属部门"),
        /** 4 面料分类（物料分类，仅来源 13/36）。 */
        FABRIC_CATEGORY(4, "面料分类"),
        /** 5 辅料分类（物料分类，仅来源 14/37）。 */
        ACCESSORY_CATEGORY(5, "辅料分类"),
        /** 6 工艺路线加工工序（外发工序，仅来源 40）。 */
        ROUTE_EXTERNAL_PROCESS(6, "工艺路线加工工序");

        /** 持久化编码。 */
        private final Integer value;

        /** 中文描述。 */
        private final String desc;

        RefType(Integer value, String desc) {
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
}
