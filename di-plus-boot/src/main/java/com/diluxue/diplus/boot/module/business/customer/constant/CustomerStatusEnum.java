package com.diluxue.diplus.boot.module.business.customer.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 客户档案启停状态与通用业务常量枚举。
 *
 * <p>集中维护客户档案启停枚举值、资源标识、权限码、操作方向、批量阈值及字典编码常量，
 * 避免在控制器、服务与导入导出器中散落硬编码字面量。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@AllArgsConstructor
public enum CustomerStatusEnum implements BaseEnum {

    /** 停用状态（仍占编码与名称唯一性，不可被新业务默认选中）。 */
    DISABLED(0, "停用"),

    /** 启用状态（新建客户默认状态）。 */
    ENABLED(1, "启用");

    /** 客户档案字段权限主资源标识。 */
    public static final String RESOURCE_CUSTOMER = "customer";

    /** 系统员工字段权限资源标识（跨资源引用业务员姓名与部门）。 */
    public static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 品牌档案字段权限资源标识（跨资源读取品牌名称）。 */
    public static final String RESOURCE_PRODUCT_BRAND = "productBrand";

    /** 加工厂档案字段权限资源标识（跨资源读取关联加工厂编码与名称）。 */
    public static final String RESOURCE_PARTNER_FACTORY = "partnerFactory";

    /** 客户档案二值标记：否。 */
    public static final int FLAG_NO = 0;

    /** 客户档案二值标记：是。 */
    public static final int FLAG_YES = 1;

    /** 客户列表调序方向：上移。 */
    public static final String DIRECTION_UP = "UP";

    /** 客户列表调序方向：下移。 */
    public static final String DIRECTION_DOWN = "DOWN";

    /** 批量启停、审核与财审单次允许操作的最大记录数。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 普通导出与多语言导出单次允许导出的最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10_000;

    /** 平台多语言功能动态配置键（复用往来单位多语言开关）。 */
    public static final String CONFIG_KEY_USE_INTL = "partner.use_intl";

    /** 权限码：客户档案查询。 */
    public static final String PERM_QUERY = "customer:archive:query";

    /** 权限码：客户档案新建。 */
    public static final String PERM_CREATE = "customer:archive:create";

    /** 权限码：客户档案编辑。 */
    public static final String PERM_UPDATE = "customer:archive:update";

    /** 权限码：客户档案启用。 */
    public static final String PERM_ENABLE = "customer:archive:enable";

    /** 权限码：客户档案停用。 */
    public static final String PERM_DISABLE = "customer:archive:disable";

    /** 权限码：客户档案业务审核。 */
    public static final String PERM_APPROVE = "customer:archive:approve";

    /** 权限码：客户档案撤销业务审核。 */
    public static final String PERM_REVOKE = "customer:archive:revoke";

    /** 权限码：客户档案财务审核。 */
    public static final String PERM_FINANCE_APPROVE = "customer:archive:financeApprove";

    /** 权限码：客户档案撤销财务审核。 */
    public static final String PERM_FINANCE_REVOKE = "customer:archive:financeRevoke";

    /** 权限码：客户档案上移。 */
    public static final String PERM_UP = "customer:archive:up";

    /** 权限码：客户档案下移。 */
    public static final String PERM_DOWN = "customer:archive:down";

    /** 权限码：客户档案普通导入。 */
    public static final String PERM_IMPORT = "customer:archive:import";

    /** 权限码：客户档案普通导出。 */
    public static final String PERM_EXPORT = "customer:archive:export";

    /** 权限码：客户档案多语言导出。 */
    public static final String PERM_TRANSLATION_EXPORT = "customer:archive:translationExport";

    /** 权限码：客户档案多语言导入。 */
    public static final String PERM_TRANSLATION_IMPORT = "customer:archive:translationImport";

    /** 权限码：客户档案变更记录查询。 */
    public static final String PERM_LOG_QUERY = "customer:archive:logQuery";

    /** 跨模块权限码：系统用户查询（选业务员与带出业务部门门禁）。 */
    public static final String PERM_SYSTEM_USER_QUERY = "system:user:query";

    /** 跨模块权限码：品牌档案查询（客户品牌读取与写入门禁）。 */
    public static final String PERM_PRODUCT_BRAND_QUERY = "product:brand:query";

    /** 跨模块权限码：加工厂档案查询（回显关联加工厂码名门禁）。 */
    public static final String PERM_PARTNER_FACTORY_QUERY = "partner:factory:query";

    /** 文件字段标识：图片 1。 */
    public static final String FIELD_IMAGE_FILE_ID_1 = "imageFileId1";

    /** 文件字段标识：图片 2。 */
    public static final String FIELD_IMAGE_FILE_ID_2 = "imageFileId2";

    /** 字典编码：客户等级。 */
    public static final String DICT_CUSTOMER_GRADE = "customer_grade";

    /** 主营分类复用款号系列字典，客户保存所选字典项值。 */
    public static final String DICT_MAIN_CATEGORY = "product_series";

    /** 字典编码：付款方式（复用往来单位目录）。 */
    public static final String DICT_PAY_TYPE = "partner_pay_type";

    /** 字典编码：税率（复用往来单位目录）。 */
    public static final String DICT_TAX_RATE = "partner_tax_rate";

    /** 字典编码：交货方式（复用往来单位目录）。 */
    public static final String DICT_DELIVERY_TYPE = "partner_delivery_type";

    /** 字典编码：工厂认证要求（复用往来单位目录）。 */
    public static final String DICT_FACTORY_CERT_REQUIRE = "partner_factory_cert_require";

    /** 字典编码：客户类型。 */
    public static final String DICT_CUSTOMER_TYPE = "customer_type";

    /** 字典编码：运费承担方式。 */
    public static final String DICT_FREIGHT_PAY_TYPE = "customer_freight_pay_type";

    /** 字典编码：收款方式。 */
    public static final String DICT_RECEIVE_TYPE = "customer_receive_type";

    /** 字典编码：价格类型。 */
    public static final String DICT_PRICE_TYPE = "customer_price_type";

    /** 字典编码：贸易方式。 */
    public static final String DICT_TRADE_MODE = "customer_trade_mode";

    /** 字典编码：主要订单类型偏好。 */
    public static final String DICT_ORDER_PREFERENCE = "customer_order_preference";

    /** 字典编码：主要销售渠道。 */
    public static final String DICT_SALES_CHANNEL = "customer_sales_channel";

    /** 字典编码：客户价格档次。 */
    public static final String DICT_PRICE_TIER = "customer_price_tier";

    /** 字典编码：客户数量档次。 */
    public static final String DICT_QUANTITY_TIER = "customer_quantity_tier";

    /** 字典编码：信保情况。 */
    public static final String DICT_CREDIT_INS_STATUS = "customer_credit_ins_status";

    /** 字典编码：国际贸易付款方式。 */
    public static final String DICT_INTL_PAY_METHOD = "customer_intl_pay_method";

    /** 字典编码：验货要求。 */
    public static final String DICT_INSPECTION_REQ = "customer_inspection_req";

    /** 状态持久化编码。 */
    private final Integer value;

    /** 状态中文描述。 */
    private final String desc;

    /**
     * 按持久化编码查找对应的启停状态枚举。
     *
     * <p>执行流程：步骤一 -> 遍历枚举项并比对持久化编码 -> 步骤二 -> 命中返回枚举项，否则返回 null。</p>
     *
     * @param value 状态编码
     * @return 匹配的启停状态枚举，未匹配返回 {@code null}
     */
    public static CustomerStatusEnum fromValue(Integer value) {
        for (CustomerStatusEnum item : values()) {
            if (Objects.equals(item.value, value)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 将启停状态编码转换为中文展示文字，供导出与审计差异使用。
     *
     * <p>执行流程：步骤一 -> 解析枚举项 -> 步骤二 -> 命中返回中文描述，未命中返回空串。</p>
     *
     * @param value 状态编码
     * @return 状态中文描述
     */
    public static String describe(Integer value) {
        // 按持久化编码定位标准枚举项，避免硬编码文本漂移
        CustomerStatusEnum item = fromValue(value);
        return item == null ? "" : item.desc;
    }
}
