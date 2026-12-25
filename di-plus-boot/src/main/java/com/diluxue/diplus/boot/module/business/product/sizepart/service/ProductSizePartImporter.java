package com.diluxue.diplus.boot.module.business.product.sizepart.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.bo.ProductSizePartPreparedBO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartImportDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 尺寸部位档案 13 列同步 Excel 仅新增导入编排器。
 *
 * <p>固定 13 列表头，单批支持 1–1,000 行，仅新增导入；零写库完成分类编码映射、
 * 同分类编码批内与库内查重、4 位小数误差/跳码校验及非空列字段修改权核验，
 * 全部通过后委托 {@link ProductSizePartService#saveImported(List)} 单事务落库。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Component
public class ProductSizePartImporter extends AbstractExcelImporter<ProductSizePartImportDTO, ProductSizePartPreparedBO> {

    /** 模板下载文件名。 */
    private static final String TEMPLATE_FILE_NAME = "尺寸部位档案导入模板.xlsx";

    /** 允许的最大数值绝对值上限（对应 decimal(10,4)）。 */
    private static final BigDecimal MAX_DECIMAL_ABS = new BigDecimal("999999.9999");

    /** 固定 13 列模板定义。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("categoryCode").title("所属分类编码")
                    .formatDescription("必填，填写已存在的尺寸部位分类编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码")
                    .formatDescription("留空自动生成 ZP 编号；手填编码同分类内不可重复").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称")
                    .formatDescription("必填，最多 100 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("unit").title("单位")
                    .formatDescription("留空默认 cm，最多 50 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("measureMethod").title("测量方法")
                    .formatDescription("最多 200 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("positiveError").title("正误差")
                    .formatDescription("允许负值，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("negativeError").title("负误差")
                    .formatDescription("允许负值，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("errorText").title("误差文本")
                    .formatDescription("最多 100 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("permissibleTolerance").title("允许公差")
                    .formatDescription("最多 100 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("preSkipRule").title("前跳规则")
                    .formatDescription("允许负值，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nextSkipRule").title("后跳规则")
                    .formatDescription("允许负值，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("locationRemark").title("位置备注")
                    .formatDescription("最多 500 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("status").title("启用状态")
                    .options(Arrays.stream(ProductArchiveEnums.EnableStatus.values())
                            .map(ProductArchiveEnums.EnableStatus::getDesc).toList())
                    .formatDescription("填写 启用/停用 或 1/0，留空默认启用").build()
    );

    private final FieldAccess fieldAccess;
    private final ProductSizePartService productSizePartService;
    private final ProductSizePartCategoryDao productSizePartCategoryDao;
    private final ProductSizePartDao productSizePartDao;

    /**
     * 构造尺寸部位导入器并注入校验器、字段权限、事务服务及分类/部位 DAO。
     *
     * @param validator                  Jakarta 校验器
     * @param fieldAccess                字段权限注册表
     * @param productSizePartService     尺寸部位事务保存服务
     * @param productSizePartCategoryDao 尺寸部位分类数据访问对象
     * @param productSizePartDao         尺寸部位数据访问对象
     */
    public ProductSizePartImporter(Validator validator,
                                   FieldAccess fieldAccess,
                                   ProductSizePartService productSizePartService,
                                   ProductSizePartCategoryDao productSizePartCategoryDao,
                                   ProductSizePartDao productSizePartDao) {
        super(validator);
        this.fieldAccess = fieldAccess;
        this.productSizePartService = productSizePartService;
        this.productSizePartCategoryDao = productSizePartCategoryDao;
        this.productSizePartDao = productSizePartDao;
    }

    @Override
    protected Class<ProductSizePartImportDTO> inputType() {
        return ProductSizePartImportDTO.class;
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return TEMPLATE_COLUMNS;
    }

    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "1. 单批支持 1–1,000 行，仅支持新增导入；同分类编码批内或库内已存在将报错回滚。",
                "2. 编码留空时由服务端自动生成 ZP 编号并永久锁定；手填编码保留大小写与前导零。",
                "3. 正误差、负误差、前跳规则、后跳规则允许负值，最多保留 4 位小数；启用状态留空默认启用。"
        );
    }

    /**
     * 校验当前会话与尺寸部位新建权限（导入操作权由 Controller 注解校验）。
     *
     * <p>执行流程：步骤一 -> 复核会话 -> 步骤二 -> 校验具备 product:sizePart:create 新建权限，缺权抛出 NO_PERMISSION。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        if (!hasPermission(ProductArchiveEnums.PERM_SIZE_PART_CREATE)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少尺寸部位档案新建权限，无法执行导入");
        }
    }

    /**
     * 零写库整批预检并转换为内部准备对象。
     *
     * <p>执行流程：步骤一 -> 收集批内全部所属分类编码并一次性查库建立映射 ->
     * 步骤二 -> 批量查库加载所涉分类的既有部位编码，同时统计批内同分类编码重复次数 ->
     * 步骤三 -> 逐行校验必填与非空列的字段修改权、分类存在性、编码唯一性、4 位小数与状态枚举，组装等长准备对象列表返回。</p>
     *
     * @param rows   原始导入行列表
     * @param errors 行级错误收集器
     * @return 与输入等长的准备对象列表
     */
    @Override
    protected List<ProductSizePartPreparedBO> validateAndConvert(List<ExcelImportRowDTO<ProductSizePartImportDTO>> rows,
                                                                 ExcelImportErrors errors) {
        // 1. 收集批内非空所属分类编码并一次性查库映射
        Set<String> categoryCodes = new LinkedHashSet<>();
        for (ExcelImportRowDTO<ProductSizePartImportDTO> row : rows) {
            String catCode = StringUtils.stripToNull(row.getData().getCategoryCode());
            if (catCode != null) {
                categoryCodes.add(catCode);
            }
        }
        Map<String, ProductSizePartCategoryEntity> categoryByCode = new HashMap<>();
        if (!categoryCodes.isEmpty()) {
            List<ProductSizePartCategoryEntity> categories = productSizePartCategoryDao.selectList(
                    Wrappers.lambdaQuery(ProductSizePartCategoryEntity.class)
                            .select(ProductSizePartCategoryEntity::getId, ProductSizePartCategoryEntity::getCode)
                            .in(ProductSizePartCategoryEntity::getCode, categoryCodes));
            for (ProductSizePartCategoryEntity cat : categories) {
                categoryByCode.put(cat.getCode(), cat);
            }
        }

        // 2. 批量查库加载所涉分类的既有部位编码，并统计批内同分类编码频次
        Set<Long> involvedCategoryIds = categoryByCode.values().stream()
                .map(ProductSizePartCategoryEntity::getId)
                .collect(HashSet::new, HashSet::add, HashSet::addAll);
        Set<String> dbCategoryCodeKeys = new HashSet<>();
        if (!involvedCategoryIds.isEmpty()) {
            List<ProductSizePartEntity> dbParts = productSizePartDao.selectList(
                    Wrappers.lambdaQuery(ProductSizePartEntity.class)
                            .select(ProductSizePartEntity::getCategoryId, ProductSizePartEntity::getCode)
                            .in(ProductSizePartEntity::getCategoryId, involvedCategoryIds));
            for (ProductSizePartEntity part : dbParts) {
                dbCategoryCodeKeys.add(categoryCodeKey(part.getCategoryId(), part.getCode()));
            }
        }

        Map<String, Integer> batchCategoryCodeCount = new HashMap<>();
        for (ExcelImportRowDTO<ProductSizePartImportDTO> row : rows) {
            String catCode = StringUtils.stripToNull(row.getData().getCategoryCode());
            String code = StringUtils.stripToNull(row.getData().getCode());
            ProductSizePartCategoryEntity cat = catCode == null ? null : categoryByCode.get(catCode);
            if (cat != null && code != null) {
                batchCategoryCodeCount.merge(categoryCodeKey(cat.getId(), code), 1, Integer::sum);
            }
        }

        // 3. 逐行校验字段权限、格式转换与业务唯一性，构造等长准备对象列表
        List<ProductSizePartPreparedBO> preparedList = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<ProductSizePartImportDTO> row : rows) {
            int rowNum = row.getRowNumber();
            ProductSizePartImportDTO data = row.getData();
            ProductSizePartPreparedBO bo = new ProductSizePartPreparedBO();
            bo.setRowNumber(rowNum);

            // 所属分类编码（映射 categoryId 修改权）
            String catCode = StringUtils.stripToNull(data.getCategoryCode());
            checkFieldEdit(rowNum, "categoryId", "categoryCode", "所属分类", errors);
            ProductSizePartCategoryEntity category = null;
            if (catCode == null) {
                errors.add(rowNum, "categoryCode", "所属分类编码不能为空");
            } else {
                category = categoryByCode.get(catCode);
                if (category == null) {
                    errors.add(rowNum, "categoryCode", "所属尺寸部位分类编码不存在：" + catCode);
                } else {
                    bo.setCategoryId(category.getId());
                    bo.setCategoryCode(catCode);
                }
            }

            // 名称（必填且须具备 name 修改权）
            String name = StringUtils.stripToNull(data.getName());
            checkFieldEdit(rowNum, "name", "name", "名称", errors);
            if (name == null) {
                errors.add(rowNum, "name", "尺寸部位名称不能为空");
            }
            bo.setName(name);

            // 编码（留空自动发 ZP 码，非空校验 code 修改权及同分类批内/库内唯一）
            String code = StringUtils.stripToNull(data.getCode());
            if (code == null) {
                bo.setAutoCode(true);
            } else {
                bo.setAutoCode(false);
                bo.setCode(code);
                checkFieldEdit(rowNum, "code", "code", "编码", errors);
                if (category != null) {
                    String key = categoryCodeKey(category.getId(), code);
                    if (batchCategoryCodeCount.getOrDefault(key, 0) > 1) {
                        errors.add(rowNum, "code", "同一分类下导入文件内存在重复编码");
                    }
                    if (dbCategoryCodeKeys.contains(key)) {
                        errors.add(rowNum, "code", "同一分类下该部位编码已存在（仅支持新增导入）");
                    }
                }
            }

            // 单位（留空默认 cm；填写时校验 unit 修改权）
            String unit = StringUtils.stripToNull(data.getUnit());
            if (unit != null) {
                checkFieldEdit(rowNum, "unit", "unit", "单位", errors);
                bo.setUnit(unit);
            } else {
                bo.setUnit(ProductArchiveEnums.DEFAULT_SIZE_PART_UNIT);
            }

            // 测量方法
            String measureMethod = StringUtils.stripToNull(data.getMeasureMethod());
            if (measureMethod != null) {
                checkFieldEdit(rowNum, "measureMethod", "measureMethod", "测量方法", errors);
                bo.setMeasureMethod(measureMethod);
            } else {
                bo.setMeasureMethod("");
            }

            // 4 个高精度允许负值的数值列
            bo.setPositiveError(parseSignedDecimal(rowNum, data.getPositiveError(), "positiveError", "正误差", errors));
            bo.setNegativeError(parseSignedDecimal(rowNum, data.getNegativeError(), "negativeError", "负误差", errors));

            String errorText = StringUtils.stripToNull(data.getErrorText());
            if (errorText != null) {
                checkFieldEdit(rowNum, "errorText", "errorText", "误差文本", errors);
                bo.setErrorText(errorText);
            } else {
                bo.setErrorText("");
            }

            String permissibleTolerance = StringUtils.stripToNull(data.getPermissibleTolerance());
            if (permissibleTolerance != null) {
                checkFieldEdit(rowNum, "permissibleTolerance", "permissibleTolerance", "允许公差", errors);
                bo.setPermissibleTolerance(permissibleTolerance);
            } else {
                bo.setPermissibleTolerance("");
            }

            bo.setPreSkipRule(parseSignedDecimal(rowNum, data.getPreSkipRule(), "preSkipRule", "前跳规则", errors));
            bo.setNextSkipRule(parseSignedDecimal(rowNum, data.getNextSkipRule(), "nextSkipRule", "后跳规则", errors));

            String locationRemark = StringUtils.stripToNull(data.getLocationRemark());
            if (locationRemark != null) {
                checkFieldEdit(rowNum, "locationRemark", "locationRemark", "位置备注", errors);
                bo.setLocationRemark(locationRemark);
            } else {
                bo.setLocationRemark("");
            }

            // 启用状态（留空默认启用；填写时校验 status 修改权与合法枚举值）
            String statusRaw = StringUtils.stripToNull(data.getStatus());
            if (statusRaw == null) {
                bo.setStatus(ProductArchiveEnums.EnableStatus.ENABLED.getValue());
            } else {
                checkFieldEdit(rowNum, "status", "status", "启用状态", errors);
                Integer statusVal = parseEnableStatus(statusRaw);
                if (statusVal == null) {
                    errors.add(rowNum, "status", "启用状态不合法，仅支持 启用/停用 或 1/0");
                } else {
                    bo.setStatus(statusVal);
                }
            }

            preparedList.add(bo);
        }
        return preparedList;
    }

    /**
     * 委托外部事务 Bean 一次单事务落库全部准备对象。
     *
     * <p>执行流程：步骤一 -> 调用 productSizePartService.saveImported 执行整批事务保存。</p>
     *
     * @param prepared 校验通过的准备对象列表
     */
    @Override
    protected void save(List<ProductSizePartPreparedBO> prepared) {
        productSizePartService.saveImported(prepared);
    }

    /** 校验非空导入列对应的受控字段修改权。 */
    private void checkFieldEdit(int rowNum, String resourceField, String dtoField, String label, ExcelImportErrors errors) {
        if (!fieldAccess.canEdit(ProductArchiveEnums.RESOURCE_SIZE_PART, resourceField)) {
            errors.add(rowNum, dtoField, "当前账号缺少「" + label + "」字段修改权限");
        }
    }

    /** 解析允许负值且最多 4 位小数的高精度数值单元格，同时校验非空列字段修改权。 */
    private BigDecimal parseSignedDecimal(int rowNum, String raw, String field, String label, ExcelImportErrors errors) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        checkFieldEdit(rowNum, field, field, label, errors);
        try {
            BigDecimal value = new BigDecimal(trimmed);
            BigDecimal normalized = value.stripTrailingZeros();
            int effectiveScale = Math.max(0, normalized.scale());
            if (effectiveScale > ProductArchiveEnums.SCALE_SIZE) {
                errors.add(rowNum, field, label + "最多保留 4 位小数");
                return null;
            }
            if (value.abs().compareTo(MAX_DECIMAL_ABS) > 0) {
                errors.add(rowNum, field, label + "数值超出允许范围");
                return null;
            }
            return value;
        } catch (NumberFormatException ignored) {
            errors.add(rowNum, field, label + "必须为有效数字");
            return null;
        }
    }

    /** 解析启用状态文本（支持 启用/停用 或 1/0）。 */
    private Integer parseEnableStatus(String raw) {
        ProductArchiveEnums.EnableStatus byDesc = ProductArchiveEnums.EnableStatus.fromDesc(raw);
        if (byDesc != null) {
            return byDesc.getValue();
        }
        if ("1".equals(raw)) {
            return ProductArchiveEnums.EnableStatus.ENABLED.getValue();
        }
        if ("0".equals(raw)) {
            return ProductArchiveEnums.EnableStatus.DISABLED.getValue();
        }
        return null;
    }

    /** 拼接分类内编码查重组合键。 */
    private String categoryCodeKey(Long categoryId, String code) {
        return categoryId + ":" + code;
    }

    /** 判断当前登录用户是否具备指定操作权限。 */
    private boolean hasPermission(String permission) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission userPermission = RequestUtil.getUserPermission();
        return userPermission != null
                && userPermission.getPermissionList() != null
                && userPermission.getPermissionList().contains(permission);
    }
}
