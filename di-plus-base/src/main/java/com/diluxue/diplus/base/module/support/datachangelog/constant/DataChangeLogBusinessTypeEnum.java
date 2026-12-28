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
    MATERIAL_OVERAGE_CONTROL(DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL_VALUE, "物料超数控制");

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
    /** 审计业务类型编码。 */
    private final Integer value;

    /** 审计业务类型中文描述。 */
    private final String desc;
}
