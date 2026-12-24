package com.diluxue.diplus.boot.module.business.process.operation.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 工序详情中关联部位有序展示轻项视图。
 *
 * <p>编码、名称与启停状态跨资源沿用 {@code processPart} 对应字段查看权，避免旁路泄露。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_PART, purpose = FieldResource.Purpose.OUTPUT)
public class ProcessOperationPartItemVO {

    /** 部位主键 ID。 */
    @Schema(description = "部位主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 部位编码（跨资源沿用 {@code processPart.code} 查看权）。 */
    @Schema(description = "部位编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 部位名称（跨资源沿用 {@code processPart.name} 查看权）。 */
    @Schema(description = "部位名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /**
     * 部位启停状态（0 停用、1 启用；跨资源沿用 {@code processPart.status} 查看权）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "部位启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private Integer status;
}
