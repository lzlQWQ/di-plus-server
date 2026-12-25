package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 尺寸部位分类受控变更摘要日志视图对象（业务类型 105）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class ProductSizePartCategoryLogVO {

    /** 变更日志主键 ID。 */
    @Schema(description = "日志主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属尺寸部位分类主键 ID。 */
    @Schema(description = "尺寸部位分类主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long targetDataId;

    /**
     * 审计业务类型编码，固定为尺寸部位分类（105）。
     *
     * @see DataChangeLogBusinessTypeEnum#PRODUCT_SIZE_PART_CATEGORY
     */
    @Schema(description = "审计业务类型编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer businessType;

    /**
     * 变更动作编码。
     *
     * @see DataChangeLogActionEnum
     */
    @Schema(description = "变更动作编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer changeAction;

    /** 变更来源编码。 */
    @Schema(description = "变更来源编码")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sourceType;

    /** 操作发生时间。 */
    @Schema(description = "操作发生时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime occurTime;

    /** 日志创建时间。 */
    @Schema(description = "日志创建时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 中文业务操作名称。 */
    @Schema(description = "操作名称")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String operation;

    /** 变更摘要文案。 */
    @Schema(description = "变更摘要")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String changeSummary;

    /** 操作人用户主键（普通用户置空，仅超级管理员可见）。 */
    @Schema(description = "操作人用户 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long operatorUserId;

    /** 操作人姓名（跨资源映射 {@code systemUser.realName}）。 */
    @Schema(description = "操作人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "systemUser", value = "realName")
    private String operatorUserName;
}
