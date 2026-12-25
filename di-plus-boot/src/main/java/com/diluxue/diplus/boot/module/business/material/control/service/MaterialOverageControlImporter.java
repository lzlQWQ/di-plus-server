package com.diluxue.diplus.boot.module.business.material.control.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.control.domain.bo.MaterialOverageControlPreparedBO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlImportDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 物料超数控制 15 列同步 Excel 仅新增导入编排器。
 *
 * <p>固定 15 列表头，单批支持 1–1,000 行，仅新增导入且默认待审核；零写库完成供应商/物料/分类编码反查、
 * 201/202 面辅料范围校验、12 种单据类别与主体限制、品类一致、控制方式互斥、非空列字段修改权及
 * 批内/库内区间 {@code (minQty, maxQty]} 不重叠预检，零错误时委托 {@link MaterialOverageControlService#saveImported(List)}
 * 在 {@code REPEATABLE_READ} 事务锁内复核并原子落库。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Component
public class MaterialOverageControlImporter
        extends AbstractExcelImporter<MaterialOverageControlImportDTO, MaterialOverageControlPreparedBO> {

    /** 模板下载文件名。 */
    private static final String TEMPLATE_FILE_NAME = "物料超数控制导入模板.xlsx";

    /** 面料类别对应的物料类型字典值集合。 */
    private static final Set<String> FABRIC_KIND_DICT_VALUES = Set.of("面料", "纱线");

    /** 区间下界为空时的哨兵值（严格小于任意非负值）。 */
    private static final BigDecimal NEGATIVE_INF_SENTINEL = BigDecimal.valueOf(-1);

    /** decimal(14,4) 最大数量值上限。 */
    private static final BigDecimal MAX_QTY_VALUE = new BigDecimal("9999999999.9999");

    /** decimal(10,4) 最大超数率上限。 */
    private static final BigDecimal MAX_RATE_VALUE = new BigDecimal("999999.9999");

    /** 面料查询权限码。 */
    private static final String PERM_MATERIAL_FABRIC_QUERY = MaterialArchive.FABRIC.permission + "query";

    /** 辅料查询权限码。 */
    private static final String PERM_MATERIAL_ACCESSORY_QUERY = MaterialArchive.ACCESSORY.permission + "query";

    /** 固定 15 列导入模板定义（顺序与前端纠错列严格一致）。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("billType").title("控制主体")
                    .options(Arrays.stream(MaterialOverageControlEnums.BillType.values())
                            .map(MaterialOverageControlEnums.BillType::getDesc).toList())
                    .formatDescription("必填：供应商 / 物料").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("providerCode").title("供应商编码")
                    .formatDescription("控制主体为供应商时必填启用供应商编码；控制主体为物料时留空").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("mateType").title("物料维度")
                    .options(Arrays.stream(MaterialOverageControlEnums.MateType.values())
                            .map(MaterialOverageControlEnums.MateType::getDesc).toList())
                    .formatDescription("必填：按物料 / 按物料分类").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("materialCode").title("物料编码")
                    .formatDescription("按物料维度选填启用物料编码（留空为全物料兜底）；按物料分类时留空").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("categoryCode").title("物料分类编码")
                    .formatDescription("按物料分类维度必填启用分类编码；按物料维度时留空").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("dataType").title("单据类别")
                    .options(Arrays.stream(MaterialOverageControlEnums.DataType.values())
                            .map(MaterialOverageControlEnums.DataType::getDesc).toList())
                    .formatDescription("必填；按供应商仅允许采购与入库类，且须与物料/分类品类一致").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("superNumberType").title("超数类型")
                    .options(Arrays.stream(MaterialOverageControlEnums.SuperNumberType.values())
                            .map(MaterialOverageControlEnums.SuperNumberType::getDesc).toList())
                    .formatDescription("按物料固定按明细数量；按物料分类留空默认按明细数量").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("minQty").title("最小数量(不包含)")
                    .formatDescription("非负数字，最多 4 位小数，留空表示无下界").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("maxQty").title("最大数量(包含)")
                    .formatDescription("大于 0 数字，最多 4 位小数，留空表示无上界").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("controlType").title("控制方式")
                    .options(Arrays.stream(MaterialOverageControlEnums.ControlType.values())
                            .map(MaterialOverageControlEnums.ControlType::getDesc).toList())
                    .formatDescription("必填：物料数量 / 比例 / 订单数量").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("overRate").title("超数率(%)")
                    .formatDescription("比例或订单数量方式必填（非负，最多 4 位小数）；物料数量方式留空").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("overQty").title("超数值")
                    .formatDescription("物料数量方式必填（非负，最多 4 位小数）；比例/订单数量方式留空").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("overLimit").title("超数上限")
                    .formatDescription("选填，留空表示不封顶，填写时必须大于 0（最多 4 位小数）").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("sortOrder").title("序号")
                    .formatDescription("非负整数，留空默认 0").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注")
                    .formatDescription("最多 500 字符").build()
    );

    private final FieldAccess fieldAccess;
    private final DataScopeResolver dataScopeResolver;
    private final MaterialOverageControlService materialOverageControlService;
    private final MaterialOverageControlDao materialOverageControlDao;
    private final PartnerArchiveDao partnerArchiveDao;
    private final MaterialItemDao materialItemDao;
    private final MaterialCategoryDao materialCategoryDao;
    private final DictDataDao dictDataDao;

    /**
     * 构造物料超数控制导入器并注入校验器、权限及关联只读 DAO。
     *
     * @param validator                     Jakarta 校验器
     * @param fieldAccess                   字段权限注册表
     * @param dataScopeResolver             数据权限解析器
     * @param materialOverageControlService 超数控制事务落库服务
     * @param materialOverageControlDao     超数控制数据访问对象
     * @param partnerArchiveDao             往来单位主表数据访问对象
     * @param materialItemDao               面辅料档案数据访问对象
     * @param materialCategoryDao           物料分类数据访问对象
     * @param dictDataDao                   字典项数据访问对象
     */
    public MaterialOverageControlImporter(Validator validator,
                                          FieldAccess fieldAccess,
                                          DataScopeResolver dataScopeResolver,
                                          MaterialOverageControlService materialOverageControlService,
                                          MaterialOverageControlDao materialOverageControlDao,
                                          PartnerArchiveDao partnerArchiveDao,
                                          MaterialItemDao materialItemDao,
                                          MaterialCategoryDao materialCategoryDao,
                                          DictDataDao dictDataDao) {
        super(validator);
        this.fieldAccess = fieldAccess;
        this.dataScopeResolver = dataScopeResolver;
        this.materialOverageControlService = materialOverageControlService;
        this.materialOverageControlDao = materialOverageControlDao;
        this.partnerArchiveDao = partnerArchiveDao;
        this.materialItemDao = materialItemDao;
        this.materialCategoryDao = materialCategoryDao;
        this.dictDataDao = dictDataDao;
    }

    @Override
    protected Class<MaterialOverageControlImportDTO> inputType() {
        return MaterialOverageControlImportDTO.class;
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
                "1. 单批支持 1–1,000 行，仅支持新增导入，导入记录默认状态为「待审核」。",
                "2. 按供应商控制仅允许采购与入库类单据（禁止出库与领料类）；指定物料或分类时品类须与单据类别一致。",
                "3. 同一控制维度下数量区间 (最小数量, 最大数量] 严禁重叠；控制方式为物料数量填超数值，比例/订单数量填超数率(%)。",
                "4. 超数上限留空表示不封顶，填写时必须严格大于 0；任一行存在错误将整批回滚，修正后请全量重传。"
        );
    }

    /**
     * 校验当前会话与物料超数控制新建权限（导入操作权由 Controller 注解校验）。
     *
     * <p>执行流程：步骤一 -> 复核会话 -> 步骤二 -> 核验具备 material:control:create 权限，缺权抛出 NO_PERMISSION。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        if (!hasPermission(MaterialOverageControlEnums.PERM_CREATE)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少物料超数控制新建权限，无法执行导入");
        }
    }

    /**
     * 零写库执行全批预检、关联编码解析、201/202 范围与品类校验以及同维度区间不重叠检查。
     *
     * <p>执行流程：步骤一 -> 收集批内全部供应商编码、物料编码、分类编码并一次性批量查库 ->
     * 步骤二 -> 逐行校验字段修改权、枚举取值、主体与品类限制、控制方式互斥与高精度数值范围 ->
     * 步骤三 -> 对有效维度批量查库校验批内与库内区间 (minQty, maxQty] 不重叠 ->
     * 步骤四 -> 返回与输入等长的准备对象列表。</p>
     *
     * @param rows   原始导入行列表
     * @param errors 行级错误收集器
     * @return 等长准备对象列表
     */
    @Override
    protected List<MaterialOverageControlPreparedBO> validateAndConvert(
            List<ExcelImportRowDTO<MaterialOverageControlImportDTO>> rows,
            ExcelImportErrors errors) {
        // 1. 收集批内全部外部档案编码并一次性批量查询
        Set<String> supplierCodes = new LinkedHashSet<>();
        Set<String> materialCodes = new LinkedHashSet<>();
        Set<String> categoryCodes = new LinkedHashSet<>();
        for (ExcelImportRowDTO<MaterialOverageControlImportDTO> row : rows) {
            MaterialOverageControlImportDTO data = row.getData();
            addIfNotBlank(supplierCodes, data.getProviderCode());
            addIfNotBlank(materialCodes, data.getMaterialCode());
            addIfNotBlank(categoryCodes, data.getCategoryCode());
        }

        Map<String, PartnerArchiveEntity> supplierByCode = loadSuppliersByCodes(supplierCodes);
        Map<String, MaterialItemEntity> materialByCode = loadMaterialsByCodes(materialCodes);
        Map<String, MaterialCategoryEntity> categoryByCode = loadCategoriesByCodes(categoryCodes);
        Map<Long, Integer> categoryAccessoryById = loadCategoryAccessoryMap(categoryByCode.values());

        boolean hasFabricQuery = hasPermission(PERM_MATERIAL_FABRIC_QUERY);
        boolean hasAccessoryQuery = hasPermission(PERM_MATERIAL_ACCESSORY_QUERY);
        ResolvedDataScope fabricScope = dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM);
        ResolvedDataScope accessoryScope = dataScopeResolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY);

        // 2. 逐行校验并构造准备对象，同时按完整维度分组准备执行批内+库内区间不重叠检查
        List<MaterialOverageControlPreparedBO> preparedList = new ArrayList<>(rows.size());
        Map<String, List<ImportIntervalEntry>> intervalGroups = new LinkedHashMap<>();
        Map<String, MaterialOverageControlPreparedBO> dimSampleMap = new LinkedHashMap<>();

        for (ExcelImportRowDTO<MaterialOverageControlImportDTO> row : rows) {
            int rowNum = row.getRowNumber();
            MaterialOverageControlImportDTO data = row.getData();
            MaterialOverageControlPreparedBO bo = new MaterialOverageControlPreparedBO();
            bo.setRowNumber(rowNum);
            boolean dimReady = true;
            boolean rangeReady = true;

            // 控制主体
            checkFieldEdit(rowNum, "billType", "billType", "控制主体", errors);
            MaterialOverageControlEnums.BillType billType = parseBillType(data.getBillType());
            if (billType == null) {
                errors.add(rowNum, "billType", "控制主体不合法，请填写 供应商 或 物料");
                dimReady = false;
            } else {
                bo.setBillType(billType.getValue());
            }

            // 供应商编码
            String providerCode = StringUtils.stripToNull(data.getProviderCode());
            if (billType == MaterialOverageControlEnums.BillType.SUPPLIER) {
                checkFieldEdit(rowNum, "providerId", "providerCode", "供应商", errors);
                if (providerCode == null) {
                    errors.add(rowNum, "providerCode", "控制主体为供应商时必须填写供应商编码");
                    dimReady = false;
                } else {
                    PartnerArchiveEntity supplier = supplierByCode.get(providerCode);
                    if (supplier == null) {
                        errors.add(rowNum, "providerCode", "供应商编码不存在：" + providerCode);
                        dimReady = false;
                    } else if (!Objects.equals(supplier.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
                        errors.add(rowNum, "providerCode", "供应商已停用，无法导入：" + providerCode);
                        dimReady = false;
                    } else {
                        bo.setProviderId(supplier.getId());
                    }
                }
            } else {
                if (providerCode != null) {
                    errors.add(rowNum, "providerCode", "控制主体为物料时不能填写供应商编码");
                }
                bo.setProviderId(MaterialOverageControlEnums.NONE_ID);
            }

            // 物料维度
            checkFieldEdit(rowNum, "mateType", "mateType", "物料维度", errors);
            MaterialOverageControlEnums.MateType mateType = parseMateType(data.getMateType());
            if (mateType == null) {
                errors.add(rowNum, "mateType", "物料维度不合法，请填写 按物料 或 按物料分类");
                dimReady = false;
            } else {
                bo.setMateType(mateType.getValue());
            }

            // 物料编码 / 物料分类编码
            String materialCode = StringUtils.stripToNull(data.getMaterialCode());
            String categoryCode = StringUtils.stripToNull(data.getCategoryCode());
            Integer boundAccessoryFlag = null;
            if (mateType == MaterialOverageControlEnums.MateType.BY_MATERIAL) {
                if (categoryCode != null) {
                    errors.add(rowNum, "categoryCode", "按物料维度时不能填写物料分类编码");
                }
                bo.setCategoryId(MaterialOverageControlEnums.NONE_ID);
                if (materialCode == null) {
                    bo.setMaterialId(MaterialOverageControlEnums.NONE_ID);
                } else {
                    checkFieldEdit(rowNum, "materialId", "materialCode", "物料", errors);
                    MaterialItemEntity material = materialByCode.get(materialCode);
                    if (material == null) {
                        errors.add(rowNum, "materialCode", "物料编码不存在：" + materialCode);
                        dimReady = false;
                    } else if (Boolean.TRUE.equals(material.getDisabledFlag())) {
                        errors.add(rowNum, "materialCode", "物料已停用，无法导入：" + materialCode);
                        dimReady = false;
                    } else {
                        boolean isAcc = Boolean.TRUE.equals(material.getAccessoryFlag());
                        boolean allowed = (isAcc ? hasAccessoryQuery : hasFabricQuery)
                                && matchesDataScope(isAcc ? accessoryScope : fabricScope,
                                material.getCreateBy(), material.getDepartmentId());
                        if (!allowed) {
                            errors.add(rowNum, "materialCode", "当前账号对该面辅料无查询权限或超出数据范围");
                            dimReady = false;
                        } else {
                            bo.setMaterialId(material.getId());
                            boundAccessoryFlag = isAcc
                                    ? MaterialOverageControlEnums.ACCESSORY_FLAG_ACCESSORY
                                    : MaterialOverageControlEnums.ACCESSORY_FLAG_FABRIC;
                        }
                    }
                }
            } else if (mateType == MaterialOverageControlEnums.MateType.BY_CATEGORY) {
                if (materialCode != null) {
                    errors.add(rowNum, "materialCode", "按物料分类维度时不能填写物料编码");
                }
                bo.setMaterialId(MaterialOverageControlEnums.NONE_ID);
                checkFieldEdit(rowNum, "categoryId", "categoryCode", "物料分类", errors);
                if (categoryCode == null) {
                    errors.add(rowNum, "categoryCode", "按物料分类维度必须填写物料分类编码");
                    dimReady = false;
                } else {
                    MaterialCategoryEntity category = categoryByCode.get(categoryCode);
                    if (category == null) {
                        errors.add(rowNum, "categoryCode", "物料分类编码不存在：" + categoryCode);
                        dimReady = false;
                    } else if (Boolean.TRUE.equals(category.getDisabledFlag())) {
                        errors.add(rowNum, "categoryCode", "物料分类已停用，无法导入：" + categoryCode);
                        dimReady = false;
                    } else {
                        bo.setCategoryId(category.getId());
                        boundAccessoryFlag = categoryAccessoryById.get(category.getId());
                    }
                }
            }

            // 单据类别
            checkFieldEdit(rowNum, "dataType", "dataType", "单据类别", errors);
            MaterialOverageControlEnums.DataType dataType = parseDataType(data.getDataType());
            if (dataType == null) {
                errors.add(rowNum, "dataType", "单据类别不合法，请使用模板下拉中的标准名称");
                dimReady = false;
            } else {
                bo.setDataType(dataType.getValue());
                if (billType != null && !dataType.supportsBillType(billType.getValue())) {
                    errors.add(rowNum, "dataType", "按供应商控制仅允许采购与入库类单据");
                }
                if (boundAccessoryFlag != null && !dataType.matchesAccessoryFlag(boundAccessoryFlag)) {
                    errors.add(rowNum, "dataType", "单据类别与所选物料或分类的面料/辅料品类不匹配");
                }
            }

            // 超数类型
            String superRaw = StringUtils.stripToNull(data.getSuperNumberType());
            if (mateType == MaterialOverageControlEnums.MateType.BY_MATERIAL) {
                if (superRaw != null) {
                    checkFieldEdit(rowNum, "superNumberType", "superNumberType", "超数类型", errors);
                    MaterialOverageControlEnums.SuperNumberType parsedSuper = parseSuperNumberType(superRaw);
                    if (parsedSuper != MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY) {
                        errors.add(rowNum, "superNumberType", "按物料维度超数类型固定为“按明细数量”");
                    }
                }
                bo.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
            } else {
                if (superRaw == null) {
                    bo.setSuperNumberType(MaterialOverageControlEnums.SuperNumberType.BY_DETAIL_QTY.getValue());
                } else {
                    checkFieldEdit(rowNum, "superNumberType", "superNumberType", "超数类型", errors);
                    MaterialOverageControlEnums.SuperNumberType parsedSuper = parseSuperNumberType(superRaw);
                    if (parsedSuper == null) {
                        errors.add(rowNum, "superNumberType", "超数类型不合法，请填写 按明细数量 / 按分类合计 / 按明细汇总");
                    } else {
                        bo.setSuperNumberType(parsedSuper.getValue());
                    }
                }
            }

            // 最小数量与最大数量
            BigDecimal minQty = parseNonNegativeDecimal(rowNum, data.getMinQty(), "minQty", "最小数量(不包含)",
                    MaterialOverageControlEnums.SCALE_QTY, MAX_QTY_VALUE, errors);
            if (StringUtils.isNotBlank(data.getMinQty()) && minQty == null) {
                rangeReady = false;
            }
            BigDecimal maxQty = parseNonNegativeDecimal(rowNum, data.getMaxQty(), "maxQty", "最大数量(包含)",
                    MaterialOverageControlEnums.SCALE_QTY, MAX_QTY_VALUE, errors);
            if (StringUtils.isNotBlank(data.getMaxQty()) && maxQty == null) {
                rangeReady = false;
            }
            if (maxQty != null && maxQty.compareTo(BigDecimal.ZERO) <= 0) {
                errors.add(rowNum, "maxQty", "最大数量(包含)必须大于 0");
                rangeReady = false;
            }
            if (minQty != null && maxQty != null && minQty.compareTo(maxQty) >= 0) {
                errors.add(rowNum, "minQty", "最小数量(不包含)必须严格小于最大数量(包含)");
                errors.add(rowNum, "maxQty", "最大数量(包含)必须严格大于最小数量(不包含)");
                rangeReady = false;
            }
            bo.setMinQty(minQty);
            bo.setMaxQty(maxQty);

            // 控制方式、超数率与超数值互斥校验
            checkFieldEdit(rowNum, "controlType", "controlType", "控制方式", errors);
            MaterialOverageControlEnums.ControlType controlType = parseControlType(data.getControlType());
            if (controlType == null) {
                errors.add(rowNum, "controlType", "控制方式不合法，请填写 物料数量 / 比例 / 订单数量");
            } else {
                bo.setControlType(controlType.getValue());
                String overRateRaw = StringUtils.stripToNull(data.getOverRate());
                String overQtyRaw = StringUtils.stripToNull(data.getOverQty());
                if (controlType.usesOverQty()) {
                    if (overRateRaw != null) {
                        errors.add(rowNum, "overRate", "控制方式为“物料数量”时不能填写超数率(%)");
                    }
                    if (overQtyRaw == null) {
                        checkFieldEdit(rowNum, "overQty", "overQty", "超数值", errors);
                        errors.add(rowNum, "overQty", "控制方式为“物料数量”时必须填写超数值");
                    } else {
                        bo.setOverQty(parseNonNegativeDecimal(rowNum, overQtyRaw, "overQty", "超数值",
                                MaterialOverageControlEnums.SCALE_QTY, MAX_QTY_VALUE, errors));
                    }
                } else {
                    if (overQtyRaw != null) {
                        errors.add(rowNum, "overQty", "控制方式为比例/订单数量时不能填写超数值");
                    }
                    if (overRateRaw == null) {
                        checkFieldEdit(rowNum, "overRate", "overRate", "超数率(%)", errors);
                        errors.add(rowNum, "overRate", "控制方式为比例/订单数量时必须填写超数率(%)");
                    } else {
                        bo.setOverRate(parseNonNegativeDecimal(rowNum, overRateRaw, "overRate", "超数率(%)",
                                MaterialOverageControlEnums.SCALE_RATE, MAX_RATE_VALUE, errors));
                    }
                }
            }

            // 超数上限（可空，填写时必须严格 > 0）
            BigDecimal overLimit = parseNonNegativeDecimal(rowNum, data.getOverLimit(), "overLimit", "超数上限",
                    MaterialOverageControlEnums.SCALE_QTY, MAX_QTY_VALUE, errors);
            if (overLimit != null && overLimit.compareTo(BigDecimal.ZERO) <= 0) {
                errors.add(rowNum, "overLimit", "超数上限留空表示不封顶，填写时必须严格大于 0");
            } else {
                bo.setOverLimit(overLimit);
            }

            // 序号
            String sortRaw = StringUtils.stripToNull(data.getSortOrder());
            if (sortRaw == null) {
                bo.setSortOrder(0);
            } else {
                checkFieldEdit(rowNum, "sortOrder", "sortOrder", "序号", errors);
                try {
                    int sortVal = Integer.parseInt(sortRaw);
                    if (sortVal < 0) {
                        errors.add(rowNum, "sortOrder", "序号不能为负数");
                    } else {
                        bo.setSortOrder(sortVal);
                    }
                } catch (NumberFormatException ignored) {
                    errors.add(rowNum, "sortOrder", "序号必须为非负整数");
                }
            }

            // 备注
            String remark = StringUtils.stripToNull(data.getRemark());
            if (remark != null) {
                checkFieldEdit(rowNum, "remark", "remark", "备注", errors);
                bo.setRemark(remark);
            } else {
                bo.setRemark("");
            }

            if (dimReady && rangeReady) {
                String dimKey = dimensionKey(bo);
                dimSampleMap.putIfAbsent(dimKey, bo);
                intervalGroups.computeIfAbsent(dimKey, k -> new ArrayList<>())
                        .add(new ImportIntervalEntry(rowNum, false,
                                minQty == null ? NEGATIVE_INF_SENTINEL : minQty, maxQty));
            }
            preparedList.add(bo);
        }

        // 3. 校验全部维度下的批内 + 库内区间不重叠
        for (Map.Entry<String, List<ImportIntervalEntry>> entry : intervalGroups.entrySet()) {
            MaterialOverageControlPreparedBO sample = dimSampleMap.get(entry.getKey());
            List<MaterialOverageControlEntity> dbRows = materialOverageControlDao.selectList(
                    Wrappers.lambdaQuery(MaterialOverageControlEntity.class)
                            .select(MaterialOverageControlEntity::getId,
                                    MaterialOverageControlEntity::getMinQty,
                                    MaterialOverageControlEntity::getMaxQty)
                            .eq(MaterialOverageControlEntity::getBillType, sample.getBillType())
                            .eq(MaterialOverageControlEntity::getProviderId, sample.getProviderId())
                            .eq(MaterialOverageControlEntity::getMateType, sample.getMateType())
                            .eq(MaterialOverageControlEntity::getMaterialId, sample.getMaterialId())
                            .eq(MaterialOverageControlEntity::getCategoryId, sample.getCategoryId())
                            .eq(MaterialOverageControlEntity::getDataType, sample.getDataType()));
            List<ImportIntervalEntry> all = new ArrayList<>(entry.getValue().size() + dbRows.size());
            all.addAll(entry.getValue());
            for (MaterialOverageControlEntity dbRow : dbRows) {
                all.add(new ImportIntervalEntry(0, true,
                        dbRow.getMinQty() == null ? NEGATIVE_INF_SENTINEL : dbRow.getMinQty(),
                        dbRow.getMaxQty()));
            }
            detectOverlapsAndRecordErrors(all, errors);
        }

        return preparedList;
    }

    /**
     * 委托外部事务 Bean 在 REPEATABLE_READ 隔离级别下整批原子落库。
     *
     * <p>执行流程：步骤一 -> 调用 materialOverageControlService.saveImported 执行事务保存。</p>
     *
     * @param prepared 校验通过的准备对象列表
     */
    @Override
    protected void save(List<MaterialOverageControlPreparedBO> prepared) {
        materialOverageControlService.saveImported(prepared);
    }

    /** 排序并维护最大右端点，标记同一控制维度下所有存在区间重叠的导入行错误（防止大区间包裹多小区间时漏报）。 */
    private void detectOverlapsAndRecordErrors(List<ImportIntervalEntry> all, ExcelImportErrors errors) {
        if (all.size() < 2) {
            return;
        }
        all.sort(ImportIntervalEntry.COMPARATOR);
        ImportIntervalEntry maxHighEntry = all.get(0);
        for (int i = 1; i < all.size(); i++) {
            ImportIntervalEntry cur = all.get(i);
            // 左开右闭区间重叠充要条件：已遍历最大右端点为 +∞ 或严格大于当前区间左端点
            if (maxHighEntry.high() == null || maxHighEntry.high().compareTo(cur.low()) > 0) {
                if (!maxHighEntry.fromDb()) {
                    String msg = cur.fromDb()
                            ? "同一控制维度下数量区间与系统已有规则存在重叠"
                            : "同一控制维度下数量区间与导入第 " + cur.rowNumber() + " 行存在重叠";
                    errors.add(maxHighEntry.rowNumber(), "minQty", msg);
                    errors.add(maxHighEntry.rowNumber(), "maxQty", msg);
                }
                if (!cur.fromDb()) {
                    String msg = maxHighEntry.fromDb()
                            ? "同一控制维度下数量区间与系统已有规则存在重叠"
                            : "同一控制维度下数量区间与导入第 " + maxHighEntry.rowNumber() + " 行存在重叠";
                    errors.add(cur.rowNumber(), "minQty", msg);
                    errors.add(cur.rowNumber(), "maxQty", msg);
                }
            }
            if (hasLargerHigh(cur, maxHighEntry)) {
                maxHighEntry = cur;
            }
        }
    }

    /** 比较两区间右端点大小（null 代表 +∞ 视为最大）。 */
    private boolean hasLargerHigh(ImportIntervalEntry candidate, ImportIntervalEntry currentMax) {
        if (currentMax.high() == null) {
            return false;
        }
        if (candidate.high() == null) {
            return true;
        }
        return candidate.high().compareTo(currentMax.high()) > 0;
    }

    /** 批量按编码查询供应商。 */
    private Map<String, PartnerArchiveEntity> loadSuppliersByCodes(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<PartnerArchiveEntity> list = partnerArchiveDao.selectList(
                Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getCode, PartnerArchiveEntity::getStatus)
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER_VALUE)
                        .in(PartnerArchiveEntity::getCode, codes));
        return list.stream().collect(Collectors.toMap(PartnerArchiveEntity::getCode, item -> item, (a, b) -> a));
    }

    /** 批量按编码查询面辅料。 */
    private Map<String, MaterialItemEntity> loadMaterialsByCodes(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<MaterialItemEntity> list = materialItemDao.selectList(
                Wrappers.lambdaQuery(MaterialItemEntity.class)
                        .select(
                                MaterialItemEntity::getId,
                                MaterialItemEntity::getCode,
                                MaterialItemEntity::getAccessoryFlag,
                                MaterialItemEntity::getDisabledFlag,
                                MaterialItemEntity::getDepartmentId,
                                MaterialItemEntity::getCreateBy
                        )
                        .in(MaterialItemEntity::getCode, codes));
        return list.stream().collect(Collectors.toMap(MaterialItemEntity::getCode, item -> item, (a, b) -> a));
    }

    /** 批量按编码查询物料分类。 */
    private Map<String, MaterialCategoryEntity> loadCategoriesByCodes(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<MaterialCategoryEntity> list = materialCategoryDao.selectList(
                Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                        .select(
                                MaterialCategoryEntity::getId,
                                MaterialCategoryEntity::getCode,
                                MaterialCategoryEntity::getKindId,
                                MaterialCategoryEntity::getDisabledFlag
                        )
                        .in(MaterialCategoryEntity::getCode, codes));
        return list.stream().collect(Collectors.toMap(MaterialCategoryEntity::getCode, item -> item, (a, b) -> a));
    }

    /** 批量解析物料分类品类标记（0 面料、1 辅料）。 */
    private Map<Long, Integer> loadCategoryAccessoryMap(Iterable<MaterialCategoryEntity> categories) {
        Set<Long> kindIds = new LinkedHashSet<>();
        for (MaterialCategoryEntity category : categories) {
            if (category.getKindId() != null) {
                kindIds.add(category.getKindId());
            }
        }
        if (kindIds.isEmpty()) {
            return Map.of();
        }
        List<DictDataEntity> dictList = dictDataDao.selectList(
                Wrappers.lambdaQuery(DictDataEntity.class)
                        .select(DictDataEntity::getId, DictDataEntity::getDataValue)
                        .in(DictDataEntity::getId, kindIds));
        Map<Long, String> valueById = dictList.stream()
                .collect(Collectors.toMap(DictDataEntity::getId, DictDataEntity::getDataValue, (a, b) -> a));
        Map<Long, Integer> result = new HashMap<>();
        for (MaterialCategoryEntity category : categories) {
            String value = valueById.get(category.getKindId());
            if (value != null) {
                result.put(category.getId(), FABRIC_KIND_DICT_VALUES.contains(value)
                        ? MaterialOverageControlEnums.ACCESSORY_FLAG_FABRIC
                        : MaterialOverageControlEnums.ACCESSORY_FLAG_ACCESSORY);
            }
        }
        return result;
    }

    /** 解析非负高精度数字单元格并校验非空列字段修改权。 */
    private BigDecimal parseNonNegativeDecimal(int rowNum,
                                               String raw,
                                               String field,
                                               String label,
                                               int maxScale,
                                               BigDecimal maxAbs,
                                               ExcelImportErrors errors) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        checkFieldEdit(rowNum, field, field, label, errors);
        try {
            BigDecimal value = new BigDecimal(trimmed);
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(rowNum, field, label + "不能为负数");
                return null;
            }
            int effectiveScale = Math.max(0, value.stripTrailingZeros().scale());
            if (effectiveScale > maxScale) {
                errors.add(rowNum, field, label + "最多保留 " + maxScale + " 位小数");
                return null;
            }
            if (value.compareTo(maxAbs) > 0) {
                errors.add(rowNum, field, label + "数值超出允许上限");
                return null;
            }
            return value;
        } catch (NumberFormatException ignored) {
            errors.add(rowNum, field, label + "必须为有效数字");
            return null;
        }
    }

    /** 校验非空导入列对应的受控字段修改权。 */
    private void checkFieldEdit(int rowNum, String resourceField, String dtoField, String label, ExcelImportErrors errors) {
        if (!fieldAccess.canEdit(MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL, resourceField)) {
            errors.add(rowNum, dtoField, "当前账号缺少「" + label + "」字段修改权限");
        }
    }

    /** 解析控制主体文本（支持中文或编码）。 */
    private MaterialOverageControlEnums.BillType parseBillType(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        MaterialOverageControlEnums.BillType byDesc = MaterialOverageControlEnums.BillType.fromDesc(trimmed);
        if (byDesc != null) {
            return byDesc;
        }
        try {
            return MaterialOverageControlEnums.BillType.fromValue(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 解析物料维度文本（支持中文或编码）。 */
    private MaterialOverageControlEnums.MateType parseMateType(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        MaterialOverageControlEnums.MateType byDesc = MaterialOverageControlEnums.MateType.fromDesc(trimmed);
        if (byDesc != null) {
            return byDesc;
        }
        try {
            return MaterialOverageControlEnums.MateType.fromValue(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 解析单据类别文本（支持中文或编码）。 */
    private MaterialOverageControlEnums.DataType parseDataType(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        MaterialOverageControlEnums.DataType byDesc = MaterialOverageControlEnums.DataType.fromDesc(trimmed);
        if (byDesc != null) {
            return byDesc;
        }
        try {
            return MaterialOverageControlEnums.DataType.fromValue(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 解析超数类型文本（支持中文或编码）。 */
    private MaterialOverageControlEnums.SuperNumberType parseSuperNumberType(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        MaterialOverageControlEnums.SuperNumberType byDesc = MaterialOverageControlEnums.SuperNumberType.fromDesc(trimmed);
        if (byDesc != null) {
            return byDesc;
        }
        try {
            return MaterialOverageControlEnums.SuperNumberType.fromValue(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 解析控制方式文本（支持中文或编码）。 */
    private MaterialOverageControlEnums.ControlType parseControlType(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed == null) {
            return null;
        }
        MaterialOverageControlEnums.ControlType byDesc = MaterialOverageControlEnums.ControlType.fromDesc(trimmed);
        if (byDesc != null) {
            return byDesc;
        }
        try {
            return MaterialOverageControlEnums.ControlType.fromValue(Integer.parseInt(trimmed));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** 按五类 ResolvedDataScope 判定目标面辅料是否落在范围内。 */
    private boolean matchesDataScope(ResolvedDataScope scope, Long createBy, Long departmentId) {
        if (scope == null || scope.kind() == null) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(scope.userId(), createBy);
            case DEPARTMENTS -> scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId);
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(scope.userId(), createBy))
                    || (scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId));
            case NONE, WAREHOUSES -> false;
        };
    }

    /** 拼接 6 元控制维度键。 */
    private String dimensionKey(MaterialOverageControlPreparedBO bo) {
        return bo.getBillType() + "|" + bo.getProviderId() + "|" + bo.getMateType() + "|"
                + bo.getMaterialId() + "|" + bo.getCategoryId() + "|" + bo.getDataType();
    }

    /** 非空白时向集合追加去首尾空白编码。 */
    private void addIfNotBlank(Set<String> target, String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        if (trimmed != null) {
            target.add(trimmed);
        }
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

    /** 导入区间预检条目。 */
    private record ImportIntervalEntry(int rowNumber, boolean fromDb, BigDecimal low, BigDecimal high) {
        private static final Comparator<ImportIntervalEntry> COMPARATOR = (a, b) -> {
            int cmp = a.low.compareTo(b.low);
            if (cmp != 0) {
                return cmp;
            }
            if (a.high == null && b.high == null) {
                return 0;
            }
            if (a.high == null) {
                return 1;
            }
            if (b.high == null) {
                return -1;
            }
            return a.high.compareTo(b.high);
        };
    }
}
