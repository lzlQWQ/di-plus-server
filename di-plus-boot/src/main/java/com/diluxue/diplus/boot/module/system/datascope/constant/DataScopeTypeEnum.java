package com.diluxue.diplus.boot.module.system.datascope.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 数据范围 类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum DataScopeTypeEnum implements BaseEnum {
    /** 用户管理数据。 */
    USER(1, 1, "用户管理", "用户管理数据"),
    /** 款号分类按创建人和建档部门独立授权。 */
    PRODUCT_CATEGORY(101, 101, "款号分类", "款号分类按创建人和建档部门控制"),
    /** 款式风格按创建人和建档部门独立授权。 */
    PRODUCT_STYLE(102, 102, "款式风格", "款式风格按创建人和建档部门控制"),
    /** 品牌档案按创建人和建档部门独立授权。 */
    PRODUCT_BRAND(103, 103, "品牌档案", "品牌档案按创建人和建档部门控制"),
    /** 颜色分类按创建人和建档部门独立授权。 */
    PRODUCT_COLOR_CATEGORY(104, 104, "颜色分类", "颜色分类按创建人和建档部门控制"),
    /** 颜色档案按创建人和建档部门独立授权。 */
    PRODUCT_COLOR(105, 105, "颜色档案", "颜色档案按创建人和建档部门控制"),
    /** 尺码组按创建人和建档部门独立授权。 */
    PRODUCT_SIZE_GROUP(106, 106, "尺码组", "尺码组按创建人和建档部门控制"),
    /** 尺码档案按创建人和建档部门独立授权。 */
    PRODUCT_SIZE(107, 107, "尺码档案", "尺码档案按创建人和建档部门控制"),
    /** 款号档案按创建人和建档部门独立授权。 */
    PRODUCT_ITEM(108, 108, "款号档案", "款号档案按创建人和建档部门控制"),
    /** 物料按建档部门和创建人授权，分类及规则由全公司共享。 */
    FABRIC_PURCHASE(401, 401, "面料采购单", "按创建人和建档部门控制"),
    ACCESSORY_PURCHASE(402, 402, "辅料采购单", "按创建人和建档部门控制"),
    PRODUCTION_ORDER(403, 403, "生产订单", "按创建人和建档部门控制"),
    /** 面料和辅料申购各自授权，子表继承单头。 */
    FABRIC_REQUISITION(404, 404, "面料申购单", "按创建人和建档部门控制"),
    ACCESSORY_REQUISITION(405, 405, "辅料申购单", "按创建人和建档部门控制"),
    SUPPLY_RECEIPT(505, 505, "采购收货", "按建档部门和创建人控制"),
    SUPPLY_QUALITY(506, 506, "来料质检", "按建档部门和创建人控制"),
    SUPPLY_INBOUND(507, 507, "采购入库", "按建档部门和创建人控制"),
    SUPPLY_REJECT(508, 508, "不良退货", "按建档部门和创建人控制"),
    SUPPLY_RETURN(509, 509, "采购退货", "按建档部门和创建人控制"),
    SUPPLY_HOLD(510, 510, "库存抵扣", "按建档部门和创建人控制"),
    SUPPLY_TRANSIT(511, 511, "在途抵扣", "按建档部门和创建人控制"),
    SUPPLY_ISSUE(512, 512, "生产领料", "按建档部门和创建人控制"),
    SUPPLY_EXTRA(513, 513, "生产补料", "按建档部门和创建人控制"),
    SUPPLY_REFUND(514, 514, "生产退料", "按建档部门和创建人控制"),
    SUPPLY_RATE(517, 517, "工价审批", "按建档部门和创建人控制"),
    SUPPLY_SCHEDULE(518, 518, "生产排产", "按建档部门和创建人控制"),
    SUPPLY_PROGRESS(519, 519, "生产报工", "按建档部门和创建人控制"),
    SUPPLY_OUTSOURCE(520, 520, "外发加工", "按建档部门和创建人控制"),
    SUPPLY_ACCEPT(521, 521, "外发验收", "按建档部门和创建人控制"),
    SUPPLY_SETTLEMENT(522, 522, "应付结算", "按建档部门和创建人控制"),
    SUPPLY_PAYMENT(523, 523, "付款登记", "按建档部门和创建人控制"),
    /** 成品外购单明细继承单头范围。 */
    COOP_BUY(701, 701, "成品外购单", "按建档部门和创建人控制"),
    /** 外购入库单明细继承单头范围。 */
    COOP_BUYIN(702, 702, "外购入库单", "按建档部门和创建人控制"),
    /** 外购退货单明细继承单头范围。 */
    COOP_BUYRETURN(703, 703, "外购退货单", "按建档部门和创建人控制"),
    /** 外协加工单明细继承单头范围。 */
    COOP_PROCESS(704, 704, "外协加工单", "按建档部门和创建人控制"),
    /** 外协领面料单明细继承单头范围。 */
    COOP_FABRICPICK(705, 705, "外协领面料单", "按建档部门和创建人控制"),
    /** 外协领辅料单明细继承单头范围。 */
    COOP_ACCESSORYPICK(706, 706, "外协领辅料单", "按建档部门和创建人控制"),
    /** 外协入库单明细继承单头范围。 */
    COOP_PROCESSIN(707, 707, "外协入库单", "按建档部门和创建人控制"),
    /** 外协退货单明细继承单头范围。 */
    COOP_PROCESSRETURN(708, 708, "外协退货单", "按建档部门和创建人控制"),
    /** 外协结算单明细继承单头范围。 */
    COOP_SETTLE(709, 709, "外协结算单", "按建档部门和创建人控制"),
    /** 物料加工单明细继承单头范围。 */
    COOP_MATERIAL(710, 710, "物料加工单", "按建档部门和创建人控制"),
    /** 加工领面料单明细继承单头范围。 */
    COOP_FABRICISSUE(711, 711, "加工领面料单", "按建档部门和创建人控制"),
    /** 加工领辅料单明细继承单头范围。 */
    COOP_ACCESSORYISSUE(712, 712, "加工领辅料单", "按建档部门和创建人控制"),
    /** 加工面料入库单明细继承单头范围。 */
    COOP_FABRICIN(713, 713, "加工面料入库单", "按建档部门和创建人控制"),
    /** 加工辅料入库单明细继承单头范围。 */
    COOP_ACCESSORYIN(714, 714, "加工辅料入库单", "按建档部门和创建人控制"),
    /** 退料单范围独立于原领料单。 */
    COOP_REFUND(715, 715, "外协退料单", "按建档部门和创建人控制"),
    /** 核销单范围独立于原领料单。 */
    COOP_CONSUME(716, 716, "外协用料核销单", "按建档部门和创建人控制"),
    /** 库存调拨单。 */
    STOCK_TRANSFER(721, 721, "库存调拨单", "按建档部门和创建人控制"),
    /** 库存盘点单。 */
    STOCK_COUNT(722, 722, "库存盘点单", "按建档部门和创建人控制"),
    /** 库存调整单。 */
    STOCK_ADJUST(723, 723, "库存调整单", "按建档部门和创建人控制"),
    /** 其他入库单。 */
    STOCK_OTHERIN(724, 724, "其他入库单", "按建档部门和创建人控制"),
    /** 其他出库单。 */
    STOCK_OTHEROUT(725, 725, "其他出库单", "按建档部门和创建人控制"),
    /** 成品销售出库单。 */
    STOCK_SALE(726, 726, "成品销售出库单", "按建档部门和创建人控制"),
    /** 面料卷匹登记。 */
    STOCK_ROLL(727, 727, "面料卷匹登记", "按建档部门和创建人控制"),
    /** 安全库存设置。 */
    STOCK_SAFETY(728, 728, "安全库存设置", "按建档部门和创建人控制"),
    /** 自制入库单范围独立于来源报工。 */
    STOCK_SELFIN(729, 729, "成品入库单", "按建档部门和创建人控制"),
    /** 成品次品退厂单。 */
    STOCK_FACTORYREJECT(730, 730, "成品次品退厂单", "按建档部门和创建人控制"),
    /** 配货单。 */
    STOCK_ALLOCATE(731, 731, "配货单", "按建档部门和创建人控制"),
    /** 客户退货单。 */
    STOCK_SALERETURN(732, 732, "客户退货单", "按建档部门和创建人控制"),
    /** 应付款期初。 */
    FINANCE_PAYABLEOPENING(741, 741, "应付款期初", "按建档部门和创建人控制"),
    /** 应付调账单。 */
    FINANCE_PAYABLEADJUST(742, 742, "应付调账单", "按建档部门和创建人控制"),
    /** 应付异常费用单。 */
    FINANCE_PAYABLEEXPENSE(743, 743, "应付异常费用单", "按建档部门和创建人控制"),
    /** 应收款期初。 */
    FINANCE_RECEIVABLEOPENING(744, 744, "应收款期初", "按建档部门和创建人控制"),
    /** 预收款单。 */
    FINANCE_ADVANCE(745, 745, "预收款单", "按建档部门和创建人控制"),
    /** 应收调账单。 */
    FINANCE_RECEIVABLEADJUST(746, 746, "应收调账单", "按建档部门和创建人控制"),
    /** 面料检验单。 */
    SUPPLY_FABRIC_QUALITY(751, 751, "面料检验单", "按建档部门和创建人控制"),
    /** 辅料检验单。 */
    SUPPLY_ACCESSORY_QUALITY(752, 752, "辅料检验单", "按建档部门和创建人控制"),
    /** 销售订单。 */
    SALES_ORDER(760, 760, "销售订单", "按建档部门和创建人控制"),
    /** 面料送货单。 */
    SUPPLY_FABRIC_DELIVERY(761, 761, "面料送货单", "按建档部门和创建人控制"),
    /** 辅料送货单。 */
    SUPPLY_ACCESSORY_DELIVERY(762, 762, "辅料送货单", "按建档部门和创建人控制"),
    /** 应收对账单。 */
    FINANCE_RECEIVABLESTATEMENT(764, 764, "应收对账单", "按建档部门和创建人控制"),
    /** 应付对账单。 */
    FINANCE_PAYABLESTATEMENT(765, 765, "应付对账单", "按建档部门和创建人控制"),
    /** 收款单。 */
    FINANCE_RECEIPT(766, 766, "收款单", "按建档部门和创建人控制"),
    /** 付款单。 */
    FINANCE_PAYOUT(767, 767, "付款单", "按建档部门和创建人控制"),
    /** 预付款独立于预收、付款，明细及核销按所属预付款单授权。 */
    FINANCE_PREPAYMENT(768, 768, "预付款单", "按建档部门和创建人控制"),
    /** 分批下达的制单按制单部门授权，生产订单另验来源。 */
    MPS_ORDER(769, 769, "生产制单", "按建档部门和创建人控制"),
    /** 制单样衣账独立控制，另查制单、款号和成品仓库范围。 */
    MPS_SAMPLE(774, 774, "制单样衣账", "按建档部门和创建人控制"),
    /** 面料领料通知不继承辅料、仓库或领料单的范围。 */
    NOTICE_FABRIC(770, 770, "面料领料通知单", "按建档部门和创建人控制"),
    /** 辅料领料通知与面料通知共表但独立授权。 */
    NOTICE_ACCESSORY(771, 771, "辅料领料通知单", "按建档部门和创建人控制"),
    /** 本人负责的任务由业务层另核验责任人和操作资格。 */
    ORDER_TASK(772, 772, "订单任务", "按建档部门和创建人控制"),
    /** 成品检验按检验单归属授权，来源制单另验。 */
    FINISHED_INSPECTION(773, 773, "成品检验单", "按建档部门和创建人控制"),
    PRODUCT_PATTERN(1037, 1037, "版单与版型", "按建档部门和创建人控制"),
    PERSONNEL_EMPLOYEE(1042, 1042, "业务员工", "按建档部门和创建人控制"),
    PERSONNEL_GRADE(1104, 1104, "职务等级", "按建档部门和创建人控制，关联历史同时核验员工范围"),
    ATTENDANCE_RECORD(1043, 1043, "考勤与人事", "按建档部门和创建人控制"),
    PERFORMANCE_ACCOUNT(1044, 1044, "绩效与额外奖励", "按建档部门和创建人控制"),
    WORK_HOURS(1102, 1102, "计时工单", "按建档部门和创建人控制，同时核验业务员工和生产来源"),
    WORKPAY_SHEET(1045, 1045, "工票计件与工资月结", "按建档部门和创建人控制"),
    QUALITY_PHYSICAL(1046, 1046, "理化待转与物测单", "按建档部门和创建人控制"),
    QUALITY_WORKSHOP(1047, 1047, "车间质检任务", "按建档部门和创建人控制"),
    CUTTING_PLAN(1054, 1054, "裁剪计划与工票", "按建档部门和创建人控制"),
    WORKSTATION_PLAN(1093, 1093, "工位方案", "按建档部门和创建人控制，另校验制单、班组与人员或设备组范围"),
    WORKSTATION_EQUIPMENT(1096, 1096, "设备组与机台", "按建档部门和创建人控制，机台同时核验设备组范围"),
    DISPATCH_JOB(1055, 1055, "工序派工", "按建档部门和创建人控制"),
    STOCK_FRAME(1056, 1056, "辅料唯一码与装框", "按建档部门和创建人控制"),
    STOCK_TOOLIN(1059, 1059, "工具入库单", "按建档部门和创建人控制"),
    PIECE_STOCK(1063, 1063, "裁片与半成品专账", "按建档部门和创建人控制"),
    STOCK_PACKING(1064, 1064, "成品装箱与稽查", "按建档部门和创建人控制"),
    STOCK_TRANSPORT(1065, 1065, "预约与装运", "按建档部门和创建人控制"),
    /** 来料加工工序档案单独按建档归属授权。 */
    PROCESS_INCOMING(1100, 1100, "来料加工工序", "按建档部门和创建人控制"),
    STOCK_INCOMING(1066, 1066, "客供来料加工", "按建档部门和创建人控制"),
    FINANCE_VOUCHER(1069, 1069, "记账凭证", "按建档部门和创建人控制"),
    FINANCE_RECEIVABLEEXPENSE(1071, 1071, "应收异常费用单", "按建档部门和创建人控制"),
    FINANCE_TRADE_FEE(1073, 1073, "进出口发票与费用申请", "按建档部门和创建人控制"),
    FINANCE_IMPORT_BILL(1092, 1092, "进口单", "按建档部门和创建人控制"),
    COST_SHARE(1074, 1074, "成本分摊", "按建档部门和创建人控制"),
    FINANCE_MONTH_COST(1075, 1075, "成本盘点与金额月结", "按建档部门和创建人控制"),
    ORDER_CUSTOM(1078, 1078, "定制单与生产通知", "按建档部门和创建人控制"),
    PRODUCT_APPLICATION(1079, 1079, "款号申请", "按建档部门和创建人控制"),
    MATERIAL_DEVELOPMENT(1086, 1086, "面料开发单", "按建档部门和创建人控制"),
    ANNUAL_PLAN(1098, 1098, "年度企划", "按建档部门和创建人控制"),
    ANNUAL_ALLOCATION(1099, 1099, "企划分配", "按建档部门和创建人控制，交集限定可用企划"),
    DESIGN_TASK(1087, 1087, "设计师任务", "按建档部门和创建人控制"),
    /** 主级与子级分别检查范围，读取子级还要复核关联的主级。 */
    MATERIAL_TECHNIQUE(1089, 1089, "面料工艺目录", "按建档部门和创建人控制"),
    /** 材质图册单独授权，不继承物料或开发单权限。 */
    MATERIAL_GALLERY(1090, 1090, "材质图册", "按建档部门和创建人控制"),
    /** 材质分类单独授权，不继承物料或开发单权限。 */
    MATERIAL_GALLERY_CATEGORY(1091, 1091, "材质分类", "按建档部门和创建人控制"),
    /** 工序档案独立按制单人或部门控制，并与真实原档范围取交集。 */
    MATERIAL_PROCESS(1094, 1094, "面料加工工序", "按建档部门和创建人控制"),
    BASIC_PALLET(1097, 1097, "托盘档案", "按建档部门和创建人控制"),
    PRODUCT_CRAFT_BANK(1137, 1137, "工艺库", "按建档部门和创建人控制"),
    PERSONNEL_TEAM(1142, 1142, "生产班组", "按建档部门和创建人控制"),
    STOCK_TOOLOUT(1159, 1159, "工具出库单", "按建档部门和创建人控制"),
    BID_PROJECT(1187, 1187, "招投标项目", "按建档部门和创建人控制"),
    BASIC_AGREEMENT(1239, 1239, "往来框架协议", "按建档部门和创建人控制"),
    PARTNER_ACCOUNT_CHANGE(1240, 1240, "收款账户变更", "按建档部门和创建人控制"),
    /** 供应商准入及变更按申请部门与创建人独立授权。 */
    SRM_PROFILE(1902, 1902, "供应商准入及变更", "按建档部门和创建人控制"),
    /** 供货组合变更按申请部门与创建人独立授权。 */
    SRM_RELATION_CHANGE(1905, 1905, "供货组合变更", "按建档部门和创建人控制"),
    /** 供应商评分申请按申请部门与创建人独立授权。 */
    SRM_SCORE(1906, 1906, "供应商评分申请", "按建档部门和创建人控制"),
    /** 内部询价按申请部门与创建人独立授权。 */
    SRM_BID(1908, 1908, "内部询价", "按建档部门和创建人控制"),
    /** 供方资料迁移按申请部门与创建人独立授权。 */
    SRM_MIGRATION(1909, 1909, "供方资料迁移", "按建档部门和创建人控制"),
    PERSONNEL_CAPACITY(1242, 1242, "班组日人力", "按建档部门和创建人控制"),
    STOCK_TOOLTRANSFER(1259, 1259, "工具调拨单", "按建档部门和创建人控制"),
    BASIC_CAPACITY(1339, 1339, "工厂产能计划", "按建档部门和创建人控制"),
    STOCK_TOOLCOUNT(1359, 1359, "工具盘点单", "按建档部门和创建人控制"),
    STOCK_CONSUMEIN(1459, 1459, "易耗品入库单", "按建档部门和创建人控制"),
    STOCK_CONSUMEOUT(1559, 1559, "易耗品出库单", "按建档部门和创建人控制"),
    STOCK_CONSUMETRANSFER(1659, 1659, "易耗品调拨单", "按建档部门和创建人控制"),
    STOCK_CONSUMECOUNT(1759, 1759, "易耗品盘点单", "按建档部门和创建人控制"),
    PRODUCT_LABEL(1101, 1101, "条码打印单", "按建档部门和创建人控制"),
    SAMPLE_QUOTE(601, 601, "报价单", "按建档部门和创建人控制"),
    SAMPLE_ORDER(602, 602, "样品订单", "按建档部门和创建人控制"),
    SAMPLE_SCHEDULE(603, 603, "样板排期", "按建档部门和创建人控制"),
    SAMPLE_REVIEW(604, 604, "样衣评审", "按建档部门和创建人控制"),
    SAMPLE_LOAN(605, 605, "样衣借还", "按建档部门和创建人控制"),
    SAMPLE_PROGRESS(606, 606, "样板生产进度", "按建档部门和创建人控制"),
    SAMPLE_CAPACITY(607, 607, "样衣产能登记", "按建档部门和创建人控制"),
    SAMPLE_WAGE(608, 608, "样衣工工资", "按建档部门和创建人控制"),
    MATERIAL_ITEM(201, 201, "面料档案", "面料按创建人和建档部门控制"),
    MATERIAL_ACCESSORY(202, 202, "辅料档案", "辅料按创建人和建档部门控制"),
    /** 按仓库主键查询，不沿树传播。 */
    WAREHOUSE_QUERY(301, 301, "仓库查询", "可查询指定仓库及其直属库位"),
    /** 仓库操作范围同时参与查询授权。 */
    WAREHOUSE_OPERATE(302, 302, "仓库操作", "可操作并查询指定仓库及其直属库位"),
    /** 生产节点按建档部门和创建人独立授权。 */
    APS_NODE(801, 801, "生产节点", "按建档部门和创建人控制"),
    /** 生产流程按建档部门和创建人独立授权，明细继承主档范围。 */
    APS_WORKFLOW(802, 802, "生产流程", "按建档部门和创建人控制"),
    /** 生产周期按建档部门和创建人独立授权，明细继承主档范围。 */
    APS_PERIOD(803, 803, "生产周期", "按建档部门和创建人控制");

    private static final Set<Integer> REGISTERED_TYPES = Arrays.stream(values())
            .map(DataScopeTypeEnum::getValue).collect(Collectors.toUnmodifiableSet());

    /**
     * 查询和锁后比对仅处理本版本可识别的授权，请求中出现未知类型仍须拒绝。
     * 执行流程：检查非空并匹配当前枚举编码。
     *
     * @param type 业务编码
     * @return 当前版本是否登记
     */
    public static boolean isRegistered(Integer type) {
        return type != null && REGISTERED_TYPES.contains(type);
    }

    /**
     * 判断是否独立按仓库授权。执行流程：比较查询和操作编码 -> 其他类型返回否。
     *
     * @param type 业务编码
     * @return 是否使用仓库范围
     */
    public static boolean isWarehouse(Integer type) {
        // 两种仓库权限均不使用本人和部门规则。
        return WAREHOUSE_QUERY.equalsValue(type) || WAREHOUSE_OPERATE.equalsValue(type);
    }

    private final Integer value;

    private final Integer sort;

    private final String name;

    private final String desc;

    DataScopeTypeEnum(Integer value, Integer sort, String name, String desc) {
        this.value = value;
        this.sort = sort;
        this.name = name;
        this.desc = desc;
    }

    @Override
    public Integer getValue() {
        return value;
    }

    public Integer getSort() {
        return sort;
    }

    @Override
    public String getDesc() {
        return desc;
    }

    public String getName() {
        return name;
    }

}
