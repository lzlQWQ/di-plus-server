package com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 工序档案同源分页、部位右侧反查与全量导出共用查询参数。
 *
 * <p>表头筛选与排序通过 {@link PageParam.Headers} 登记静态白名单并联动字段查看权校验；
 * {@code scope} 仅在导出端点生效（{@code CURRENT} 按当前分类筛选，{@code ALL} 忽略左侧分类筛选）。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProcessEnums.RESOURCE_PROCESS_OPERATION,
        value = {
                "categoryName:categoryId",
                "groupName:groupId",
                "code",
                "name",
                "nameEn",
                "nameTw",
                "nameVi",
                "nameJa",
                "operationMark",
                "benchmarkPrice",
                "operationPrice",
                "price",
                "dozenPrice",
                "workHours",
                "inputPriceType",
                "sendType",
                "groupCompletion",
                "qtySource",
                "sortOrder",
                "status",
                "checkState",
                "checkByName:checkBy",
                "checkTime",
                "remark",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ProcessOperationQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 所属工序分类 ID 筛选。 */
    @Schema(description = "所属工序分类 ID")
    @SerializeAsString
    @Positive(message = "工序分类 ID 必须为正数")
    private Long categoryId;

    /** 选中分类时是否包含下级子分类（默认 false，仅查询当前分类）。 */
    @Schema(description = "是否包含子分类")
    private Boolean includeChildren;

    /** 所属工序组 ID 集合筛选。 */
    @Schema(description = "所属工序组 ID 列表")
    @SerializeElementsAsString
    private List<@Positive(message = "工序组 ID 必须为正数") Long> groupIds;

    /** 关联部位 ID 筛选（同时复用于部位档案右侧只读关联工序反查）。 */
    @Schema(description = "关联部位 ID")
    @SerializeAsString
    @Positive(message = "部位 ID 必须为正数")
    private Long partId;

    /** 综合模糊关键词（匹配编码、名称、工序代码）。 */
    @Schema(description = "关键词")
    @Size(max = 200, message = "关键词最多 200 字符")
    private String keyword;

    /** 工序编码模糊筛选。 */
    @Schema(description = "工序编码")
    @Size(max = 64, message = "工序编码最多 64 字符")
    private String code;

    /** 工序名称模糊筛选。 */
    @Schema(description = "工序名称")
    @Size(max = 200, message = "工序名称最多 200 字符")
    private String name;

    /**
     * 启停状态筛选（0 停用、1 启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @CheckEnum(value = ProcessEnums.EnableStatus.class, message = "启停状态取值不合法")
    private Integer status;

    /**
     * 审核状态筛选（0 未审核、1 已审核）。
     *
     * @see ProcessEnums.CheckState
     */
    @Schema(description = "审核状态：0未审核、1已审核")
    @CheckEnum(value = ProcessEnums.CheckState.class, message = "审核状态取值不合法")
    private Integer checkState;

    /**
     * 导出范围（仅导出端点有效：{@code CURRENT} 当前分类筛选，{@code ALL} 忽略左侧分类全量导出）。
     *
     * @see ProcessEnums#EXPORT_SCOPE_CURRENT
     * @see ProcessEnums#EXPORT_SCOPE_ALL
     */
    @Schema(description = "导出范围：CURRENT当前分类、ALL全部导出")
    @Size(max = 16, message = "导出范围取值不合法")
    private String scope;
}
