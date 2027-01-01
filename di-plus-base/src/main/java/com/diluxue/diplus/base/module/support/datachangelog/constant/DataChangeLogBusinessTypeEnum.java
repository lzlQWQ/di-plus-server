package com.diluxue.diplus.base.module.support.datachangelog.constant;


import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 数据业务类型
 *
 * @author lzl
 * @date 2026-08-19
 */
@AllArgsConstructor
@Getter
public enum DataChangeLogBusinessTypeEnum implements BaseEnum {

    /**
     * 用户个人资料。
     */
    USER_PROFILE(DataChangeLogBusinessTypeEnum.USER_PROFILE_VALUE, "用户个人资料"),

    /**
     * 系统管理用户分组审计。
     */
    USER_GROUP(DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE, "用户分组"),

    /**
     * 系统管理部门审计。
     */
    DEPARTMENT(DataChangeLogBusinessTypeEnum.DEPARTMENT_VALUE, "部门"),

    /**
     * 加工厂档案审计。
     */
    PARTNER_FACTORY(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE, "加工厂档案"),

    /**
     * 供应商档案审计。
     */
    PARTNER_SUPPLIER(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE, "供应商档案"),

    /**
     * 客户档案审计。
     */
    CUSTOMER_ARCHIVE(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE, "客户档案"),

    /** 币种档案。 */
    BASIC_CURRENCY(DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE, "币种档案"),
    /** 国家地区档案。 */
    BASIC_COUNTRY(DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE, "国家地区档案"),
    /** 公司档案。 */
    BASIC_COVENANT(DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE, "合同条款"),
    BASIC_BANK_ACCOUNT(DataChangeLogBusinessTypeEnum.BASIC_BANK_ACCOUNT_VALUE, "银行账号"),
    PRODUCT_STANDARD(DataChangeLogBusinessTypeEnum.PRODUCT_STANDARD_VALUE, "执行标准"),
    BASIC_TRANSPORT(DataChangeLogBusinessTypeEnum.BASIC_TRANSPORT_VALUE, "运输方式档案"),
    BASIC_DELIVERY_ADDRESS(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE, "送货地址档案"),
    BASIC_DELIVERY_CATEGORY(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE, "送货公司分类"),
    BASIC_DELIVERY_COMPANY(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_COMPANY_VALUE, "送货公司档案"),
    PARTNER_SUPPLIER_ADDRESS(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE, "供应商地址档案"),
    BASIC_COMPANY(DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE, "公司档案"),
    /** 仓库档案，按当前仓库查询范围隔离。 */
    BASIC_WAREHOUSE(DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE, "仓库档案"),
    /** 库位档案，继承当前或删除前最后所属仓库的范围。 */
    BASIC_LOCATION(DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE, "库位档案"),
    /** 默认仓库规则和仓库档案分开授权。 */
    BASIC_WAREHOUSE_RULE(DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE, "默认仓库规则"),
    /** 款号档案。 */
    PRODUCT_ITEM(DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE, "款号档案"),
    /** 面辅料档案。 */
    MATERIAL_ITEM(DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE, "面辅料档案"),
    /** 采购与生产单据。 */
    TRADE_ORDER(DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE, "采购与生产单据"),
    /** 成品外购、外协加工及物料加工单据，按单据权限查看。 */
    COOPERATION(DataChangeLogBusinessTypeEnum.COOPERATION_VALUE, "外协单据"),
    /** 库存单据按业务单号、仓库和记录范围授权查看。 */
    STOCK(DataChangeLogBusinessTypeEnum.STOCK_VALUE, "库存单据"),
    /** 销售订单的独立审计分类。 */
    SALES_ORDER(DataChangeLogBusinessTypeEnum.SALES_ORDER_VALUE, "销售订单"),
    /** 往来财务单据。 */
    FINANCE(DataChangeLogBusinessTypeEnum.FINANCE_VALUE, "往来财务单据"),
    /** 成品封账与反月结审计。 */
    STOCK_MONTH(DataChangeLogBusinessTypeEnum.STOCK_MONTH_VALUE, "成品月结"),
    /** 制单日志由制单历史按原单范围查询。 */
    MPS_ORDER(DataChangeLogBusinessTypeEnum.MPS_ORDER_VALUE, "生产制单"),
    /** 领料通知按已授权单头确定面辅料类别。 */
    NOTICE(DataChangeLogBusinessTypeEnum.NOTICE_VALUE, "领料通知单"),
    /** 物料月结独立于成品月结，另验对应仓库权限。 */
    STOCK_MATERIAL_MONTH(DataChangeLogBusinessTypeEnum.STOCK_MATERIAL_MONTH_VALUE, "物料月结"),
    /** 工作日历按日期记录变更，读取时复核日历查看和历史权限。 */
    WORKDAY(DataChangeLogBusinessTypeEnum.WORKDAY_VALUE, "年月周工作日历"),
    /** 订单任务日志由原业务入口授权。 */
    ORDER_TASK(DataChangeLogBusinessTypeEnum.ORDER_TASK_VALUE, "订单任务"),
    /** 成品检验单日志由原业务入口授权。 */
    FINISHED_INSPECTION(DataChangeLogBusinessTypeEnum.FINISHED_INSPECTION_VALUE, "成品检验单"),
    /** 阶梯损耗与采购价日志由原业务入口授权。 */
    MATERIAL_PRICING(DataChangeLogBusinessTypeEnum.MATERIAL_PRICING_VALUE, "阶梯损耗与采购价"),
    /** 品质参数与抽检方案日志由原业务入口授权。 */
    QUALITY_PLAN(DataChangeLogBusinessTypeEnum.QUALITY_PLAN_VALUE, "品质参数与抽检方案"),
    AUTOMATION(DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE, "公司自动化配置"),
    PAGE_EXTENSION(DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE, "动态字段变更"),
    /** 样衣与报价共表，由原单据按类型和来源复核后读取操作摘要。 */
    SAMPLE(DataChangeLogBusinessTypeEnum.SAMPLE_VALUE, "样衣与报价单据"),
    /** 客户及等级价只在原档案按价格字段、款号和客户范围读取。 */
    PRODUCT_CUSTOMER_PRICE(DataChangeLogBusinessTypeEnum.PRODUCT_CUSTOMER_PRICE_VALUE, "客户及等级价"),
    PRODUCT_PATTERN(DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE, "版单与版型", true),
    BASIC_FREIGHT(DataChangeLogBusinessTypeEnum.BASIC_FREIGHT_VALUE, "分段运价", true),
    BASIC_CONTRACT_PARTY(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_PARTY_VALUE, "合同主体", true),
    BASIC_PURPOSE(DataChangeLogBusinessTypeEnum.BASIC_PURPOSE_VALUE, "结算用途", true),
    SALES_PACKAGING(DataChangeLogBusinessTypeEnum.SALES_PACKAGING_VALUE, "客户包装与短溢", true),
    PERSONNEL_EMPLOYEE(DataChangeLogBusinessTypeEnum.PERSONNEL_EMPLOYEE_VALUE, "业务员工", true),
    PERSONNEL_GRADE(DataChangeLogBusinessTypeEnum.PERSONNEL_GRADE_VALUE, "职务等级", true),
    ATTENDANCE_RECORD(DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE, "考勤与人事", true),
    /** 冻结范围和版本仅允许由有权读取考勤的业务入口核对。 */
    ATTENDANCE_FREEZE(DataChangeLogBusinessTypeEnum.ATTENDANCE_FREEZE_VALUE, "日月考勤冻结", true),
    PERFORMANCE_ACCOUNT(DataChangeLogBusinessTypeEnum.PERFORMANCE_ACCOUNT_VALUE, "绩效与额外奖励", true),
    WORK_HOURS(DataChangeLogBusinessTypeEnum.WORK_HOURS_VALUE, "计时工单", true),
    WORKPAY_SHEET(DataChangeLogBusinessTypeEnum.WORKPAY_SHEET_VALUE, "工票计件与工资月结", true),
    QUALITY_PHYSICAL(DataChangeLogBusinessTypeEnum.QUALITY_PHYSICAL_VALUE, "理化待转与物测单", true),
    QUALITY_WORKSHOP(DataChangeLogBusinessTypeEnum.QUALITY_WORKSHOP_VALUE, "车间质检任务", true),
    QUALITY_CRITERION(DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE, "检验项目与工艺不良", true),
    MATERIAL_CATEGORY(DataChangeLogBusinessTypeEnum.MATERIAL_CATEGORY_VALUE, "物料分类", true),
    CUTTING_PLAN(DataChangeLogBusinessTypeEnum.CUTTING_PLAN_VALUE, "裁剪计划与工票", true),
    WORKSTATION_PLAN(DataChangeLogBusinessTypeEnum.WORKSTATION_PLAN_VALUE, "工位方案", true),
    WORKSTATION_EQUIPMENT(DataChangeLogBusinessTypeEnum.WORKSTATION_EQUIPMENT_VALUE, "设备组与机台", true),
    DISPATCH_JOB(DataChangeLogBusinessTypeEnum.DISPATCH_JOB_VALUE, "工序派工", true),
    STOCK_REBATCH(DataChangeLogBusinessTypeEnum.STOCK_REBATCH_VALUE, "成品库存改批", true),
    PIECE_STOCK(DataChangeLogBusinessTypeEnum.PIECE_STOCK_VALUE, "裁片与半成品专账", true),
    STOCK_PACKING(DataChangeLogBusinessTypeEnum.STOCK_PACKING_VALUE, "成品装箱与稽查", true),
    STOCK_TRANSPORT(DataChangeLogBusinessTypeEnum.STOCK_TRANSPORT_VALUE, "预约与装运", true),
    /** 客户来料专用工序的建档、启停与删除记录。 */
    PROCESS_INCOMING(DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE, "来料加工工序", true),
    STOCK_INCOMING(DataChangeLogBusinessTypeEnum.STOCK_INCOMING_VALUE, "客供来料加工", true),
    STOCK_DELIVERY_MONTH(DataChangeLogBusinessTypeEnum.STOCK_DELIVERY_MONTH_VALUE, "送货月结", true),
    FINANCE_VOUCHER(DataChangeLogBusinessTypeEnum.FINANCE_VOUCHER_VALUE, "记账凭证", true),
    FINANCE_TRADE_FEE(DataChangeLogBusinessTypeEnum.FINANCE_TRADE_FEE_VALUE, "进出口发票与费用申请", true),
    FINANCE_IMPORT_BILL(DataChangeLogBusinessTypeEnum.FINANCE_IMPORT_BILL_VALUE, "进口单", true),
    COST_SHARE(DataChangeLogBusinessTypeEnum.COST_SHARE_VALUE, "成本分摊", true),
    FINANCE_MONTH_COST(DataChangeLogBusinessTypeEnum.FINANCE_MONTH_COST_VALUE, "成本盘点与金额月结", true),
    SCHEDULE_CAPACITY(DataChangeLogBusinessTypeEnum.SCHEDULE_CAPACITY_VALUE, "生产线日容量", true),
    ORDER_CUSTOM(DataChangeLogBusinessTypeEnum.ORDER_CUSTOM_VALUE, "定制单与生产通知", true),
    PRODUCT_APPLICATION(DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE, "款号申请", true),
    MATERIAL_DEVELOPMENT(DataChangeLogBusinessTypeEnum.MATERIAL_DEVELOPMENT_VALUE, "面料开发单", true),
    /** 工艺主级与二级均只审计主键和版本。 */
    MATERIAL_TECHNIQUE(DataChangeLogBusinessTypeEnum.MATERIAL_TECHNIQUE_VALUE, "面料工艺目录", true),
    /** 材质图册按独立档案主键记日志。 */
    MATERIAL_GALLERY(DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE, "材质图册", true),
    /** 材质分类按独立档案主键记日志。 */
    MATERIAL_GALLERY_CATEGORY(DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_CATEGORY_VALUE, "材质分类", true),
    /** 面料加工工序的独立审核、明细及同步审计。 */
    MATERIAL_PROCESS(DataChangeLogBusinessTypeEnum.MATERIAL_PROCESS_VALUE, "面料加工工序", true),
    /** 临时面料独立建档，业务权限和归属沿用面料开发范围。 */
    MATERIAL_TEMPORARY(DataChangeLogBusinessTypeEnum.MATERIAL_TEMPORARY_VALUE, "临时面料", true),
    ANNUAL_PLAN(DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE, "年度企划", true),
    ANNUAL_ALLOCATION(DataChangeLogBusinessTypeEnum.ANNUAL_ALLOCATION_VALUE, "企划分配", true),
    DESIGN_TASK(DataChangeLogBusinessTypeEnum.DESIGN_TASK_VALUE, "设计师任务", true),
    /** 制单样衣账仅保留独立单据的版本和状态摘要。 */
    MPS_SAMPLE(DataChangeLogBusinessTypeEnum.MPS_SAMPLE_VALUE, "制单样衣账", true),
    MATERIAL_CONVERSION(DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE, "单位换算", true),
    BASIC_PALLET(DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE, "托盘档案", true),
    PRODUCT_CRAFT_BANK(DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE, "工艺库", true),
    BASIC_TRADE(DataChangeLogBusinessTypeEnum.BASIC_TRADE_VALUE, "港口与进出口费用", true),
    BASIC_CONTRACT_TITLE(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_TITLE_VALUE, "合同抬头", true),
    BASIC_PAY_METHOD(DataChangeLogBusinessTypeEnum.BASIC_PAY_METHOD_VALUE, "付款方式", true),
    PERSONNEL_TEAM(DataChangeLogBusinessTypeEnum.PERSONNEL_TEAM_VALUE, "生产班组", true),
    ATTENDANCE_RULE(DataChangeLogBusinessTypeEnum.ATTENDANCE_RULE_VALUE, "考勤规则", true),
    PERFORMANCE_RULE(DataChangeLogBusinessTypeEnum.PERFORMANCE_RULE_VALUE, "岗位绩效与工龄奖", true),
    FINANCE_BOOK(DataChangeLogBusinessTypeEnum.FINANCE_BOOK_VALUE, "财务账套", true),
    BID_PROJECT(DataChangeLogBusinessTypeEnum.BID_PROJECT_VALUE, "招投标项目", true),
    BASIC_AGREEMENT(DataChangeLogBusinessTypeEnum.BASIC_AGREEMENT_VALUE, "往来框架协议", true),
    PARTNER_ACCOUNT_CHANGE(DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE, "收款账户变更", true),
    /** 供货分类变更仅由授权业务入口读取。 */
    SRM_DIRECTORY(DataChangeLogBusinessTypeEnum.SRM_DIRECTORY_VALUE, "供货分类", true),
    /** 供应商准入及变更变更仅由授权业务入口读取。 */
    SRM_PROFILE(DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE, "供应商准入及变更", true),
    /** 供货组合变更仅由授权业务入口读取。 */
    SRM_RELATION(DataChangeLogBusinessTypeEnum.SRM_RELATION_VALUE, "供货组合", true),
    /** 供货组合变更变更仅由授权业务入口读取。 */
    SRM_RELATION_CHANGE(DataChangeLogBusinessTypeEnum.SRM_RELATION_CHANGE_VALUE, "供货组合变更", true),
    /** 供应商评分申请变更仅由授权业务入口读取。 */
    SRM_SCORE(DataChangeLogBusinessTypeEnum.SRM_SCORE_VALUE, "供应商评分申请", true),
    /** 供应商评估变更仅由授权业务入口读取。 */
    SRM_REVIEW(DataChangeLogBusinessTypeEnum.SRM_REVIEW_VALUE, "供应商评估", true),
    /** 内部询价变更仅由授权业务入口读取。 */
    SRM_BID(DataChangeLogBusinessTypeEnum.SRM_BID_VALUE, "内部询价", true),
    /** 供方资料迁移变更仅由授权业务入口读取。 */
    SRM_MIGRATION(DataChangeLogBusinessTypeEnum.SRM_MIGRATION_VALUE, "供方资料迁移", true),
    /** 供应商评价规则变更仅由授权业务入口读取。 */
    SRM_RULES(DataChangeLogBusinessTypeEnum.SRM_RULES_VALUE, "供应商评价规则", true),
    PERSONNEL_CAPACITY(DataChangeLogBusinessTypeEnum.PERSONNEL_CAPACITY_VALUE, "班组日人力", true),
    FINANCE_TEMPLATE(DataChangeLogBusinessTypeEnum.FINANCE_TEMPLATE_VALUE, "制证模板", true),
    BASIC_CAPACITY(DataChangeLogBusinessTypeEnum.BASIC_CAPACITY_VALUE, "工厂产能计划", true),
    PRODUCT_LABEL(DataChangeLogBusinessTypeEnum.PRODUCT_LABEL_VALUE, "条码打印单", true),
    PRODUCT_PRICE_RATIO(DataChangeLogBusinessTypeEnum.PRODUCT_PRICE_RATIO_VALUE, "价格系数", true),
    PRODUCT_SIZE_TRANSLATE(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_TRANSLATE_VALUE, "码制翻译", true),
    PRODUCT_DISPATCH_CHARGE(DataChangeLogBusinessTypeEnum.PRODUCT_DISPATCH_CHARGE_VALUE, "派工计价", true),
    /** 工序组档案审计。 */
    PROCESS_GROUP(DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE, "工序组档案"),
    /** 工序分类审计。 */
    PROCESS_CATEGORY(DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE, "工序分类"),
    /** 工序档案审计。 */
    PROCESS_OPERATION(DataChangeLogBusinessTypeEnum.PROCESS_OPERATION_VALUE, "工序档案"),
    /** 部位档案审计。 */
    PROCESS_PART(DataChangeLogBusinessTypeEnum.PROCESS_PART_VALUE, "部位档案"),
    /** 外发工序审计。 */
    PROCESS_OUTSOURCE(DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE_VALUE, "外发工序"),
    /** 套装部位档案审计。 */
    PRODUCT_SUIT_PART(DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE, "套装部位档案"),
    /** 工艺说明分类审计。 */
    PRODUCT_CRAFT_CATEGORY(DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE, "工艺说明分类"),
    /** 工艺说明审计。 */
    PRODUCT_CRAFT(DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE, "工艺说明"),
    /** 尺寸部位分类审计。 */
    PRODUCT_SIZE_PART_CATEGORY(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE, "尺寸部位分类"),
    /** 尺寸部位档案审计。 */
    PRODUCT_SIZE_PART(DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE, "尺寸部位档案"),
    /** 款工艺路线审计。 */
    PRODUCT_ITEM_ROUTE(DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_ROUTE_VALUE, "款工艺路线"),
    /** 物料超数控制审计。 */
    MATERIAL_OVERAGE_CONTROL(DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL_VALUE, "物料超数控制"),
    /** 排产档案生产节点审计。 */
    APS_NODE(DataChangeLogBusinessTypeEnum.APS_NODE_VALUE, "生产节点"),
    /** 排产档案生产流程审计。 */
    APS_WORKFLOW(DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE, "生产流程"),
    /** 排产档案生产周期审计。 */
    APS_PERIOD(DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE, "生产周期");

    /**
     * 用户个人资料审计编译期编码。
     */
    public static final int USER_PROFILE_VALUE = 1;

    /**
     * 系统管理用户分组审计编译期编码。
     */
    public static final int USER_GROUP_VALUE = 2;

    /**
     * 系统管理部门审计编译期编码。
     */
    public static final int DEPARTMENT_VALUE = 3;

    /**
     * 加工厂档案审计编译期编码。
     */
    public static final int PARTNER_FACTORY_VALUE = 4;

    /**
     * 供应商档案审计编译期编码。
     */
    public static final int PARTNER_SUPPLIER_VALUE = 5;

    /**
     * 客户档案审计编译期编码。
     */
    public static final int CUSTOMER_ARCHIVE_VALUE = 6;

    /** 款号档案审计稳定编码。 */
    public static final int PRODUCT_ITEM_VALUE = 101;
    /** 套装部位档案审计稳定编码。 */
    public static final int PRODUCT_SUIT_PART_VALUE = 102;
    /** 工艺说明分类审计稳定编码。 */
    public static final int PRODUCT_CRAFT_CATEGORY_VALUE = 103;
    /** 工艺说明审计稳定编码。 */
    public static final int PRODUCT_CRAFT_VALUE = 104;
    /** 尺寸部位分类审计稳定编码。 */
    public static final int PRODUCT_SIZE_PART_CATEGORY_VALUE = 105;
    /** 尺寸部位档案审计稳定编码。 */
    public static final int PRODUCT_SIZE_PART_VALUE = 106;
    /** 款工艺路线审计稳定编码。 */
    public static final int PRODUCT_ITEM_ROUTE_VALUE = 107;

    /** 面辅料档案审计稳定编码。 */
    public static final int MATERIAL_ITEM_VALUE = 201;
    /** 物料超数控制审计稳定编码。 */
    public static final int MATERIAL_OVERAGE_CONTROL_VALUE = 202;

    /** 币种档案审计稳定编码。 */
    public static final int BASIC_CURRENCY_VALUE = 301;
    /** 国家地区档案审计稳定编码。 */
    public static final int BASIC_COUNTRY_VALUE = 302;
    /** 公司档案审计稳定编码。 */
    public static final int BASIC_COVENANT_VALUE = 309;
    public static final int BASIC_BANK_ACCOUNT_VALUE = 310;
    public static final int PRODUCT_STANDARD_VALUE = 311;
    public static final int BASIC_TRANSPORT_VALUE = 304;
    public static final int BASIC_DELIVERY_ADDRESS_VALUE = 305;
    public static final int BASIC_DELIVERY_CATEGORY_VALUE = 306;
    public static final int BASIC_DELIVERY_COMPANY_VALUE = 307;
    public static final int PARTNER_SUPPLIER_ADDRESS_VALUE = 308;
    public static final int BASIC_COMPANY_VALUE = 303;
    /** 采购与生产单据审计稳定编码。 */
    public static final int TRADE_ORDER_VALUE = 401;
    /** 外协单据审计稳定编码，单据类型由已授权的单头确定。 */
    public static final int COOPERATION_VALUE = 715;
    /** 库存单据审计稳定编码。 */
    public static final int STOCK_VALUE = 716;
    /** 销售订单审计稳定编码。 */
    public static final int SALES_ORDER_VALUE = 719;
    /** 往来财务单据。 */
    public static final int FINANCE_VALUE = 717;
    /** 成品月结。 */
    public static final int STOCK_MONTH_VALUE = 718;
    /** 生产制单审计的稳定编码。 */
    public static final int MPS_ORDER_VALUE = 720;
    /** 面、辅料领料通知共用的审计编码。 */
    public static final int NOTICE_VALUE = 721;
    /** 物料仓月结及反月结审计编码。 */
    public static final int STOCK_MATERIAL_MONTH_VALUE = 722;
    /** 工作日历生成和修改的审计编码。 */
    public static final int WORKDAY_VALUE = 723;
    /** 订单任务审计编码。 */
    public static final int ORDER_TASK_VALUE = 724;
    /** 成品检验单审计编码。 */
    public static final int FINISHED_INSPECTION_VALUE = 725;
    /** 阶梯损耗与采购价审计编码。 */
    public static final int MATERIAL_PRICING_VALUE = 728;
    /** 品质参数与抽检方案审计编码。 */
    public static final int QUALITY_PLAN_VALUE = 730;
    /** 公司自动化参数，使用字段权限目录过滤变更差异。 */
    public static final int AUTOMATION_VALUE = 731;
    /** 动态字段仅限归属业务重新核实来源和明细后读取。 */
    public static final int PAGE_EXTENSION_VALUE = 732;
    /** 样衣与报价单据审计编码。 */
    public static final int SAMPLE_VALUE = 733;
    /** 版单与版型审计编码。 */
    public static final int PRODUCT_PATTERN_VALUE = 1037;
    /** 分段运价审计编码。 */
    public static final int BASIC_FREIGHT_VALUE = 1038;
    /** 合同主体审计编码。 */
    public static final int BASIC_CONTRACT_PARTY_VALUE = 1039;
    /** 结算用途审计编码。 */
    public static final int BASIC_PURPOSE_VALUE = 1040;
    /** 客户包装与短溢审计编码。 */
    public static final int SALES_PACKAGING_VALUE = 1041;
    /** 业务员工审计编码。 */
    public static final int PERSONNEL_EMPLOYEE_VALUE = 1042;
    /** 职务等级独立审计，员工关联沿用员工原类型。 */
    public static final int PERSONNEL_GRADE_VALUE = 1104;
    /** 考勤与人事审计编码。 */
    public static final int ATTENDANCE_RECORD_VALUE = 1043;
    /** 日月考勤冻结与解除的独立审计编码。 */
    public static final int ATTENDANCE_FREEZE_VALUE = 2136;
    /** 绩效与额外奖励审计编码。 */
    public static final int PERFORMANCE_ACCOUNT_VALUE = 1044;
    /** 计时工单独立审计编码。 */
    public static final int WORK_HOURS_VALUE = 1102;
    /** 工票计件与工资月结审计编码。 */
    public static final int WORKPAY_SHEET_VALUE = 1045;
    /** 理化待转与物测单审计编码。 */
    public static final int QUALITY_PHYSICAL_VALUE = 1046;
    /** 车间质检任务审计编码。 */
    public static final int QUALITY_WORKSHOP_VALUE = 1047;
    /** 检验项目与工艺不良审计编码。 */
    public static final int QUALITY_CRITERION_VALUE = 1048;
    /** 物料分类审计编码。 */
    public static final int MATERIAL_CATEGORY_VALUE = 1049;
    /** 裁剪计划与工票审计编码。 */
    public static final int CUTTING_PLAN_VALUE = 1054;
    /** 工位方案审计编码。 */
    public static final int WORKSTATION_PLAN_VALUE = 1093;
    /** 设备组与机台审计编码。 */
    public static final int WORKSTATION_EQUIPMENT_VALUE = 1096;
    /** 工序派工审计编码。 */
    public static final int DISPATCH_JOB_VALUE = 1055;
    /** 成品库存改批审计编码。 */
    public static final int STOCK_REBATCH_VALUE = 1062;
    /** 裁片与半成品专账审计编码。 */
    public static final int PIECE_STOCK_VALUE = 1063;
    /** 成品装箱与稽查审计编码。 */
    public static final int STOCK_PACKING_VALUE = 1064;
    /** 预约与装运审计编码。 */
    public static final int STOCK_TRANSPORT_VALUE = 1065;
    /** 专用工序档案审计类型，与来料单据分离。 */
    public static final int PROCESS_INCOMING_VALUE = 1100;
    /** 客供来料加工审计编码。 */
    public static final int STOCK_INCOMING_VALUE = 1066;
    /** 送货月结审计编码。 */
    public static final int STOCK_DELIVERY_MONTH_VALUE = 1067;
    /** 记账凭证审计编码。 */
    public static final int FINANCE_VOUCHER_VALUE = 1069;
    /** 进出口发票与费用申请审计编码。 */
    public static final int FINANCE_TRADE_FEE_VALUE = 1073;
    /** 进口单审计编码。 */
    public static final int FINANCE_IMPORT_BILL_VALUE = 1092;
    /** 成本分摊审计编码。 */
    public static final int COST_SHARE_VALUE = 1074;
    /** 成本盘点与金额月结审计编码。 */
    public static final int FINANCE_MONTH_COST_VALUE = 1075;
    /** 生产线日容量审计编码。 */
    public static final int SCHEDULE_CAPACITY_VALUE = 1077;
    /** 定制单与生产通知审计编码。 */
    public static final int ORDER_CUSTOM_VALUE = 1078;
    /** 款号申请审计编码。 */
    public static final int PRODUCT_APPLICATION_VALUE = 1079;
    /** 面料开发单审计编码。 */
    public static final int MATERIAL_DEVELOPMENT_VALUE = 1086;
    /** 面料工艺目录审计类型。 */
    public static final int MATERIAL_TECHNIQUE_VALUE = 1089;
    /** 材质图册审计类型。 */
    public static final int MATERIAL_GALLERY_VALUE = 1090;
    /** 材质分类审计类型。 */
    public static final int MATERIAL_GALLERY_CATEGORY_VALUE = 1091;
    /** 工序主档及明细的独立版本审计编号。 */
    public static final int MATERIAL_PROCESS_VALUE = 1094;
    /** 临时面料独立审计编码，不能按同号正式档案查询。 */
    public static final int MATERIAL_TEMPORARY_VALUE = 1950;
    /** 年度企划额度与年度单据共用一个记录主键。 */
    public static final int ANNUAL_PLAN_VALUE = 1098;
    /** 企划分配归属每张真实批次单。 */
    public static final int ANNUAL_ALLOCATION_VALUE = 1099;
    /** 设计师任务审计编码。 */
    public static final int DESIGN_TASK_VALUE = 1087;
    /** 制单样衣账。 */
    public static final int MPS_SAMPLE_VALUE = 1088;
    /** 单位换算审计编码。 */
    public static final int MATERIAL_CONVERSION_VALUE = 1095;
    /** 托盘档案审计编码。 */
    public static final int BASIC_PALLET_VALUE = 1097;
    /** 工艺库审计编码。 */
    public static final int PRODUCT_CRAFT_BANK_VALUE = 1137;
    /** 港口与进出口费用审计编码。 */
    public static final int BASIC_TRADE_VALUE = 1138;
    /** 合同抬头审计编码。 */
    public static final int BASIC_CONTRACT_TITLE_VALUE = 1139;
    /** 付款方式审计编码。 */
    public static final int BASIC_PAY_METHOD_VALUE = 1140;
    /** 生产班组审计编码。 */
    public static final int PERSONNEL_TEAM_VALUE = 1142;
    /** 考勤规则审计编码。 */
    public static final int ATTENDANCE_RULE_VALUE = 1143;
    /** 岗位绩效与工龄奖审计编码。 */
    public static final int PERFORMANCE_RULE_VALUE = 1144;
    /** 财务账套审计编码。 */
    public static final int FINANCE_BOOK_VALUE = 1169;
    /** 招投标项目审计编码。 */
    public static final int BID_PROJECT_VALUE = 1187;
    /** 往来框架协议审计编码。 */
    public static final int BASIC_AGREEMENT_VALUE = 1239;
    /** 收款账户变更审计编码。 */
    public static final int PARTNER_ACCOUNT_CHANGE_VALUE = 1240;
    /** 供货分类审计编码。 */
    public static final int SRM_DIRECTORY_VALUE = 1901;
    /** 供应商准入及变更审计编码。 */
    public static final int SRM_PROFILE_VALUE = 1902;
    /** 供货组合审计编码。 */
    public static final int SRM_RELATION_VALUE = 1904;
    /** 供货组合变更审计编码。 */
    public static final int SRM_RELATION_CHANGE_VALUE = 1905;
    /** 供应商评分申请审计编码。 */
    public static final int SRM_SCORE_VALUE = 1906;
    /** 供应商评估审计编码。 */
    public static final int SRM_REVIEW_VALUE = 1907;
    /** 内部询价审计编码。 */
    public static final int SRM_BID_VALUE = 1908;
    /** 供方资料迁移审计编码。 */
    public static final int SRM_MIGRATION_VALUE = 1909;
    /** 供应商评价规则审计编码。 */
    public static final int SRM_RULES_VALUE = 1910;
    /** 班组日人力审计编码。 */
    public static final int PERSONNEL_CAPACITY_VALUE = 1242;
    /** 制证模板审计编码。 */
    public static final int FINANCE_TEMPLATE_VALUE = 1269;
    /** 工厂产能计划审计编码。 */
    public static final int BASIC_CAPACITY_VALUE = 1339;
    /** 条码打印单审计编码。 */
    public static final int PRODUCT_LABEL_VALUE = 1101;
    /** 价格系数审计编码。 */
    public static final int PRODUCT_PRICE_RATIO_VALUE = 1105;
    /** 码制翻译审计编码。 */
    public static final int PRODUCT_SIZE_TRANSLATE_VALUE = 1205;
    /** 派工计价审计编码。 */
    public static final int PRODUCT_DISPATCH_CHARGE_VALUE = 1305;
    /** 客户及等级价审计编码。 */
    public static final int PRODUCT_CUSTOMER_PRICE_VALUE = 734;
    /** 工序组档案审计稳定编码。 */
    public static final int PROCESS_GROUP_VALUE = 406;
    /** 工序分类审计稳定编码。 */
    public static final int PROCESS_CATEGORY_VALUE = 402;
    /** 工序档案审计稳定编码。 */
    public static final int PROCESS_OPERATION_VALUE = 403;
    /** 部位档案审计稳定编码。 */
    public static final int PROCESS_PART_VALUE = 404;
    /** 外发工序审计稳定编码。 */
    public static final int PROCESS_OUTSOURCE_VALUE = 405;
    /** 仓库变更记录的持久化编码。 */
    public static final int BASIC_WAREHOUSE_VALUE = 312;
    /** 库位变更记录的持久化编码。 */
    public static final int BASIC_LOCATION_VALUE = 313;
    /** 默认仓库规则的持久化编码。 */
    public static final int BASIC_WAREHOUSE_RULE_VALUE = 314;
    /** 排产档案生产节点审计稳定编码。 */
    public static final int APS_NODE_VALUE = 801;
    /** 排产档案生产流程审计稳定编码。 */
    public static final int APS_WORKFLOW_VALUE = 802;
    /** 排产档案生产周期审计稳定编码。 */
    public static final int APS_PERIOD_VALUE = 803;
    /** 审计业务类型编码。 */
    private final Integer value;

    /** 审计业务类型中文描述。 */
    private final String desc;

    /** 独立业务历史只通过原单投影操作与时间，不得由通用查询暴露主键、人员或摘要。 */
    private final boolean documentHistory;

    /** 保留既有分类的逐项授权路径。 */
    DataChangeLogBusinessTypeEnum(Integer value, String desc) {
        this(value,desc,false);
    }

    /** 统一生成受限业务类型集合，分页、导出、详情、原单投影共用。 */
    public static final java.util.List<Integer> DOCUMENT_HISTORY_TYPES = java.util.Arrays.stream(values())
            .filter(type -> type.documentHistory).map(type -> type.value).toList();
}
