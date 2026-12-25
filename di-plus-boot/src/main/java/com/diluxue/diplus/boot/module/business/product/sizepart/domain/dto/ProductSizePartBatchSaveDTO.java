package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 尺寸部位整分类矩阵原子保存请求参数（{@code PUT /admin/product/size-part/batch}）。
 *
 * <p>顶层通过 {@code submittedFields} + setter 跟踪 {@code baseSizeId} 与 {@code detailSkipFlag} 提交状态，
 * 明细行通过 {@link ProductSizePartBatchRowDTO} 逐行跟踪提交字段并按字段权限合并；
 * 同时支持 {@code deleteItems} 标记待删行在单事务内原子落库。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartBatchSaveDTO {

    /** 所属尺寸部位分类 ID（必填）。 */
    @Schema(description = "所属尺寸部位分类 ID")
    @SerializeAsString
    @NotNull(message = "尺寸部位分类 ID 不能为空")
    @Positive(message = "尺寸部位分类 ID 必须为正数")
    private Long categoryId;

    /** 分类期望乐观锁版本号（必填）。 */
    @Schema(description = "分类乐观锁版本号")
    @NotNull(message = "分类版本号不能为空")
    @PositiveOrZero(message = "分类版本号不能小于 0")
    private Integer categoryVersion;

    /** 记录顶层分类配置字段的实际提交集合，区分省略与显式清空，不接受客户端伪造。 */
    @JsonIgnore
    private final Set<String> submittedFields = new HashSet<>();

    /** 分类基准尺码 ID（提交时支持显式清空为 null）。 */
    @Schema(description = "基准尺码 ID")
    @SerializeAsString
    @Positive(message = "基准尺码 ID 必须为正数")
    private Long baseSizeId;

    /**
     * 是否开启明细跳码（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否开启明细跳码：0否、1是")
    @Min(value = 0, message = "是否开启明细跳码取值不合法")
    @Max(value = 1, message = "是否开启明细跳码取值不合法")
    private Integer detailSkipFlag;

    /** 本次新增与修改的尺寸部位行列表（无 id 为新增行，有 id 与 version 为修改行）。 */
    @Schema(description = "新增与修改的尺寸部位行列表")
    @Valid
    @Size(max = ProductArchiveEnums.MAX_IMPORT_ROWS, message = "单次保存最多支持 1000 行尺寸部位")
    private List<ProductSizePartBatchRowDTO> rows;

    /** 矩阵内标记待删除的尺寸部位定位列表（带版本，与独立删除复用同一内部逻辑）。 */
    @Schema(description = "待删除的尺寸部位定位列表")
    @Valid
    @Size(max = ProductArchiveEnums.MAX_BATCH_SIZE, message = "单次保存最多支持删除 200 行尺寸部位")
    private List<ProductSizePartActionDTO.Item> deleteItems;

    /**
     * 记录基准尺码字段已由请求显式提交（包含显式清空为 {@code null}）。
     *
     * <p>执行流程：步骤一 -> 登记 baseSizeId 至 submittedFields -> 步骤二 -> 写入字段值。</p>
     *
     * @param baseSizeId 基准尺码 ID
     */
    public void setBaseSizeId(Long baseSizeId) {
        this.submittedFields.add("baseSizeId");
        this.baseSizeId = baseSizeId;
    }

    /**
     * 记录明细跳码开关字段已由请求显式提交。
     *
     * <p>执行流程：步骤一 -> 登记 detailSkipFlag 至 submittedFields -> 步骤二 -> 写入字段值。</p>
     *
     * @param detailSkipFlag 是否开启明细跳码
     */
    public void setDetailSkipFlag(Integer detailSkipFlag) {
        this.submittedFields.add("detailSkipFlag");
        this.detailSkipFlag = detailSkipFlag;
    }

    /**
     * 判断指定顶层分类配置字段是否在本次请求中被显式提交。
     *
     * <p>执行流程：步骤一 -> 检查字段名是否存在于 submittedFields 集合中。</p>
     *
     * @param field 字段属性名
     * @return 已显式提交返回 {@code true}
     */
    public boolean isSubmitted(String field) {
        return this.submittedFields.contains(field);
    }
}
