package com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * 码制翻译分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "productSizeTranslate", name = "码制翻译", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSizeTranslateVO implements PageDesignService.Row, UserService.AuditRow {

    /** 参数主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 尺码编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码编码", editable = true, order = 1)
    private String sizeCode;

    /** 译文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "译文", editable = true, order = 2)
    private String translation;

    /** 保留数字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保留数字", editable = true, order = 3)
    private Boolean addNumber;

    /** 加服饰备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加服饰备注", editable = true, order = 4)
    private Boolean addClothingNotes;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 5)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 6)
    private LocalDateTime updateTime;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 42)
    private Long updateBy;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 新增填写权与编辑权独立。 */
    @FieldResource(value = "productSizeTranslateCreate", name = "码制翻译·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 尺码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码编码", editable = true, order = 101)
        private Boolean sizeCode;

        /** 译文。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "译文", editable = true, order = 102)
        private Boolean translation;

        /** 保留数字。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保留数字", editable = true, order = 103)
        private Boolean addNumber;

        /** 加服饰备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加服饰备注", editable = true, order = 104)
        private Boolean addClothingNotes;
    }

    /** 计算结果只在校验完整输入来源和全部参与字段后生成。 */
    public record Result(String translation) {}
}
