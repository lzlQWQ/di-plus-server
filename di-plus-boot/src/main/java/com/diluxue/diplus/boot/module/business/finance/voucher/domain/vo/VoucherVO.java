package com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享入口先按类别、来源和列授权投影，再交给统一序列化。 */
public record VoucherVO(@JsonValue Map<String,Object> fields) {
    /** 已授权的凭证或配置分页。 */
    public record Listing(long total, List<VoucherVO> list) {}
    /** 已授权的操作摘要。 */
    public record History(LocalDateTime occurTime, String operation) {}
    /** 仅由已审核的凭证科目构建，主键不作为显示文本。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Subject(String id, Integer version, String number, String name, String parentId) {}

    /** 记账凭证。 */
    @FieldResource(value = "financeVoucher", name = "记账凭证", purpose = FieldResource.Purpose.OUTPUT)
    public static class Voucher {
        /** 编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        /** 本币合计。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币合计", editable = false, order = 5)
        private Boolean amount;
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = false, order = 6)
        private Boolean sourceType;
        /** 模拟上传次数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模拟上传次数", editable = false, order = 7)
        private Boolean attempts;
        /** 模拟失败原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模拟失败原因", editable = false, order = 8)
        private Boolean failure;
        /** 账套。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套", editable = true, order = 9)
        private Boolean bookId;
        /** 记账日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "记账日期", editable = true, order = 10)
        private Boolean date;
        /** 制证模板。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制证模板", editable = false, order = 11)
        private Boolean templateId;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = false, order = 12)
        private Boolean sourceId;
        /** 外来凭证号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外来凭证号", editable = false, order = 13)
        private Boolean externalNo;
        /** 摘要。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "摘要", editable = true, order = 14)
        private Boolean remark;
        /** 凭证分录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证分录", editable = true, order = 15)
        private Boolean lines;
        /** 科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "科目", editable = true, order = 16)
        private Boolean subjectId;
        /** 借方金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借方金额", editable = true, order = 17)
        private Boolean debit;
        /** 贷方金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贷方金额", editable = true, order = 18)
        private Boolean credit;
        /** 分录摘要。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分录摘要", editable = true, order = 19)
        private Boolean memo;
    }

    /** 记账凭证·新增。 */
    @FieldResource(value = "financeVoucherCreate", name = "记账凭证·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class VoucherCreate {
        /** 账套。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套", editable = true, order = 1)
        private Boolean bookId;
        /** 记账日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "记账日期", editable = true, order = 2)
        private Boolean date;
        /** 制证模板。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制证模板", editable = true, order = 3)
        private Boolean templateId;
        /** 来源单据。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 4)
        private Boolean sourceId;
        /** 外来凭证号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外来凭证号", editable = true, order = 5)
        private Boolean externalNo;
        /** 摘要。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "摘要", editable = true, order = 6)
        private Boolean remark;
        /** 凭证分录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证分录", editable = true, order = 7)
        private Boolean lines;
        /** 科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "科目", editable = true, order = 8)
        private Boolean subjectId;
        /** 借方金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借方金额", editable = true, order = 9)
        private Boolean debit;
        /** 贷方金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贷方金额", editable = true, order = 10)
        private Boolean credit;
        /** 分录摘要。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分录摘要", editable = true, order = 11)
        private Boolean memo;
    }

    /** 财务账套。 */
    @FieldResource(value = "financeBook", name = "财务账套", purpose = FieldResource.Purpose.OUTPUT)
    public static class Book {
        /** 编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        /** 账套名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套名称", editable = true, order = 5)
        private Boolean name;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    /** 财务账套·新增。 */
    @FieldResource(value = "financeBookCreate", name = "财务账套·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BookCreate {
        /** 账套名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套名称", editable = true, order = 1)
        private Boolean name;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 2)
        private Boolean remark;
    }

    /** 制证模板。 */
    @FieldResource(value = "financeTemplate", name = "制证模板", purpose = FieldResource.Purpose.OUTPUT)
    public static class Template {
        /** 编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        /** 模板名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板名称", editable = true, order = 5)
        private Boolean name;
        /** 账套。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套", editable = true, order = 6)
        private Boolean bookId;
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 7)
        private Boolean sourceType;
        /** 借方科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借方科目", editable = true, order = 8)
        private Boolean debitId;
        /** 贷方科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贷方科目", editable = true, order = 9)
        private Boolean creditId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
        /** 调价差额科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调价差额科目", editable = true, order = 11)
        private Boolean adjustmentId;
    }

    /** 制证模板·新增。 */
    @FieldResource(value = "financeTemplateCreate", name = "制证模板·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class TemplateCreate {
        /** 模板名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板名称", editable = true, order = 1)
        private Boolean name;
        /** 账套。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账套", editable = true, order = 2)
        private Boolean bookId;
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 3)
        private Boolean sourceType;
        /** 借方科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "借方科目", editable = true, order = 4)
        private Boolean debitId;
        /** 贷方科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贷方科目", editable = true, order = 5)
        private Boolean creditId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
        /** 调价差额科目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调价差额科目", editable = true, order = 7)
        private Boolean adjustmentId;
    }
}
