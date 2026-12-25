package com.diluxue.diplus.boot.module.business.process.group.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工序组档案分页与全量筛选导出共用查询参数。
 *
 * <p>表头筛选与排序通过 {@link PageParam.Headers} 登记静态白名单并联动 {@code processGroup} 字段查看权校验。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProcessEnums.RESOURCE_PROCESS_GROUP,
        value = {
                "code",
                "name",
                "nameEn",
                "nameTw",
                "nameVi",
                "nameJa",
                "type",
                "sortOrder",
                "isHanging",
                "isDefaultGroupDefaultOp",
                "logisticsPoint",
                "isSewingPrice",
                "remark",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ProcessGroupQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 综合模糊关键词（匹配编码、名称、英文名称）。 */
    @Schema(description = "关键词")
    @Size(max = 100, message = "关键词最多 100 字符")
    private String keyword;

    /** 工序组编码模糊筛选。 */
    @Schema(description = "工序组编码")
    @Size(max = 64, message = "工序组编码最多 64 字符")
    private String code;

    /** 工序组名称模糊筛选。 */
    @Schema(description = "工序组名称")
    @Size(max = 100, message = "工序组名称最多 100 字符")
    private String name;

    /**
     * 工序组类型精确筛选（1 裁剪、2 车缝、3 尾部）。
     *
     * @see ProcessEnums.GroupType
     */
    @Schema(description = "工序组类型：1裁剪、2车缝、3尾部")
    @CheckEnum(value = ProcessEnums.GroupType.class, message = "工序组类型取值不合法")
    private Integer type;

    /**
     * 物流点精确筛选（0–5）。
     *
     * @see ProcessEnums.LogisticsPoint
     */
    @Schema(description = "物流点：0模板、1零部件、2充绒、3无线外、4压标、5组装")
    @CheckEnum(value = ProcessEnums.LogisticsPoint.class, message = "物流点取值不合法")
    private Integer logisticsPoint;
}
