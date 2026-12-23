package com.diluxue.diplus.boot.module.business.partner.archive.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 往来单位档案业务身份枚举。
 *
 * <p>身份由服务端固定路由决定，严禁由请求参数指定；同一企业兼营供应商与加工厂时分身份建档，
 * 各自使用独立的字段权限资源、操作权限码、审计业务类型及平台自动编号前缀。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@AllArgsConstructor
public enum PartnerArchiveEnum implements BaseEnum {

    /** 供应商档案身份，映射 {@code partner_archive.archive_type = 1} 与 {@code partner_supplier} 扩展表。 */
    SUPPLIER(
            PartnerArchiveEnum.SUPPLIER_VALUE,
            "供应商",
            "partnerSupplier",
            "partnerSupplierCategory",
            DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER,
            BizOrderTypeEnum.PARTNER_SUPPLIER,
            "partner:supplier:query",
            "partner:supplier:detail",
            "partner:supplier:logQuery",
            "partner:supplier:attachmentQuery",
            "partner:supplier:attachmentList"
    ),

    /** 加工厂档案身份，映射 {@code partner_archive.archive_type = 2} 与 {@code partner_factory} 扩展表。 */
    FACTORY(
            PartnerArchiveEnum.FACTORY_VALUE,
            "加工厂",
            "partnerFactory",
            "partnerFactoryCategory",
            DataChangeLogBusinessTypeEnum.PARTNER_FACTORY,
            BizOrderTypeEnum.PARTNER_FACTORY,
            "partner:factory:query",
            "partner:factory:detail",
            "partner:factory:logQuery",
            null,
            null
    );

    /** 供应商身份持久化编码，对应 {@code archive_type = 1} 与 {@code category_type = 1}。 */
    public static final int SUPPLIER_VALUE = 1;

    /** 加工厂身份持久化编码，对应 {@code archive_type = 2} 与 {@code category_type = 2}。 */
    public static final int FACTORY_VALUE = 2;

    /** 往来单位停用状态编码。 */
    public static final int STATUS_DISABLED = 0;

    /** 往来单位启用状态编码。 */
    public static final int STATUS_ENABLED = 1;

    /** 往来单位布尔标志：否。 */
    public static final int FLAG_NO = 0;

    /** 往来单位布尔标志：是。 */
    public static final int FLAG_YES = 1;

    /** 持久化身份编码，1 表示供应商，2 表示加工厂。 */
    private final Integer value;

    /** 身份中文描述。 */
    private final String desc;

    /** 对应主档案的字段权限资源标识。 */
    private final String fieldResourceCode;

    /** 对应分类树的字段权限资源标识。 */
    private final String categoryFieldResourceCode;

    /** 对应数据变更审计的业务类型枚举。 */
    private final DataChangeLogBusinessTypeEnum auditBusinessType;

    /** 对应平台统一自动编号的业务单据类型枚举。 */
    private final BizOrderTypeEnum orderType;

    /** 对应主档案分页查询的操作权限码。 */
    private final String queryPermission;

    /** 对应主档案详情查询的操作权限码。 */
    private final String detailPermission;

    /** 对应主档案操作日志查询的操作权限码。 */
    private final String logQueryPermission;

    /** 对应供应商附件明细接口查询的操作权限码，加工厂无此子资源时为 {@code null}。 */
    private final String attachmentQueryPermission;

    /** 对应供应商附件列表页签入口的操作权限码，加工厂无此子资源时为 {@code null}。 */
    private final String attachmentListPermission;

    /**
     * 按持久化整数编码解析往来单位档案身份枚举。
     *
     * <p>执行流程：步骤一 -> 传入编码为空时直接返回 null ->
     * 步骤二 -> 遍历枚举项匹配持久化编码 -> 命中则返回对应身份，未命中返回 null。</p>
     *
     * @param value 数据库存储的身份编码
     * @return 匹配的身份枚举；未匹配时返回 {@code null}
     */
    public static PartnerArchiveEnum fromValue(Integer value) {
        if (value == null) {
            return null;
        }
        // 遍历全部已登记往来单位身份，按持久化编码精确匹配
        for (PartnerArchiveEnum item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        return null;
    }
}
