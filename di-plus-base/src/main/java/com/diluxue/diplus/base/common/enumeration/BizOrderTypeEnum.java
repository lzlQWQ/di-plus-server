package com.diluxue.diplus.base.common.enumeration;

import lombok.Getter;

import java.util.HashSet;
import java.util.Set;

/**
 * 业务工单类型及其统一编号前缀。
 *
 * <p>每个前缀均为对应业务场景英文名称的两位大写字母缩写，且在全部业务工单类型中保持唯一。</p>
 *
 * @author lzl
 * @since 2026/09/04
 */
@Getter
public enum BizOrderTypeEnum {

    /** 通用编号，供支撑能力生成独立业务标识。 */
    FABRIC_PURCHASE("FC", "面料采购单"),
    ACCESSORY_PURCHASE("AC", "辅料采购单"),
    PRODUCTION_ORDER("MO", "生产订单"),
    /** 面料申购，仅首次新建时发号。 */
    FABRIC_REQUISITION("FR", "面料申购单"),
    /** 辅料申购使用独立编号。 */
    ACCESSORY_REQUISITION("AR", "辅料申购单"),
    SUPPLY_SUBJECT("VS", "凭证科目"),
    SUPPLY_RECEIPT("RC", "采购收货"),
    /** 供应商面料送货。 */
    SUPPLY_FABRICDELIVERY("FD", "面料送货单"),
    /** 供应商辅料送货。 */
    SUPPLY_ACCESSORYDELIVERY("AD", "辅料送货单"),
    SUPPLY_QUALITY("IQ", "来料质检"),
    SUPPLY_INBOUND("IN", "采购入库"),
    SUPPLY_REJECT("RJ", "不良退货"),
    SUPPLY_RETURN("RT", "采购退货"),
    SUPPLY_HOLD("HD", "库存抵扣"),
    SUPPLY_TRANSIT("TR", "在途抵扣"),
    SUPPLY_ISSUE("IS", "生产领料"),
    SUPPLY_EXTRA("EX", "生产补料"),
    SUPPLY_REFUND("RF", "生产退料"),
    SUPPLY_BOM("BV", "BOM 版本"),
    SUPPLY_SUBSTITUTE("SU", "替代料审批"),
    SUPPLY_RATE("PR", "工价审批"),
    SUPPLY_SCHEDULE("PA", "生产排产"),
    SUPPLY_PROGRESS("RP", "生产报工"),
    SUPPLY_OUTSOURCE("OS", "外发加工"),
    SUPPLY_ACCEPT("OA", "外发验收"),
    SUPPLY_SETTLEMENT("ST", "应付结算"),
    SUPPLY_PAYMENT("PY", "付款登记"),
    /** 成品外购单的独立单号前缀。 */
    COOP_BUY("WB", "成品外购单"),
    /** 外购入库单的独立单号前缀。 */
    COOP_BUYIN("WI", "外购入库单"),
    /** 外购退货单的独立单号前缀。 */
    COOP_BUYRETURN("WR", "外购退货单"),
    /** 外协加工单的独立单号前缀。 */
    COOP_PROCESS("XP", "外协加工单"),
    /** 外协领面料单的独立单号前缀。 */
    COOP_FABRICPICK("XF", "外协领面料单"),
    /** 外协领辅料单的独立单号前缀。 */
    COOP_ACCESSORYPICK("XA", "外协领辅料单"),
    /** 外协入库单的独立单号前缀。 */
    COOP_PROCESSIN("XI", "外协入库单"),
    /** 外协退货单的独立单号前缀。 */
    COOP_PROCESSRETURN("XR", "外协退货单"),
    /** 外协结算单的独立单号前缀。 */
    COOP_SETTLE("XS", "外协结算单"),
    /** 物料加工单的独立单号前缀。 */
    COOP_MATERIAL("MP", "物料加工单"),
    /** 加工领面料单的独立单号前缀。 */
    COOP_FABRICISSUE("MF", "加工领面料单"),
    /** 加工领辅料单的独立单号前缀。 */
    COOP_ACCESSORYISSUE("MA", "加工领辅料单"),
    /** 加工面料入库单的独立单号前缀。 */
    COOP_FABRICIN("FI", "加工面料入库单"),
    /** 加工辅料入库单的独立单号前缀。 */
    COOP_ACCESSORYIN("AI", "加工辅料入库单"),
    /** 已发物料由外协单位退回原仓。 */
    COOP_REFUND("XT", "外协退料单"),
    /** 记录外协单位的实际耗用及损耗。 */
    COOP_CONSUME("XH", "外协用料核销单"),
    /** 库存调拨单。 */
    STOCK_TRANSFER("KT", "库存调拨单"),
    /** 库存盘点单。 */
    STOCK_COUNT("KP", "库存盘点单"),
    /** 库存调整单。 */
    STOCK_ADJUST("KJ", "库存调整单"),
    /** 其他入库单。 */
    STOCK_OTHERIN("KI", "其他入库单"),
    /** 其他出库单。 */
    STOCK_OTHEROUT("KO", "其他出库单"),
    /** 成品销售出库单。 */
    STOCK_SALE("KS", "成品销售出库单"),
    /** 面料卷匹登记。 */
    STOCK_ROLL("KX", "面料卷匹登记"),
    /** 安全库存设置。 */
    STOCK_SAFETY("KA", "安全库存设置"),
    /** 自制成品按合格报工量入库。 */
    STOCK_SELFIN("KZ", "成品入库单"),
    /** 成品次品退厂单。 */
    STOCK_FACTORYREJECT("KF", "成品次品退厂单"),
    /** 配货单。 */
    STOCK_ALLOCATE("KD", "配货单"),
    /** 客户退货单。 */
    STOCK_SALERETURN("KR", "客户退货单"),
    /** 销售订单。 */
    SALES_ORDER("SO", "销售订单"),
    /** 应收对账单。 */
    FINANCE_RECEIVABLESTATEMENT("DZ", "应收对账单"),
    /** 应付对账单。 */
    FINANCE_PAYABLESTATEMENT("DF", "应付对账单"),
    /** 收款单。 */
    FINANCE_RECEIPT("SR", "收款单"),
    /** 付款单。 */
    FINANCE_PAYOUT("FK", "付款单"),
    /** 预付款与实际付款使用不同的内部台账单号。 */
    FINANCE_PREPAYMENT("YF", "预付款单"),
    /** 企划单和设计师分配批次采用独立编号。 */
    ANNUAL_PLAN("YA", "年度企划"),
    ANNUAL_ALLOCATION("AA", "企划分配"),
    /** 同一生产订单每次分批下达生成独立制单号。 */
    MPS_ORDER("ZD", "生产制单"),
    /** 制单样衣借出及归还共用一个编号序列。 */
    MPS_SAMPLE("ZY", "制单样衣账"),
    /** 面料通知单号保留到转领料后，独立于实际领料单号。 */
    NOTICE_FABRIC("NF", "面料领料通知单"),
    /** 辅料通知与面料通知按单据类别区分。 */
    NOTICE_ACCESSORY("NA", "辅料领料通知单"),
    /** 订单任务编号独立于来源生产订单。 */
    ATTENDANCE_RECORD("AT", "考勤与人事"),
    BID_PROJECT("BJ", "招投标项目"),
    STOCK_CARTON("BX", "成品箱贴"),
    PRODUCT_CRAFT_BANK("CB", "工艺库"),
    STOCK_CONSUMEIN("CI", "易耗品入库单"),
    FINANCE_DISPATCH_SETTLE("CJ", "成品出货结算单"),
    STOCK_CONSUMEOUT("CO", "易耗品出库单"),
    STOCK_CONSUMECOUNT("CP", "易耗品盘点单"),
    COST_SHARE("CS", "成本分摊"),
    CUTTING_PLAN("CT", "裁剪计划"),
    STOCK_CONSUMETRANSFER("CX", "易耗品调拨单"),
    DISPATCH_JOB("DP", "工序派工"),
    /** 工位方案。 */
    WORKSTATION_PLAN("WS", "工位方案"),
    /** 设备组与机台。 */
    WORKSTATION_EQUIPMENT("EQ", "设备组与机台"),
    DESIGN_TASK("DT", "设计师任务"),
    SUPPLY_DELIVERY_BARCODE("DX", "供应商送货条码"),
    PERSONNEL_EMPLOYEE("EM", "业务员工"),
    STOCK_FRAME("FM", "辅料唯一码与装框"),
    BASIC_CAPACITY("HN", "工厂产能计划"),
    BASIC_CONTRACT_PARTY("HT", "合同主体"),
    BASIC_CONTRACT_TITLE("HU", "合同抬头"),
    BASIC_AGREEMENT("HY", "往来框架协议"),
    STOCK_INCOMING("IC", "客供来料加工"),
    BASIC_PURPOSE("JP", "结算用途"),
    PRODUCT_APPLICATION("KQ", "款号申请"),
    MATERIAL_BARCODE("MB", "物料规格条码"),
    MATERIAL_DEVELOPMENT("MD", "面料开发单"),
    /** 开发及正式面料各自独立的加工工序档案。 */
    MATERIAL_PROCESS("MX", "面料加工工序"),
    /** 独立临时面料编号，正式建档另用面辅料编码。 */
    MATERIAL_TEMPORARY("LM", "临时面料"),
    PERFORMANCE_ACCOUNT("PB", "绩效核算单"),
    QUALITY_PHYSICAL("PH", "理化待转与物测单"),
    PIECE_STOCK("PJ", "裁片与半成品专账"),
    STOCK_PACKING("PK", "成品装箱计划"),
    BASIC_PALLET("PL", "托盘档案"),
    ORDER_CUSTOM("PN", "定制单与生产通知"),
    PRODUCT_PATTERN("PV", "版单与版型"),
    BASIC_PAY_METHOD("PX", "付款方式"),
    FINANCE_RECEIVABLEEXPENSE("RX", "应收异常费用单"),
    CUTTING_TICKET("TC", "裁剪工票"),
    FINANCE_TRADE_FEE("TF", "进出口发票与费用申请"),
    FINANCE_IMPORT_BILL("IB", "进口单"),
    STOCK_TOOLIN("TI", "工具入库单"),
    PERSONNEL_TEAM("TM", "生产班组"),
    STOCK_TOOLOUT("TO", "工具出库单"),
    STOCK_TOOLCOUNT("TP", "工具盘点单"),
    STOCK_TOOLTRANSFER("TT", "工具调拨单"),
    STOCK_TRANSPORT("TY", "预约与装运"),
    STOCK_PIECE("UC", "商品唯一码"),
    FINANCE_VOUCHER("VJ", "记账凭证"),
    FINANCE_BOOK("VK", "财务账套"),
    FINANCE_TEMPLATE("VL", "制证模板"),
    WORK_HOURS("TW", "计时工单"),
    WORKPAY_SHEET("WP", "工票计件与工资月结"),
    QUALITY_WORKSHOP("WQ", "车间质检任务"),
    PARTNER_ACCOUNT_CHANGE("ZB", "收款账户变更"),
    /** 供货分类编号。 */
    SRM_DIRECTORY("SX", "供货分类"),
    /** 供应商准入及变更编号。 */
    SRM_PROFILE("SV", "供应商准入及变更"),
    /** 供货组合变更编号。 */
    SRM_RELATION_CHANGE("SM", "供货组合变更"),
    /** 供应商评分申请编号。 */
    SRM_SCORE("SZ", "供应商评分申请"),
    /** 内部询价编号。 */
    SRM_BID("SB", "内部询价"),
    PRODUCT_LABEL("LB", "条码打印单"),
    PRODUCT_PRICE_RATIO("QX", "价格系数"),
    SALES_PACKAGING("PW", "客户包装方案"),
    STOCK_ACCESSORY_CODE("UF", "辅料唯一码"),
    ORDER_TASK("OT", "订单任务"),
    /** 成品初检与复检各自生成独立检验单号。 */
    FINISHED_INSPECTION("QC", "成品检验单"),
    /** 应付款期初。 */
    FINANCE_PAYABLEOPENING("FQ", "应付款期初"),
    /** 应付调账单。 */
    FINANCE_PAYABLEADJUST("FT", "应付调账单"),
    /** 应付异常费用单。 */
    FINANCE_PAYABLEEXPENSE("FE", "应付异常费用单"),
    /** 应收款期初。 */
    FINANCE_RECEIVABLEOPENING("SQ", "应收款期初"),
    /** 预收款单。 */
    FINANCE_ADVANCE("SA", "预收款单"),
    /** 应收调账单。 */
    FINANCE_RECEIVABLEADJUST("SJ", "应收调账单"),
    /** 面料检验单。 */
    SUPPLY_FABRICQUALITY("MQ", "面料检验单"),
    /** 辅料检验单。 */
    SUPPLY_ACCESSORYQUALITY("AQ", "辅料检验单"),
    SAMPLE_QUOTE("YQ", "报价单"),
    SAMPLE_ORDER("YO", "样品订单"),
    SAMPLE_SCHEDULE("YP", "样板排期"),
    SAMPLE_REVIEW("YV", "样衣评审"),
    SAMPLE_LOAN("YL", "样衣借还"),
    SAMPLE_PROGRESS("YJ", "样板生产进度"),
    SAMPLE_CAPACITY("YC", "样衣产能登记"),
    SAMPLE_WAGE("YG", "样衣工工资"),
    GENERAL("GN", "通用单据"),

    /** 货品规格条码，仅在首次生成对应组合时分配。 */
    PRODUCT_SKU("SK", "货品规格条码"),

    /** 款号。 */
    PRODUCT_ITEM("KH", "款号"),

    /** 品牌。 */
    BASIC_DELIVERY_ADDRESS("SD", "送货地址"),
    BASIC_DELIVERY_CATEGORY("SC", "送货公司分类"),
    BASIC_DELIVERY_COMPANY("SG", "送货公司"),
    BASIC_COMPANY("GS", "公司"),
    /** 仓库档案自动编码。 */
    BASIC_WAREHOUSE("CK", "仓库"),
    /** 库位档案自动编码。 */
    BASIC_LOCATION("KW", "库位"),
    PRODUCT_BRAND("PP", "品牌"),

    /** 款号分类。 */
    PRODUCT_CATEGORY("FL", "款号分类"),

    /** 颜色分类。 */
    PRODUCT_COLOR_CATEGORY("SF", "颜色分类"),

    /** 颜色。 */
    PRODUCT_COLOR("YS", "颜色"),

    /** 尺码组。 */
    PRODUCT_SIZE_GROUP("CZ", "尺码组"),

    /** 尺码。 */
    PRODUCT_SIZE("CM", "尺码"),

    /** 物料分类。 */
    MATERIAL_CATEGORY("WF", "物料分类"),
    /** 材质分类建档未填写编码时，使用独立的两位号段。 */
    MATERIAL_GALLERY_CATEGORY("MG", "材质分类"),

    /** 面辅料。 */
    MATERIAL_ITEM("WL", "面辅料"),

    /** 加工厂档案编码，仅在新建加工厂且编码留空时自动分配。 */
    PARTNER_FACTORY("PF", "加工厂"),

    /** 供应商档案编码，仅在新建供应商且编码留空时自动分配。 */
    PARTNER_SUPPLIER("PS", "供应商"),

    /** 供应商分类，新建及导入补建缺码时分配。 */
    PARTNER_SUPPLIER_CATEGORY("GL", "供应商分类"),

    /** 加工厂分类，与供应商分类分别编号。 */
    PARTNER_FACTORY_CATEGORY("JC", "加工厂分类"),

    /** 客户档案编码，仅在新建客户档案且编码留空时自动分配。 */
    CUSTOMER("CU", "客户档案"),

    /** 工序组档案编码，仅在新建工序组且编码留空时自动分配。 */
    PROCESS_GROUP("PG", "工序组"),

    /** 工序分类编码，仅在新建工序分类且编码留空时自动分配。 */
    PROCESS_CATEGORY("PC", "工序分类"),

    /** 工序档案编码，仅在新建或导入工序且编码留空时自动分配。 */
    PROCESS_OPERATION("PO", "工序"),

    /** 部位档案编码，仅在新建或导入部位且编码留空时自动分配。 */
    PROCESS_PART("PT", "工序部位"),

    /** 外发工序编码，仅在新建外发工序且编码留空时自动分配。 */
    PROCESS_OUTSOURCE("OW", "外发工序"),

    /** 套装部位档案编码，仅在新建套装部位且编码留空时自动分配。 */
    PRODUCT_SUIT_PART("SP", "套装部位"),

    /** 工艺说明分类编码，仅在新建工艺说明分类且编码留空时自动分配。 */
    PRODUCT_CRAFT_CATEGORY("CF", "工艺说明分类"),

    /** 工艺说明编码，仅在新建工艺说明且编码留空时自动分配。 */
    PRODUCT_CRAFT("CR", "工艺说明"),

    /** 尺寸部位分类编码，仅在新建尺寸部位分类且编码留空时自动分配。 */
    PRODUCT_SIZE_PART_CATEGORY("ZC", "尺寸部位分类"),

    /** 尺寸部位档案编码，仅在新建或导入尺寸部位且编码留空时自动分配。 */
    PRODUCT_SIZE_PART("ZP", "尺寸部位");

    /** 业务工单前缀的固定长度。 */
    private static final int PREFIX_LENGTH = 2;

    /** 当前业务工单类型对应的两位唯一前缀。 */
    private final String prefix;

    /** 系统支撑展示的业务名称。 */
    private final String label;

    static {
        // 已登记前缀集合用于在应用启动加载枚举时阻止长度错误或重复配置。
        // 原仓库、货位及仓库授权前缀已发放，停止新发后仍禁止其他业务复用。
        Set<String> registeredPrefixes = new HashSet<>(Set.of("WH","BN","WA"));
        // 逐项校验全部业务类型，确保新增类型不会破坏统一编号约束。
        for (BizOrderTypeEnum orderType : values()) {
            if (!orderType.prefix.matches("[A-Z]{" + PREFIX_LENGTH + "}")
                    || !registeredPrefixes.add(orderType.prefix)) {
                throw new IllegalStateException("业务工单前缀必须为两位大写英文字母且不可重复: " + orderType.prefix);
            }
        }
    }

    /**
     * 创建业务工单类型。
     *
     * 执行流程：接收业务场景前缀 -> 保存为当前枚举项的只读属性。
     *
     * @param label 业务名称
     * @param prefix 业务场景英文名称的两位大写字母缩写，且在全部业务类型中唯一
     */
    BizOrderTypeEnum(String prefix, String label) {
        this.label = label;
        this.prefix = prefix;
    }

}
