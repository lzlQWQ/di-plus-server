package com.diluxue.diplus.boot.module.business.finance.voucher.service;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import lombok.RequiredArgsConstructor;

/** 只允许从固定入口选择权限、动态列、编号与审计。 */
@RequiredArgsConstructor
public enum VoucherKind implements BaseEnum {
    /** 记账凭证。 */
    voucher("记账凭证", "financeVoucher", BizOrderTypeEnum.FINANCE_VOUCHER, DataChangeLogBusinessTypeEnum.FINANCE_VOUCHER),
    /** 公司共享账套。 */
    book("财务账套", "financeBook", BizOrderTypeEnum.FINANCE_BOOK, DataChangeLogBusinessTypeEnum.FINANCE_BOOK),
    /** 公司共享模板。 */
    template("制证模板", "financeTemplate", BizOrderTypeEnum.FINANCE_TEMPLATE, DataChangeLogBusinessTypeEnum.FINANCE_TEMPLATE);

    /** 审计操作名后缀。 */
    final String title;
    /** 页面设计和字段授权入口。 */
    final String resource;
    /** 单号前缀。 */
    final BizOrderTypeEnum numbering;
    /** 变更审计业务类型。 */
    final DataChangeLogBusinessTypeEnum audit;

    /** 入口枚举 -> 数据库存储类别。 */
    public String getValue() { return name(); }
    /** 入口枚举 -> 业务显示名。 */
    public String getDesc() { return title; }

    /** 凭证和配置的状态，上传仅模拟。 */
    @RequiredArgsConstructor
    public enum State implements BaseEnum {
        /** 未启用。 */ DISABLED("停用"),
        /** 可供凭证引用。 */ ENABLED("启用"),
        /** 可编辑。 */ DRAFT("草稿"),
        /** 可模拟上传。 */ APPROVED("已审核"),
        /** 可重试或撤销。 */ FAILED("模拟失败"),
        /** 已完成模拟。 */ UPLOADED("模拟已上传"),
        /** 终态。 */ VOID("作废");
        /** 状态描述。 */
        private final String label;
        /** 状态枚举 -> 持久化编码。 */
        public String getValue() { return name(); }
        /** 状态枚举 -> 业务状态。 */
        public String getDesc() { return label; }
    }
}
