package com.diluxue.diplus.boot.module.business.partner.supplier.service;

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
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 供应商多语言 6 列 Excel 导入器。
 *
 * <p>仅在企业开启多语言（{@code partner.use_intl}）时放行；按编号定位既有有效供应商并核对名称一致，
 * 仅覆盖更新非空白译名（空串与纯空白均保留原值），改译名同时校验改名操作权及对应译名字段修改权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Component
public class PartnerTranslationImporter extends AbstractExcelImporter<PartnerTranslationImportDTO, PartnerTranslationImportDTO> {

    /** 多语言导入模板文件名。 */
    private static final String TEMPLATE_FILE_NAME = "供应商多语言导入模板.xlsx";

    private final PartnerSupplierService partnerSupplierService;
    private final PartnerArchiveService partnerArchiveService;
    private final PartnerSupplierDao partnerSupplierDao;
    private final FieldAccess fieldAccess;

    /**
     * 构造供应商多语言 6 列导入器。
     *
     * <p>执行流程：步骤一 -> 传递校验器给父类 -> 步骤二 -> 保存只读预检与事务保存协作依赖。</p>
     *
     * @param validator              Jakarta 校验器
     * @param partnerSupplierService 供应商业务服务
     * @param partnerArchiveService  共用档案服务
     * @param partnerSupplierDao     供应商扩展表 DAO
     * @param fieldAccess            字段权限注册表
     */
    public PartnerTranslationImporter(Validator validator,
                                      PartnerSupplierService partnerSupplierService,
                                      PartnerArchiveService partnerArchiveService,
                                      PartnerSupplierDao partnerSupplierDao,
                                      FieldAccess fieldAccess) {
        super(validator);
        this.partnerSupplierService = partnerSupplierService;
        this.partnerArchiveService = partnerArchiveService;
        this.partnerSupplierDao = partnerSupplierDao;
        this.fieldAccess = fieldAccess;
    }

    /**
     * 返回多语言 6 列输入 DTO 类型。
     *
     * <p>执行流程：步骤一 -> 返回 {@link PartnerTranslationImportDTO} 类型。</p>
     *
     * @return 多语言输入 DTO 类
     */
    @Override
    protected Class<PartnerTranslationImportDTO> inputType() {
        return PartnerTranslationImportDTO.class;
    }

    /**
     * 返回固定 6 列模板定义（编号、名称、繁体中文、英语、越南语、日语）。
     *
     * <p>执行流程：步骤一 -> 按约定顺序返回 6 个列定义对象。</p>
     *
     * @return 6 列模板定义列表
     */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("编号")
                        .formatDescription("必填；定位已有供应商编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称")
                        .formatDescription("必填；须与档案现有名一致，仅核对不改名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体中文")
                        .formatDescription("留空或纯空白不覆盖原值").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英语")
                        .formatDescription("留空或纯空白不覆盖原值").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南语")
                        .formatDescription("留空或纯空白不覆盖原值").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日语")
                        .formatDescription("留空或纯空白不覆盖原值").build()
        );
    }

    /**
     * 校验当前会话有效性及企业是否启用多语言，关闭时模板下载与两个导入入口全部拒绝。
     *
     * <p>执行流程：步骤一 -> 复核当前请求会话 ->
     * 步骤二 -> 读取配置检查 useIntl 是否开启，未开启则记录错误日志并抛出业务异常。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        PartnerConfigurationVO config = partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false);
        if (!Boolean.TRUE.equals(config.getUseIntl())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能");
            log.error("供应商多语言导入 - 未启用多语言配置, configKey: {}", PartnerArchiveService.CONFIG_KEY_USE_INTL, exception);
            throw exception;
        }
    }

    /**
     * 返回多语言模板文件名。
     *
     * <p>执行流程：步骤一 -> 返回固定模板文件名。</p>
     *
     * @return 模板文件名
     */
    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    /**
     * 返回多语言模板专属填写说明。
     *
     * <p>执行流程：步骤一 -> 返回定位、核名与空白保留说明。</p>
     *
     * @return 填写说明列表
     */
    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "仅更新既有供应商的四语译名，不新增供应商、不修改主名称。",
                "空白或纯空格译名列不会覆盖数据库中已有译名。",
                "超过 1,000 条多语言记录请按模板分批上传提交。"
        );
    }

    /**
     * 无写入地预检整批多语言导入行：改名与译名字段修改权、批内重复、既有供应商存在与名称一致、来源与审核锁。
     *
     * <p>执行流程：步骤一 -> 收集本批实际非空白的译名目标字段，校验改名操作权及对应译名字段修改权 ->
     * 步骤二 -> 统计批内编号重复并标注全部冲突行 ->
     * 步骤三 -> 批量只读查询目标编号对应的有效供应商主档与扩展，逐行核对存在性、名称一致、来源与审核锁 ->
     * 步骤四 -> 返回与输入等量的准备列表。</p>
     *
     * @param rows   全量原始输入行
     * @param errors 本轮错误收集器
     * @return 与输入等量的准备列表
     */
    @Override
    protected List<PartnerTranslationImportDTO> validateAndConvert(List<ExcelImportRowDTO<PartnerTranslationImportDTO>> rows,
                                                                   ExcelImportErrors errors) {
        // 1. 收集本批实际出现非空白译名的字段并立即核验字段修改权与改名操作权（缺权抛 30005）
        Set<String> touchedTranslationFields = new HashSet<>();
        Map<String, List<Integer>> codeRows = new HashMap<>();
        for (ExcelImportRowDTO<PartnerTranslationImportDTO> row : rows) {
            PartnerTranslationImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            if (code != null) {
                codeRows.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (StringUtils.isNotBlank(data.getNameTw())) {
                touchedTranslationFields.add("nameTw");
            }
            if (StringUtils.isNotBlank(data.getNameEn())) {
                touchedTranslationFields.add("nameEn");
            }
            if (StringUtils.isNotBlank(data.getNameVi())) {
                touchedTranslationFields.add("nameVi");
            }
            if (StringUtils.isNotBlank(data.getNameJa())) {
                touchedTranslationFields.add("nameJa");
            }
        }
        if (!touchedTranslationFields.isEmpty()) {
            if (!hasOperationPermission(PartnerSupplierService.PERM_UPDATE)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商编辑操作权限，无法更新译名");
            }
            if (!hasOperationPermission(PartnerSupplierService.PERM_RENAME)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商改名操作权限，无法更新译名");
            }
            for (String fieldCode : touchedTranslationFields) {
                fieldAccess.requireEdit(PartnerSupplierService.RESOURCE_SUPPLIER, fieldCode);
            }
        }

        // 2. 标注批内重复编号
        for (List<Integer> rowNumbers : codeRows.values()) {
            if (rowNumbers.size() > 1) {
                for (Integer rowNumber : rowNumbers) {
                    errors.add(rowNumber, "code", "编号在本次导入中重复");
                }
            }
        }

        // 3. 批量按编号只读查询有效供应商主档与扩展资料
        Map<String, PartnerArchiveEntity> archiveByCode = new HashMap<>();
        Map<Long, PartnerSupplierEntity> extById = new HashMap<>();
        if (!codeRows.isEmpty()) {
            List<PartnerArchiveEntity> archives = partnerArchiveService.list(
                    Wrappers.<PartnerArchiveEntity>lambdaQuery()
                            .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER.getValue())
                            .in(PartnerArchiveEntity::getCode, codeRows.keySet()));
            List<Long> ids = new ArrayList<>(archives.size());
            for (PartnerArchiveEntity archive : archives) {
                archiveByCode.put(archive.getCode(), archive);
                ids.add(archive.getId());
            }
            if (!ids.isEmpty()) {
                List<PartnerSupplierEntity> exts = partnerSupplierDao.selectList(
                        Wrappers.<PartnerSupplierEntity>lambdaQuery().in(PartnerSupplierEntity::getId, ids));
                for (PartnerSupplierEntity ext : exts) {
                    extById.put(ext.getId(), ext);
                }
            }
        }

        // 4. 逐行校验定位、名称匹配、来源保护及审核锁
        List<PartnerTranslationImportDTO> prepared = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<PartnerTranslationImportDTO> row : rows) {
            Integer rowNumber = row.getRowNumber();
            PartnerTranslationImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            if (code != null) {
                PartnerArchiveEntity archive = archiveByCode.get(code);
                if (archive == null) {
                    errors.add(rowNumber, "code", "供应商编号不存在");
                } else {
                    if (name != null && !name.equals(StringUtils.trimToNull(archive.getName()))) {
                        errors.add(rowNumber, "name", "名称与系统现有供应商名称不一致");
                    }
                    // 译名和整档维护共用调用端来源校验，不限制获授权的管理端人员。
                    if (PartnerArchiveService.blocksOpenWrite(archive)) {
                        errors.add(rowNumber, "code", "开放应用不能通过导入修改外部来源供应商译名");
                    }
                    PartnerSupplierEntity ext = extById.get(archive.getId());
                    if (ext == null) {
                        errors.add(rowNumber, "code", "供应商扩展资料缺失");
                    } else if (Objects.equals(ext.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
                        errors.add(rowNumber, "code", "供应商已审核，不允许修改译名");
                    }
                }
            }
            prepared.add(data);
        }
        return prepared;
    }

    /**
     * 委托供应商服务在单个本地事务中整批提交译名更新。
     *
     * <p>执行流程：步骤一 -> 调用经 Spring 代理的 {@link PartnerSupplierService#saveTranslations(List)}。</p>
     *
     * @param prepared 已校验通过的全部多语言行
     */
    @Override
    protected void save(List<PartnerTranslationImportDTO> prepared) {
        partnerSupplierService.saveTranslations(prepared);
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
