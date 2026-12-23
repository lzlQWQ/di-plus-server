package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * 加工厂生产线编辑与删除共用请求参数。
 *
 * <p>编辑端点支持批量修改已有行以及混合新增行（新增行无 {@code id}/{@code version}，服务层另验新建操作权与必填字段权）；
 * 删除端点仅接收行定位 {@code id} 与 {@code version}，拒绝夹带业务变更字段。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY_LINE, purpose = FieldResource.Purpose.UPDATE)
public class PartnerFactoryLineUpdateDTO {

    /** 所属加工厂档案主键 ID。 */
    @Schema(description = "所属加工厂档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂档案主键 ID 不能为空")
    @Positive(message = "所属加工厂档案主键 ID 必须为正数")
    private Long archiveId;

    /** 所属加工厂主表乐观锁版本号。 */
    @Schema(description = "所属加工厂主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂主表版本号不能为空")
    @PositiveOrZero(message = "所属加工厂主表版本号不能小于 0")
    private Integer version;

    /** 所属加工厂扩展表乐观锁版本号。 */
    @Schema(description = "所属加工厂扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂扩展表版本号不能为空")
    @PositiveOrZero(message = "所属加工厂扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 待处理的生产线明细行列表。 */
    @Schema(description = "生产线明细行列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "生产线明细不能为空")
    @Size(max = PartnerFactoryEnum.MAX_BATCH_SIZE, message = "单次最多提交 200 条生产线")
    @Valid
    private List<@NotNull(message = "生产线明细行不能为空") Row> rows;

    /**
     * 加工厂生产线编辑与删除单行参数，在可写业务属性基础上增加行主键与乐观锁版本号。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class Row extends PartnerFactoryLineAddDTO.Row {

        /** 生产线主键 ID；编辑已有行与删除必填，混合新增行时为空。 */
        @Schema(description = "生产线主键 ID")
        @SerializeAsString
        @Positive(message = "生产线主键 ID 必须为正数")
        private Long id;

        /** 生产线乐观锁版本号；编辑已有行与删除必填。 */
        @Schema(description = "生产线乐观锁版本号")
        @PositiveOrZero(message = "生产线版本号不能小于 0")
        private Integer version;
    }
}
