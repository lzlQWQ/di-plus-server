package com.diluxue.diplus.boot.module.business.material.item.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 面辅料档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialItem", value = {"id:", "code", "imageIds", "name", "categoryId", "specifications", "colors", "composition", "gramWeight", "fabricWidth", "shrinkWarp", "shrinkWeft", "lossRate", "purchaseUnitId", "processUnitId", "supplierName", "supplierCode", "costPrice", "purchasePrice", "netPrice", "minOrder", "leadDays", "safetyStock", "attachmentIds", "remark", "changeState", "disabledFlag", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class MaterialItemQueryDTO extends PageParam {
    /** 物料编码片段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 80)
    private String code;

    /** 物料名称片段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String name;

    /** 供应商主档编码片段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String supplierArchiveCode;

    /** 供应商主档名称片段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String supplierArchiveName;

    /** 当前主供方。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long supplierId;

    /** 曾经转出的供方。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long formerSupplierId;

    /** 采购指定供方的有效可供范围。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long supplyArchiveId;

    /** 规范库为真，待整理为假，未指定保留原库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean normalized;

    /** 规范一级名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String firstName;

    /** 规范二级标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long srmCategoryId;

    /** 凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long voucherSubjectId;

    /** 绑定款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long bindItemId;

    /** 成衣分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long clothingCategoryId;

    /** 适用客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long customerId;

    /** 是否需要校验并追加档案来源筛选条件。 */
    public boolean hasLinkFilters() {
        return customerId != null || bindItemId != null || voucherSubjectId != null || clothingCategoryId != null;
    }

    /** 动态筛选，JSON 对象，按字段编码指定字符串数组。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String extensionFilter;


    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 在当前授权仓库内按库位名称检索。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "货位名称最多 100 字符")
    private String locationName;

    /** 精确分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long categoryId;

    /** 是否已上传物料图片。 */
    private Boolean hasImage;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<MaterialItemEntity> toWrapper(boolean supplierVisible) {
        if (!supplierVisible && ((getHeaderSort() != null && "supplierName".equals(getHeaderSort().getField()))
                || (getHeaderFilters() != null && getHeaderFilters().stream().anyMatch(f -> "supplierName".equals(f.getField()))))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((StringUtils.isNotBlank(code) && !fields.canView("materialItem", "code"))
                || (StringUtils.isNotBlank(name) && !fields.canView("materialItem", "name"))
                || (disabledFlag != null && !fields.canView("materialItem", "disabledFlag"))
                || (categoryId != null && !fields.canView("materialItem", "categoryId"))
                || (hasImage != null && !fields.canView("materialItem", "imageIds"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<MaterialItemEntity> wrapper = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .like(StringUtils.isNotBlank(code), MaterialItemEntity::getCode, StringUtils.strip(code))
                .like(StringUtils.isNotBlank(name), MaterialItemEntity::getName, StringUtils.strip(name))
                .eq(disabledFlag != null, MaterialItemEntity::getDisabledFlag, disabledFlag)
                .eq(categoryId != null, MaterialItemEntity::getCategoryId, categoryId)
                .isNotNull(Boolean.TRUE.equals(hasImage), MaterialItemEntity::getImageIds)
                .isNull(Boolean.FALSE.equals(hasImage), MaterialItemEntity::getImageIds);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<MaterialItemEntity, ?>>ofEntries(
                Map.entry("id", MaterialItemEntity::getId),
                Map.entry("code", MaterialItemEntity::getCode),
                Map.entry("imageIds", MaterialItemEntity::getImageIds),
                Map.entry("name", MaterialItemEntity::getName),
                Map.entry("specifications", MaterialItemEntity::getSpecifications),
                Map.entry("colors", MaterialItemEntity::getColors),
                Map.entry("composition", MaterialItemEntity::getComposition),
                Map.entry("gramWeight", MaterialItemEntity::getGramWeight),
                Map.entry("fabricWidth", MaterialItemEntity::getFabricWidth),
                Map.entry("shrinkWarp", MaterialItemEntity::getShrinkWarp),
                Map.entry("shrinkWeft", MaterialItemEntity::getShrinkWeft),
                Map.entry("lossRate", MaterialItemEntity::getLossRate),
                Map.entry("supplierName", MaterialItemEntity::getSupplierName),
                Map.entry("supplierCode", MaterialItemEntity::getSupplierCode),
                Map.entry("costPrice", MaterialItemEntity::getCostPrice),
                Map.entry("purchasePrice", MaterialItemEntity::getPurchasePrice),
                Map.entry("netPrice", MaterialItemEntity::getNetPrice),
                Map.entry("minOrder", MaterialItemEntity::getMinOrder),
                Map.entry("leadDays", MaterialItemEntity::getLeadDays),
                Map.entry("safetyStock", MaterialItemEntity::getSafetyStock),
                Map.entry("attachmentIds", MaterialItemEntity::getAttachmentIds),
                Map.entry("remark", MaterialItemEntity::getRemark),
                Map.entry("disabledFlag", MaterialItemEntity::getDisabledFlag),
                Map.entry("changeState", MaterialItemEntity::getChangeState),
                Map.entry("createTime", MaterialItemEntity::getCreateTime),
                Map.entry("updateTime", MaterialItemEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("code", "name", "composition", "supplierName", "supplierCode", "remark").stream()
                    .filter(key -> supplierVisible || !"supplierName".equals(key))
                    .filter(key -> fields.canView("materialItem", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty() && !fields.canView("materialItem", "supplierName")) wrapper.isNull(MaterialItemEntity::getId);
            else wrapper.and(group -> {
                visible.forEach(column -> group.or().like(column, term));
                if (!supplierVisible && fields.canView("materialItem", "supplierName")) {
                    group.or(manual -> manual.isNull(MaterialItemEntity::getSupplierId).like(MaterialItemEntity::getSupplierName, term));
                }
            });
        }
        // 图片按是否关联文件筛选，不对 JSON 文件编号执行模糊查询。
        PageUtil.validateHeaders(this);
        if (super.getHeaderFilters() != null) {
            for (var filter : super.getHeaderFilters()) {
                if ("imageIds".equals(filter.getField())) {
                    if ("有图".equals(filter.getValue())) wrapper.isNotNull(MaterialItemEntity::getImageIds);
                    else if ("无图".equals(filter.getValue())) wrapper.isNull(MaterialItemEntity::getImageIds);
                    else wrapper.isNull(MaterialItemEntity::getId);
                }
            }
            // 其余授权列继续走公共表头逻辑。
            super.setHeaderFilters(super.getHeaderFilters().stream().filter(f -> !"imageIds".equals(f.getField())).toList());
        }
        // 采购、工艺单位与分类按当前可见名称查排，主键仍仅用于保存及精确关联。
        var labels = new java.util.HashMap<>(MaterialConversionQueryDTO.ITEM_UNIT_COLUMNS);
        // 与表格中文名称保持一致，只允许头部注册过且可见的申请状态参与筛选。
        labels.put("changeState", "CASE material_item.change_state WHEN 'PENDING' THEN '待审核' "
                + "WHEN 'APPROVED' THEN '已审核' WHEN 'REVOKED' THEN '已撤销' ELSE '—' END");
        if ((getHeaderSort() != null && "categoryId".equals(getHeaderSort().getField()))
                || (getHeaderFilters() != null && getHeaderFilters().stream().anyMatch(f -> "categoryId".equals(f.getField())))) {
            // 分类目录共享，表头与 useCatalogNames 均只组合已授权的编码和名称。
            boolean code = fields.canView("materialCategory", "code");
            boolean name = fields.canView("materialCategory", "name");
            if ((!code && !name) || !StpAdminUtil.hasPermission("material:category:query")) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
            String label = code && name ? "CONCAT_WS(' · ', c.code, c.name)" : code ? "c.code" : "c.name";
            labels.put("categoryId", "(SELECT " + label + " FROM material_category c WHERE c.id=material_item.category_id AND c.deleted=0)");
        }
        return PageUtil.applyHeaders(this, wrapper, columns, labels)
                .orderByDesc(MaterialItemEntity::getCreateTime, MaterialItemEntity::getId);
    }
}
