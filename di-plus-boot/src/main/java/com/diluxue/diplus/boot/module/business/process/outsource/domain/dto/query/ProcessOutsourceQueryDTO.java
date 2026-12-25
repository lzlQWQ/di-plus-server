package com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 外发工序分页与全量筛选导出共用查询参数。
 *
 * <p>表头过滤与排序受 {@link PageParam.Headers} 白名单与实时字段查看权限双重约束；
 * 左侧固定 3 类加工类型通过 {@code outsourceType} 筛选，默认按创建时间与主键降序排列。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE,
        value = {
                "outsourceType",
                "code",
                "name",
                "factoryTypeName:factoryTypeId",
                "sendType",
                "price",
                "businessType",
                "specialProcessType",
                "status",
                "isOutsourceCut",
                "isWholeSew",
                "isWholeOutsource",
                "backBySecondCard",
                "isOutsourcingIn",
                "isScanInFilter",
                "defaultQuote",
                "defaultItemQuote",
                "defaultOrderQuote",
                "remark",
                "createByName:createBy",
                "updateByName:updateBy",
                "createTime",
                "updateTime"
        }
)
public class ProcessOutsourceQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /**
     * 加工类型筛选（2 裁片加工、4 外发加工、6 面料加工）。
     *
     * @see ProcessEnums.OutsourceType
     */
    @Schema(description = "加工类型：2裁片加工、4外发加工、6面料加工")
    private Integer outsourceType;

    /** 综合模糊搜索词（匹配编码或名称）。 */
    @Schema(description = "关键字")
    @Size(max = 100, message = "关键字最多 100 字符")
    private String keyword;

    /** 外发工序编码模糊筛选。 */
    @Schema(description = "编码")
    @Size(max = 64, message = "编码筛选最多 64 字符")
    private String code;

    /** 外发工序名称模糊筛选。 */
    @Schema(description = "名称")
    @Size(max = 100, message = "名称筛选最多 100 字符")
    private String name;

    /** 加工厂分类字典项 ID 精确筛选。 */
    @Schema(description = "加工厂分类 ID")
    @SerializeAsString
    @Positive(message = "加工厂分类 ID 必须为正数")
    private Long factoryTypeId;

    /**
     * 交接点精确筛选（1–6）。
     *
     * @see ProcessEnums.OutsourceSendType
     */
    @Schema(description = "交接点：1裁床、2裁片加工、3车缝、4外发加工、5尾部、6面料加工")
    private Integer sendType;

    /**
     * 业务类型精确筛选（1–6）。
     *
     * @see ProcessEnums.OutsourceBusinessType
     */
    @Schema(description = "业务类型：1印花、2绣花、3水洗、4特殊工艺、5生成生产订单、6生成面料生产订单")
    private Integer businessType;

    /**
     * 启停状态筛选（0 停用，1 启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    @Schema(description = "启停状态：0停用、1启用")
    @Min(value = 0, message = "启停状态取值不合法")
    @Max(value = 1, message = "启停状态取值不合法")
    private Integer status;
}
