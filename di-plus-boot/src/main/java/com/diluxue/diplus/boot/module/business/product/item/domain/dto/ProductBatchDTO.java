package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.util.List;

/** 批量操作只接收定位信息与目标值，既有明细在服务端合并。 */
@Data
public class ProductBatchDTO {
    /** 报价客户须为款号已关联的可见客户。 */
    @Positive @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long customerId;

    /** 同类同步时单独锁定并核对版本的来源款。 */
    @Valid
    private Row source;

    /** 指定同类款的非空文字快照列。未传时沿用单列复制，见 {@link PeerField}。 */
    @Size(min = 1, max = 13)
    private List<@NotBlank @Size(max = 32) String> peerFields;

    /** 仅列出可从同类款复制的文字字段，明确区分来源和目标，禁止动态属性路径。 */
    @Getter
    @RequiredArgsConstructor
    public enum PeerField implements BaseEnum {
        /** 设计说明。 */
        DESIGN_DESCRIPTION("designDescription", "设计说明", ProductItemEntity::getDesignDescription, ProductItemEntity::setDesignDescription),
        /** 主题。 */
        THEME("theme", "主题", ProductItemEntity::getTheme, ProductItemEntity::setTheme),
        /** 款号说明。 */
        DESCRIPTION("description", "款号说明", ProductItemEntity::getDescription, ProductItemEntity::setDescription),
        /** 英文名。 */
        NAME_EN("nameEn", "英文名", ProductItemEntity::getNameEn, ProductItemEntity::setNameEn),
        /** 繁体中文名。 */
        NAME_TW("nameTw", "繁体中文名", ProductItemEntity::getNameTw, ProductItemEntity::setNameTw),
        /** 越南语名。 */
        NAME_VI("nameVi", "越南语名", ProductItemEntity::getNameVi, ProductItemEntity::setNameVi),
        /** 日文名。 */
        NAME_JA("nameJa", "日文名", ProductItemEntity::getNameJa, ProductItemEntity::setNameJa),
        /** 成分说明一。 */
        COMPOSITION_1("composition1", "成分说明一", ProductItemEntity::getComposition1, ProductItemEntity::setComposition1),
        /** 成分说明二。 */
        COMPOSITION_2("composition2", "成分说明二", ProductItemEntity::getComposition2, ProductItemEntity::setComposition2),
        /** 成分说明三。 */
        COMPOSITION_3("composition3", "成分说明三", ProductItemEntity::getComposition3, ProductItemEntity::setComposition3),
        /** 洗涤说明。 */
        WASHING("washing", "洗涤说明", ProductItemEntity::getWashing, ProductItemEntity::setWashing),
        /** 执行标准。 */
        EXECUTION_STANDARD("executionStandard", "执行标准", ProductItemEntity::getExecutionStandard, ProductItemEntity::setExecutionStandard),
        /** 安全类别。 */
        SAFETY_CATEGORY("safetyCategory", "安全类别", ProductItemEntity::getSafetyCategory, ProductItemEntity::setSafetyCategory);

        /** 既有字段权限目录键。 */
        private final String value;
        /** 授权后可展示的来源缺值提示。 */
        private final String desc;
        /** 仅读取锁定来源的已授权列。 */
        private final Function<ProductItemEntity, String> read;
        /** 只修改目标副本，校验失败时不入库。 */
        private final BiConsumer<ProductItemEntity, String> write;
    }

    /** 生成款色时明确选择的已审颜色。 */
    @Size(min = 1, max = 100)
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> colorIds;

    /** 移类或申请生成时选定的分类。 */
    @SerializeAsString @Positive private Long categoryId;
    @Valid @NotEmpty @Size(max=500) private List<@NotNull Row> rows;

    @Data
    public static class Row {
        /** 单据或档案主键，跨端一律使用字符串。 */
        @SerializeAsString @NotNull @Positive private Long id;
        @NotNull @PositiveOrZero private Integer version;
        /** 批量绑定款图时使用的文件主键。 */
        @SerializeAsString @Positive private Long fileId;
        @Min(1) @Max(5) private Integer imageType;
        @Size(max=80) private String colorCode;
    }
}
