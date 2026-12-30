package com.diluxue.diplus.boot.module.business.customer.service;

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
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerConfigurationVO;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 客户档案多语言 6 列 Excel 导入编排器。
 *
 * <p>受动态开关 {@code partner.use_intl} 控制；按编码定位既有有效客户并核对中文名称一致，
 * 仅覆盖非空译名列，校验未审、开放应用来源限制及对应译名字段修改权，写入事务按预检版本复核。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Component
public class CustomerTranslationImporter extends AbstractExcelImporter<CustomerTranslationImportDTO, CustomerPreparedBO> {

    /** 多语言导入模板默认文件名。 */
    private static final String TEMPLATE_FILE_NAME = "客户档案多语言导入模板.xlsx";

    /** 固定 6 列模板定义（编码、名称、繁体中文、英语、越南语、日语）。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码")
                    .formatDescription("必填；定位已有客户编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称")
                    .formatDescription("必填；须与系统现有客户中文名称一致，仅核对不改名").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体中文")
                    .formatDescription("留空或纯空白不覆盖原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英语")
                    .formatDescription("留空或纯空白不覆盖原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南语")
                    .formatDescription("留空或纯空白不覆盖原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日语")
                    .formatDescription("留空或纯空白不覆盖原值").build()
    );

    private final CustomerArchiveService customerArchiveService;
    private final CustomerArchiveDao customerArchiveDao;
    private final FieldAccess fieldAccess;

    /**
     * 构造客户多语言 6 列导入器。
     *
     * <p>执行流程：步骤一 -> 向父类传递 Jakarta Validator -> 步骤二 -> 保存服务、DAO 与字段权限依赖。</p>
     *
     * @param validator              Jakarta 校验器
     * @param customerArchiveService 客户档案外部事务保存代理服务
     * @param customerArchiveDao     客户档案只读 DAO
     * @param fieldAccess            字段权限注册表
     */
    public CustomerTranslationImporter(Validator validator,
                                       CustomerArchiveService customerArchiveService,
                                       CustomerArchiveDao customerArchiveDao,
                                       FieldAccess fieldAccess) {
        super(validator);
        this.customerArchiveService = customerArchiveService;
        this.customerArchiveDao = customerArchiveDao;
        this.fieldAccess = fieldAccess;
    }

    /**
     * 返回多语言 6 列原始字符串输入 DTO 类型。
     *
     * <p>执行流程：步骤一 -> 返回 {@link CustomerTranslationImportDTO} 类字面量。</p>
     *
     * @return 多语言输入 DTO 类
     */
    @Override
    protected Class<CustomerTranslationImportDTO> inputType() {
        return CustomerTranslationImportDTO.class;
    }

    /**
     * 返回固定 6 列模板定义。
     *
     * <p>执行流程：步骤一 -> 返回不可变 6 列模板元数据列表。</p>
     *
     * @return 6 列模板定义列表
     */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return TEMPLATE_COLUMNS;
    }

    /**
     * 返回模板下载文件名。
     *
     * <p>执行流程：步骤一 -> 返回客户多语言模板文件名。</p>
     *
     * @return 模板文件名
     */
    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    /**
     * 返回多语言模板填写说明。
     *
     * <p>执行流程：步骤一 -> 返回定位、核名与空白保留规则说明。</p>
     *
     * @return 填写说明列表
     */
    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "仅按编码更新既有有效客户的四语译名，不新增客户、不修改中文名称。",
                "空白或纯空格译名列保留原值不覆盖；已业务审核客户禁止导入译名。",
                "单次最多导入 1,000 行，超出请分批提交。"
        );
    }

    /**
     * 校验当前会话有效性及多语言动态开关（关闭时模板下载与两个导入入口全部拒绝）。
     *
     * <p>执行流程：步骤一 -> 复核登录会话 ->
     * 步骤二 -> 读取配置检查 useIntl，关闭时记录错误日志并抛出业务异常。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        CustomerConfigurationVO config = customerArchiveService.queryConfiguration();
        if (!Boolean.TRUE.equals(config.getUseIntl())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能");
            log.error("客户多语言导入 - 未启用多语言配置, configKey: {}", CustomerStatusEnum.CONFIG_KEY_USE_INTL, exception);
            throw exception;
        }
    }

    /**
     * 无写入地预检整批多语言导入行，校验权限、批内重复、既有客户匹配与审核状态与开放应用来源限制，并记录预检版本。
     *
     * <p>执行流程：步骤一 -> 收集本批非空译名字段并校验编辑操作权与对应译名字段修改权（缺权直抛 30005） ->
     * 步骤二 -> 标注批内重复编码 ->
     * 步骤三 -> 批量只读查询目标客户并逐行核对存在性、中文名一致、未业务审核与开放应用来源限制 ->
     * 步骤四 -> 构造携带目标 ID、预期版本号与非空译名的准备对象列表返回。</p>
     *
     * @param rows   全量原始输入行列表
     * @param errors 本轮字段级错误收集器
     * @return 与输入等长的准备对象列表
     */
    @Override
    protected List<CustomerPreparedBO> validateAndConvert(List<ExcelImportRowDTO<CustomerTranslationImportDTO>> rows,
                                                          ExcelImportErrors errors) {
        Map<String, List<Integer>> codeRows = new HashMap<>();
        Set<String> allTouchedFields = new LinkedHashSet<>();
        for (ExcelImportRowDTO<CustomerTranslationImportDTO> row : rows) {
            CustomerTranslationImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            if (code != null) {
                codeRows.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (StringUtils.isNotBlank(data.getNameTw())) {
                allTouchedFields.add("nameTw");
            }
            if (StringUtils.isNotBlank(data.getNameEn())) {
                allTouchedFields.add("nameEn");
            }
            if (StringUtils.isNotBlank(data.getNameVi())) {
                allTouchedFields.add("nameVi");
            }
            if (StringUtils.isNotBlank(data.getNameJa())) {
                allTouchedFields.add("nameJa");
            }
        }
        if (!allTouchedFields.isEmpty()) {
            if (!hasOperationPermission(CustomerStatusEnum.PERM_UPDATE)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少客户编辑操作权限，无法更新多语言译名");
            }
            for (String fieldCode : allTouchedFields) {
                fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, fieldCode);
            }
        }

        // 标注批内重复编码
        for (List<Integer> rowNumbers : codeRows.values()) {
            if (rowNumbers.size() > 1) {
                for (Integer rowNumber : rowNumbers) {
                    errors.add(rowNumber, "code", "编码在本次导入中重复");
                }
            }
        }

        // 批量按编码查询既有有效客户
        Map<String, CustomerArchiveEntity> customerByCode = new HashMap<>();
        if (!codeRows.isEmpty()) {
            List<CustomerArchiveEntity> existingList = customerArchiveDao.selectList(
                    Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                            .select(CustomerArchiveEntity::getId,
                                    CustomerArchiveEntity::getCode,
                                    CustomerArchiveEntity::getName,
                                    CustomerArchiveEntity::getCheckState,
                                    CustomerArchiveEntity::getSourceTenantId,
                                    CustomerArchiveEntity::getSourceId,
                                    CustomerArchiveEntity::getVersion)
                            .in(CustomerArchiveEntity::getCode, codeRows.keySet()));
            for (CustomerArchiveEntity entity : existingList) {
                customerByCode.put(entity.getCode(), entity);
            }
        }

        List<CustomerPreparedBO> prepared = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<CustomerTranslationImportDTO> row : rows) {
            Integer rowNumber = row.getRowNumber();
            CustomerTranslationImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            String nameTw = StringUtils.trimToNull(data.getNameTw());
            String nameEn = StringUtils.trimToNull(data.getNameEn());
            String nameVi = StringUtils.trimToNull(data.getNameVi());
            String nameJa = StringUtils.trimToNull(data.getNameJa());

            Set<String> rowTouched = new LinkedHashSet<>();
            if (nameTw != null) {
                rowTouched.add("nameTw");
            }
            if (nameEn != null) {
                rowTouched.add("nameEn");
            }
            if (nameVi != null) {
                rowTouched.add("nameVi");
            }
            if (nameJa != null) {
                rowTouched.add("nameJa");
            }

            CustomerPreparedBO bo = new CustomerPreparedBO();
            bo.setRowNumber(rowNumber);
            bo.setUpdateMode(true);
            bo.setCode(code);
            bo.setName(name);
            bo.setNameTw(nameTw);
            bo.setNameEn(nameEn);
            bo.setNameVi(nameVi);
            bo.setNameJa(nameJa);
            bo.setTouchedFields(rowTouched);

            if (code != null) {
                CustomerArchiveEntity existing = customerByCode.get(code);
                if (existing == null) {
                    errors.add(rowNumber, "code", "客户编码不存在");
                } else {
                    bo.setTargetId(existing.getId());
                    bo.setExpectedVersion(existing.getVersion());
                    if (name != null && !Objects.equals(name, existing.getName())) {
                        errors.add(rowNumber, "name", "名称与系统现有客户中文名称不一致");
                    }
                    // 本地人员按客户修改权限导入，开放应用不可借表格改写其他来源。
                    if (PartnerArchiveService.blocksOpenWrite(existing.getSourceTenantId(), existing.getSourceId())) {
                        errors.add(rowNumber, "code", "开放应用不能对外部客户修改多语言译名");
                    }
                    if (Objects.equals(existing.getCheckState(), CustomerAuditStateEnum.CHECKED.getValue())) {
                        errors.add(rowNumber, "code", "客户已通过业务审核，不允许修改多语言译名");
                    }
                }
            }
            prepared.add(bo);
        }
        return prepared;
    }

    /**
     * 委托客户档案服务在单个本地事务中整批提交多语言译名更新。
     *
     * <p>执行流程：步骤一 -> 调用经 Spring 代理的 {@link CustomerArchiveService#saveTranslationImported(List)}。</p>
     *
     * @param prepared 已校验通过的全部多语言准备对象
     */
    @Override
    protected void save(List<CustomerPreparedBO> prepared) {
        customerArchiveService.saveTranslationImported(prepared);
    }

    /** 判断当前登录用户是否具备指定操作权限码。 */
    private static boolean hasOperationPermission(String permissionCode) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }
}
