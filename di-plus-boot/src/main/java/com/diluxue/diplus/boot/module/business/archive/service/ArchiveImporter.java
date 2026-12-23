package com.diluxue.diplus.boot.module.business.archive.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.archive.dao.ArchiveImportDao;
import com.diluxue.diplus.boot.module.business.archive.domain.dto.ArchiveImportDTO;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.colorcategory.dao.ProductColorCategoryDao;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity.ProductColorCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import jakarta.annotation.Resource;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * 复用公共 Excel 导入器，集中核对建档权限、原始编码、字典和关联范围。
 * @author Codex
 * @since 2026/12/23
 */
public abstract class ArchiveImporter<T> extends AbstractExcelImporter<ArchiveImportDTO, T> {
    @Resource private FieldAccess fields;
    @Resource private DataScopeOperations scopes;
    @Resource private ArchiveImportDao conflicts;
    @Resource private ProductCategoryDao categories;
    @Resource private ProductColorCategoryDao colorCategories;
    @Resource private ProductSizeGroupDao groups;
    @Resource private MaterialCategoryDao materials;
    @Resource private DictDataDao dictionaries;
    private final BizOrderTypeEnum type;
    private final String resource;
    private final String permission;

    /** 每个具体导入器固定业务目标，客户端不可切换表或授权资源。 */
    protected ArchiveImporter(Validator validator, BizOrderTypeEnum type, String resource, String permission) {
        super(validator);
        this.type = type;
        this.resource = resource;
        this.permission = permission;
    }

    @Override
    protected Class<ArchiveImportDTO> inputType() {
        return ArchiveImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return type.getLabel() + "基础档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增档案。编码列请用文本格式，保留前导零。留空自动生成，旧编码无需符合通用单号格式。",
                "引用的分类和尺码组必须已建档。面辅料的计量单位同时用于采购和工艺，建档后可分别调整。");
    }

    /** 仅显示当前业务需要的列。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        var list = new ArrayList<ExcelImportTemplateColumnBO>();
        list.add(ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").formatDescription("文本，留空自动生成").build());
        list.add(ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").build());
        String title = switch (type) {
            case MATERIAL_CATEGORY, PRODUCT_CATEGORY, PRODUCT_COLOR_CATEGORY -> "上级分类编码";
            case PRODUCT_COLOR, MATERIAL_ITEM -> "分类编码";
            case PRODUCT_SIZE -> "尺码组编码";
            default -> null;
        };
        if (title != null) list.add(ExcelImportTemplateColumnBO.builder().fieldName("parentCode").title(title)
                .formatDescription(parentRequired() ? "必填，已建档" : "可选，留空为根分类").build());
        if (type == BizOrderTypeEnum.MATERIAL_CATEGORY) list.add(ExcelImportTemplateColumnBO.builder()
                .fieldName("kind").title("物料类型").formatDescription("必填，字典显示名称").build());
        if (type == BizOrderTypeEnum.MATERIAL_ITEM) list.add(ExcelImportTemplateColumnBO.builder()
                .fieldName("unit").title("计量单位").formatDescription("必填，字典显示名称").build());
        return list;
    }

    private boolean parentRequired() {
        return type == BizOrderTypeEnum.PRODUCT_COLOR || type == BizOrderTypeEnum.PRODUCT_SIZE || type == BizOrderTypeEnum.MATERIAL_ITEM;
    }

    /** 模板、上传和修正重传使用一致的新增授权。 */
    @Override
    protected void checkAccess() {
        requireAction(permission + ":add");
        fields.requireEdit(resource, "name");
        if (type == BizOrderTypeEnum.MATERIAL_CATEGORY) fields.requireEdit(resource, "kindId");
        if (type == BizOrderTypeEnum.MATERIAL_ITEM) {
            fields.requireEdit(resource, "purchaseUnitId");
            fields.requireEdit(resource, "processUnitId");
        }
    }

    private void requireAction(String action) {
        if (Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())) return;
        var granted = RequestUtil.getUserPermission();
        if (granted == null || granted.getPermissionList() == null || !granted.getPermissionList().contains(action)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /** 执行流程：按行保留原文，批量查询现存键，再汇总全部冲突行。 */
    @Override
    protected List<T> validateAndConvert(List<ExcelImportRowDTO<ArchiveImportDTO>> rows, ExcelImportErrors errors) {
        var parents = new HashSet<String>();
        var labels = new HashSet<String>();
        for (var source : rows) {
            var row = source.getData();
            if (StringUtils.isNotBlank(row.getCode())) fields.requireEdit(resource, "code");
            if (StringUtils.isNotBlank(row.getParentCode())) parents.add(row.getParentCode().strip());
            if (StringUtils.isNotBlank(row.getName())) labels.add(row.getName().strip());
        }
        Map<Long, Long> kinds = new HashMap<>();
        var links = resolve(parents, kinds);
        Map<String, Long> options = new HashMap<>();
        if (type == BizOrderTypeEnum.MATERIAL_ITEM || type == BizOrderTypeEnum.MATERIAL_CATEGORY) {
            String dict = type == BizOrderTypeEnum.MATERIAL_ITEM ? "product_unit" : "material_kind";
            for (var value : dictionaries.getAll()) {
                if (dict.equals(value.getDictCode()) && Boolean.FALSE.equals(value.getDisabledFlag())
                        && Boolean.FALSE.equals(value.getDictDisabledFlag())) options.put(value.getDataLabel(), value.getId());
            }
        }
        Map<String, List<Integer>> codes = new HashMap<>();
        Map<String, List<Integer>> names = new HashMap<>();
        List<T> ready = new ArrayList<>(rows.size());
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            String code = StringUtils.stripToNull(row.getCode());
            String name = StringUtils.stripToNull(row.getName());
            String parent = StringUtils.stripToNull(row.getParentCode());
            Long id = links.get(parent);
            if ((parentRequired() || parent != null) && id == null) errors.add(line, "parentCode", "请填写可用的上级或所属档案编码");
            Long option = null;
            if (type == BizOrderTypeEnum.MATERIAL_CATEGORY) {
                option = options.get(StringUtils.stripToNull(row.getKind()));
                if (option == null || (id != null && !option.equals(kinds.get(id)))) errors.add(line, "kind", "请选择有效且与上级相同的物料类型");
                if (name != null) names.computeIfAbsent((id == null ? 0L : id) + ":" + name, k -> new ArrayList<>()).add(line);
                if (StringUtils.length(name) > 100) errors.add(line, "name", "分类名称最多 100 字符");
            }
            if (type == BizOrderTypeEnum.MATERIAL_ITEM) {
                option = options.get(StringUtils.stripToNull(row.getUnit()));
                if (option == null) errors.add(line, "unit", "请填写启用的计量单位名称");
            }
            if (code != null) {
                int max = type == BizOrderTypeEnum.MATERIAL_CATEGORY ? 32 : type == BizOrderTypeEnum.MATERIAL_ITEM ? 80 : 64;
                if (code.length() > max) errors.add(line, "code", "编码最多 " + max + " 字符");
                String k = type == BizOrderTypeEnum.PRODUCT_SIZE ? id + ":" + code : code;
                codes.computeIfAbsent(k, ignored -> new ArrayList<>()).add(line);
            }
            ready.add(prepare(code, name, id, option));
        }
        if (!codes.isEmpty()) duplicates(codes, new HashSet<>(conflicts.occupied(type, codes.keySet())), "code", errors);
        if (!names.isEmpty()) duplicates(names, new HashSet<>(conflicts.siblings(labels)), "name", errors);
        return ready;
    }

    private void duplicates(Map<String, List<Integer>> batches, Set<String> existing, String field, ExcelImportErrors errors) {
        batches.forEach((key, lines) -> {
            if (lines.size() > 1 || existing.contains(key)) {
                for (int line : lines) errors.add(line, field, "批内重复或已被占用");
            }
        });
    }

    /** 执行流程：当前账号必须能写入关联字段，并能在原数据范围查看来源编码。 */
    private Map<String, Long> resolve(Set<String> keys, Map<Long, Long> kinds) {
        Map<String, Long> ids = new HashMap<>();
        if (keys.isEmpty()) return ids;
        fields.requireEdit(resource, parentRequired() ? type == BizOrderTypeEnum.PRODUCT_SIZE ? "groupId" : "categoryId" : "parentId");
        switch (type) {
            case PRODUCT_CATEGORY -> {
                requireSource("productCategory", "product:category:query");
                categories.selectList(scopes.query(Wrappers.lambdaQuery(ProductCategoryEntity.class).in(ProductCategoryEntity::getCode, keys),
                        DataScopeTypeEnum.PRODUCT_CATEGORY, ProductCategoryEntity::getDepartmentId)).forEach(v -> ids.put(v.getCode(), v.getId()));
            }
            case PRODUCT_COLOR_CATEGORY, PRODUCT_COLOR -> {
                requireSource("productColorCategory", "product:color:query");
                colorCategories.selectList(scopes.query(Wrappers.lambdaQuery(ProductColorCategoryEntity.class).in(ProductColorCategoryEntity::getCode, keys),
                        DataScopeTypeEnum.PRODUCT_COLOR_CATEGORY, ProductColorCategoryEntity::getDepartmentId)).forEach(v -> ids.put(v.getCode(), v.getId()));
            }
            case PRODUCT_SIZE -> {
                requireSource("productSizeGroup", "product:sizeGroup:query");
                groups.selectList(scopes.query(Wrappers.lambdaQuery(ProductSizeGroupEntity.class).in(ProductSizeGroupEntity::getCode, keys)
                        .eq(ProductSizeGroupEntity::getDisabledFlag, false), DataScopeTypeEnum.PRODUCT_SIZE_GROUP, ProductSizeGroupEntity::getDepartmentId))
                        .forEach(v -> ids.put(v.getCode(), v.getId()));
            }
            case MATERIAL_CATEGORY, MATERIAL_ITEM -> {
                requireSource("materialCategory", "material:category:query");
                materials.selectList(Wrappers.lambdaQuery(MaterialCategoryEntity.class).in(MaterialCategoryEntity::getCode, keys)
                        .eq(MaterialCategoryEntity::getDisabledFlag, false)).forEach(v -> {
                            ids.put(v.getCode(), v.getId());
                            kinds.put(v.getId(), v.getKindId());
                        });
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR);
        }
        return ids;
    }

    private void requireSource(String source, String permissionCode) {
        requireAction(permissionCode);
        if (!fields.canView(source, "code")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }

    /** 只接收解析后的服务端关联标识。 */
    protected abstract T prepare(String code, String name, Long parent, Long option);
}
