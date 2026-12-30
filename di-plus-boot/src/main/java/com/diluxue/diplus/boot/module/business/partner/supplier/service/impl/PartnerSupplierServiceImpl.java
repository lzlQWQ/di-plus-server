package com.diluxue.diplus.boot.module.business.partner.supplier.service.impl;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import com.diluxue.diplus.boot.module.system.openapi.OpenSourceAspect;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PartnerRows;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.srm.profile.service.impl.ProfileServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierAttachmentDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierPayTypeDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierActionDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerAttachmentEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierPayTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 往来单位供应商档案核心业务服务实现。
 *
 * <p>完整落地供应商主档与扩展资料并发事务写入、本页调序、启停、备用字段 1 快捷修改、
 * 普通/财务/附件三类独立审核状态机、付款方式明细维护与默认回写、附件列表维护、当前页投影导出、
 * 多语言跨页导出以及普通/多语言整批事务导入。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerSupplierServiceImpl extends ServiceImpl<PartnerSupplierDao, PartnerSupplierEntity>
        implements PartnerSupplierService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 企业税号组合查重槽位：银行账号一。 */
    private static final int BANK_ACCOUNT_SLOT_FIRST = 1;

    /** 企业税号组合查重槽位：银行账号二。 */
    private static final int BANK_ACCOUNT_SLOT_SECOND = 2;

    /** 字典项名称拼接分隔符。 */
    private static final String NAME_JOIN_DELIMITER = "、";

    /** 启用状态可读文字。 */
    private static final String TEXT_ENABLED = "启用";

    /** 停用状态可读文字。 */
    private static final String TEXT_DISABLED = "停用";

    /** 布尔标志可读文字：是。 */
    private static final String TEXT_YES = "是";

    /** 布尔标志可读文字：否。 */
    private static final String TEXT_NO = "否";

    /** 缺省操作人显示名，防止极端无登录姓名快照为空。 */
    private static final String DEFAULT_OPERATOR_NAME = "系统";

    /** 普通导出需将字典值转为字典名称的全部字典编码列表。 */
    private static final List<String> EXPORT_VALUE_DICT_CODES = List.of(
            DICT_SUPPLIER_CATEGORY,
            DICT_DELIVERY_TYPE,
            DICT_TRADE,
            DICT_PAY_TAX_TYPE,
            DICT_IS_SPECIFY,
            DICT_DEV_CAP,
            DICT_COOP_DEGREE,
            DICT_QUALITY_GRADE,
            DICT_PRICE_TIER,
            DICT_GRADE
    );

    private final PartnerArchiveService partnerArchiveService;
    @jakarta.annotation.Resource
    private PartnerBasicReferences basicReferences;

    /** 跨档案选用、锁定及回显凭证科目。 */
    @jakarta.annotation.Resource
    private SupplyReferences supply;
    private final PartnerCategoryService partnerCategoryService;
    private final PartnerSupplierPayTypeDao partnerSupplierPayTypeDao;
    private final PartnerSupplierAttachmentDao partnerSupplierAttachmentDao;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final FileDao fileDao;
    private final UserDao userDao;
    private final RoleDao roleDao;
    private final FieldAccess fieldAccess;

    /** 仅首次供货分类初始化才加载，避免供方准入反向依赖本服务。 */
    @Autowired
    private ObjectProvider<ProfileService> externalProfiles;

    /** 新接入档案还须带有非空状态，名称相同的历史下发来源不可接管。 */
    private static final String OPEN_APP_PREFIX = "openapi:";

    /**
     * 读取供应商档案页面生效配置与已确认导入模板契约。
     *
     * <p>执行流程：步骤一 -> 固定按供应商身份委托共用档案服务读取当前生效配置并返回。</p>
     *
     * @return 供应商页面生效配置视图
     */
    @Override
    public PartnerConfigurationVO queryConfiguration() {
        // 固定使用服务端可信身份 SUPPLIER 读取配置与已确认的导入模板列序
        return partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false);
    }

    /**
     * 按统一筛选、分类子树、表头条件及稳定排序分页查询供应商列表。
     *
     * <p>执行流程：步骤一 -> 校验分页与表头白名单权限并按需展开分类子树 ->
     * 步骤二 -> 若指定分类不存在则直接返回空分页结果 ->
     * 步骤三 -> 执行主扩展联表分页查询并批量装配分类、文件、字典、角色、人名与可见联系人 ->
     * 步骤四 -> 包装统一分页结果返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 供应商分页视图结果
     */
    @Override
    public PageResult<PartnerSupplierVO> queryPage(PartnerSupplierQueryDTO query) {
        // 规范化查询对象防止空引用
        PartnerSupplierQueryDTO safeQuery = query == null ? new PartnerSupplierQueryDTO() : query;
        // 校验表头筛选与排序白名单及实时字段查看权，并创建 MyBatis-Plus 分页对象
        Page<PartnerSupplierVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 若指定左侧分类树节点则展开整棵有效子树（含自身），节点无效时直接返回空页
        List<Long> categoryIds = resolveFilterCategorySubtree(safeQuery.getCategoryId());
        if (safeQuery.getCategoryId() != null && categoryIds.isEmpty()) {
            return PageUtil.convert2PageResult(page, List.of());
        }
        // 执行联表分页查询（内置逐表逻辑删除条件、LIKE 转义与稳定排序）
        PartnerSupplierQueryDTO escapedQuery = copyQueryWithEscapedLikes(safeQuery);
        escapedQuery.prepareFilters(pageFields, "partnerSupplier", query==null ? null : query.getExtensionFilter());
        List<PartnerSupplierVO> records = super.baseMapper.queryPage(page, escapedQuery, categoryIds);
        if (records != null && !records.isEmpty()) {
            // 批量装配关联展示信息，避免逐行 N+1 查询
            assembleSupplierDetails(records);
            // 以本页已获权的主档为边界，无准入查看权限时保持空值。
            var states = partnerArchiveService.admissionStates(PartnerArchiveEnum.SUPPLIER,
                    records.stream().map(PartnerSupplierVO::getId).toList());
            records.forEach(row -> row.setAdmitted(states.get(row.getId())));
        // 主档旧账号无论页面、关联或导出均只允许尾号。
        records.forEach(row -> {
            row.setBankAccount1(PartnerAccountService.masked(row.getBankAccount1()));
            row.setBankAccount2(PartnerAccountService.masked(row.getBankAccount2()));
            row.setAlipayAccount(PartnerAccountService.masked(row.getAlipayAccount()));
        });
        auditUsers.fillAuditNames(records, RESOURCE_SUPPLIER, false);
        records.forEach(row -> row.setCheckBy(null));
        }
        return PageUtil.convert2PageResult(page, records == null ? List.of() : records);
    }

    /**
     * 按主键查询单个有效供应商完整受控详情。
     *
     * <p>执行流程：步骤一 -> 校验主键非空并核对有效供应商主档与扩展资料同时存在 ->
     * 步骤二 -> 组装主档与扩展全量开放字段并批量补齐分类、文件、字典、角色、人名与可见联系人 ->
     * 步骤三 -> 返回受控详情视图。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 供应商详情视图
     */
    @Override
    public PartnerSupplierVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商 ID 不能为空", "queryDetail", String.valueOf(id));
        }
        // 按可信身份查询有效主档记录
        PartnerArchiveEntity archive = partnerArchiveService.getOne(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER.getValue())
                        .eq(PartnerArchiveEntity::getId, id),
                false);
        // 查询有效供应商扩展记录
        PartnerSupplierEntity extension = super.baseMapper.selectById(id);
        if (archive == null || extension == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "供应商档案不存在或不可访问", "queryDetail", String.valueOf(id));
        }
        // 断言不存在对侧工厂扩展记录，防止双重身份扩展污染读取
        partnerArchiveService.assertSingleExtension(PartnerArchiveEnum.SUPPLIER, id);
        // 将主档与扩展实体属性拷贝到统一视图对象
        PartnerSupplierVO detail = buildBaseSupplierVo(archive, extension);
        // 批量装配关联信息并裁剪受控联系人
        assembleSupplierDetails(List.of(detail));
        // 详情和列表沿用相同准入查看权，未授权时保留空值，不把未知状态当成未准入。
        detail.setAdmitted(partnerArchiveService.admissionStates(PartnerArchiveEnum.SUPPLIER, List.of(id)).get(id));
        fillEditCapabilities(archive, extension, detail);
        auditUsers.fillAuditNames(List.of(detail), RESOURCE_SUPPLIER, true);
        var actor = RequestUtil.getRequestUser();
        if (actor == null || !Boolean.TRUE.equals(actor.getAdministratorFlag())) detail.setCheckBy(null);
        return detail;
    }

    /**
     * 按负责该操作的权限和字段核对详情可办性。审核及准入字段的输出仍受各自查看权保护。
     *
     * @param archive 已验证身份的主档
     * @param extension 当前供应商扩展资料
     * @param detail 仅用于本次详情的输出
     */
    private void fillEditCapabilities(PartnerArchiveEntity archive, PartnerSupplierEntity extension, PartnerSupplierVO detail) {
        boolean nativeWrite = !PartnerArchiveService.blocksOpenWrite(archive);
        boolean basic = nativeWrite && Objects.equals(extension.getCheckState(), PartnerSupplierEnum.AUDIT_UNCHECKED);
        // 先校验操作和字段范围，避免只读用户从操作提示反推状态。
        if (hasOperationPermission(PERM_UPDATE) && hasEditableField(RESOURCE_SUPPLIER)) {
            detail.setBasicWritable(basic);
            boolean code = canEditSupplier("code");
            boolean type = canEditSupplier("supplierType");
            if (code || type) {
                // 可见时复用本次投影，不可见时只作一次内部判定。提交仍执行锁内校验。
                boolean direct = basic && (detail.getAdmitted() == null
                        ? partnerArchiveService.allowsIdentityEdit(archive.getId()) : !detail.getAdmitted());
                if (code) detail.setCodeWritable(direct);
                if (type) detail.setSupplierTypeWritable(direct);
            }
        }
        // 付款方式与附件使用各自授权，附件审核独立于基本资料审核。
        if (hasOperationPermission("partner:supplier:payTypeQuery") && hasOperationPermission("partner:supplier:payTypeUpdate")
                && hasEditableField(RESOURCE_PAY_TYPE)) {
            detail.setPayTypeWritable(basic);
        }
        if (hasOperationPermission("partner:supplier:attachmentList") && hasOperationPermission("partner:supplier:attachmentQuery")
                && hasOperationPermission("partner:supplier:attachmentUpdate") && hasEditableField(RESOURCE_ATTACHMENT)) {
            detail.setAttachmentWritable(nativeWrite && Objects.equals(extension.getFilesState(), PartnerSupplierEnum.AUDIT_UNCHECKED));
        }
    }

    /** 只遍历当前账号在本资源下有修改权的候选，沿用字段目录裁剪，避免详情加载全系统字段。 */
    private boolean hasEditableField(String resource) {
        RequestUser actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) return true;
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getFieldPermissions() == null) return false;
        return permission.getFieldPermissions().stream().anyMatch(grant -> grant != null
                && resource.equals(grant.getResourceCode()) && Boolean.TRUE.equals(grant.getCanEdit())
                && canEditDetailField(resource, grant.getFieldCode()));
    }

    /** 启停走独立操作，改名还需额外操作权。仅有这些授权时不能误报基本资料可编辑。 */
    private boolean canEditDetailField(String resource, String field) {
        if (!fieldAccess.canEdit(resource, field)) return false;
        if (!RESOURCE_SUPPLIER.equals(resource)) return true;
        return switch (field) {
            case "status" -> false;
            case "name", "shortName" -> hasOperationPermission(PERM_RENAME);
            case "nameTw", "nameEn", "nameVi", "nameJa" -> hasOperationPermission(PERM_RENAME)
                    && Boolean.TRUE.equals(queryConfiguration().getUseIntl());
            case "otherContactName", "otherContactPhone", "otherContactEmail", "otherContactPosition", "otherContactRemark" ->
                    fieldAccess.canView(RESOURCE_SUPPLIER, "otherContactSlot");
            default -> true;
        };
    }

    /**
     * 检查分组权限 -> 获取主档状态 -> 导入前校验实际调用端和分组审核锁 -> 按保存版本返回明细。
     *
     * @param id 供应商档案编号
     * @param section 付款方式或附件分组
     * @param writing 为真时预览导入
     * @return 已授权的当前分组数据
     * @throws BusinessException 分组无权限、应用越界或明细已审核时拒绝预览
     */
    @Override
    public PartnerRows.Sheet queryRowSheet(Long id, String section, boolean writing) {
        // 核对实际分组权限，禁止利用其他分组授权修改本组。
        var group = PartnerRows.authorize(PageModule.partnerSupplier, section, writing);
        // 从当前记录获得来源和审核状态，忽略请求中的任何同名列。
        var detail = queryDetail(id);
        // 附件采用独立审核锁，付款方式跟随普通审核状态。
        boolean files = group == PartnerRows.ATTACHMENTS;
        if (writing && (PartnerArchiveService.blocksOpenWrite(Boolean.TRUE.equals(detail.getExternalManaged()))
                || PartnerArchiveService.blocksOpenWrite(detail.getSourceTenantId(), detail.getSourceId()))) {
            // 不返回受限的明细内容或当前来源标识。
            throw businessError(UserErrorCode.NO_PERMISSION, "开放应用不能通过导入修改外部来源供应商明细",
                    "queryRowSheet", String.valueOf(id));
        }
        // 与正式保存保持相同审核边界。
        if (writing && !Objects.equals(PartnerSupplierEnum.AUDIT_UNCHECKED,
                files ? detail.getFilesState() : detail.getCheckState())) {
            // 普通审核和附件审核独立生效。
            throw businessError(UserErrorCode.PARAM_ERROR, "已审核的明细不允许导入", "queryRowSheet", String.valueOf(id));
        }
        // 附带父档和扩展版本以便写入时复核。
        return new PartnerRows.Sheet(id, detail.getVersion(), detail.getExtensionVersion(),
                files ? queryAttachments(id) : queryPayTypes(id));
    }

    /**
     * 在可重复读本地事务中新建供应商主档、扩展资料及多选分类关系。
     *
     * <p>执行流程：步骤一 -> 校验业务枚举取值、开启多语言门禁、字典项、角色及文件绑定 ->
     * 步骤二 -> 若未手填编码则自动分配 PS 平台编码，加同身份范围锁串行核对重名、启用简称与企业税号 ->
     * 步骤三 -> 写入主档及分类关系 -> 步骤四 -> 复用主档主键写入供应商扩展记录并返回 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建供应商档案主键 ID
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建供应商档案"
    )
    public Long create(PartnerSupplierAddDTO input) {
        return createArchive(input, null);
    }

    /**
     * 专用新增：核对应用来源与字段权限 -> 转换允许的字段 -> 复用主档建档与编号 -> 首次组合初始化。
     *
     * @param input 来源供应商基本资料及状态
     * @return 本地供应商主键
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "外部同步供应商")
    public Long createExternal(PartnerSupplierExternalAddDTO input) {
        OpenSourceAspect.current();
        requireOperationPermission(PERM_CREATE, "缺少供应商新建权限");
        // 显式白名单转换，不接受本地编码、审核、资金账户、开票信息或评分。
        var data = new PartnerSupplierAddDTO();
        data.setName(input.getName());
        data.setSupplierType(input.getSupplierType());
        data.setExternalCode(input.getExternalCode());
        data.setShortName(input.getShortName());
        data.setContactName(input.getContactName());
        data.setContactPhone(input.getContactPhone());
        data.setContactEmail(input.getContactEmail());
        data.setAddress(input.getAddress());
        data.setRemark(input.getRemark());
        return createArchive(data, input);
    }

    /**
     * 专用更新：锁定本地主扩展双版本 -> 核对来源归属 -> 校验状态、改名和字段权限 -> 差异更新。
     *
     * @param input 来源状态、外部字段与本地双版本
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]?.id", operation = "外部更新供应商")
    public void updateExternal(PartnerSupplierExternalUpdateDTO input) {
        var source = OpenSourceAspect.current();
        requireOperationPermission(PERM_UPDATE, "缺少供应商编辑权限");
        var before = partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, input.getId(), input.getVersion());
        // 本地或旧下发档案即使业务代码、来源字符串恰好相同也不允许认领。
        if (before.getExternalMode() == null || !Objects.equals(before.getSourceTenantId(), OPEN_APP_PREFIX + source.appId())
                || !Objects.equals(before.getSourceId(), source.externalId())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "当前应用无权更新该来源档案");
        }
        var extension = lockExtensionWithVersion(input.getId(), input.getExtensionVersion());
        var delta = copyArchiveEntity(before);
        applyExternalState(delta, input);
        // 缺省不改变，传空串明确清空。不得由外部改写未开放的本地字段。
        delta.setName(StringUtils.trimToNull(input.getName()));
        if (input.getShortName() != null) delta.setShortName(StringUtils.trimToNull(input.getShortName()));
        if (input.getExternalCode() != null) delta.setExternalCode(StringUtils.trimToNull(input.getExternalCode()));
        if (input.getContactName() != null) delta.setContactName(StringUtils.trimToNull(input.getContactName()));
        if (input.getContactPhone() != null) delta.setContactPhone(StringUtils.trimToNull(input.getContactPhone()));
        if (input.getContactEmail() != null) delta.setContactEmail(StringUtils.trimToNull(input.getContactEmail()));
        if (input.getAddress() != null) delta.setAddress(StringUtils.trimToNull(input.getAddress()));
        if (input.getRemark() != null) delta.setRemark(StringUtils.trimToNull(input.getRemark()));
        // 改名与变更供货类型均以锁内差异判定，未更改字段不要求额外操作权。
        boolean renamed = !Objects.equals(before.getName(), delta.getName()) || !Objects.equals(before.getShortName(), delta.getShortName());
        // 本地审核后仍允许来源暂停或撤回，但不能借状态同步改写审核过的业务值。
        boolean typeChanged = !Objects.equals(extension.getSupplierType(), input.getSupplierType());
        if (Objects.equals(extension.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED)
                && (renamed || typeChanged || !Objects.equals(before.getExternalCode(), delta.getExternalCode())
                || !Objects.equals(before.getContactName(), delta.getContactName())
                || !Objects.equals(before.getContactPhone(), delta.getContactPhone())
                || !Objects.equals(before.getContactEmail(), delta.getContactEmail())
                || !Objects.equals(before.getAddress(), delta.getAddress())
                || !Objects.equals(before.getRemark(), delta.getRemark()))) {
            // 整笔拒绝并由上层回滚来源版本，调用方可用当前资料单独提交状态。
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商已审核，修改资料请先撤审。仅同步状态时请保留当前资料",
                    "updateExternal", String.valueOf(before.getId()));
        }
        // 仅发生改名时复核改名权限。
        if (renamed) requireOperationPermission(PERM_RENAME, "缺少供应商改名操作权限");
        boolean activated = !Objects.equals(before.getStatus(), delta.getStatus())
                && Objects.equals(delta.getStatus(), PartnerArchiveEnum.STATUS_ENABLED);
        if (renamed || activated) {
            var rows = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER);
            partnerArchiveService.validateUniqueNameAndShortName(rows, delta, Boolean.TRUE.equals(queryConfiguration().getAllowDuplicateName()));
        }
        // 复用主档及扩展差异校验，已建立本地组合时禁止单独改写供货类型。
        partnerArchiveService.update(before, delta, null);
        if (typeChanged) {
            var target = copyExtensionEntity(extension);
            target.setSupplierType(input.getSupplierType());
            persistExtensionDiff(extension, target);
        }
        initializeExternalProfile(input.getId(), input);
    }

    /** 校验来源状态、业务权限和每个接收字段的编辑权 -> 写入来源和档案状态，不触碰本地审核。 */
    private void applyExternalState(PartnerArchiveEntity archive, PartnerSupplierExternalAddDTO input) {
        var source = OpenSourceAspect.current();
        ExternalSupplierMode mode;
        try {
            mode = ExternalSupplierMode.valueOf(input.getExternalMode());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "外部接入状态无效");
        }
        if (!PartnerSupplierEnum.isValidSupplierType(input.getSupplierType())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "供货类型无效");
        }
        // 状态上限由单独授权的来源接口和原业务权限共同决定，不能由普通更新提升。
        if (mode.allowsMaterial()) {
            requireOperationPermission(PERM_ENABLE, "缺少供应商启用权限");
            requireOperationPermission("srm:profile:admit", "缺少供方准入权限");
            if (mode == ExternalSupplierMode.PURCHASE) requireOperationPermission(PERM_APPROVE, "缺少供应商审核权限");
        } else {
            requireOperationPermission(PERM_DISABLE, "缺少供应商停用权限");
        }
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "name");
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "status");
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "supplierType");
        if (input.getExternalCode() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "externalCode");
        if (input.getShortName() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "shortName");
        if (input.getContactName() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "contactName");
        if (input.getContactPhone() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "contactPhone");
        if (input.getContactEmail() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "contactEmail");
        if (input.getAddress() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "address");
        if (input.getRemark() != null) fieldAccess.requireEdit(RESOURCE_SUPPLIER, "remark");
        archive.setSourceTenantId(OPEN_APP_PREFIX + source.appId());
        archive.setSourceId(source.externalId());
        archive.setExternalMode(mode.name());
        archive.setExternalBasis(input.getExternalBasis().trim());
        // 来源恢复只解除外部限制。本地停用或清退保留至本地授权人员显式启用。
        archive.setStatus(mode.allowsMaterial() && !Objects.equals(archive.getLocalDisabled(), PartnerArchiveEnum.FLAG_YES)
                ? PartnerArchiveEnum.STATUS_ENABLED : PartnerArchiveEnum.STATUS_DISABLED);
    }

    /** 未传首批组合时不推测分类或维护人，可由来源补充或经本地关联准入建立，后续组合沿用本地权限。 */
    private void initializeExternalProfile(Long id, PartnerSupplierExternalAddDTO input) {
        if (input.getCategoryIds() == null && input.getPrimaryCategoryId() == null && input.getOwnerId() == null) return;
        if (!ExternalSupplierMode.valueOf(input.getExternalMode()).allowsMaterial()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "当前来源状态不能初始化供货组合");
        }
        externalProfiles.getObject().initializeExternal(id, input.getSupplierType(), input.getCategoryIds(), input.getPrimaryCategoryId(), input.getOwnerId());
    }

    /** 统一新建管线，外部信息只允许来自专用入口；普通新建仍按本地档案处理。 */
    private Long createArchive(PartnerSupplierAddDTO input, PartnerSupplierExternalAddDTO external) {
        if (input == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "新增供应商参数不能为空", "create", "null");
        }
        // 校验供货类型、条码方向、信用评估及开关标志合法性
        validateSupplierEnumsOnCreate(input);
        // 读取当前企业生效配置（重名策略与多语言开关）
        PartnerConfigurationVO config = queryConfiguration();
        boolean useIntl = Boolean.TRUE.equals(config.getUseIntl());
        boolean allowDuplicateName = Boolean.TRUE.equals(config.getAllowDuplicateName());
        // 企业关闭多语言时禁止写入四语译名
        validateIntlAllowedOnWrite(useIntl, input.getNameTw(), input.getNameEn(), input.getNameVi(), input.getNameJa());
        // 校验付款方式、发票类型字典项与电脑端角色有效性
        validateDictDataId(DICT_PAY_TYPE, input.getPayTypeId(), "付款方式");
        validateDictDataId(DICT_INVOICE_TYPE, input.getInvoiceTypeId(), "发票类型");
        List<Long> normalizedRoles = deduplicateAndValidateRoles(input.getPcRoleIds());
        // 逐个核验基本资料三张图片与主附件的文件目录与上传归属
        verifyArchiveFileBinding(input.getImageFileId1(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        verifyArchiveFileBinding(input.getImageFileId2(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        verifyArchiveFileBinding(input.getImageFileId3(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);
        verifyArchiveFileBinding(input.getAttachmentFileId(), null, PartnerArchiveService.FIELD_ATTACHMENT_FILE_ID);

        // 按槽位合并并逐属性校验其他联系人权限与合法性
        List<PartnerContactBO> mergedContacts = partnerArchiveService.mergeContacts(
                PartnerArchiveEnum.SUPPLIER, List.of(), input.getOtherContacts(), true);

        // 留空编码时走平台统一编号（PS 前缀），手填编码去除首尾空白
        ProfileServiceImpl.validateCode(input.getCode());
        String effectiveCode = StringUtils.trimToNull(input.getCode());
        if (effectiveCode == null) {
            effectiveCode = partnerArchiveService.generateCode(PartnerArchiveEnum.SUPPLIER);
        }

        // 组装主档候选实体用于范围锁查重与建档
        PartnerArchiveEntity archive = buildArchiveForCreate(input, effectiveCode, mergedContacts, normalizedRoles);
        if (external != null) applyExternalState(archive, external);
        // 在可重复读事务中锁定供应商身份范围，串行校验名称及启用简称唯一性
        List<PartnerArchiveEntity> lockedRows = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER);
        partnerArchiveService.validateUniqueNameAndShortName(lockedRows, archive, allowDuplicateName);

        // 校验企业税号唯一性及其与银行账号一、二组合的唯一性
        String normalizedTax = StringUtils.trimToNull(input.getEnterpriseTaxNumber());
        validateEnterpriseTaxUniqueness(normalizedTax, archive.getBankAccount1(), archive.getBankAccount2(), null);

        // 分配排序号：未手填时取当前最大有效排序号加 1
        Integer effectiveSortOrder = input.getSortOrder();
        if (effectiveSortOrder == null) {
            effectiveSortOrder = nextSortOrder();
        }

        // 写入共用主档表与多选分类关系，获取雪花主键 ID
        Long archiveId = partnerArchiveService.create(archive, input.getCategoryIds());

        // 复用主档主键构造并插入供应商扩展表记录
        PartnerSupplierEntity extension = buildExtensionForCreate(archiveId, input, normalizedTax, effectiveSortOrder);
        insertExtensionWithConflictHandling(extension);

        log.info("供应商档案 - 新建成功, supplierId: {}", archiveId);
        var createdId = archiveId;
        pageFields.save("partnerSupplier",Long.valueOf(createdId),input.getExtensions(),true);
        if (external != null) initializeExternalProfile(createdId, external);
        return createdId;
    }

    /**
     * 在可重复读本地事务中更新供应商主档、扩展资料及多选分类关系差异。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表并核对双版本、开放应用归属及普通审核锁 ->
     * 步骤二 -> 以最新原值构造更新基线并通过 fieldAccess.merge 合并合法提交项 ->
     * 步骤三 -> 校验多语言开关、实际改名权、重名/简称、企业税号、字典项、角色、联系人与文件绑定 ->
     * 步骤四 -> 分别差异更新主档（含分类关系）与扩展表并推进对应乐观锁版本。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0]?.id",
            operation = "编辑供应商档案"
    )
    public void update(PartnerSupplierUpdateDTO input) {
        if (input == null || input.getId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "编辑供应商定位参数不能为空", "update", "null");
        }
        // 锁定供应商主档与扩展资料并核对双版本、开放应用归属与未审核状态
        PartnerArchiveEntity beforeArchive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getId(), input.getVersion());
        PartnerSupplierEntity beforeExtension = lockExtensionWithVersion(input.getId(), input.getExtensionVersion());
        ensureMutableUnchecked(beforeArchive, beforeExtension, "update");

        // 读取当前有效分类 ID 列表并构造基于最新数据库原值的更新基线
        List<Long> beforeCategoryIds = partnerArchiveService.queryCategoryIds(beforeArchive.getId());
        PartnerSupplierUpdateDTO original = buildUpdateBaseline(beforeArchive, beforeExtension, beforeCategoryIds);
        // 经字段权限合并合法提交属性并对已提交字段逐项执行 Update 组校验
        PartnerSupplierUpdateDTO merged = fieldAccess.merge(original, input);

        // 读取生效配置并校验多语言修改门禁（关闭多语言时禁止修改任意译名）
        PartnerConfigurationVO config = queryConfiguration();
        boolean useIntl = Boolean.TRUE.equals(config.getUseIntl());
        boolean allowDuplicateName = Boolean.TRUE.equals(config.getAllowDuplicateName());
        validateIntlChangesOnUpdate(useIntl, beforeExtension, merged);

        // 核对名称、简称或四语译名是否实际变更，实际变更必须具备改名操作权
        if (isRenameTriggered(beforeArchive, beforeExtension, merged)) {
            requireOperationPermission(PERM_RENAME, "缺少供应商改名操作权限");
        }

        // 校验合并后的枚举、标志位及条码默认方向联动
        validateSupplierEnumsOnMerged(merged);
        // 仅当付款方式或发票类型变更且非空时核对启用字典项
        if (!Objects.equals(beforeArchive.getPayTypeId(), merged.getPayTypeId())) {
            validateDictDataId(DICT_PAY_TYPE, merged.getPayTypeId(), "付款方式");
        }
        if (!Objects.equals(beforeArchive.getInvoiceTypeId(), merged.getInvoiceTypeId())) {
            validateDictDataId(DICT_INVOICE_TYPE, merged.getInvoiceTypeId(), "发票类型");
        }
        // 仅当 PC 角色发生变更时核对目标角色有效性
        List<Long> targetRoleIds = Objects.equals(beforeArchive.getPcRoleIds(), merged.getPcRoleIds())
                ? beforeArchive.getPcRoleIds()
                : deduplicateAndValidateRoles(merged.getPcRoleIds());
        merged.setPcRoleIds(targetRoleIds);

        // 仅对实际变更且非空的新文件绑定执行归属与目录校验
        verifyChangedFileBinding(beforeArchive.getImageFileId1(), merged.getImageFileId1(),
                beforeArchive.getId(), PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        verifyChangedFileBinding(beforeArchive.getImageFileId2(), merged.getImageFileId2(),
                beforeArchive.getId(), PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        verifyChangedFileBinding(beforeArchive.getImageFileId3(), merged.getImageFileId3(),
                beforeArchive.getId(), PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);
        verifyChangedFileBinding(beforeExtension.getAttachmentFileId(), merged.getAttachmentFileId(),
                beforeArchive.getId(), PartnerArchiveService.FIELD_ATTACHMENT_FILE_ID);

        // 按槽位合并并逐项核权其他联系人（未提交时原样保留）
        List<PartnerContactBO> incomingContacts = fieldAccess.submitted(input, "otherContacts")
                ? input.getOtherContacts() : null;
        List<PartnerContactBO> mergedContacts = partnerArchiveService.mergeContacts(
                PartnerArchiveEnum.SUPPLIER, beforeArchive.getOtherContacts(), incomingContacts, false);

        // 构造目标主档实体并在名称/简称变化时加范围锁查重
        PartnerArchiveEntity deltaArchive = buildDeltaArchive(beforeArchive, merged, mergedContacts);
        // 若显式修改了付款方式 ID，同步清除历史未匹配字典原名保持互斥
        if (fieldAccess.submitted(input, "payTypeId") && fieldAccess.canEdit(RESOURCE_SUPPLIER, "payTypeId")) {
            deltaArchive.setPayTypeName(null);
        }
        if (!Objects.equals(beforeArchive.getName(), deltaArchive.getName())
                || !Objects.equals(beforeArchive.getShortName(), deltaArchive.getShortName())) {
            List<PartnerArchiveEntity> lockedRows = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER);
            partnerArchiveService.validateUniqueNameAndShortName(lockedRows, deltaArchive, allowDuplicateName);
        }

        // 构造目标扩展实体并校验企业税号及银行账号组合唯一性（排除自身）
        String normalizedTax = StringUtils.trimToNull(merged.getEnterpriseTaxNumber());
        validateEnterpriseTaxUniqueness(
                normalizedTax, deltaArchive.getBankAccount1(), deltaArchive.getBankAccount2(), beforeArchive.getId());
        PartnerSupplierEntity deltaExtension = buildDeltaExtension(beforeExtension, merged, normalizedTax);

        // 区分分类未提交（传 null 保留）与合法提交（可能为空列表表示清空）
        List<Long> targetCategoryIds = fieldAccess.submitted(input, "categoryIds")
                && fieldAccess.canEdit(RESOURCE_SUPPLIER, "categoryIds")
                ? (merged.getCategoryIds() == null ? List.of() : merged.getCategoryIds())
                : null;

        // 差异更新主档与分类关系
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("partnerSupplier", beforeArchive.getId(), input.getExtensions(), false);
        if (extensionsChanged) {
            partnerArchiveService.update(beforeArchive, deltaArchive, targetCategoryIds, true);
        } else {
            partnerArchiveService.update(beforeArchive, deltaArchive, targetCategoryIds);
        }
        // 差异更新供应商扩展表（支持显式置空与版本推进）
        persistExtensionDiff(beforeExtension, deltaExtension);

        log.info("供应商档案 - 编辑成功, supplierId: {}", beforeArchive.getId());
    }

    /**
     * 批量启停供应商档案（仅允许 0→1 或 1→0，不改变三组审核状态）。
     *
     * <p>执行流程：步骤一 -> 校验启停专属载荷、精确启用/停用操作权与 status 字段修改权 ->
     * 步骤二 -> 按 ID 升序锁定全部目标主档与扩展表，逐行核对版本、启用资格与前置状态，启用时再复核重名 ->
     * 步骤三 -> 仅带前置状态与旧版本号条件更新主表 status，不触碰审核状态 ->
     * 步骤四 -> 逐档投递批量审计事件。</p>
     *
     * @param input 仅包含 {@code targets} 与 {@code status} 的启停请求体
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void changeStatus(PartnerSupplierActionDTO input) {
        // 校验启停动作专属载荷且目标状态必须为 0 或 1
        validateStatusActionPayload(input);
        Integer targetStatus = input.getStatus();
        Integer expectedStatus = Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED)
                ? PartnerArchiveEnum.STATUS_DISABLED
                : PartnerArchiveEnum.STATUS_ENABLED;
        // 按目标状态精确核对启用或停用操作权，并校验 status 字段修改权
        String permCode = Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED) ? PERM_ENABLE : PERM_DISABLE;
        requireOperationPermission(permCode, Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED)
                ? "缺少供应商启用操作权限" : "缺少供应商停用操作权限");
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "status");

        // 去重并按主键升序锁定全部目标记录
        List<PartnerSupplierActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "changeStatus");
        List<PartnerArchiveEntity> lockedArchives = new ArrayList<>(sortedTargets.size());
        for (PartnerSupplierActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.SUPPLIER, target.getId(), target.getVersion());
            lockExtensionWithVersion(target.getId(), target.getExtensionVersion());
            // 普通开放接口不得替代专用来源同步，本地启用也不能越过暂停或未核准状态。
            requireNativeWrite(archive, "changeStatus");
            if (Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED) && !PartnerArchiveService.allowsEnable(archive)) {
                // 保留可修改资料的能力，拒绝仅靠本地启用扩大业务范围。
                throw businessError(UserErrorCode.PARAM_ERROR, "当前外部核准状态不允许启用，请先核准物料或采购业务",
                        "changeStatus", String.valueOf(archive.getId()));
            }
            // 已准入记录必须通过整档流程。
            partnerArchiveService.requireUnmanaged(archive.getId());
            // 禁止重复同态启停，批内混入已处目标态整批拒绝
            if (Objects.equals(archive.getStatus(), targetStatus)) {
                String msg = Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED)
                        ? "所选记录中存在已启用供应商，不能重复启用"
                        : "所选记录中存在已停用供应商，不能重复停用";
                throw businessError(UserErrorCode.PARAM_ERROR, msg, "changeStatus", String.valueOf(archive.getId()));
            }
            lockedArchives.add(archive);
        }

        // 在第一条写入前复核整批，避免同一简称被两个原本都停用的供应商同时占用。
        if (Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED)) {
            partnerArchiveService.validateSupplierEnable(lockedArchives.stream()
                    .map(PartnerArchiveEntity::getId).collect(Collectors.toSet()));
        }
        // 写入前复核会话并逐行执行带前置状态与旧版本的条件更新
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = Objects.equals(targetStatus, PartnerArchiveEnum.STATUS_ENABLED) ? "启用供应商档案" : "停用供应商档案";
        for (PartnerArchiveEntity archive : lockedArchives) {
            PartnerArchiveEntity patch = new PartnerArchiveEntity();
            patch.setId(archive.getId());
            patch.setStatus(targetStatus);
            // 仅对专用同步的档案保留本地决定，与主表状态、版本一并更新。
            patch.setLocalDisabled(PartnerArchiveService.localDisabled(archive, targetStatus));
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateArchiveStatus(patch, expectedStatus, archive.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商状态已变更，请刷新后重试",
                        "changeStatus", String.valueOf(archive.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("status")
                    .label("启停状态")
                    .before(describeStatus(expectedStatus))
                    .after(describeStatus(targetStatus))
                    .build());
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("供应商档案 - 批量启停成功, count: {}", lockedArchives.size());
    }

    /**
     * 批量快捷修改供应商备用字段 1（校验来源、审核锁与 {@code extendStr1} 修改权）。
     *
     * <p>执行流程：步骤一 -> 校验快捷修改专属载荷与 extendStr1 字段修改权 ->
     * 步骤二 -> 按 ID 升序锁定全部目标主档与扩展表，校验调用权限且普通未审 ->
     * 步骤三 -> 条件更新主档 extendStr1 并推进主表版本 -> 步骤四 -> 逐档投递批量审计事件。</p>
     *
     * @param input 仅包含 {@code targets} 与 {@code extendStr1} 的请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeExtension(PartnerSupplierActionDTO input) {
        // 校验快捷修改仅传 targets 与显式提交的 extendStr1
        validateExtensionActionPayload(input);
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "extendStr1");

        String targetValue = StringUtils.trimToNull(input.getExtendStr1());
        List<PartnerSupplierActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "changeExtension");
        List<PartnerArchiveEntity> lockedArchives = new ArrayList<>(sortedTargets.size());
        for (PartnerSupplierActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.SUPPLIER, target.getId(), target.getVersion());
            PartnerSupplierEntity ext = lockExtensionWithVersion(target.getId(), target.getExtensionVersion());
            ensureMutableUnchecked(archive, ext, "changeExtension");
            lockedArchives.add(archive);
        }

        // 写库前复核当前会话并逐行条件更新备用字段 1
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (PartnerArchiveEntity archive : lockedArchives) {
            PartnerArchiveEntity patch = new PartnerArchiveEntity();
            patch.setId(archive.getId());
            patch.setExtendStr1(targetValue);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateArchiveExtendStr1(patch, archive.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商档案已变更，请刷新后重试",
                        "changeExtension", String.valueOf(archive.getId()));
            }
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "修改供应商备用字段1", List.of());
        }
        log.info("供应商档案 - 批量修改备用字段1成功, count: {}", lockedArchives.size());
    }

    /**
     * 在未按供货类型与字典分类筛选的前提下，交换当前页相邻两行供应商的 {@code sortOrder}。
     *
     * <p>执行流程：步骤一 -> 校验调序专属载荷、精确上下移操作权、sortOrder 字段修改权及禁止筛选限制 ->
     * 步骤二 -> 在同一事务内按 query 重查当前页验证目标行与相邻行在当前页真实相邻且未越界 ->
     * 步骤三 -> 按主键升序锁定两行主档与扩展表，核验双版本及调用端权限 ->
     * 步骤四 -> 计算互换后的 sortOrder，带版本号更新两行扩展记录并投递审计事件。</p>
     *
     * @param input 仅包含相邻两行双版本定位、方向与查询分页条件的请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOrder(PartnerSupplierActionDTO input) {
        // 校验调序专属参数与方向字面量
        validateOrderActionPayload(input);
        boolean moveUp = PartnerSupplierEnum.DIRECTION_UP.equals(input.getDirection());
        requireOperationPermission(moveUp ? PERM_UP : PERM_DOWN, moveUp ? "缺少供应商上移操作权限" : "缺少供应商下移操作权限");
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "sortOrder");

        // 按供货类型或供应商分类筛选（含表头筛选）时禁止调序
        PartnerSupplierQueryDTO query = input.getQuery();
        if (query.getSupplierType() != null
                || StringUtils.isNotBlank(query.getSupplierCategory())
                || hasOrderBlockedHeaderFilter(query)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "按供货类型或供应商分类筛选时不支持调整顺序",
                    "changeOrder", String.valueOf(input.getId()));
        }

        // 在当前事务内按相同查询条件与分页参数重查当前页核验相邻位置
        Page<PartnerSupplierVO> page = PageUtil.convert2PageQuery(query);
        List<Long> categoryIds = resolveFilterCategorySubtree(query.getCategoryId());
        PartnerSupplierQueryDTO escapedQuery = copyQueryWithEscapedLikes(query);
        List<PartnerSupplierVO> pageRows = (query.getCategoryId() != null && categoryIds.isEmpty())
                ? List.of()
                : super.baseMapper.queryPage(page, escapedQuery, categoryIds);
        verifyPageAdjacency(pageRows, input.getId(), input.getAdjacentId(), moveUp);

        // 按主键升序依次加锁两行主档与扩展表，防止并发死锁
        Long firstId = Math.min(input.getId(), input.getAdjacentId());
        Long secondId = Math.max(input.getId(), input.getAdjacentId());
        Map<Long, PartnerArchiveEntity> archiveMap = new HashMap<>(2);
        Map<Long, PartnerSupplierEntity> extMap = new HashMap<>(2);
        lockOrderTarget(firstId, input, archiveMap, extMap);
        lockOrderTarget(secondId, input, archiveMap, extMap);

        PartnerSupplierEntity currentExt = extMap.get(input.getId());
        PartnerSupplierEntity adjacentExt = extMap.get(input.getAdjacentId());
        // 计算交换后的排序号：同序号或含空序号时按目标方向拉开 1 位确保互换后顺序明确变化
        int[] swappedOrders = computeSwappedSortOrders(currentExt.getSortOrder(), adjacentExt.getSortOrder(), moveUp);
        int nextCurrentSort = swappedOrders[0];
        int nextAdjacentSort = swappedOrders[1];

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        updateSingleSortOrder(currentExt, nextCurrentSort, operatorId, now);
        updateSingleSortOrder(adjacentExt, nextAdjacentSort, operatorId, now);

        String operation = moveUp ? "上移供应商排序" : "下移供应商排序";
        publishSortOrderAudit(currentExt.getId(), currentExt.getSortOrder(), nextCurrentSort, operation);
        publishSortOrderAudit(adjacentExt.getId(), adjacentExt.getSortOrder(), nextAdjacentSort, operation);
        log.info("供应商档案 - 本页调序成功, supplierId: {}", input.getId());
    }

    /**
     * 批量办理供应商普通审核或撤销普通审核（00 ↔ 10）。
     *
     * <p>执行流程：步骤一 -> 校验审核专属载荷与精确审/撤审权限 ->
     * 步骤二 -> 按 ID 升序锁定全部目标主档与扩展表，核验开放应用归属与前置状态（00→10 或 10→00） ->
     * 步骤三 -> 带前置状态与旧扩展版本条件更新普通审核状态及审核人/时间 ->
     * 步骤四 -> 逐档投递批量审计事件。</p>
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的审核请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeApproval(PartnerSupplierActionDTO input) {
        validateApprovalActionPayload(input, "changeApproval");
        boolean approve = Boolean.TRUE.equals(input.getApproved());
        requireOperationPermission(approve ? PERM_APPROVE : PERM_REVOKE,
                approve ? "缺少供应商审核操作权限" : "缺少供应商撤审操作权限");

        List<PartnerSupplierActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "changeApproval");
        List<PartnerSupplierEntity> lockedExtensions = new ArrayList<>(sortedTargets.size());
        for (PartnerSupplierActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.SUPPLIER, target.getId(), target.getVersion());
            PartnerSupplierEntity ext = lockExtensionWithVersion(target.getId(), target.getExtensionVersion());
            // 限制开放应用借普通操作改写其他来源，本地按本动作权限办理。
            requireNativeWrite(archive, "changeApproval");
            validateNormalApprovalPrecondition(ext, approve);
            lockedExtensions.add(ext);
        }

        // 写库前复核当前请求会话并执行严格状态机条件更新
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int expectedCheck = approve ? PartnerSupplierEnum.AUDIT_UNCHECKED : PartnerSupplierEnum.AUDIT_CHECKED;
        int targetCheck = approve ? PartnerSupplierEnum.AUDIT_CHECKED : PartnerSupplierEnum.AUDIT_UNCHECKED;
        String operation = approve ? "审核供应商档案" : "撤销供应商档案审核";
        for (PartnerSupplierEntity ext : lockedExtensions) {
            PartnerSupplierEntity patch = new PartnerSupplierEntity();
            patch.setId(ext.getId());
            patch.setCheckState(targetCheck);
            patch.setCheckBy(approve ? operatorId : null);
            patch.setCheckTime(approve ? now : null);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateCheckState(
                    patch, expectedCheck, PartnerSupplierEnum.AUDIT_UNCHECKED, ext.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商审核状态已变更，请刷新后重试",
                        "changeApproval", String.valueOf(ext.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("checkState")
                    .label("审核状态")
                    .before(PartnerSupplierEnum.describeAuditState(expectedCheck))
                    .after(PartnerSupplierEnum.describeAuditState(targetCheck))
                    .build());
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.SUPPLIER, ext.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("供应商档案 - 批量普通审核流转成功, count: {}", lockedExtensions.size());
    }

    /**
     * 批量办理供应商财务审核或撤销财务审核（10 ↔ 11）。
     *
     * <p>执行流程：步骤一 -> 校验审核专属载荷与精确财审/撤财审权限 ->
     * 步骤二 -> 按 ID 升序锁定全部目标主档与扩展表，核验开放应用归属与前置状态（10→11 或 11→10） ->
     * 步骤三 -> 带前置状态与旧扩展版本条件更新财务审核状态及财审人/时间 ->
     * 步骤四 -> 逐档投递批量审计事件。</p>
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的财审请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeFinanceApproval(PartnerSupplierActionDTO input) {
        validateApprovalActionPayload(input, "changeFinanceApproval");
        boolean approve = Boolean.TRUE.equals(input.getApproved());
        requireOperationPermission(approve ? PERM_FINANCE_APPROVE : PERM_FINANCE_REVOKE,
                approve ? "缺少供应商财务审核操作权限" : "缺少供应商撤销财务审核操作权限");

        List<PartnerSupplierActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "changeFinanceApproval");
        List<PartnerSupplierEntity> lockedExtensions = new ArrayList<>(sortedTargets.size());
        for (PartnerSupplierActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.SUPPLIER, target.getId(), target.getVersion());
            PartnerSupplierEntity ext = lockExtensionWithVersion(target.getId(), target.getExtensionVersion());
            // 限制开放应用借普通操作改写其他来源，本地按本动作权限办理。
            requireNativeWrite(archive, "changeFinanceApproval");
            validateFinanceApprovalPrecondition(ext, approve);
            lockedExtensions.add(ext);
        }

        // 写库前复核当前请求会话并执行严格状态机条件更新
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        String operatorName = resolveOperatorDisplayName();
        LocalDateTime now = DateUtil.now();
        int expectedFinance = approve ? PartnerSupplierEnum.AUDIT_UNCHECKED : PartnerSupplierEnum.AUDIT_CHECKED;
        int targetFinance = approve ? PartnerSupplierEnum.AUDIT_CHECKED : PartnerSupplierEnum.AUDIT_UNCHECKED;
        String operation = approve ? "财务审核供应商档案" : "撤销供应商财务审核";
        for (PartnerSupplierEntity ext : lockedExtensions) {
            PartnerSupplierEntity patch = new PartnerSupplierEntity();
            patch.setId(ext.getId());
            patch.setFinanceState(targetFinance);
            patch.setFinanceName(approve ? operatorName : null);
            patch.setFinanceTime(approve ? now : null);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateFinanceState(
                    patch, PartnerSupplierEnum.AUDIT_CHECKED, expectedFinance, ext.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商财务审核状态已变更，请刷新后重试",
                        "changeFinanceApproval", String.valueOf(ext.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("financeState")
                    .label("财务审核状态")
                    .before(PartnerSupplierEnum.describeAuditState(expectedFinance))
                    .after(PartnerSupplierEnum.describeAuditState(targetFinance))
                    .build());
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.SUPPLIER, ext.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("供应商档案 - 批量财务审核流转成功, count: {}", lockedExtensions.size());
    }

    /**
     * 批量办理供应商附件列表独立审核或撤销附件审核（0 ↔ 1）。
     *
     * <p>执行流程：步骤一 -> 校验审核专属载荷与精确附件审/撤附件审权限 ->
     * 步骤二 -> 按 ID 升序锁定全部目标主档与扩展表，核验开放应用归属、前置状态及附件审核前至少 1 条已保存有效附件 ->
     * 步骤三 -> 带前置附件审核状态与旧扩展版本条件更新 filesState 及审核人/时间 ->
     * 步骤四 -> 逐档投递批量审计事件。</p>
     *
     * @param input 仅包含 {@code targets} 与 {@code approved} 的附件审核请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeAttachmentApproval(PartnerSupplierActionDTO input) {
        validateApprovalActionPayload(input, "changeAttachmentApproval");
        boolean approve = Boolean.TRUE.equals(input.getApproved());
        requireOperationPermission(approve ? PERM_ATTACHMENT_APPROVE : PERM_ATTACHMENT_REVOKE,
                approve ? "缺少供应商附件审核操作权限" : "缺少供应商撤销附件审核操作权限");

        List<PartnerSupplierActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "changeAttachmentApproval");
        List<PartnerSupplierEntity> lockedExtensions = new ArrayList<>(sortedTargets.size());
        for (PartnerSupplierActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.SUPPLIER, target.getId(), target.getVersion());
            PartnerSupplierEntity ext = lockExtensionWithVersion(target.getId(), target.getExtensionVersion());
            // 限制开放应用借普通操作改写其他来源，本地按本动作权限办理。
            requireNativeWrite(archive, "changeAttachmentApproval");
            if (approve) {
                if (Objects.equals(ext.getFilesState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选供应商附件已审核，不能重复审核",
                            "changeAttachmentApproval", String.valueOf(ext.getId()));
                }
                // 至少存在一条已保存的有效供应商附件列表行才允许附件审核
                if (!super.baseMapper.existsSupplierAttachment(ext.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "请先保存至少一条有效供应商附件后再执行附件审核",
                            "changeAttachmentApproval", String.valueOf(ext.getId()));
                }
            } else if (!Objects.equals(ext.getFilesState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选供应商附件尚未审核，无法撤销附件审核",
                        "changeAttachmentApproval", String.valueOf(ext.getId()));
            }
            lockedExtensions.add(ext);
        }

        // 写库前复核当前会话并条件更新独立附件审核状态
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        String operatorName = resolveOperatorDisplayName();
        LocalDateTime now = DateUtil.now();
        int expectedFiles = approve ? PartnerSupplierEnum.AUDIT_UNCHECKED : PartnerSupplierEnum.AUDIT_CHECKED;
        int targetFiles = approve ? PartnerSupplierEnum.AUDIT_CHECKED : PartnerSupplierEnum.AUDIT_UNCHECKED;
        String operation = approve ? "审核供应商附件" : "撤销供应商附件审核";
        for (PartnerSupplierEntity ext : lockedExtensions) {
            PartnerSupplierEntity patch = new PartnerSupplierEntity();
            patch.setId(ext.getId());
            patch.setFilesState(targetFiles);
            patch.setFilesName(approve ? operatorName : null);
            patch.setFilesTime(approve ? now : null);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateFilesState(patch, expectedFiles, ext.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商附件审核状态已变更，请刷新后重试",
                        "changeAttachmentApproval", String.valueOf(ext.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("filesState")
                    .label("附件审核状态")
                    .before(PartnerSupplierEnum.describeAuditState(expectedFiles))
                    .after(PartnerSupplierEnum.describeAuditState(targetFiles))
                    .build());
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.SUPPLIER, ext.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("供应商档案 - 批量附件审核流转成功, count: {}", lockedExtensions.size());
    }

    /**
     * 查询指定供应商全部有效付款方式明细。
     *
     * <p>执行流程：步骤一 -> 校验供应商有效存在 ->
     * 步骤二 -> 按序号与主键升序查询该供应商全部有效付款方式明细并转为受控视图返回。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 按序号升序排列的付款方式明细列表
     */
    @Override
    public List<PartnerSupplierPayTypeVO> queryPayTypes(Long id) {
        ensureSupplierExists(id, "queryPayTypes");
        List<PartnerSupplierPayTypeEntity> rows = partnerSupplierPayTypeDao.selectList(
                Wrappers.<PartnerSupplierPayTypeEntity>lambdaQuery()
                        .eq(PartnerSupplierPayTypeEntity::getSupplierId, id)
                        .orderByAsc(PartnerSupplierPayTypeEntity::getSortOrder)
                        .orderByAsc(PartnerSupplierPayTypeEntity::getId));
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<PartnerSupplierPayTypeVO> result = new ArrayList<>(rows.size());
        for (PartnerSupplierPayTypeEntity row : rows) {
            PartnerSupplierPayTypeVO vo = new PartnerSupplierPayTypeVO();
            vo.setId(row.getId());
            vo.setSupplierId(row.getSupplierId());
            vo.setVersion(row.getVersion());
            vo.setSortOrder(row.getSortOrder());
            vo.setName(row.getName());
            vo.setIsDefault(row.getIsDefault());
            vo.setRemark(row.getRemark());
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateTime(row.getUpdateTime());
            result.add(vo);
        }
        pageFields.fillRows("partnerSupplier", id, "payTypes", result, PartnerSupplierPayTypeVO::getId);
        return result;
    }

    /**
     * 批量新增供应商付款方式明细并按默认项回写主档付款方式。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表，校验开放应用归属与未审状态 ->
     * 步骤二 -> 锁定全部现存有效付款明细，逐行拦截未知键并校验提交字段修改权与启用字典项 ->
     * 步骤三 -> 合并现存与新增行核对默认项不超过 1 个 ->
     * 步骤四 -> 批量插入新行，按最终默认项回写主档付款方式并投递批量审计事件。</p>
     *
     * @param input 付款方式明细新增请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createPayTypes(PartnerSupplierPayTypeAddDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式明细新增参数不能为空", "createPayTypes", "null");
        }
        // 锁定未审供应商父档与全部现存有效付款明细
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureMutableUnchecked(archive, ext, "createPayTypes");
        List<PartnerSupplierPayTypeEntity> existingRows = super.baseMapper.lockPayTypesBySupplier(archive.getId());

        // 加载启用中的付款方式字典（名称 -> 字典项 ID）
        Map<String, Long> enabledPayTypes = loadEnabledDictLabelToIdMap(DICT_PAY_TYPE);
        int nextOrder = resolveNextPayTypeSortOrder(existingRows);

        List<PartnerSupplierPayTypeEntity> toInsert = new ArrayList<>(input.getRows().size());
        for (PartnerSupplierPayTypeAddDTO.Row row : input.getRows()) {
            rejectPayTypeUnknownFields(row, archive.getId(), "createPayTypes");
            requirePayTypeCreatePermissions(row);
            PartnerSupplierPayTypeEntity entity = buildNewPayTypeEntity(archive.getId(), row, enabledPayTypes, nextOrder++);
            toInsert.add(entity);
        }

        // 合并现有行与本次新增行，校验同一供应商默认项最多 1 个
        List<PartnerSupplierPayTypeEntity> finalRows = new ArrayList<>(existingRows.size() + toInsert.size());
        finalRows.addAll(existingRows);
        finalRows.addAll(toInsert);
        PartnerSupplierPayTypeEntity defaultRow = resolveSingleDefaultPayType(finalRows, archive.getId());

        RequestUtil.verifyCurrentSession();
        for (PartnerSupplierPayTypeEntity entity : toInsert) {
            partnerSupplierPayTypeDao.insert(entity);
        }
        // 存在唯一非空默认项时在同事务回写主档付款方式
        syncDefaultPayTypeToArchive(archive, defaultRow, enabledPayTypes);
        PartnerRows.PAY_TYPES.add(pageFields, archive.getId(), input.getRows(),
                toInsert.stream().map(PartnerSupplierPayTypeEntity::getId).toList());
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "新增供应商付款方式明细", List.of());
        log.info("供应商付款方式 - 批量新增成功, supplierId: {}", archive.getId());
    }

    /**
     * 批量保存（更新或混合新增）供应商付款方式明细并按默认项回写主档付款方式。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表，校验开放应用归属与未审状态 ->
     * 步骤二 -> 锁定全部现存有效付款明细，区分已有行（验归属与行版本、按字段权合并）与混合新增行 ->
     * 步骤三 -> 计算合并后全量明细并校验默认项不超过 1 个 ->
     * 步骤四 -> 分别差异更新已有行并插入新增行，同步回写默认付款方式至主档并投递审计事件。</p>
     *
     * @param input 付款方式明细保存请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePayTypes(PartnerSupplierPayTypeUpdateDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式明细保存参数不能为空", "updatePayTypes", "null");
        }
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureMutableUnchecked(archive, ext, "updatePayTypes");

        List<PartnerSupplierPayTypeEntity> existingRows = super.baseMapper.lockPayTypesBySupplier(archive.getId());
        Map<Long, PartnerSupplierPayTypeEntity> existingById = new LinkedHashMap<>(existingRows.size());
        for (PartnerSupplierPayTypeEntity item : existingRows) {
            existingById.put(item.getId(), item);
        }

        Map<String, Long> enabledPayTypes = loadEnabledDictLabelToIdMap(DICT_PAY_TYPE);
        int nextOrder = resolveNextPayTypeSortOrder(existingRows);

        Set<Long> seenUpdateIds = new HashSet<>();
        Map<Long, PartnerSupplierPayTypeEntity> mergedById = new LinkedHashMap<>(existingById);
        Set<Long> dynamicEdits = new HashSet<>();
        List<PartnerSupplierPayTypeEntity> toUpdateBefore = new ArrayList<>();
        List<PartnerSupplierPayTypeEntity> toUpdateAfter = new ArrayList<>();
        List<PartnerSupplierPayTypeEntity> toInsert = new ArrayList<>();

        for (PartnerSupplierPayTypeUpdateDTO.Row row : input.getRows()) {
            rejectPayTypeUnknownFields(row, archive.getId(), "updatePayTypes");
            if (row.getId() == null) {
                if (row.getVersion() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增付款方式行不能携带版本号",
                            "updatePayTypes", String.valueOf(archive.getId()));
                }
                requirePayTypeCreatePermissions(row);
                PartnerSupplierPayTypeEntity created = buildNewPayTypeEntity(archive.getId(), row, enabledPayTypes, nextOrder++);
                toInsert.add(created);
            } else {
                if (row.getVersion() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "编辑付款方式行必须提供行版本号",
                            "updatePayTypes", String.valueOf(row.getId()));
                }
                if (!seenUpdateIds.add(row.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交包含重复的付款方式明细行",
                            "updatePayTypes", String.valueOf(row.getId()));
                }
                PartnerSupplierPayTypeEntity before = existingById.get(row.getId());
                if (before == null) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "付款方式明细不存在或不属于当前供应商",
                            "updatePayTypes", String.valueOf(row.getId()));
                }
                if (!Objects.equals(before.getVersion(), row.getVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "付款方式明细已变更，请刷新后重试",
                            "updatePayTypes", String.valueOf(row.getId()));
                }
                PartnerSupplierPayTypeEntity merged = mergeExistingPayType(before, row, enabledPayTypes);
                mergedById.put(before.getId(), merged);
                if (row.getRowExtensions() != null && !row.getRowExtensions().isEmpty()) dynamicEdits.add(before.getId());
                toUpdateBefore.add(before);
                toUpdateAfter.add(merged);
            }
        }

        // 校验最终全部有效明细中最多只有 1 个默认项
        List<PartnerSupplierPayTypeEntity> finalRows = new ArrayList<>(mergedById.size() + toInsert.size());
        finalRows.addAll(mergedById.values());
        finalRows.addAll(toInsert);
        PartnerSupplierPayTypeEntity defaultRow = resolveSingleDefaultPayType(finalRows, archive.getId());

        RequestUtil.verifyCurrentSession();
        for (int i = 0; i < toUpdateBefore.size(); i++) {
            persistPayTypeDiff(toUpdateBefore.get(i), toUpdateAfter.get(i), dynamicEdits.contains(toUpdateBefore.get(i).getId()));
        }
        for (PartnerSupplierPayTypeEntity created : toInsert) {
            partnerSupplierPayTypeDao.insert(created);
        }
        // 按最终默认项回写主档付款方式，无默认保留主档原值
        syncDefaultPayTypeToArchive(archive, defaultRow, enabledPayTypes);
        PartnerRows.PAY_TYPES.save(pageFields, archive.getId(), input.getRows(),
                input.getRows().stream().map(PartnerSupplierPayTypeUpdateDTO.Row::getId).toList(),
                toInsert.stream().map(PartnerSupplierPayTypeEntity::getId).toList());
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "保存供应商付款方式明细", List.of());
        log.info("供应商付款方式 - 批量保存成功, supplierId: {}", archive.getId());
    }

    /**
     * 批量逻辑删除供应商付款方式明细。
     *
     * <p>执行流程：步骤一 -> 锁定未审供应商父档与全部现存有效明细 ->
     * 步骤二 -> 核验每行仅包含定位 id 与 version 且无业务或未知属性，校验归属与行版本 ->
     * 步骤三 -> 带归属与版本号条件逻辑删除（不清空主档原付款方式）并投递审计事件。</p>
     *
     * @param input 仅包含定位信息的付款方式明细删除请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePayTypes(PartnerSupplierPayTypeUpdateDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式明细删除参数不能为空", "deletePayTypes", "null");
        }
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureMutableUnchecked(archive, ext, "deletePayTypes");

        List<PartnerSupplierPayTypeEntity> existingRows = super.baseMapper.lockPayTypesBySupplier(archive.getId());
        Map<Long, PartnerSupplierPayTypeEntity> existingById = new HashMap<>(existingRows.size());
        for (PartnerSupplierPayTypeEntity item : existingRows) {
            existingById.put(item.getId(), item);
        }

        Set<Long> seenIds = new HashSet<>();
        List<PartnerSupplierPayTypeUpdateDTO.Row> sortedRows = new ArrayList<>(input.getRows());
        for (PartnerSupplierPayTypeUpdateDTO.Row row : sortedRows) {
            if (row.getId() == null || row.getVersion() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除付款方式明细必须提供行 ID 与版本号",
                        "deletePayTypes", String.valueOf(archive.getId()));
            }
            if (row.getRowExtensions() != null || !row.submittedFields().isEmpty() || !row.unknownFields().isEmpty()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除请求仅允许提交行定位信息",
                        "deletePayTypes", String.valueOf(row.getId()));
            }
            if (!seenIds.add(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除请求包含重复的付款方式行",
                        "deletePayTypes", String.valueOf(row.getId()));
            }
            PartnerSupplierPayTypeEntity before = existingById.get(row.getId());
            if (before == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "付款方式明细不存在或不属于当前供应商",
                        "deletePayTypes", String.valueOf(row.getId()));
            }
            if (!Objects.equals(before.getVersion(), row.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "付款方式明细已变更，请刷新后重试",
                        "deletePayTypes", String.valueOf(row.getId()));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        sortedRows.sort(Comparator.comparing(PartnerSupplierPayTypeUpdateDTO.Row::getId));
        for (PartnerSupplierPayTypeUpdateDTO.Row row : sortedRows) {
            int affected = super.baseMapper.logicDeletePayType(
                    row.getId(), archive.getId(), row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "付款方式明细已变更，请刷新后重试",
                        "deletePayTypes", String.valueOf(row.getId()));
            }
        }
        PartnerRows.PAY_TYPES.remove(pageFields, archive.getId(), seenIds);
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "删除供应商付款方式明细", List.of());
        log.info("供应商付款方式 - 批量删除成功, supplierId: {}", archive.getId());
    }

    /**
     * 查询指定供应商附件列表（仅 {@code file_type = 2} 且非协议/变更附件）。
     *
     * <p>执行流程：步骤一 -> 校验供应商有效存在 ->
     * 步骤二 -> 仅按 supplier_id、file_type=2 且 agreement_id/change_id 为空查询有效附件行 ->
     * 步骤三 -> 按字段查看权批量装配文件元信息（fileName/fileKey）与上传人姓名（uploadName）后返回。</p>
     *
     * @param id 供应商档案主键 ID
     * @return 按序号升序排列的供应商附件视图列表
     */
    @Override
    public List<PartnerSupplierAttachmentVO> queryAttachments(Long id) {
        ensureSupplierExists(id, "queryAttachments");
        List<PartnerAttachmentEntity> rows = partnerSupplierAttachmentDao.selectList(
                Wrappers.<PartnerAttachmentEntity>lambdaQuery()
                        .eq(PartnerAttachmentEntity::getSupplierId, id)
                        .eq(PartnerAttachmentEntity::getFileType, PartnerSupplierEnum.ATTACHMENT_FILE_TYPE_FILE)
                        .isNull(PartnerAttachmentEntity::getAgreementId)
                        .isNull(PartnerAttachmentEntity::getChangeId)
                        .orderByAsc(PartnerAttachmentEntity::getSortOrder)
                        .orderByAsc(PartnerAttachmentEntity::getId));
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        // 按字段权限批量查询关联文件元信息与上传人姓名
        boolean canViewFile = fieldAccess.canView(RESOURCE_ATTACHMENT, "fileId");
        boolean canViewUserName = fieldAccess.canView("partnerSupplierAttachment", "uploadBy");
        Set<Long> fileIds = new LinkedHashSet<>();
        Set<Long> uploadUserIds = new LinkedHashSet<>();
        for (PartnerAttachmentEntity row : rows) {
            if (canViewFile && row.getFileId() != null) {
                fileIds.add(row.getFileId());
            }
            if (canViewUserName && row.getUploadBy() != null) {
                uploadUserIds.add(row.getUploadBy());
            }
        }
        Map<Long, FileEntity> fileMap = loadActiveFileMap(fileIds);
        Map<Long, String> userNameMap = loadUserRealNameMap(uploadUserIds);

        List<PartnerSupplierAttachmentVO> result = new ArrayList<>(rows.size());
        for (PartnerAttachmentEntity row : rows) {
            PartnerSupplierAttachmentVO vo = new PartnerSupplierAttachmentVO();
            vo.setId(row.getId());
            vo.setSupplierId(row.getSupplierId());
            vo.setFileType(row.getFileType());
            vo.setVersion(row.getVersion());
            vo.setSortOrder(row.getSortOrder());
            vo.setName(row.getName());
            vo.setFileId(row.getFileId());
            if (canViewFile && row.getFileId() != null) {
                FileEntity file = fileMap.get(row.getFileId());
                if (file != null) {
                    vo.setFileName(file.getFileName());
                    vo.setFileKey(file.getFileKey());
                }
            }
            vo.setIsErect(row.getIsErect());
            vo.setRemark(row.getRemark());
            if (canViewUserName && row.getUploadBy() != null) {
                vo.setUploadName(userNameMap.get(row.getUploadBy()));
            }
            vo.setUploadTime(row.getUploadTime());
            vo.setSourceId(row.getSourceId());
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateTime(row.getUpdateTime());
            result.add(vo);
        }
        pageFields.fillRows("partnerSupplier", id, "attachments", result, PartnerSupplierAttachmentVO::getId);
        return result;
    }

    /**
     * 批量新增供应商附件列表行（锁定父档复核 {@code filesState == 0} 并验文件绑定）。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表，校验开放应用归属且附件未审（filesState == 0） ->
     * 步骤二 -> 逐行拦截未知键、校验提交字段修改权、必填登记名及文件绑定授权 ->
     * 步骤三 -> 强制写入固定 supplierId 与 fileType=2 并批量插入 ->
     * 步骤四 -> 投递批量审计事件。</p>
     *
     * @param input 供应商附件新增请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createAttachments(PartnerSupplierAttachmentAddDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商附件新增参数不能为空", "createAttachments", "null");
        }
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureAttachmentMutable(archive, ext, "createAttachments");

        int nextOrder = resolveNextAttachmentSortOrder(archive.getId());
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        List<PartnerAttachmentEntity> toInsert = new ArrayList<>(input.getRows().size());
        for (PartnerSupplierAttachmentAddDTO.Row row : input.getRows()) {
            rejectAttachmentUnknownFields(row, archive.getId(), "createAttachments");
            requireAttachmentCreatePermissions(row);
            PartnerAttachmentEntity entity = buildNewAttachmentEntity(
                    archive.getId(), row, nextOrder++, operatorId, now);
            toInsert.add(entity);
        }

        RequestUtil.verifyCurrentSession();
        for (PartnerAttachmentEntity entity : toInsert) {
            partnerSupplierAttachmentDao.insert(entity);
        }
        PartnerRows.ATTACHMENTS.add(pageFields, archive.getId(), input.getRows(),
                toInsert.stream().map(PartnerAttachmentEntity::getId).toList());
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "新增供应商附件列表", List.of());
        log.info("供应商附件 - 批量新增成功, supplierId: {}", archive.getId());
    }

    /**
     * 批量保存（更新或混合新增）供应商附件列表行。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表，校验开放应用归属且附件未审（filesState == 0） ->
     * 步骤二 -> 锁定本次涉及的已有供应商附件行并核验全部归属当前供应商且 file_type=2、版本一致 ->
     * 步骤三 -> 逐行拦截未知键、校验权限与新文件绑定授权，差异更新已有行并插入混合新增行 ->
     * 步骤四 -> 投递批量审计事件。</p>
     *
     * @param input 供应商附件保存请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAttachments(PartnerSupplierAttachmentUpdateDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商附件保存参数不能为空", "updateAttachments", "null");
        }
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureAttachmentMutable(archive, ext, "updateAttachments");

        // 收集并按升序锁定本次提交的已有附件行，严防越界修改他档或协议/变更附件
        List<Long> existingIds = new ArrayList<>();
        Set<Long> seenUpdateIds = new HashSet<>();
        for (PartnerSupplierAttachmentUpdateDTO.Row row : input.getRows()) {
            rejectAttachmentUnknownFields(row, archive.getId(), "updateAttachments");
            if (row.getId() != null) {
                if (row.getVersion() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "编辑附件行必须提供行版本号",
                            "updateAttachments", String.valueOf(row.getId()));
                }
                if (!seenUpdateIds.add(row.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交包含重复的附件行",
                            "updateAttachments", String.valueOf(row.getId()));
                }
                existingIds.add(row.getId());
            } else if (row.getVersion() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "新增附件行不能携带版本号",
                        "updateAttachments", String.valueOf(archive.getId()));
            }
        }
        Map<Long, PartnerAttachmentEntity> lockedById = lockAndVerifyAttachments(archive.getId(), existingIds, "updateAttachments");

        int nextOrder = resolveNextAttachmentSortOrder(archive.getId());
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        Set<Long> dynamicEdits = new HashSet<>();
        List<PartnerAttachmentEntity> toUpdateBefore = new ArrayList<>();
        List<PartnerAttachmentEntity> toUpdateAfter = new ArrayList<>();
        List<PartnerAttachmentEntity> toInsert = new ArrayList<>();

        for (PartnerSupplierAttachmentUpdateDTO.Row row : input.getRows()) {
            if (row.getId() == null) {
                requireAttachmentCreatePermissions(row);
                toInsert.add(buildNewAttachmentEntity(archive.getId(), row, nextOrder++, operatorId, now));
            } else {
                PartnerAttachmentEntity before = lockedById.get(row.getId());
                if (!Objects.equals(before.getVersion(), row.getVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "附件记录已变更，请刷新后重试",
                            "updateAttachments", String.valueOf(row.getId()));
                }
                PartnerAttachmentEntity merged = mergeExistingAttachment(archive.getId(), before, row, operatorId, now);
                if (row.getRowExtensions() != null && !row.getRowExtensions().isEmpty()) dynamicEdits.add(before.getId());
                toUpdateBefore.add(before);
                toUpdateAfter.add(merged);
            }
        }

        RequestUtil.verifyCurrentSession();
        for (int i = 0; i < toUpdateBefore.size(); i++) {
            persistAttachmentDiff(toUpdateBefore.get(i), toUpdateAfter.get(i), dynamicEdits.contains(toUpdateBefore.get(i).getId()));
        }
        for (PartnerAttachmentEntity created : toInsert) {
            partnerSupplierAttachmentDao.insert(created);
        }
        PartnerRows.ATTACHMENTS.save(pageFields, archive.getId(), input.getRows(),
                input.getRows().stream().map(PartnerSupplierAttachmentUpdateDTO.Row::getId).toList(),
                toInsert.stream().map(PartnerAttachmentEntity::getId).toList());
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "保存供应商附件列表", List.of());
        log.info("供应商附件 - 批量保存成功, supplierId: {}", archive.getId());
    }

    /**
     * 批量逻辑删除供应商附件列表行。
     *
     * <p>执行流程：步骤一 -> 锁定供应商主档与扩展表，校验开放应用归属且附件未审（filesState == 0） ->
     * 步骤二 -> 核验每行仅包含定位 id 与 version 且无业务或未知属性，按升序锁行核验归属与版本 ->
     * 步骤三 -> 带归属、类别与版本号条件逻辑删除并投递批量审计事件。</p>
     *
     * @param input 仅包含定位信息的供应商附件删除请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAttachments(PartnerSupplierAttachmentUpdateDTO input) {
        if (input == null || input.getArchiveId() == null || input.getRows() == null || input.getRows().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商附件删除参数不能为空", "deleteAttachments", "null");
        }
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, input.getArchiveId(), input.getVersion());
        PartnerSupplierEntity ext = lockExtensionWithVersion(input.getArchiveId(), input.getExtensionVersion());
        ensureAttachmentMutable(archive, ext, "deleteAttachments");

        Set<Long> seenIds = new HashSet<>();
        List<Long> targetIds = new ArrayList<>(input.getRows().size());
        for (PartnerSupplierAttachmentUpdateDTO.Row row : input.getRows()) {
            if (row.getId() == null || row.getVersion() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除附件行必须提供行 ID 与版本号",
                        "deleteAttachments", String.valueOf(archive.getId()));
            }
            if (row.getRowExtensions() != null || !row.submittedFields().isEmpty() || !row.unknownFields().isEmpty()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除请求仅允许提交行定位信息",
                        "deleteAttachments", String.valueOf(row.getId()));
            }
            if (!seenIds.add(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除请求包含重复的附件行",
                        "deleteAttachments", String.valueOf(row.getId()));
            }
            targetIds.add(row.getId());
        }
        Map<Long, PartnerAttachmentEntity> lockedById = lockAndVerifyAttachments(archive.getId(), targetIds, "deleteAttachments");
        for (PartnerSupplierAttachmentUpdateDTO.Row row : input.getRows()) {
            PartnerAttachmentEntity before = lockedById.get(row.getId());
            if (!Objects.equals(before.getVersion(), row.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "附件记录已变更，请刷新后重试",
                        "deleteAttachments", String.valueOf(row.getId()));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        List<PartnerSupplierAttachmentUpdateDTO.Row> sortedRows = new ArrayList<>(input.getRows());
        sortedRows.sort(Comparator.comparing(PartnerSupplierAttachmentUpdateDTO.Row::getId));
        for (PartnerSupplierAttachmentUpdateDTO.Row row : sortedRows) {
            int affected = super.baseMapper.logicDeleteAttachment(
                    row.getId(), archive.getId(), row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "附件记录已变更，请刷新后重试",
                        "deleteAttachments", String.valueOf(row.getId()));
            }
        }
        PartnerRows.ATTACHMENTS.remove(pageFields, archive.getId(), seenIds);
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archive.getId(), DataChangeLogActionEnum.UPDATE, "删除供应商附件列表", List.of());
        log.info("供应商附件 - 批量删除成功, supplierId: {}", archive.getId());
    }

    /**
     * 分页查询指定供应商的受控操作摘要日志。
     *
     * <p>执行流程：步骤一 -> 固定按供应商身份委托共用档案服务查询受控操作日志并返回。</p>
     *
     * @param id    供应商档案主键 ID
     * @param query 分页与筛选参数
     * @return 受控操作日志分页结果
     */
    @Override
    public PageResult<PartnerLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        return partnerArchiveService.queryLogs(PartnerArchiveEnum.SUPPLIER, id, query);
    }

    /**
     * 按当前页查询条件重查本页并按请求 {@code rowIds} 顺序投影组装普通导出数据。
     *
     * <p>执行流程：步骤一 -> 校验请求参数与 rowIds 去重 ->
     * 步骤二 -> 复用 queryPage 按完全一致的条件重查当前页结果并建立主键索引 ->
     * 步骤三 -> 校验每个 rowId 均命中当前页（拒绝页外 ID 或过期行集） ->
     * 步骤四 -> 批量加载字典名称映射并按 rowIds 原序组装服务端文字化后的导出模型列表。</p>
     *
     * @param input 当前页查询条件、有序行 ID 与有序可见列键
     * @return 已在服务端完成文字转换的有序导出数据列表
     */
    @Override
    public List<PartnerSupplierExcelVO> queryExport(PartnerSupplierExportDTO input) {
        if (input == null || input.getQuery() == null || input.getRowIds() == null || input.getRowIds().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出参数不能为空", "queryExport", "null");
        }
        // 拦截重复行 ID，避免客户端伪造翻倍导出行
        Set<Long> uniqueIds = new LinkedHashSet<>(input.getRowIds());
        if (uniqueIds.size() != input.getRowIds().size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出行 ID 列表存在重复项", "queryExport", "duplicate");
        }

        // 重查与当前页完全一致的分页数据（包含表头权限校验与关联展示字段装配）
        PageResult<PartnerSupplierVO> pageResult = queryPage(input.getQuery());
        List<PartnerSupplierVO> pageList = pageResult.getList() == null ? List.of() : pageResult.getList();
        Map<Long, PartnerSupplierVO> pageRowMap = new HashMap<>(pageList.size());
        for (PartnerSupplierVO item : pageList) {
            pageRowMap.put(item.getId(), item);
        }

        // 严格校验请求行集全部位于当前页内且与当前页完整集合一致，拒绝页外 ID、子集或过期行集
        List<PartnerSupplierVO> orderedRows = new ArrayList<>(input.getRowIds().size());
        for (Long rowId : input.getRowIds()) {
            PartnerSupplierVO matched = pageRowMap.get(rowId);
            if (matched == null) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "当前页数据已变化或包含非当前页记录，请刷新列表后重新导出",
                        "queryExport", String.valueOf(rowId));
            }
            orderedRows.add(matched);
        }
        if (uniqueIds.size() != pageRowMap.size()) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "当前页数据已变化，请刷新列表后重新导出",
                    "queryExport", String.valueOf(uniqueIds.size()));
        }

        // 批量加载需要按字典值转显示名称的字典映射表
        Map<String, Map<String, String>> dictValueLabelMaps = loadExportValueLabelMaps();
        List<PartnerSupplierExcelVO> exportList = new ArrayList<>(orderedRows.size());
        for (PartnerSupplierVO row : orderedRows) {
            exportList.add(convertToExcelVo(row, dictValueLabelMaps));
        }
        return exportList;
    }

    /**
     * 按筛选条件跨页查询供应商多语言导出数据（校验 {@code useIntl} 开启与 10,000 行上限）。
     *
     * <p>执行流程：步骤一 -> 校验企业已开启多语言配置（关闭直接拒绝） ->
     * 步骤二 -> 校验表头白名单与字段查看权并展开左侧分类子树 ->
     * 步骤三 -> 按 10,001 上限查询全部符合筛选条件的供应商，超过 10,000 行立即拒绝 ->
     * 步骤四 -> 映射为固定 6 列受控导出模型列表返回。</p>
     *
     * @param query 列表筛选与表头条件
     * @return 固定 6 列多语言导出数据列表
     */
    @Override
    public List<PartnerTranslationExcelVO> queryTranslations(PartnerSupplierQueryDTO query) {
        PartnerConfigurationVO config = queryConfiguration();
        if (!Boolean.TRUE.equals(config.getUseIntl())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能",
                    "queryTranslations", PartnerArchiveService.CONFIG_KEY_USE_INTL);
        }
        PartnerSupplierQueryDTO safeQuery = query == null ? new PartnerSupplierQueryDTO() : query;
        // 核验表头筛选与排序字段白名单及查看权
        PageUtil.validateHeaders(safeQuery);
        List<Long> categoryIds = resolveFilterCategorySubtree(safeQuery.getCategoryId());
        if (safeQuery.getCategoryId() != null && categoryIds.isEmpty()) {
            return List.of();
        }
        // 多查 1 条做 10,000 行判界，命中 10,001 条立即拒绝导出
        PartnerSupplierQueryDTO escapedQuery = copyQueryWithEscapedLikes(safeQuery);
        List<PartnerSupplierVO> rows = super.baseMapper.queryTranslationList(
                escapedQuery, categoryIds, MAX_TRANSLATION_EXPORT_ROWS + 1);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        if (rows.size() > MAX_TRANSLATION_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR, "多语言导出数据超过 10,000 行上限，请缩小筛选范围后重试",
                    "queryTranslations", String.valueOf(rows.size()));
        }
        List<PartnerTranslationExcelVO> result = new ArrayList<>(rows.size());
        for (PartnerSupplierVO row : rows) {
            PartnerTranslationExcelVO item = new PartnerTranslationExcelVO();
            item.setCode(row.getCode());
            item.setName(row.getName());
            item.setNameTw(row.getNameTw());
            item.setNameEn(row.getNameEn());
            item.setNameVi(row.getNameVi());
            item.setNameJa(row.getNameJa());
            result.add(item);
        }
        return result;
    }

    /**
     * 在单次可重复读本地事务中整批保存已预检通过的 31 列普通导入供应商数据及完整三级分类路径。
     *
     * <p>执行流程：步骤一 -> 读取重名配置并加同身份范围锁建立编码索引与字典索引 ->
     * 步骤二 -> 逐行定位编码：不存在则按 31 列新建主档、扩展及可选三级分类末级关系；存在则锁定并仅以非空白列覆盖更新，
     * 完整三级路径解析后追加至多选分类末尾不覆盖原项 ->
     * 步骤三 -> 逐档投递批量审计事件，任一冲突整批回滚。</p>
     *
     * @param rows 已通过整批预检的原始导入行列表
     */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void saveImported(List<PartnerSupplierImportDTO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        PartnerConfigurationVO config = queryConfiguration();
        boolean allowDuplicateName = Boolean.TRUE.equals(config.getAllowDuplicateName());

        // 加同身份范围锁串行化同批及并发重名/启用简称查重
        List<PartnerArchiveEntity> lockedIdentityRows = new ArrayList<>(
                partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.SUPPLIER));
        Map<String, PartnerArchiveEntity> archiveByCode = new HashMap<>(lockedIdentityRows.size());
        for (PartnerArchiveEntity item : lockedIdentityRows) {
            if (item.getCode() != null) {
                archiveByCode.put(item.getCode().trim(), item);
            }
        }
        Map<String, Long> enabledPayTypes = loadEnabledDictLabelToIdMap(DICT_PAY_TYPE);
        Map<String, Long> enabledInvoiceTypes = loadEnabledDictLabelAndValueMap(DICT_INVOICE_TYPE);
        int nextOrder = nextSortOrder();
        Set<String> seenCodes = new HashSet<>(rows.size());

        Map<String, Long> subjects = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getVoucherSubjectName()))
                ? supply.subjectIndex(true) : Map.of();
        for (PartnerSupplierImportDTO row : rows) {
            String code = StringUtils.trimToNull(row.getCode());
            if (code == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "导入行编码不能为空", "saveImported", "null");
            }
            if (!seenCodes.add(code)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "导入批次存在重复的供应商编码", "saveImported", "duplicate");
            }
            boolean hasCategoryPath = isFullImportCategoryPath(row);
            PartnerArchiveEntity existingSummary = archiveByCode.get(code);
            Long subject = null;
            if (StringUtils.isNotBlank(row.getVoucherSubjectName())) {
                fieldAccess.requireEdit(existingSummary == null ? "partnerSupplierCreate" : RESOURCE_SUPPLIER, "voucherSubjectId");
                subject = SupplyReferences.resolve(subjects, row.getVoucherSubjectName(), false);
                if (subject == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "请填写唯一已审凭证科目", "saveImported", "subject");
                }
                supply.verify(SupplyKind.Subject, subject);
            }
            if (existingSummary == null) {
                // 新档校验原始编码，编辑历史长码不截短。
                ProfileServiceImpl.validateCode(row.getCode());
                // 锁内重验新建操作权与本行实际触达字段修改权
                requireOperationPermission(PERM_CREATE, "缺少供应商新建操作权限");
                requireImportTouchedFields(row, true, hasCategoryPath);
                Long leafCategoryId = hasCategoryPath ? resolveImportCategoryLeaf(row) : null;
                PartnerArchiveEntity archive = buildImportedArchiveForCreate(row, code, enabledPayTypes, enabledInvoiceTypes);
                partnerArchiveService.validateUniqueNameAndShortName(lockedIdentityRows, archive, allowDuplicateName);
                PartnerArchiveEntity createdArchive = persistImportedNewSupplier(archive, row, leafCategoryId, nextOrder++, subject);
                lockedIdentityRows.add(createdArchive);
                archiveByCode.put(code, createdArchive);
            } else {
                // 锁内重验编辑操作权、本行触达字段修改权，加锁后再按实际改名复核 rename 权
                requireOperationPermission(PERM_UPDATE, "缺少供应商编辑操作权限");
                requireImportTouchedFields(row, false, hasCategoryPath);
                PartnerArchiveEntity beforeArchive = partnerArchiveService.lock(
                        PartnerArchiveEnum.SUPPLIER, existingSummary.getId(), null);
                PartnerSupplierEntity beforeExt = super.baseMapper.lockExtension(existingSummary.getId());
                if (beforeExt == null) {
                    throw businessError(UserErrorCode.DATA_NOT_EXIST, "供应商扩展资料缺失",
                            "saveImported", String.valueOf(existingSummary.getId()));
                }
                ensureMutableUnchecked(beforeArchive, beforeExt, "saveImported");
                PartnerArchiveEntity deltaArchive = copyArchiveEntity(beforeArchive);
                PartnerSupplierEntity deltaExt = copyExtensionEntity(beforeExt);
                basicReferences.applyImport(deltaArchive, row, true);
                if (subject != null) deltaExt.setVoucherSubjectId(subject);
                applyImportedRowUpdates(deltaArchive, deltaExt, row, enabledPayTypes, enabledInvoiceTypes);
                boolean renamed = !Objects.equals(beforeArchive.getName(), deltaArchive.getName())
                        || !Objects.equals(beforeArchive.getShortName(), deltaArchive.getShortName());
                if (renamed) {
                    requireOperationPermission(PERM_RENAME, "缺少供应商改名操作权限");
                    partnerArchiveService.validateUniqueNameAndShortName(lockedIdentityRows, deltaArchive, allowDuplicateName);
                }
                validateEnterpriseTaxUniqueness(deltaExt.getEnterpriseTaxNumber(),
                        deltaArchive.getBankAccount1(), deltaArchive.getBankAccount2(), beforeArchive.getId());
                Long leafCategoryId = hasCategoryPath ? resolveImportCategoryLeaf(row) : null;
                List<Long> targetCategoryIds = resolveUpdatedImportCategories(beforeArchive.getId(), leafCategoryId);
                partnerArchiveService.update(beforeArchive, deltaArchive, targetCategoryIds);
                persistExtensionDiff(beforeExt, deltaExt);
                partnerArchiveService.publishBatchAuditEvent(
                        PartnerArchiveEnum.SUPPLIER, beforeArchive.getId(), DataChangeLogActionEnum.UPDATE, "导入更新供应商档案", List.of());
                replaceSnapshotRow(lockedIdentityRows, deltaArchive);
                archiveByCode.put(code, deltaArchive);
            }
        }
        log.info("供应商档案 - 普通 31 列导入事务落库成功, count: {}", rows.size());
    }

    /**
     * 在单次本地事务中整批保存已预检通过的 6 列多语言译名更新数据。
     *
     * <p>执行流程：步骤一 -> 复核多语言开关已开启 ->
     * 步骤二 -> 按编号查出并按主键升序锁定目标供应商主档与扩展表，复核名称一致、开放应用归属且未审核 ->
     * 步骤三 -> 仅以非空白译名覆盖更新扩展表并递增版本，空串与纯空白保持原值，逐档投递审计事件。</p>
     *
     * @param rows 已通过整批预检的多语言导入行列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveTranslations(List<PartnerTranslationImportDTO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        PartnerConfigurationVO config = queryConfiguration();
        if (!Boolean.TRUE.equals(config.getUseIntl())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能",
                    "saveTranslations", PartnerArchiveService.CONFIG_KEY_USE_INTL);
        }

        // 先按编号查出对应供应商 ID 并按主键升序排列加锁，防止并发互锁
        Set<String> codes = new LinkedHashSet<>(rows.size());
        Map<String, PartnerTranslationImportDTO> rowByCode = new LinkedHashMap<>(rows.size());
        for (PartnerTranslationImportDTO row : rows) {
            String code = StringUtils.trimToNull(row.getCode());
            if (code == null || rowByCode.containsKey(code)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "多语言导入编号缺失或重复", "saveTranslations", String.valueOf(code));
            }
            codes.add(code);
            rowByCode.put(code, row);
        }
        List<PartnerArchiveEntity> matched = partnerArchiveService.list(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER.getValue())
                        .in(PartnerArchiveEntity::getCode, codes));
        if (matched.size() != codes.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "多语言导入包含不存在的供应商编号，请重试",
                    "saveTranslations", String.valueOf(codes.size()));
        }
        List<PartnerArchiveEntity> sortedMatched = new ArrayList<>(matched);
        sortedMatched.sort(Comparator.comparing(PartnerArchiveEntity::getId));

        RequestUtil.verifyCurrentSession();
        for (PartnerArchiveEntity item : sortedMatched) {
            PartnerTranslationImportDTO row = rowByCode.get(item.getCode().trim());
            PartnerArchiveEntity lockedArchive = partnerArchiveService.lock(PartnerArchiveEnum.SUPPLIER, item.getId(), null);
            PartnerSupplierEntity lockedExt = super.baseMapper.lockExtension(item.getId());
            if (lockedExt == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "供应商扩展资料不存在",
                        "saveTranslations", String.valueOf(item.getId()));
            }
            ensureMutableUnchecked(lockedArchive, lockedExt, "saveTranslations");
            // 再次复核名称与数据库现有名称严格一致，绝不改主名称
            String expectedName = StringUtils.trimToNull(row.getName());
            if (expectedName == null || !expectedName.equals(StringUtils.trimToNull(lockedArchive.getName()))) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商名称与系统现有名不一致，无法更新译名",
                        "saveTranslations", lockedArchive.getCode());
            }

            PartnerSupplierEntity deltaExt = copyExtensionEntity(lockedExt);
            List<String> changedIntlFields = new ArrayList<>(4);
            String tw = StringUtils.trimToNull(row.getNameTw());
            if (tw != null && !tw.equals(lockedExt.getNameTw())) {
                deltaExt.setNameTw(tw);
                changedIntlFields.add("nameTw");
            }
            String en = StringUtils.trimToNull(row.getNameEn());
            if (en != null && !en.equals(lockedExt.getNameEn())) {
                deltaExt.setNameEn(en);
                changedIntlFields.add("nameEn");
            }
            String vi = StringUtils.trimToNull(row.getNameVi());
            if (vi != null && !vi.equals(lockedExt.getNameVi())) {
                deltaExt.setNameVi(vi);
                changedIntlFields.add("nameVi");
            }
            String ja = StringUtils.trimToNull(row.getNameJa());
            if (ja != null && !ja.equals(lockedExt.getNameJa())) {
                deltaExt.setNameJa(ja);
                changedIntlFields.add("nameJa");
            }
            if (!changedIntlFields.isEmpty()) {
                // 锁内逐行重验编辑权、改名操作权及实际变更译名字段修改权
                requireOperationPermission(PERM_UPDATE, "缺少供应商编辑操作权限，无法更新译名");
                requireOperationPermission(PERM_RENAME, "缺少供应商改名操作权限，无法更新译名");
                for (String fieldCode : changedIntlFields) {
                    fieldAccess.requireEdit(RESOURCE_SUPPLIER, fieldCode);
                }
                persistExtensionDiff(lockedExt, deltaExt);
                partnerArchiveService.publishBatchAuditEvent(
                        PartnerArchiveEnum.SUPPLIER, lockedArchive.getId(),
                        DataChangeLogActionEnum.UPDATE, "多语言导入更新供应商译名", List.of());
            }
        }
        log.info("供应商档案 - 多语言 6 列导入事务落库成功, count: {}", rows.size());
    }

    /**
     * 展开左侧供应商分类树筛选节点及其全部有效后代主键列表。
     *
     * <p>执行流程：步骤一 -> 分类 ID 为空返回 null -> 步骤二 -> 调用分类服务返回子树节点集合。</p>
     *
     * @param categoryId 筛选分类节点 ID
     * @return 子树主键集合，未筛选返回 {@code null}
     */
    private List<Long> resolveFilterCategorySubtree(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        // 调用 T3 分类树服务展开自身及全部有效下级节点
        return partnerCategoryService.querySubtreeIds(PartnerArchiveEnum.SUPPLIER, categoryId);
    }

    /**
     * 批量装配供应商视图的分类、文件元信息、字典名称、角色名称、人名及受控其他联系人，消除 N+1 查询。
     *
     * <p>执行流程：步骤一 -> 根据实时字段查看权收集待查 ID 集合 ->
     * 步骤二 -> 批量查询分类关系、分类名称、文件元信息、字典项、角色、员工姓名及主表联系人 ->
     * 步骤三 -> 逐条回填到视图对象并裁剪不可见联系人字段。</p>
     *
     * @param list 待装配的供应商视图列表
     */
    private void assembleSupplierDetails(List<PartnerSupplierVO> list) {
        basicReferences.fill(list);
        if (list.stream().anyMatch(row -> row.getVoucherSubjectId() != null)) {
            // 整页一次查询，来源无权或无效时同时裁掉 ID 和文字。
            Map<Long, String> labels = fieldAccess.canView(RESOURCE_SUPPLIER, "voucherSubjectId")
                    ? supply.labels(SupplyKind.Subject, list.stream().map(PartnerSupplierVO::getVoucherSubjectId)
                    .filter(Objects::nonNull).collect(Collectors.toSet())) : Map.of();
            for (var vo : list) {
                if (vo.getVoucherSubjectId() == null) continue;
                vo.setVoucherSubjectName(labels.get(vo.getVoucherSubjectId()));
                if (vo.getVoucherSubjectName() == null) vo.setVoucherSubjectId(null);
            }
        }
        List<Long> archiveIds = new ArrayList<>(list.size());
        for (PartnerSupplierVO vo : list) {
            archiveIds.add(vo.getId());
        }

        // 检查相关扩展展示字段的实时查看权，无权时避免不必要的跨表查询
        boolean canViewCategory = fieldAccess.canView(RESOURCE_SUPPLIER, "categoryIds");
        boolean canViewImg1 = fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        boolean canViewImg2 = fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        boolean canViewImg3 = fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);
        boolean canViewAttachment = fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_ATTACHMENT_FILE_ID);
        boolean canViewRoles = fieldAccess.canView(RESOURCE_SUPPLIER, "pcRoleIds");
        boolean canViewPayType = fieldAccess.canView(RESOURCE_SUPPLIER, "payTypeId");
        boolean canViewInvoiceType = fieldAccess.canView(RESOURCE_SUPPLIER, "invoiceTypeId");
        boolean canViewUserName = fieldAccess.canView(RESOURCE_SUPPLIER, "checkBy");
        boolean canViewContacts = fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_OTHER_CONTACT_SLOT);

        Map<Long, List<Long>> categoryIdMap = canViewCategory
                ? partnerArchiveService.queryCategoryIdMap(archiveIds)
                : Map.of();
        Set<Long> allCategoryIds = new LinkedHashSet<>();
        for (List<Long> catIds : categoryIdMap.values()) {
            allCategoryIds.addAll(catIds);
        }
        Map<Long, String> categoryNameMap = loadCategoryNameMap(allCategoryIds);

        Set<Long> fileIds = new LinkedHashSet<>();
        Set<Long> roleIds = new LinkedHashSet<>();
        Set<Long> dictDataIds = new LinkedHashSet<>();
        Set<Long> userIds = new LinkedHashSet<>();
        for (PartnerSupplierVO vo : list) {
            if (canViewImg1 && vo.getImageFileId1() != null) {
                fileIds.add(vo.getImageFileId1());
            }
            if (canViewImg2 && vo.getImageFileId2() != null) {
                fileIds.add(vo.getImageFileId2());
            }
            if (canViewImg3 && vo.getImageFileId3() != null) {
                fileIds.add(vo.getImageFileId3());
            }
            if (canViewAttachment && vo.getAttachmentFileId() != null) {
                fileIds.add(vo.getAttachmentFileId());
            }
            if (canViewRoles && vo.getPcRoleIds() != null) {
                roleIds.addAll(vo.getPcRoleIds());
            }
            if (canViewPayType && vo.getPayTypeId() != null) {
                dictDataIds.add(vo.getPayTypeId());
            }
            if (canViewInvoiceType && vo.getInvoiceTypeId() != null) {
                dictDataIds.add(vo.getInvoiceTypeId());
            }
            if (canViewUserName) {
                if (vo.getCheckBy() != null) {
                    userIds.add(vo.getCheckBy());
                }
            }
        }

        Map<Long, FileEntity> fileMap = loadActiveFileMap(fileIds);
        Map<Long, String> roleNameMap = loadActiveRoleNameMap(roleIds);
        Map<Long, String> dictLabelByIdMap = loadDictLabelByIdMap(dictDataIds);
        Map<Long, String> userNameMap = loadUserRealNameMap(userIds);
        Map<Long, List<PartnerContactBO>> contactMap = canViewContacts ? loadContactsMap(archiveIds) : Map.of();

        // 逐条回填装配字段并裁剪联系人权限
        for (PartnerSupplierVO vo : list) {
            if (canViewCategory) {
                List<Long> catIds = categoryIdMap.getOrDefault(vo.getId(), List.of());
                vo.setCategoryIds(catIds);
                List<String> catNames = new ArrayList<>(catIds.size());
                for (Long catId : catIds) {
                    String catName = categoryNameMap.get(catId);
                    if (catName != null) {
                        catNames.add(catName);
                    }
                }
                vo.setCategoryNames(catNames);
            }
            fillFileInfo(vo, fileMap);
            if (canViewRoles && vo.getPcRoleIds() != null && !vo.getPcRoleIds().isEmpty()) {
                List<String> roleNames = new ArrayList<>(vo.getPcRoleIds().size());
                for (Long roleId : vo.getPcRoleIds()) {
                    String roleName = roleNameMap.get(roleId);
                    if (roleName != null) {
                        roleNames.add(roleName);
                    }
                }
                vo.setPcRoleNames(roleNames);
            }
            if (canViewPayType && vo.getPayTypeId() != null) {
                String dictLabel = dictLabelByIdMap.get(vo.getPayTypeId());
                if (dictLabel != null) {
                    vo.setPayTypeName(dictLabel);
                }
            }
            if (canViewInvoiceType && vo.getInvoiceTypeId() != null) {
                vo.setInvoiceTypeName(dictLabelByIdMap.get(vo.getInvoiceTypeId()));
            }
            if (canViewUserName) {
                vo.setCheckByName(vo.getCheckBy() == null ? null : userNameMap.get(vo.getCheckBy()));
            } else {
                vo.setCheckByName(null);
            }
            if (canViewContacts) {
                List<PartnerContactBO> rawContacts = contactMap.getOrDefault(vo.getId(), List.of());
                vo.setOtherContacts(partnerArchiveService.filterVisibleContacts(PartnerArchiveEnum.SUPPLIER, rawContacts));
            } else {
                vo.setOtherContacts(null);
            }
        }
    }

    /**
     * 按当前查看权把图片一/二/三与基本信息主附件的文件键及原始名回填至视图对象。
     *
     * <p>执行流程：步骤一 -> 逐个槽位判断查看权限并查文件索引 -> 步骤二 -> 命中有效文件则回填对象键与文件名。</p>
     *
     * @param vo      供应商视图对象
     * @param fileMap 有效文件映射
     */
    private void fillFileInfo(PartnerSupplierVO vo, Map<Long, FileEntity> fileMap) {
        if (vo.getImageFileId1() != null
                && fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1)) {
            FileEntity file = fileMap.get(vo.getImageFileId1());
            if (file != null) {
                vo.setImageFileKey1(file.getFileKey());
                vo.setImageFileName1(file.getFileName());
            }
        }
        if (vo.getImageFileId2() != null
                && fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2)) {
            FileEntity file = fileMap.get(vo.getImageFileId2());
            if (file != null) {
                vo.setImageFileKey2(file.getFileKey());
                vo.setImageFileName2(file.getFileName());
            }
        }
        if (vo.getImageFileId3() != null
                && fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3)) {
            FileEntity file = fileMap.get(vo.getImageFileId3());
            if (file != null) {
                vo.setImageFileKey3(file.getFileKey());
                vo.setImageFileName3(file.getFileName());
            }
        }
        if (vo.getAttachmentFileId() != null
                && fieldAccess.canView(RESOURCE_SUPPLIER, PartnerArchiveService.FIELD_ATTACHMENT_FILE_ID)) {
            FileEntity file = fileMap.get(vo.getAttachmentFileId());
            if (file != null) {
                vo.setAttachmentFileKey(file.getFileKey());
                vo.setAttachmentFileName(file.getFileName());
            }
        }
    }

    /**
     * 将主档实体与扩展实体属性拼装为基础供应商详情视图对象。
     *
     * <p>执行流程：步骤一 -> 复制主档定位、身份、联系、结算、图片、角色、备用与审计字段 ->
     * 步骤二 -> 复制扩展表供货类型、译名、采购、税务、评估、主附件及三组审核字段并返回。</p>
     *
     * @param archive   供应商主档实体
     * @param extension 供应商扩展实体
     * @return 基础供应商视图对象
     */
    private PartnerSupplierVO buildBaseSupplierVo(PartnerArchiveEntity archive, PartnerSupplierEntity extension) {
        PartnerSupplierVO vo = new PartnerSupplierVO();
        vo.setId(archive.getId());
        vo.setVersion(archive.getVersion());
        vo.setExtensionVersion(extension.getVersion());
        vo.setArchiveType(archive.getArchiveType());
        vo.setCode(archive.getCode());
        vo.setExternalCode(archive.getExternalCode());
        vo.setName(archive.getName());
        vo.setShortName(archive.getShortName());
        vo.setSupplierType(extension.getSupplierType());
        vo.setSupplierCategory(extension.getSupplierCategory());
        vo.setSortOrder(extension.getSortOrder());
        vo.setNameTw(extension.getNameTw());
        vo.setNameEn(extension.getNameEn());
        vo.setNameVi(extension.getNameVi());
        vo.setNameJa(extension.getNameJa());
        vo.setEmail(archive.getEmail());
        vo.setContactName(archive.getContactName());
        vo.setContactPhone(archive.getContactPhone());
        vo.setContactEmail(archive.getContactEmail());
        vo.setContactPosition(archive.getContactPosition());
        vo.setContactRemark(archive.getContactRemark());
        vo.setAddress(archive.getAddress());
        vo.setOtherAddress(archive.getOtherAddress());
        vo.setWechat(archive.getWechat());
        vo.setQq(archive.getQq());
        vo.setCreditCode(archive.getCreditCode());
        vo.setFax(archive.getFax());
        vo.setPurchasePeriod(extension.getPurchasePeriod());
        vo.setDeliveryType(extension.getDeliveryType());
        vo.setDeliveryCycle(extension.getDeliveryCycle());
        vo.setMinimumOrderQuantity(extension.getMinimumOrderQuantity());
        vo.setPlaceOrigin(extension.getPlaceOrigin());
        vo.setIsSpecified(extension.getIsSpecified());
        vo.setIsProviderBarcode(extension.getIsProviderBarcode());
        vo.setBindType(extension.getBindType());
        vo.setPayee(archive.getPayee());
        vo.setBankName1(archive.getBankName1());
        vo.setBankCode(extension.getBankCode());
        vo.setBankNumber(extension.getBankNumber());
        vo.setBankAccount1(PartnerAccountService.masked(archive.getBankAccount1()));
        vo.setBankAccount2(PartnerAccountService.masked(archive.getBankAccount2()));
        vo.setAlipayAccount(PartnerAccountService.masked(archive.getAlipayAccount()));
        vo.setPayUnit(extension.getPayUnit());
        vo.setVoucherSubjectId(extension.getVoucherSubjectId());
        vo.setPayTypeId(archive.getPayTypeId());
        vo.setCountryId(archive.getCountryId());
        vo.setCovenantId(archive.getCovenantId());
        vo.setCurrencyId(archive.getCurrencyId());
        vo.setExchangeRate(archive.getExchangeRate());
        vo.setOrderCompanyIds(archive.getOrderCompanyIds());
        vo.setCurrencyName(archive.getCurrencyName());
        vo.setPayTypeName(archive.getPayTypeName());
        vo.setDiscountRate(archive.getDiscountRate());
        vo.setInvoiceTypeId(archive.getInvoiceTypeId());
        vo.setInvoiceTax(archive.getInvoiceTax());
        vo.setIsInvoice(archive.getIsInvoice());
        vo.setTaxRate(archive.getTaxRate());
        vo.setEnterpriseTaxNumber(extension.getEnterpriseTaxNumber());
        vo.setTaxpayerNumber(extension.getTaxpayerNumber());
        vo.setVatRegNumber(archive.getVatRegNumber());
        vo.setTrade(archive.getTrade());
        vo.setPayTaxType(archive.getPayTaxType());
        vo.setTaxCreditEvaluation(extension.getTaxCreditEvaluation());
        vo.setCspVsPsConsistency(extension.getCspVsPsConsistency());
        vo.setIsSpecify(extension.getIsSpecify());
        vo.setDevelopmentCapability(extension.getDevelopmentCapability());
        vo.setCooperationDegree(extension.getCooperationDegree());
        vo.setQualityGrade(extension.getQualityGrade() == null ? null : new ArrayList<>(extension.getQualityGrade()));
        vo.setPriceTier(extension.getPriceTier() == null ? null : new ArrayList<>(extension.getPriceTier()));
        vo.setScore(extension.getScore());
        vo.setGrade(extension.getGrade());
        vo.setImageFileId1(archive.getImageFileId1());
        vo.setImageFileId2(archive.getImageFileId2());
        vo.setImageFileId3(archive.getImageFileId3());
        vo.setAttachmentFileId(extension.getAttachmentFileId());
        vo.setPcRoleIds(archive.getPcRoleIds() == null ? null : new ArrayList<>(archive.getPcRoleIds()));
        vo.setExtendStr1(archive.getExtendStr1());
        vo.setExtendStr2(archive.getExtendStr2());
        vo.setExtendStr3(archive.getExtendStr3());
        vo.setRemark(archive.getRemark());
        vo.setStatus(archive.getStatus());
        vo.setExternalManaged(archive.getExternalMode() != null);
        vo.setExternalMode(archive.getExternalMode());
        vo.setErpId(archive.getErpId());
        vo.setErpSubsidiaryId(archive.getErpSubsidiaryId());
        vo.setSourceTenantId(archive.getSourceTenantId());
        vo.setSourceId(archive.getSourceId());
        vo.setCheckState(extension.getCheckState());
        vo.setCheckBy(extension.getCheckBy());
        vo.setCheckTime(extension.getCheckTime());
        vo.setFinanceState(extension.getFinanceState());
        vo.setFinanceName(extension.getFinanceName());
        vo.setFinanceTime(extension.getFinanceTime());
        vo.setFilesState(extension.getFilesState());
        vo.setFilesName(extension.getFilesName());
        vo.setFilesTime(extension.getFilesTime());
        vo.setCreateBy(archive.getCreateBy());
        vo.setCreateTime(archive.getCreateTime());
        vo.setUpdateBy(archive.getUpdateBy());
        vo.setUpdateTime(archive.getUpdateTime());
        return vo;
    }

    /**
     * 将新建请求组装为主档持久化实体。
     *
     * <p>执行流程：步骤一 -> 赋值可信供应商身份、规范化文本、联系、结算、文件、角色与备用字段 ->
     * 步骤二 -> 默认设定启停状态为启用（1）。</p>
     *
     * @param input    新增请求参数
     * @param code     已确立的供应商编码
     * @param contacts 已校验合并的其他联系人列表
     * @param roleIds  已去重校验的 PC 角色 ID 列表
     * @return 待持久化主档实体
     */
    private PartnerArchiveEntity buildArchiveForCreate(PartnerSupplierAddDTO input,
                                                       String code,
                                                       List<PartnerContactBO> contacts,
                                                       List<Long> roleIds) {
        PartnerArchiveEntity archive = new PartnerArchiveEntity();
        archive.setArchiveType(PartnerArchiveEnum.SUPPLIER.getValue());
        archive.setCode(code);
        archive.setExternalCode(StringUtils.trimToNull(input.getExternalCode()));
        archive.setName(StringUtils.trimToNull(input.getName()));
        archive.setShortName(StringUtils.trimToNull(input.getShortName()));
        archive.setEmail(StringUtils.trimToNull(input.getEmail()));
        archive.setContactName(StringUtils.trimToNull(input.getContactName()));
        archive.setContactPhone(StringUtils.trimToNull(input.getContactPhone()));
        archive.setContactEmail(StringUtils.trimToNull(input.getContactEmail()));
        archive.setContactPosition(StringUtils.trimToNull(input.getContactPosition()));
        archive.setContactRemark(StringUtils.trimToNull(input.getContactRemark()));
        archive.setOtherContacts(contacts);
        archive.setAddress(StringUtils.trimToNull(input.getAddress()));
        archive.setOtherAddress(StringUtils.trimToNull(input.getOtherAddress()));
        archive.setWechat(StringUtils.trimToNull(input.getWechat()));
        archive.setQq(StringUtils.trimToNull(input.getQq()));
        archive.setCreditCode(StringUtils.trimToNull(input.getCreditCode()));
        archive.setFax(StringUtils.trimToNull(input.getFax()));
        archive.setPayee(StringUtils.trimToNull(input.getPayee()));
        archive.setPayTypeId(input.getPayTypeId());
        basicReferences.covenant(archive, input.getCovenantId());
        basicReferences.apply(archive, input.getCountryId(), input.getCurrencyId(),
                input.getExchangeRate(), input.getOrderCompanyIds());
        archive.setPayTypeName(null);
        archive.setDiscountRate(input.getDiscountRate());
        archive.setBankName1(StringUtils.trimToNull(input.getBankName1()));
        archive.setBankAccount1(StringUtils.trimToNull(input.getBankAccount1()));
        archive.setBankAccount2(StringUtils.trimToNull(input.getBankAccount2()));
        archive.setInvoiceTypeId(input.getInvoiceTypeId());
        archive.setInvoiceTax(input.getInvoiceTax());
        archive.setAlipayAccount(StringUtils.trimToNull(input.getAlipayAccount()));
        archive.setTrade(StringUtils.trimToNull(input.getTrade()));
        archive.setPayTaxType(StringUtils.trimToNull(input.getPayTaxType()));
        archive.setVatRegNumber(StringUtils.trimToNull(input.getVatRegNumber()));
        archive.setIsInvoice(input.getIsInvoice() == null ? PartnerArchiveEnum.FLAG_NO : input.getIsInvoice());
        archive.setTaxRate(input.getTaxRate());
        archive.setImageFileId1(input.getImageFileId1());
        archive.setImageFileId2(input.getImageFileId2());
        archive.setImageFileId3(input.getImageFileId3());
        archive.setPcRoleIds(roleIds);
        archive.setExtendStr1(StringUtils.trimToNull(input.getExtendStr1()));
        archive.setExtendStr2(StringUtils.trimToNull(input.getExtendStr2()));
        archive.setExtendStr3(StringUtils.trimToNull(input.getExtendStr3()));
        archive.setRemark(StringUtils.trimToNull(input.getRemark()));
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        return archive;
    }

    /**
     * 将新建请求组装为供应商扩展持久化实体，补齐条码、一致性及三组审核默认值。
     *
     * <p>执行流程：步骤一 -> 复用主档主键并赋值扩展开放字段 ->
     * 步骤二 -> 补齐 isSpecified/isProviderBarcode/cspVsPsConsistency 默认 0、开启条码未选方向默认 1、三组审核默认 0 与初始版本号。</p>
     *
     * @param archiveId     已生成的主档主键 ID
     * @param input         新增请求参数
     * @param normalizedTax 去首尾空白后的企业税号
     * @param sortOrder     已分配的排序号
     * @return 待插入的供应商扩展实体
     */
    private PartnerSupplierEntity buildExtensionForCreate(Long archiveId,
                                                          PartnerSupplierAddDTO input,
                                                          String normalizedTax,
                                                          Integer sortOrder) {
        PartnerSupplierEntity ext = new PartnerSupplierEntity();
        ext.setId(archiveId);
        ext.setSupplierType(input.getSupplierType());
        ext.setSupplierCategory(StringUtils.trimToNull(input.getSupplierCategory()));
        ext.setSortOrder(sortOrder);
        ext.setNameEn(StringUtils.trimToNull(input.getNameEn()));
        ext.setNameTw(StringUtils.trimToNull(input.getNameTw()));
        ext.setNameVi(StringUtils.trimToNull(input.getNameVi()));
        ext.setNameJa(StringUtils.trimToNull(input.getNameJa()));
        ext.setPurchasePeriod(input.getPurchasePeriod());
        ext.setDeliveryType(StringUtils.trimToNull(input.getDeliveryType()));
        ext.setDeliveryCycle(StringUtils.trimToNull(input.getDeliveryCycle()));
        ext.setMinimumOrderQuantity(StringUtils.trimToNull(input.getMinimumOrderQuantity()));
        ext.setPlaceOrigin(StringUtils.trimToNull(input.getPlaceOrigin()));
        ext.setIsSpecified(input.getIsSpecified() == null ? PartnerArchiveEnum.FLAG_NO : input.getIsSpecified());
        // 统一应用条码开关和方向，关闭时允许方向为空。
        applyBarcodeBinding(ext, input.getIsProviderBarcode(), input.getBindType());
        ext.setPayUnit(StringUtils.trimToNull(input.getPayUnit()));
        if (input.getVoucherSubjectId() != null) {
            supply.verify(SupplyKind.Subject, input.getVoucherSubjectId());
            ext.setVoucherSubjectId(input.getVoucherSubjectId());
        }
        ext.setBankCode(StringUtils.trimToNull(input.getBankCode()));
        ext.setBankNumber(StringUtils.trimToNull(input.getBankNumber()));
        ext.setEnterpriseTaxNumber(normalizedTax);
        ext.setTaxpayerNumber(StringUtils.trimToNull(input.getTaxpayerNumber()));
        ext.setTaxCreditEvaluation(StringUtils.trimToNull(input.getTaxCreditEvaluation()));
        ext.setCspVsPsConsistency(input.getCspVsPsConsistency() == null
                ? PartnerArchiveEnum.FLAG_NO : input.getCspVsPsConsistency());
        ext.setIsSpecify(StringUtils.trimToNull(input.getIsSpecify()));
        ext.setDevelopmentCapability(StringUtils.trimToNull(input.getDevelopmentCapability()));
        ext.setCooperationDegree(StringUtils.trimToNull(input.getCooperationDegree()));
        ext.setQualityGrade(cleanStringList(input.getQualityGrade()));
        ext.setPriceTier(cleanStringList(input.getPriceTier()));
        ext.setScore(input.getScore());
        ext.setGrade(StringUtils.trimToNull(input.getGrade()));
        ext.setAttachmentFileId(input.getAttachmentFileId());
        ext.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setFinanceState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setFilesState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setVersion(0);
        ext.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return ext;
    }

    /**
     * 新建与编辑共用条码绑定规则，未开启时允许方向为空。
     *
     * <p>执行流程：步骤一 -> 未指定开关时按关闭处理 -> 步骤二 -> 仅在开启且方向为空时补入库，
     * 其余情况保留传入方向 -> 步骤三 -> 将方向写入供应商扩展资料。</p>
     *
     * @param target 待保存的供应商扩展资料
     * @param enabled 新建或编辑合并后的条码开关
     * @param bindType 新建或编辑合并后的方向，可为空
     */
    private static void applyBarcodeBinding(PartnerSupplierEntity target, Integer enabled, Integer bindType) {
        // 开关默认关闭，只有开启时才需要默认方向。
        int barcodeFlag = enabled == null ? PartnerArchiveEnum.FLAG_NO : enabled;
        target.setIsProviderBarcode(barcodeFlag);
        // 使用独立分支，避免将可空方向与 int 常量混合运算而触发空值拆箱。
        if (barcodeFlag == PartnerArchiveEnum.FLAG_YES && bindType == null) {
            bindType = PartnerSupplierEnum.BIND_TYPE_INBOUND;
        }
        // 保留用户指定的方向以及关闭时允许的空值。
        target.setBindType(bindType);
    }

    /**
     * 基于最新锁定的数据库原值构造编辑合并基线对象。
     *
     * <p>执行流程：步骤一 -> 将主档、扩展与现存分类关系全部复制到更新 DTO 基线对象中返回。</p>
     *
     * @param archive     已锁定最新主档实体
     * @param ext         已锁定最新扩展实体
     * @param categoryIds 现存有效分类 ID 列表
     * @return 更新原值基线 DTO
     */
    private PartnerSupplierUpdateDTO buildUpdateBaseline(PartnerArchiveEntity archive,
                                                         PartnerSupplierEntity ext,
                                                         List<Long> categoryIds) {
        PartnerSupplierUpdateDTO baseline = new PartnerSupplierUpdateDTO();
        baseline.setId(archive.getId());
        baseline.setVersion(archive.getVersion());
        baseline.setExtensionVersion(ext.getVersion());
        baseline.setCode(archive.getCode());
        baseline.setExternalCode(archive.getExternalCode());
        baseline.setName(archive.getName());
        baseline.setShortName(archive.getShortName());
        baseline.setSupplierType(ext.getSupplierType());
        baseline.setSupplierCategory(ext.getSupplierCategory());
        baseline.setCategoryIds(categoryIds == null ? List.of() : new ArrayList<>(categoryIds));
        baseline.setSortOrder(ext.getSortOrder());
        baseline.setNameTw(ext.getNameTw());
        baseline.setNameEn(ext.getNameEn());
        baseline.setNameVi(ext.getNameVi());
        baseline.setNameJa(ext.getNameJa());
        baseline.setEmail(archive.getEmail());
        baseline.setContactName(archive.getContactName());
        baseline.setContactPhone(archive.getContactPhone());
        baseline.setContactEmail(archive.getContactEmail());
        baseline.setContactPosition(archive.getContactPosition());
        baseline.setContactRemark(archive.getContactRemark());
        baseline.setOtherContacts(archive.getOtherContacts());
        baseline.setAddress(archive.getAddress());
        baseline.setOtherAddress(archive.getOtherAddress());
        baseline.setWechat(archive.getWechat());
        baseline.setQq(archive.getQq());
        baseline.setCreditCode(archive.getCreditCode());
        baseline.setFax(archive.getFax());
        baseline.setPurchasePeriod(ext.getPurchasePeriod());
        baseline.setDeliveryType(ext.getDeliveryType());
        baseline.setDeliveryCycle(ext.getDeliveryCycle());
        baseline.setMinimumOrderQuantity(ext.getMinimumOrderQuantity());
        baseline.setPlaceOrigin(ext.getPlaceOrigin());
        baseline.setIsSpecified(ext.getIsSpecified());
        baseline.setIsProviderBarcode(ext.getIsProviderBarcode());
        baseline.setBindType(ext.getBindType());
        baseline.setPayee(archive.getPayee());
        baseline.setBankName1(archive.getBankName1());
        baseline.setBankCode(ext.getBankCode());
        baseline.setBankNumber(ext.getBankNumber());
        baseline.setBankAccount1(archive.getBankAccount1());
        baseline.setBankAccount2(archive.getBankAccount2());
        baseline.setAlipayAccount(archive.getAlipayAccount());
        baseline.setPayUnit(ext.getPayUnit());
        baseline.setVoucherSubjectId(ext.getVoucherSubjectId());
        baseline.setPayTypeId(archive.getPayTypeId());
        baseline.setCountryId(archive.getCountryId());
        baseline.setCovenantId(archive.getCovenantId());
        baseline.setCurrencyId(archive.getCurrencyId());
        baseline.setExchangeRate(archive.getExchangeRate());
        baseline.setOrderCompanyIds(archive.getOrderCompanyIds());
        baseline.setDiscountRate(archive.getDiscountRate());
        baseline.setInvoiceTypeId(archive.getInvoiceTypeId());
        baseline.setInvoiceTax(archive.getInvoiceTax());
        baseline.setIsInvoice(archive.getIsInvoice());
        baseline.setTaxRate(archive.getTaxRate());
        baseline.setEnterpriseTaxNumber(ext.getEnterpriseTaxNumber());
        baseline.setTaxpayerNumber(ext.getTaxpayerNumber());
        baseline.setVatRegNumber(archive.getVatRegNumber());
        baseline.setTrade(archive.getTrade());
        baseline.setPayTaxType(archive.getPayTaxType());
        baseline.setTaxCreditEvaluation(ext.getTaxCreditEvaluation());
        baseline.setCspVsPsConsistency(ext.getCspVsPsConsistency());
        baseline.setIsSpecify(ext.getIsSpecify());
        baseline.setDevelopmentCapability(ext.getDevelopmentCapability());
        baseline.setCooperationDegree(ext.getCooperationDegree());
        baseline.setQualityGrade(ext.getQualityGrade() == null ? null : new ArrayList<>(ext.getQualityGrade()));
        baseline.setPriceTier(ext.getPriceTier() == null ? null : new ArrayList<>(ext.getPriceTier()));
        baseline.setScore(ext.getScore());
        baseline.setGrade(ext.getGrade());
        baseline.setImageFileId1(archive.getImageFileId1());
        baseline.setImageFileId2(archive.getImageFileId2());
        baseline.setImageFileId3(archive.getImageFileId3());
        baseline.setAttachmentFileId(ext.getAttachmentFileId());
        baseline.setPcRoleIds(archive.getPcRoleIds() == null ? null : new ArrayList<>(archive.getPcRoleIds()));
        baseline.setExtendStr1(archive.getExtendStr1());
        baseline.setExtendStr2(archive.getExtendStr2());
        baseline.setExtendStr3(archive.getExtendStr3());
        baseline.setRemark(archive.getRemark());
        return baseline;
    }

    /**
     * 基于原主档实体与合并后的编辑 DTO 构造目标主档实体（保留后置列与启停状态不动）。
     *
     * <p>执行流程：步骤一 -> 浅拷贝原主档保留后置未开放列与 status ->
     * 步骤二 -> 用合并后已规范化的开放字段覆写对应属性并返回。</p>
     *
     * @param before   已锁定最新主档实体
     * @param merged   字段权限合并后的更新 DTO
     * @param contacts 合并校验后的联系人列表
     * @return 目标主档实体
     */
    private PartnerArchiveEntity buildDeltaArchive(PartnerArchiveEntity before,
                                                   PartnerSupplierUpdateDTO merged,
                                                   List<PartnerContactBO> contacts) {
        PartnerArchiveEntity delta = copyArchiveEntity(before);
        delta.setCode(StringUtils.trimToNull(merged.getCode()));
        delta.setExternalCode(StringUtils.trimToNull(merged.getExternalCode()));
        delta.setName(StringUtils.trimToNull(merged.getName()));
        delta.setShortName(StringUtils.trimToNull(merged.getShortName()));
        delta.setEmail(StringUtils.trimToNull(merged.getEmail()));
        delta.setContactName(StringUtils.trimToNull(merged.getContactName()));
        delta.setContactPhone(StringUtils.trimToNull(merged.getContactPhone()));
        delta.setContactEmail(StringUtils.trimToNull(merged.getContactEmail()));
        delta.setContactPosition(StringUtils.trimToNull(merged.getContactPosition()));
        delta.setContactRemark(StringUtils.trimToNull(merged.getContactRemark()));
        delta.setOtherContacts(contacts);
        delta.setAddress(StringUtils.trimToNull(merged.getAddress()));
        delta.setOtherAddress(StringUtils.trimToNull(merged.getOtherAddress()));
        delta.setWechat(StringUtils.trimToNull(merged.getWechat()));
        delta.setQq(StringUtils.trimToNull(merged.getQq()));
        delta.setCreditCode(StringUtils.trimToNull(merged.getCreditCode()));
        delta.setFax(StringUtils.trimToNull(merged.getFax()));
        delta.setPayee(StringUtils.trimToNull(merged.getPayee()));
        delta.setPayTypeId(merged.getPayTypeId());
        basicReferences.covenant(delta, merged.getCovenantId());
        basicReferences.apply(delta, merged.getCountryId(), merged.getCurrencyId(),
                merged.getExchangeRate(), merged.getOrderCompanyIds());
        delta.setDiscountRate(merged.getDiscountRate());
        // 历史账号只读，不能使用主档编辑绕过逐户复核。
        PartnerAccountService.requireUnchanged(before, merged.getBankAccount1(), merged.getBankAccount2(), merged.getAlipayAccount());
        delta.setBankName1(StringUtils.trimToNull(merged.getBankName1()));
        delta.setInvoiceTypeId(merged.getInvoiceTypeId());
        delta.setInvoiceTax(merged.getInvoiceTax());
        delta.setTrade(StringUtils.trimToNull(merged.getTrade()));
        delta.setPayTaxType(StringUtils.trimToNull(merged.getPayTaxType()));
        delta.setVatRegNumber(StringUtils.trimToNull(merged.getVatRegNumber()));
        delta.setIsInvoice(merged.getIsInvoice() == null ? PartnerArchiveEnum.FLAG_NO : merged.getIsInvoice());
        delta.setTaxRate(merged.getTaxRate());
        delta.setImageFileId1(merged.getImageFileId1());
        delta.setImageFileId2(merged.getImageFileId2());
        delta.setImageFileId3(merged.getImageFileId3());
        delta.setPcRoleIds(merged.getPcRoleIds());
        delta.setExtendStr1(StringUtils.trimToNull(merged.getExtendStr1()));
        delta.setExtendStr2(StringUtils.trimToNull(merged.getExtendStr2()));
        delta.setExtendStr3(StringUtils.trimToNull(merged.getExtendStr3()));
        delta.setRemark(StringUtils.trimToNull(merged.getRemark()));
        return delta;
    }

    /**
     * 基于原扩展实体与合并后的编辑 DTO 构造目标供应商扩展实体（保留三组审核字段不动）。
     *
     * <p>执行流程：步骤一 -> 复制原扩展实体 -> 步骤二 -> 覆写可维护开放字段并应用条码开启默认方向规则。</p>
     *
     * @param before        已锁定最新扩展实体
     * @param merged        字段权限合并后的更新 DTO
     * @param normalizedTax 规范化企业税号
     * @return 目标供应商扩展实体
     */
    private PartnerSupplierEntity buildDeltaExtension(PartnerSupplierEntity before,
                                                      PartnerSupplierUpdateDTO merged,
                                                      String normalizedTax) {
        PartnerSupplierEntity delta = copyExtensionEntity(before);
        delta.setSupplierType(merged.getSupplierType());
        delta.setSupplierCategory(StringUtils.trimToNull(merged.getSupplierCategory()));
        delta.setSortOrder(merged.getSortOrder());
        delta.setNameEn(StringUtils.trimToNull(merged.getNameEn()));
        delta.setNameTw(StringUtils.trimToNull(merged.getNameTw()));
        delta.setNameVi(StringUtils.trimToNull(merged.getNameVi()));
        delta.setNameJa(StringUtils.trimToNull(merged.getNameJa()));
        delta.setPurchasePeriod(merged.getPurchasePeriod());
        delta.setDeliveryType(StringUtils.trimToNull(merged.getDeliveryType()));
        delta.setDeliveryCycle(StringUtils.trimToNull(merged.getDeliveryCycle()));
        delta.setMinimumOrderQuantity(StringUtils.trimToNull(merged.getMinimumOrderQuantity()));
        delta.setPlaceOrigin(StringUtils.trimToNull(merged.getPlaceOrigin()));
        delta.setIsSpecified(merged.getIsSpecified() == null ? PartnerArchiveEnum.FLAG_NO : merged.getIsSpecified());
        // 统一应用条码开关和方向，关闭时允许方向为空。
        applyBarcodeBinding(delta, merged.getIsProviderBarcode(), merged.getBindType());
        delta.setPayUnit(StringUtils.trimToNull(merged.getPayUnit()));
        if (!Objects.equals(before.getVoucherSubjectId(), merged.getVoucherSubjectId())) {
            supply.verify(SupplyKind.Subject, merged.getVoucherSubjectId());
            delta.setVoucherSubjectId(merged.getVoucherSubjectId());
        }
        delta.setBankCode(StringUtils.trimToNull(merged.getBankCode()));
        delta.setBankNumber(StringUtils.trimToNull(merged.getBankNumber()));
        delta.setEnterpriseTaxNumber(normalizedTax);
        delta.setTaxpayerNumber(StringUtils.trimToNull(merged.getTaxpayerNumber()));
        delta.setTaxCreditEvaluation(StringUtils.trimToNull(merged.getTaxCreditEvaluation()));
        delta.setCspVsPsConsistency(merged.getCspVsPsConsistency() == null
                ? PartnerArchiveEnum.FLAG_NO : merged.getCspVsPsConsistency());
        delta.setIsSpecify(StringUtils.trimToNull(merged.getIsSpecify()));
        delta.setDevelopmentCapability(StringUtils.trimToNull(merged.getDevelopmentCapability()));
        delta.setCooperationDegree(StringUtils.trimToNull(merged.getCooperationDegree()));
        delta.setQualityGrade(cleanStringList(merged.getQualityGrade()));
        delta.setPriceTier(cleanStringList(merged.getPriceTier()));
        delta.setScore(merged.getScore());
        delta.setGrade(StringUtils.trimToNull(merged.getGrade()));
        delta.setAttachmentFileId(merged.getAttachmentFileId());
        return delta;
    }

    /**
     * 对比扩展实体差异并持久化（支持可空字段显式置空、JSON 类型处理器及乐观锁版本校验递增）。
     *
     * <p>执行流程：步骤一 -> 逐个开放扩展字段对比 before 与 delta，非空变化写入 updateEntity，置空变化写入 updateWrapper ->
     * 步骤二 -> 无变化直接返回 false；有变化则复核会话后执行带实体与旧版本号的更新 ->
     * 步骤三 -> 捕获唯一键冲突转 ALREADY_EXIST，受影响行数不为 1 抛 AUTHORIZATION_CONFLICT。</p>
     *
     * @param before 已锁定扩展原值
     * @param delta  合并后扩展目标值
     * @return 发生实际落库变更返回 {@code true}
     */
    private boolean persistExtensionDiff(PartnerSupplierEntity before, PartnerSupplierEntity delta) {
        PartnerSupplierEntity updateEntity = new PartnerSupplierEntity();
        LambdaUpdateWrapper<PartnerSupplierEntity> wrapper = Wrappers.lambdaUpdate(PartnerSupplierEntity.class)
                .eq(PartnerSupplierEntity::getId, before.getId());
        boolean changed = false;

        if (!Objects.equals(before.getSupplierType(), delta.getSupplierType())) {
            // 防止准入后的分类与供货范围不一致。
            partnerArchiveService.requireUnmanaged(before.getId());
            updateEntity.setSupplierType(delta.getSupplierType());
            changed = true;
        }
        changed |= diffNullableField(before.getSupplierCategory(), delta.getSupplierCategory(),
                updateEntity::setSupplierCategory, wrapper, PartnerSupplierEntity::getSupplierCategory);
        changed |= diffNullableField(before.getSortOrder(), delta.getSortOrder(),
                updateEntity::setSortOrder, wrapper, PartnerSupplierEntity::getSortOrder);
        changed |= diffNullableField(before.getNameEn(), delta.getNameEn(),
                updateEntity::setNameEn, wrapper, PartnerSupplierEntity::getNameEn);
        changed |= diffNullableField(before.getNameTw(), delta.getNameTw(),
                updateEntity::setNameTw, wrapper, PartnerSupplierEntity::getNameTw);
        changed |= diffNullableField(before.getNameVi(), delta.getNameVi(),
                updateEntity::setNameVi, wrapper, PartnerSupplierEntity::getNameVi);
        changed |= diffNullableField(before.getNameJa(), delta.getNameJa(),
                updateEntity::setNameJa, wrapper, PartnerSupplierEntity::getNameJa);
        changed |= diffNullableDecimal(before.getPurchasePeriod(), delta.getPurchasePeriod(),
                updateEntity::setPurchasePeriod, wrapper, PartnerSupplierEntity::getPurchasePeriod);
        changed |= diffNullableField(before.getDeliveryType(), delta.getDeliveryType(),
                updateEntity::setDeliveryType, wrapper, PartnerSupplierEntity::getDeliveryType);
        changed |= diffNullableField(before.getDeliveryCycle(), delta.getDeliveryCycle(),
                updateEntity::setDeliveryCycle, wrapper, PartnerSupplierEntity::getDeliveryCycle);
        changed |= diffNullableField(before.getMinimumOrderQuantity(), delta.getMinimumOrderQuantity(),
                updateEntity::setMinimumOrderQuantity, wrapper, PartnerSupplierEntity::getMinimumOrderQuantity);
        changed |= diffNullableField(before.getPlaceOrigin(), delta.getPlaceOrigin(),
                updateEntity::setPlaceOrigin, wrapper, PartnerSupplierEntity::getPlaceOrigin);
        if (!Objects.equals(before.getIsSpecified(), delta.getIsSpecified())) {
            updateEntity.setIsSpecified(delta.getIsSpecified());
            changed = true;
        }
        if (!Objects.equals(before.getIsProviderBarcode(), delta.getIsProviderBarcode())) {
            updateEntity.setIsProviderBarcode(delta.getIsProviderBarcode());
            changed = true;
        }
        changed |= diffNullableField(before.getBindType(), delta.getBindType(),
                updateEntity::setBindType, wrapper, PartnerSupplierEntity::getBindType);
        changed |= diffNullableField(before.getVoucherSubjectId(), delta.getVoucherSubjectId(),
                updateEntity::setVoucherSubjectId, wrapper, PartnerSupplierEntity::getVoucherSubjectId);
        changed |= diffNullableField(before.getPayUnit(), delta.getPayUnit(),
                updateEntity::setPayUnit, wrapper, PartnerSupplierEntity::getPayUnit);
        changed |= diffNullableField(before.getBankCode(), delta.getBankCode(),
                updateEntity::setBankCode, wrapper, PartnerSupplierEntity::getBankCode);
        changed |= diffNullableField(before.getBankNumber(), delta.getBankNumber(),
                updateEntity::setBankNumber, wrapper, PartnerSupplierEntity::getBankNumber);
        changed |= diffNullableField(before.getEnterpriseTaxNumber(), delta.getEnterpriseTaxNumber(),
                updateEntity::setEnterpriseTaxNumber, wrapper, PartnerSupplierEntity::getEnterpriseTaxNumber);
        changed |= diffNullableField(before.getTaxpayerNumber(), delta.getTaxpayerNumber(),
                updateEntity::setTaxpayerNumber, wrapper, PartnerSupplierEntity::getTaxpayerNumber);
        changed |= diffNullableField(before.getTaxCreditEvaluation(), delta.getTaxCreditEvaluation(),
                updateEntity::setTaxCreditEvaluation, wrapper, PartnerSupplierEntity::getTaxCreditEvaluation);
        if (!Objects.equals(before.getCspVsPsConsistency(), delta.getCspVsPsConsistency())) {
            updateEntity.setCspVsPsConsistency(delta.getCspVsPsConsistency());
            changed = true;
        }
        changed |= diffNullableField(before.getIsSpecify(), delta.getIsSpecify(),
                updateEntity::setIsSpecify, wrapper, PartnerSupplierEntity::getIsSpecify);
        changed |= diffNullableField(before.getDevelopmentCapability(), delta.getDevelopmentCapability(),
                updateEntity::setDevelopmentCapability, wrapper, PartnerSupplierEntity::getDevelopmentCapability);
        changed |= diffNullableField(before.getCooperationDegree(), delta.getCooperationDegree(),
                updateEntity::setCooperationDegree, wrapper, PartnerSupplierEntity::getCooperationDegree);
        changed |= diffNullableField(before.getQualityGrade(), delta.getQualityGrade(),
                updateEntity::setQualityGrade, wrapper, PartnerSupplierEntity::getQualityGrade);
        changed |= diffNullableField(before.getPriceTier(), delta.getPriceTier(),
                updateEntity::setPriceTier, wrapper, PartnerSupplierEntity::getPriceTier);
        changed |= diffNullableDecimal(before.getScore(), delta.getScore(),
                updateEntity::setScore, wrapper, PartnerSupplierEntity::getScore);
        changed |= diffNullableField(before.getGrade(), delta.getGrade(),
                updateEntity::setGrade, wrapper, PartnerSupplierEntity::getGrade);
        changed |= diffNullableField(before.getAttachmentFileId(), delta.getAttachmentFileId(),
                updateEntity::setAttachmentFileId, wrapper, PartnerSupplierEntity::getAttachmentFileId);

        if (!changed) {
            return false;
        }
        // 写库前复核当前会话并携带旧版本号触发 MyBatis-Plus 乐观锁校验递增（不向 update 实体写入主键）
        RequestUtil.verifyCurrentSession();
        updateEntity.setVersion(before.getVersion());
        updateEntity.setUpdateBy(RequestUtil.getRequestUserId());
        updateEntity.setUpdateTime(DateUtil.now());
        int affected;
        try {
            affected = super.baseMapper.update(updateEntity, wrapper);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("供应商档案 - 更新扩展表触发税号唯一键冲突, supplierId: {}", before.getId(), duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "企业税号已存在");
        }
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商扩展资料已变更，请刷新后重试",
                    "persistExtensionDiff", String.valueOf(before.getId()));
        }
        return true;
    }

    /**
     * 通用可空字段差异收集辅助方法（非空改动经实体走 TypeHandler，清空改动经 Wrapper 显式置 NULL）。
     *
     * <p>执行流程：步骤一 -> 值相等返回 false -> 步骤二 -> 新值为 null 时置空列，否则写入更新实体并返回 true。</p>
     *
     * @param beforeValue 原值
     * @param afterValue  新值
     * @param setter      更新实体字段写入函数
     * @param wrapper     更新条件包装器
     * @param column      目标列引用
     * @param <T>         实体类型
     * @param <V>         字段值类型
     * @return 发生变更返回 {@code true}
     */
    private <T, V> boolean diffNullableField(V beforeValue,
                                             V afterValue,
                                             Consumer<V> setter,
                                             LambdaUpdateWrapper<T> wrapper,
                                             SFunction<T, V> column) {
        if (Objects.equals(beforeValue, afterValue)) {
            return false;
        }
        if (afterValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(afterValue);
        }
        return true;
    }

    /**
     * BigDecimal 数值等价差异收集辅助方法（13.0 与 13.00 视为无实质数值变更）。
     *
     * <p>执行流程：步骤一 -> 按数值相等判重 -> 步骤二 -> 变化时按空/非空分别写入置空列或更新实体。</p>
     *
     * @param beforeValue 原数值
     * @param afterValue  新数值
     * @param setter      更新实体字段写入函数
     * @param wrapper     更新条件包装器
     * @param column      目标列引用
     * @param <T>         实体类型
     * @return 发生变更返回 {@code true}
     */
    private <T> boolean diffNullableDecimal(BigDecimal beforeValue,
                                            BigDecimal afterValue,
                                            Consumer<BigDecimal> setter,
                                            LambdaUpdateWrapper<T> wrapper,
                                            SFunction<T, BigDecimal> column) {
        if (isDecimalEqual(beforeValue, afterValue)) {
            return false;
        }
        if (afterValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(afterValue);
        }
        return true;
    }

    /**
     * 插入供应商扩展记录并将数据库唯一键异常转换为业务已存在异常。
     *
     * <p>执行流程：步骤一 -> 复核会话并执行插入 -> 步骤二 -> 捕获 DuplicateKeyException 记错并抛 ALREADY_EXIST。</p>
     *
     * @param extension 待插入扩展实体
     */
    private void insertExtensionWithConflictHandling(PartnerSupplierEntity extension) {
        RequestUtil.verifyCurrentSession();
        try {
            super.baseMapper.insert(extension);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("供应商档案 - 插入扩展表触发税号唯一键冲突, supplierId: {}", extension.getId(), duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "企业税号已存在");
        }
    }

    /**
     * 锁定单条供应商扩展记录并校验乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 调用 lockExtension 加行锁 ->
     * 步骤二 -> 不存在抛 DATA_NOT_EXIST，版本号不符抛 AUTHORIZATION_CONFLICT。</p>
     *
     * @param id              供应商主键 ID
     * @param expectedVersion 期望扩展版本号
     * @return 已锁定的供应商扩展实体
     */
    private PartnerSupplierEntity lockExtensionWithVersion(Long id, Integer expectedVersion) {
        PartnerSupplierEntity ext = super.baseMapper.lockExtension(id);
        if (ext == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "供应商扩展资料不存在或不可访问",
                    "lockExtension", String.valueOf(id));
        }
        if (expectedVersion != null && !Objects.equals(expectedVersion, ext.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商资料已变更，请刷新后重试",
                    "lockExtension", String.valueOf(id));
        }
        return ext;
    }

    /**
     * 校验供应商有效存在（供只读明细查询入口前置防越界）。
     *
     * <p>执行流程：步骤一 -> 校验 ID 合法且主档（身份=1）与扩展记录同时有效存在。</p>
     *
     * @param id     供应商主键 ID
     * @param action 调用场景名
     */
    private void ensureSupplierExists(Long id, String action) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商 ID 不能为空", action, String.valueOf(id));
        }
        boolean archiveExists = partnerArchiveService.exists(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER.getValue())
                        .eq(PartnerArchiveEntity::getId, id));
        if (!archiveExists || super.baseMapper.selectById(id) == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "供应商档案不存在或不可访问", action, String.valueOf(id));
        }
    }

    /**
     * 校验目标供应商的调用端权限和未审核状态（普通已审即锁基本资料与付款方式）。
     *
     * <p>执行流程：步骤一 -> 核查调用端与来源记录的写入边界 -> 步骤二 -> 核查 checkState == 0。</p>
     *
     * @param archive 主档实体
     * @param ext     扩展实体
     * @param action  场景名
     */
    private void ensureMutableUnchecked(PartnerArchiveEntity archive, PartnerSupplierEntity ext, String action) {
        // 先核对调用端对来源记录的写入边界，再检查当前审核状态。
        requireNativeWrite(archive, action);
        if (Objects.equals(ext.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商已审核，请先撤审后再修改",
                    action, String.valueOf(archive.getId()));
        }
    }

    /**
     * 校验目标供应商附件列表处于可维护状态（调用端可写且附件独立审核未审 {@code filesState == 0}）。
     *
     * <p>执行流程：步骤一 -> 校验开放应用归属 -> 步骤二 -> 校验 filesState == 0。</p>
     *
     * @param archive 主档实体
     * @param ext     扩展实体
     * @param action  场景名
     */
    private void ensureAttachmentMutable(PartnerArchiveEntity archive, PartnerSupplierEntity ext, String action) {
        // 先核对调用端对来源记录的写入边界，再检查当前审核状态。
        requireNativeWrite(archive, action);
        if (Objects.equals(ext.getFilesState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商附件已审核，请先撤销附件审核后再修改",
                    action, String.valueOf(archive.getId()));
        }
    }

    /**
     * 校验普通审核/撤审前置状态机（仅允许 00 ↔ 10）。
     *
     * <p>执行流程：步骤一 -> 审核要求未审且未财审 -> 步骤二 -> 撤审要求已审且未财审（已财审须先撤财审）。</p>
     *
     * @param ext     扩展实体
     * @param approve true 审核 / false 撤审
     */
    private void validateNormalApprovalPrecondition(PartnerSupplierEntity ext, boolean approve) {
        boolean checked = Objects.equals(ext.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED);
        boolean financeChecked = Objects.equals(ext.getFinanceState(), PartnerSupplierEnum.AUDIT_CHECKED);
        if (approve) {
            if (checked || financeChecked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商已审核，不能重复审核",
                        "changeApproval", String.valueOf(ext.getId()));
            }
        } else {
            if (!checked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商尚未审核，无法撤审",
                        "changeApproval", String.valueOf(ext.getId()));
            }
            if (financeChecked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商已完成财务审核，请先撤销财务审核后再撤审",
                        "changeApproval", String.valueOf(ext.getId()));
            }
        }
    }

    /**
     * 校验财务审核/撤财审前置状态机（仅允许 10 ↔ 11）。
     *
     * <p>执行流程：步骤一 -> 财审要求普通已审且未财审 -> 步骤二 -> 撤财审要求普通已审且已财审。</p>
     *
     * @param ext     扩展实体
     * @param approve true 财审 / false 撤财审
     */
    private void validateFinanceApprovalPrecondition(PartnerSupplierEntity ext, boolean approve) {
        boolean checked = Objects.equals(ext.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED);
        boolean financeChecked = Objects.equals(ext.getFinanceState(), PartnerSupplierEnum.AUDIT_CHECKED);
        if (approve) {
            if (!checked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "请先完成供应商普通审核后再执行财务审核",
                        "changeFinanceApproval", String.valueOf(ext.getId()));
            }
            if (financeChecked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商已完成财务审核，不能重复财务审核",
                        "changeFinanceApproval", String.valueOf(ext.getId()));
            }
        } else {
            if (!checked || !financeChecked) {
                throw businessError(UserErrorCode.PARAM_ERROR, "供应商尚未完成财务审核，无法撤销财务审核",
                        "changeFinanceApproval", String.valueOf(ext.getId()));
            }
        }
    }

    /**
     * 校验新建请求中的供货类型、开关标志、条码方向及纳税信用评估取值。
     *
     * <p>执行流程：步骤一 -> 校验必填供货类型 -> 步骤二 -> 校验各 0/1 标志、条码方向与信用等级白名单。</p>
     *
     * @param input 新增请求参数
     */
    private void validateSupplierEnumsOnCreate(PartnerSupplierAddDTO input) {
        if (!PartnerSupplierEnum.isValidSupplierType(input.getSupplierType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供货类型取值不合法", "create", String.valueOf(input.getSupplierType()));
        }
        validateBinaryFlag(input.getIsInvoice(), "是否开票", "create");
        validateBinaryFlag(input.getIsSpecified(), "指定供应商", "create");
        validateBinaryFlag(input.getIsProviderBarcode(), "条码绑定", "create");
        validateBinaryFlag(input.getCspVsPsConsistency(), "签约主体与场地一致", "create");
        if (input.getBindType() != null && !PartnerSupplierEnum.isValidBindType(input.getBindType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "条码绑定方向取值不合法", "create", String.valueOf(input.getBindType()));
        }
        String taxCredit = StringUtils.trimToNull(input.getTaxCreditEvaluation());
        if (taxCredit != null && !PartnerSupplierEnum.isValidTaxCreditEvaluation(taxCredit)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "纳税信用评估等级仅支持 A、B、C、D、E、M", "create", taxCredit);
        }
    }

    /**
     * 校验合并编辑后的供货类型、开关标志、条码方向及纳税信用评估取值。
     *
     * <p>执行流程：步骤一 -> 校验合并后的必填供货类型 -> 步骤二 -> 校验各 0/1 标志、条码方向与信用等级白名单。</p>
     *
     * @param merged 合并后的更新 DTO
     */
    private void validateSupplierEnumsOnMerged(PartnerSupplierUpdateDTO merged) {
        if (!PartnerSupplierEnum.isValidSupplierType(merged.getSupplierType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供货类型取值不合法", "update", String.valueOf(merged.getSupplierType()));
        }
        validateBinaryFlag(merged.getIsInvoice(), "是否开票", "update");
        validateBinaryFlag(merged.getIsSpecified(), "指定供应商", "update");
        validateBinaryFlag(merged.getIsProviderBarcode(), "条码绑定", "update");
        validateBinaryFlag(merged.getCspVsPsConsistency(), "签约主体与场地一致", "update");
        if (merged.getBindType() != null && !PartnerSupplierEnum.isValidBindType(merged.getBindType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "条码绑定方向取值不合法", "update", String.valueOf(merged.getBindType()));
        }
        String taxCredit = StringUtils.trimToNull(merged.getTaxCreditEvaluation());
        if (taxCredit != null && !PartnerSupplierEnum.isValidTaxCreditEvaluation(taxCredit)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "纳税信用评估等级仅支持 A、B、C、D、E、M", "update", taxCredit);
        }
    }

    /** 校验可空 0/1 布尔标志位。 */
    private void validateBinaryFlag(Integer value, String label, String action) {
        if (value != null && value != PartnerArchiveEnum.FLAG_NO && value != PartnerArchiveEnum.FLAG_YES) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "取值仅支持 0 或 1", action, String.valueOf(value));
        }
    }

    /** 校验新建时多语言未开启不得填写四语译名。 */
    private void validateIntlAllowedOnWrite(boolean useIntl, String nameTw, String nameEn, String nameVi, String nameJa) {
        if (!useIntl && (StringUtils.isNotBlank(nameTw) || StringUtils.isNotBlank(nameEn)
                || StringUtils.isNotBlank(nameVi) || StringUtils.isNotBlank(nameJa))) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能，不允许填写译名",
                    "create", PartnerArchiveService.CONFIG_KEY_USE_INTL);
        }
    }

    /** 校验编辑时多语言未开启不得改写四语译名。 */
    private void validateIntlChangesOnUpdate(boolean useIntl, PartnerSupplierEntity before, PartnerSupplierUpdateDTO merged) {
        if (useIntl) {
            return;
        }
        boolean intlChanged = !Objects.equals(StringUtils.trimToNull(before.getNameTw()), StringUtils.trimToNull(merged.getNameTw()))
                || !Objects.equals(StringUtils.trimToNull(before.getNameEn()), StringUtils.trimToNull(merged.getNameEn()))
                || !Objects.equals(StringUtils.trimToNull(before.getNameVi()), StringUtils.trimToNull(merged.getNameVi()))
                || !Objects.equals(StringUtils.trimToNull(before.getNameJa()), StringUtils.trimToNull(merged.getNameJa()));
        if (intlChanged) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能，不允许修改译名",
                    "update", PartnerArchiveService.CONFIG_KEY_USE_INTL);
        }
    }

    /** 判断编辑合并后是否实际改变了名称、简称或四语译名。 */
    private boolean isRenameTriggered(PartnerArchiveEntity beforeArchive,
                                      PartnerSupplierEntity beforeExt,
                                      PartnerSupplierUpdateDTO merged) {
        return !Objects.equals(StringUtils.trimToNull(beforeArchive.getName()), StringUtils.trimToNull(merged.getName()))
                || !Objects.equals(StringUtils.trimToNull(beforeArchive.getShortName()), StringUtils.trimToNull(merged.getShortName()))
                || !Objects.equals(StringUtils.trimToNull(beforeExt.getNameTw()), StringUtils.trimToNull(merged.getNameTw()))
                || !Objects.equals(StringUtils.trimToNull(beforeExt.getNameEn()), StringUtils.trimToNull(merged.getNameEn()))
                || !Objects.equals(StringUtils.trimToNull(beforeExt.getNameVi()), StringUtils.trimToNull(merged.getNameVi()))
                || !Objects.equals(StringUtils.trimToNull(beforeExt.getNameJa()), StringUtils.trimToNull(merged.getNameJa()));
    }

    /**
     * 校验去首尾空白后的企业税号全局唯一性及其与银行账号一、二组合唯一性（排除自身）。
     *
     * <p>执行流程：步骤一 -> 税号为空直接跳过 ->
     * 步骤二 -> 先分别核对税号+账号一、税号+账号二组合冲突 ->
     * 步骤三 -> 再核对有效供应商中企业税号全局唯一。</p>
     *
     * @param normalizedTax 去首尾空白后的企业税号
     * @param bankAccount1  去首尾空白后的银行账号一
     * @param bankAccount2  去首尾空白后的银行账号二
     * @param excludeId     编辑排除自身 ID
     */
    private void validateEnterpriseTaxUniqueness(String normalizedTax,
                                                 String bankAccount1,
                                                 String bankAccount2,
                                                 Long excludeId) {
        if (normalizedTax == null) {
            return;
        }
        String account1 = StringUtils.trimToNull(bankAccount1);
        if (account1 != null && super.baseMapper.existsTaxNumberWithBankAccount(
                normalizedTax, account1, BANK_ACCOUNT_SLOT_FIRST, excludeId)) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "企业税号与银行账号一组合已被其他供应商占用",
                    "validateTax", String.valueOf(excludeId));
        }
        String account2 = StringUtils.trimToNull(bankAccount2);
        if (account2 != null && super.baseMapper.existsTaxNumberWithBankAccount(
                normalizedTax, account2, BANK_ACCOUNT_SLOT_SECOND, excludeId)) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "企业税号与银行账号二组合已被其他供应商占用",
                    "validateTax", String.valueOf(excludeId));
        }
        if (super.baseMapper.existsActiveTaxNumber(normalizedTax, excludeId)) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "企业税号已存在",
                    "validateTax", String.valueOf(excludeId));
        }
    }

    /**
     * 校验指定字典项 ID 属于指定有效字典目录且当前处于启用状态。
     *
     * <p>执行流程：步骤一 -> ID 为空直接跳过 ->
     * 步骤二 -> 查询目标字典目录与该目录下全部有效启用项，未命中抛 PARAM_ERROR。</p>
     *
     * @param dictCode   字典目录编码
     * @param dictDataId 字典项 ID
     * @param label      中文业务名
     */
    private void validateDictDataId(String dictCode, Long dictDataId, String label) {
        if (dictDataId == null) {
            return;
        }
        Map<String, Long> enabledItems = loadEnabledDictLabelToIdMap(dictCode);
        if (!enabledItems.containsValue(dictDataId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "字典项不存在或已停用",
                    "validateDict", String.valueOf(dictDataId));
        }
    }

    /**
     * 去重保序并校验 PC 端角色 ID 全部为有效未删除角色。
     *
     * <p>执行流程：步骤一 -> 空集合原样返回 ->
     * 步骤二 -> 去重保序并批量查库核验每个角色有效存在。</p>
     *
     * @param roleIds 提交的角色 ID 列表
     * @return 去重保序后的有效角色 ID 列表
     */
    private List<Long> deduplicateAndValidateRoles(List<Long> roleIds) {
        if (roleIds == null) {
            return null;
        }
        if (roleIds.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>(roleIds);
        List<RoleEntity> roles = roleDao.selectBatchIds(uniqueIds);
        Set<Long> validIds = new HashSet<>();
        if (roles != null) {
            for (RoleEntity role : roles) {
                if (role != null && !DeletedEnum.DELETED.equalsValue(role.getDeleted())) {
                    validIds.add(role.getId());
                }
            }
        }
        if (validIds.size() != uniqueIds.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选电脑端角色不存在或已删除",
                    "validateRoles", String.valueOf(uniqueIds.size()));
        }
        return new ArrayList<>(uniqueIds);
    }

    /** 新建时非空文件 ID 校验目录与上传归属。 */
    private void verifyArchiveFileBinding(Long fileId, Long archiveId, String fieldCode) {
        if (fileId != null) {
            partnerArchiveService.verifyBinding(fileId, archiveId, fieldCode);
        }
    }

    /** 编辑时仅当文件 ID 发生变化且非空时校验绑定授权。 */
    private void verifyChangedFileBinding(Long beforeFileId, Long afterFileId, Long archiveId, String fieldCode) {
        if (afterFileId != null && !Objects.equals(beforeFileId, afterFileId)) {
            partnerArchiveService.verifyBinding(afterFileId, archiveId, fieldCode);
        }
    }

    /** 获取新建供应商留空序号时的下一递增排序号。 */
    private int nextSortOrder() {
        Integer max = super.baseMapper.selectMaxSortOrder();
        return max == null ? 1 : max + 1;
    }

    /** 校验启停动作仅携带 targets 与 status（0 或 1）。 */
    private void validateStatusActionPayload(PartnerSupplierActionDTO input) {
        if (input == null || input.getTargets() == null || input.getTargets().isEmpty() || input.getStatus() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "启停目标列表与目标状态不能为空", "changeStatus", "null");
        }
        if (!Objects.equals(input.getStatus(), PartnerArchiveEnum.STATUS_DISABLED)
                && !Objects.equals(input.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标启停状态仅支持 0（停用）或 1（启用）",
                    "changeStatus", String.valueOf(input.getStatus()));
        }
        if (!input.unknownFields().isEmpty()
                || input.isExtendStr1Submitted()
                || input.getApproved() != null
                || input.getId() != null
                || input.getAdjacentId() != null
                || input.getDirection() != null
                || input.getQuery() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "启停请求包含非法或跨动作参数", "changeStatus", "payload");
        }
    }

    /** 校验修改备用字段 1 仅携带 targets 与显式提交的 extendStr1。 */
    private void validateExtensionActionPayload(PartnerSupplierActionDTO input) {
        if (input == null || input.getTargets() == null || input.getTargets().isEmpty() || !input.isExtendStr1Submitted()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "修改备用字段1必须提供目标列表与字段值", "changeExtension", "null");
        }
        if (!input.unknownFields().isEmpty()
                || input.getStatus() != null
                || input.getApproved() != null
                || input.getId() != null
                || input.getAdjacentId() != null
                || input.getDirection() != null
                || input.getQuery() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "修改备用字段1请求包含非法或跨动作参数", "changeExtension", "payload");
        }
    }

    /** 校验本页调序仅携带双行定位、方向与查询分页参数。 */
    private void validateOrderActionPayload(PartnerSupplierActionDTO input) {
        if (input == null || input.getId() == null || input.getVersion() == null || input.getExtensionVersion() == null
                || input.getAdjacentId() == null || input.getAdjacentVersion() == null
                || input.getAdjacentExtensionVersion() == null || input.getQuery() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "调序参数不完整，必须提供相邻两行定位与当前查询条件",
                    "changeOrder", "null");
        }
        if (!PartnerSupplierEnum.DIRECTION_UP.equals(input.getDirection())
                && !PartnerSupplierEnum.DIRECTION_DOWN.equals(input.getDirection())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "调序方向仅支持 up 或 down",
                    "changeOrder", String.valueOf(input.getDirection()));
        }
        if (Objects.equals(input.getId(), input.getAdjacentId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前记录与相邻记录不能相同",
                    "changeOrder", String.valueOf(input.getId()));
        }
        if (!input.unknownFields().isEmpty()
                || input.getTargets() != null
                || input.getStatus() != null
                || input.isExtendStr1Submitted()
                || input.getApproved() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "调序请求包含非法或跨动作参数", "changeOrder", "payload");
        }
    }

    /** 校验三类审核动作仅携带 targets 与 approved，严禁客户端伪造审核人或审核时间。 */
    private void validateApprovalActionPayload(PartnerSupplierActionDTO input, String action) {
        if (input == null || input.getTargets() == null || input.getTargets().isEmpty() || input.getApproved() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "审核目标列表与审核方向不能为空", action, "null");
        }
        if (!input.unknownFields().isEmpty()
                || input.getStatus() != null
                || input.isExtendStr1Submitted()
                || input.getId() != null
                || input.getAdjacentId() != null
                || input.getDirection() != null
                || input.getQuery() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "审核请求包含非法或不允许由客户端传入的参数", action, "payload");
        }
    }

    /** 去重并按主键升序排列批量目标定位列表，防止死锁与重复提交。 */
    private List<PartnerSupplierActionDTO.Target> sortAndValidateTargets(
            List<PartnerSupplierActionDTO.Target> targets, String action) {
        Set<Long> seenIds = new HashSet<>(targets.size());
        for (PartnerSupplierActionDTO.Target target : targets) {
            if (!seenIds.add(target.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "批量目标中包含重复供应商记录",
                        action, String.valueOf(target.getId()));
            }
        }
        List<PartnerSupplierActionDTO.Target> sorted = new ArrayList<>(targets);
        sorted.sort(Comparator.comparing(PartnerSupplierActionDTO.Target::getId));
        return sorted;
    }

    /** 在重查当前页结果中核验目标行与相邻行真实相邻且未越首末边界。 */
    private void verifyPageAdjacency(List<PartnerSupplierVO> pageRows, Long currentId, Long adjacentId, boolean moveUp) {
        int currentIndex = -1;
        int adjacentIndex = -1;
        for (int i = 0; i < pageRows.size(); i++) {
            Long rowId = pageRows.get(i).getId();
            if (Objects.equals(rowId, currentId)) {
                currentIndex = i;
            } else if (Objects.equals(rowId, adjacentId)) {
                adjacentIndex = i;
            }
        }
        if (currentIndex < 0) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "当前页数据已变化，请刷新后重试",
                    "changeOrder", String.valueOf(currentId));
        }
        if (moveUp && currentIndex == 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前记录已在当前页首行，无法继续上移",
                    "changeOrder", String.valueOf(currentId));
        }
        if (!moveUp && currentIndex == pageRows.size() - 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前记录已在当前页末行，无法继续下移",
                    "changeOrder", String.valueOf(currentId));
        }
        int expectedAdjacentIndex = moveUp ? currentIndex - 1 : currentIndex + 1;
        if (adjacentIndex != expectedAdjacentIndex) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "相邻顺序已变化，请刷新后重试",
                    "changeOrder", String.valueOf(adjacentId));
        }
    }

    /** 按指定 ID 锁定调序涉及的主档与扩展表，并核验双版本与开放应用归属。 */
    private void lockOrderTarget(Long targetId,
                                 PartnerSupplierActionDTO input,
                                 Map<Long, PartnerArchiveEntity> archiveMap,
                                 Map<Long, PartnerSupplierEntity> extMap) {
        boolean isCurrent = Objects.equals(targetId, input.getId());
        Integer expectedArchiveVer = isCurrent ? input.getVersion() : input.getAdjacentVersion();
        Integer expectedExtVer = isCurrent ? input.getExtensionVersion() : input.getAdjacentExtensionVersion();
        PartnerArchiveEntity archive = partnerArchiveService.lock(
                PartnerArchiveEnum.SUPPLIER, targetId, expectedArchiveVer);
        PartnerSupplierEntity ext = lockExtensionWithVersion(targetId, expectedExtVer);
        // 限制开放应用借普通操作改写其他来源，本地按本动作权限办理。
        requireNativeWrite(archive, "changeOrder");
        archiveMap.put(targetId, archive);
        extMap.put(targetId, ext);
    }

    /** 计算交换后的两行排序号（返回数组索引 0 为当前行新序号，索引 1 为相邻行新序号）。 */
    private int[] computeSwappedSortOrders(Integer currentSort, Integer adjacentSort, boolean moveUp) {
        if (currentSort != null && adjacentSort != null && !currentSort.equals(adjacentSort)) {
            return new int[]{adjacentSort, currentSort};
        }
        int base = currentSort != null ? currentSort : (adjacentSort != null ? adjacentSort : 0);
        int normalizedBase = Math.max(0, base);
        return moveUp ? new int[]{normalizedBase, normalizedBase + 1} : new int[]{normalizedBase + 1, normalizedBase};
    }

    /** 条件更新单条扩展记录排序号。 */
    private void updateSingleSortOrder(PartnerSupplierEntity ext, int nextSortOrder, Long operatorId, LocalDateTime now) {
        PartnerSupplierEntity patch = new PartnerSupplierEntity();
        patch.setId(ext.getId());
        patch.setSortOrder(nextSortOrder);
        patch.setUpdateBy(operatorId);
        patch.setUpdateTime(now);
        int affected = super.baseMapper.updateSortOrder(patch, ext.getVersion());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "供应商排序已变更，请刷新后重试",
                    "changeOrder", String.valueOf(ext.getId()));
        }
    }

    /** 投递单条供应商调序审计事件。 */
    private void publishSortOrderAudit(Long id, Integer beforeSort, Integer afterSort, String operation) {
        List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                .field("sortOrder")
                .label("排序号")
                .before(beforeSort == null ? "" : String.valueOf(beforeSort))
                .after(String.valueOf(afterSort))
                .build());
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, id, DataChangeLogActionEnum.UPDATE, operation, changes);
    }

    /** 计算付款方式明细下一默认序号。 */
    private int resolveNextPayTypeSortOrder(List<PartnerSupplierPayTypeEntity> existingRows) {
        int max = 0;
        for (PartnerSupplierPayTypeEntity item : existingRows) {
            if (item.getSortOrder() != null && item.getSortOrder() > max) {
                max = item.getSortOrder();
            }
        }
        return max + 1;
    }

    /** 拦截付款方式明细行未识别属性。 */
    private void rejectPayTypeUnknownFields(PartnerSupplierPayTypeAddDTO.Row row, Long archiveId, String action) {
        if (!row.unknownFields().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式明细包含未识别字段", action, String.valueOf(archiveId));
        }
    }

    /** 校验付款方式新增行的必填字段修改权及全部已提交属性修改权。 */
    private void requirePayTypeCreatePermissions(PartnerSupplierPayTypeAddDTO.Row row) {
        fieldAccess.requireEdit(RESOURCE_PAY_TYPE, PartnerSupplierPayTypeAddDTO.Row.PROP_NAME);
        for (String field : row.submittedFields()) {
            fieldAccess.requireEdit(RESOURCE_PAY_TYPE, field);
        }
    }

    /** 构造新增付款方式明细实体，校验名称取自启用付款方式字典且默认标志合法。 */
    private PartnerSupplierPayTypeEntity buildNewPayTypeEntity(Long supplierId,
                                                               PartnerSupplierPayTypeAddDTO.Row row,
                                                               Map<String, Long> enabledPayTypes,
                                                               int fallbackOrder) {
        String name = StringUtils.trimToNull(row.getName());
        if (name == null || name.length() > 100) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式名称不能为空且长度不能超过 100 个字符",
                    "payType", String.valueOf(supplierId));
        }
        if (!enabledPayTypes.containsKey(name)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式必须从启用中的付款方式字典选择",
                    "payType", String.valueOf(supplierId));
        }
        int isDefault = row.getIsDefault() == null ? PartnerArchiveEnum.FLAG_NO : row.getIsDefault();
        validateBinaryFlag(isDefault, "是否默认付款方式", "payType");
        Integer sortOrder = row.getSortOrder() == null ? fallbackOrder : row.getSortOrder();
        if (sortOrder < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式序号不能小于 0", "payType", String.valueOf(supplierId));
        }
        String remark = StringUtils.trimToNull(row.getRemark());
        if (remark != null && remark.length() > 500) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款备注长度不能超过 500 个字符", "payType", String.valueOf(supplierId));
        }

        PartnerSupplierPayTypeEntity entity = new PartnerSupplierPayTypeEntity();
        entity.setSupplierId(supplierId);
        entity.setSortOrder(sortOrder);
        entity.setName(name);
        entity.setIsDefault(isDefault);
        entity.setRemark(remark);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /** 按字段修改权合并已有付款方式明细行变更。 */
    private PartnerSupplierPayTypeEntity mergeExistingPayType(PartnerSupplierPayTypeEntity before,
                                                              PartnerSupplierPayTypeUpdateDTO.Row row,
                                                              Map<String, Long> enabledPayTypes) {
        PartnerSupplierPayTypeEntity merged = new PartnerSupplierPayTypeEntity();
        merged.setId(before.getId());
        merged.setSupplierId(before.getSupplierId());
        merged.setSortOrder(before.getSortOrder());
        merged.setName(before.getName());
        merged.setIsDefault(before.getIsDefault());
        merged.setRemark(before.getRemark());
        merged.setVersion(before.getVersion());

        if (row.hasSubmitted(PartnerSupplierPayTypeAddDTO.Row.PROP_SORT_ORDER)
                && fieldAccess.canEdit(RESOURCE_PAY_TYPE, PartnerSupplierPayTypeAddDTO.Row.PROP_SORT_ORDER)) {
            Integer nextOrder = row.getSortOrder() == null ? 0 : row.getSortOrder();
            if (nextOrder < 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "付款方式序号不能小于 0",
                        "updatePayTypes", String.valueOf(before.getId()));
            }
            merged.setSortOrder(nextOrder);
        }
        if (row.hasSubmitted(PartnerSupplierPayTypeAddDTO.Row.PROP_NAME)
                && fieldAccess.canEdit(RESOURCE_PAY_TYPE, PartnerSupplierPayTypeAddDTO.Row.PROP_NAME)) {
            String nextName = StringUtils.trimToNull(row.getName());
            if (nextName == null || nextName.length() > 100) {
                throw businessError(UserErrorCode.PARAM_ERROR, "付款方式名称不能为空且长度不能超过 100 个字符",
                        "updatePayTypes", String.valueOf(before.getId()));
            }
            if (!nextName.equals(before.getName()) && !enabledPayTypes.containsKey(nextName)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "付款方式必须从启用中的付款方式字典选择",
                        "updatePayTypes", String.valueOf(before.getId()));
            }
            merged.setName(nextName);
        }
        if (row.hasSubmitted(PartnerSupplierPayTypeAddDTO.Row.PROP_IS_DEFAULT)
                && fieldAccess.canEdit(RESOURCE_PAY_TYPE, PartnerSupplierPayTypeAddDTO.Row.PROP_IS_DEFAULT)) {
            int nextDefault = row.getIsDefault() == null ? PartnerArchiveEnum.FLAG_NO : row.getIsDefault();
            validateBinaryFlag(nextDefault, "是否默认付款方式", "updatePayTypes");
            merged.setIsDefault(nextDefault);
        }
        if (row.hasSubmitted(PartnerSupplierPayTypeAddDTO.Row.PROP_REMARK)
                && fieldAccess.canEdit(RESOURCE_PAY_TYPE, PartnerSupplierPayTypeAddDTO.Row.PROP_REMARK)) {
            String nextRemark = StringUtils.trimToNull(row.getRemark());
            if (nextRemark != null && nextRemark.length() > 500) {
                throw businessError(UserErrorCode.PARAM_ERROR, "付款备注长度不能超过 500 个字符",
                        "updatePayTypes", String.valueOf(before.getId()));
            }
            merged.setRemark(nextRemark);
        }
        return merged;
    }

    /** 差异持久化单条付款方式明细行并校验乐观锁版本号。 */
    private void persistPayTypeDiff(PartnerSupplierPayTypeEntity before, PartnerSupplierPayTypeEntity after, boolean dynamicEdit) {
        PartnerSupplierPayTypeEntity updateEntity = new PartnerSupplierPayTypeEntity();
        LambdaUpdateWrapper<PartnerSupplierPayTypeEntity> wrapper = Wrappers.lambdaUpdate(PartnerSupplierPayTypeEntity.class)
                .eq(PartnerSupplierPayTypeEntity::getId, before.getId())
                .eq(PartnerSupplierPayTypeEntity::getSupplierId, before.getSupplierId());
        boolean changed = false;
        if (!Objects.equals(before.getSortOrder(), after.getSortOrder())) {
            updateEntity.setSortOrder(after.getSortOrder());
            changed = true;
        }
        if (!Objects.equals(before.getName(), after.getName())) {
            updateEntity.setName(after.getName());
            changed = true;
        }
        if (!Objects.equals(before.getIsDefault(), after.getIsDefault())) {
            updateEntity.setIsDefault(after.getIsDefault());
            changed = true;
        }
        changed |= diffNullableField(before.getRemark(), after.getRemark(),
                updateEntity::setRemark, wrapper, PartnerSupplierPayTypeEntity::getRemark);
        if (!changed && !dynamicEdit) {
            return;
        }
        updateEntity.setVersion(before.getVersion());
        updateEntity.setUpdateBy(RequestUtil.getRequestUserId());
        updateEntity.setUpdateTime(DateUtil.now());
        int affected = partnerSupplierPayTypeDao.update(updateEntity, wrapper);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "付款方式明细已变更，请刷新后重试",
                    "persistPayTypeDiff", String.valueOf(before.getId()));
        }
    }

    /** 校验最终付款方式集合中默认项至多 1 个；存在 2 个及以上立即拒绝。 */
    private PartnerSupplierPayTypeEntity resolveSingleDefaultPayType(List<PartnerSupplierPayTypeEntity> finalRows,
                                                                     Long supplierId) {
        PartnerSupplierPayTypeEntity matched = null;
        for (PartnerSupplierPayTypeEntity item : finalRows) {
            if (Objects.equals(item.getIsDefault(), PartnerArchiveEnum.FLAG_YES)) {
                if (matched != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "同一供应商最多只能设置一个默认付款方式",
                            "payTypeDefault", String.valueOf(supplierId));
                }
                matched = item;
            }
        }
        return matched;
    }

    /**
     * 存在非空默认付款方式时按名称匹配启用字典回写主档；无默认时保留主档原值。
     *
     * <p>执行流程：步骤一 -> 无默认或默认名称为空直接返回 ->
     * 步骤二 -> 按名称查启用字典，命中则填 payTypeId 并清 payTypeName，未命中则清 payTypeId 并留 payTypeName ->
     * 步骤三 -> 若相对主档原值有实际变化，校验主档 payTypeId 字段修改权后更新主档。</p>
     *
     * @param archive         已锁定最新主档实体
     * @param defaultRow      最终唯一默认付款方式行，可为 {@code null}
     * @param enabledPayTypes 启用付款方式字典映射
     */
    private void syncDefaultPayTypeToArchive(PartnerArchiveEntity archive,
                                             PartnerSupplierPayTypeEntity defaultRow,
                                             Map<String, Long> enabledPayTypes) {
        if (defaultRow == null || StringUtils.isBlank(defaultRow.getName())) {
            return;
        }
        String defaultName = defaultRow.getName().trim();
        Long matchedDictId = enabledPayTypes.get(defaultName);
        Long nextPayTypeId = matchedDictId;
        String nextPayTypeName = matchedDictId != null ? null : defaultName;
        if (Objects.equals(archive.getPayTypeId(), nextPayTypeId)
                && Objects.equals(archive.getPayTypeName(), nextPayTypeName)) {
            return;
        }
        // 主档默认付款方式实际变化时必须校验供应商主档 payTypeId 字段修改权
        fieldAccess.requireEdit(RESOURCE_SUPPLIER, "payTypeId");
        PartnerArchiveEntity deltaArchive = copyArchiveEntity(archive);
        deltaArchive.setPayTypeId(nextPayTypeId);
        deltaArchive.setPayTypeName(nextPayTypeName);
        partnerArchiveService.update(archive, deltaArchive, null);
    }

    /** 查询指定供应商有效附件列表的下一默认序号。 */
    private int resolveNextAttachmentSortOrder(Long supplierId) {
        List<PartnerAttachmentEntity> rows = partnerSupplierAttachmentDao.selectList(
                Wrappers.<PartnerAttachmentEntity>lambdaQuery()
                        .select(PartnerAttachmentEntity::getSortOrder)
                        .eq(PartnerAttachmentEntity::getSupplierId, supplierId)
                        .eq(PartnerAttachmentEntity::getFileType, PartnerSupplierEnum.ATTACHMENT_FILE_TYPE_FILE)
                        .isNull(PartnerAttachmentEntity::getAgreementId)
                        .isNull(PartnerAttachmentEntity::getChangeId));
        int max = 0;
        if (rows != null) {
            for (PartnerAttachmentEntity row : rows) {
                if (row.getSortOrder() != null && row.getSortOrder() > max) {
                    max = row.getSortOrder();
                }
            }
        }
        return max + 1;
    }

    /** 拦截附件明细行未识别属性（含协议/变更归属及类别伪造键）。 */
    private void rejectAttachmentUnknownFields(PartnerSupplierAttachmentAddDTO.Row row, Long archiveId, String action) {
        if (!row.unknownFields().isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "供应商附件明细包含未识别或不允许提交的字段",
                    action, String.valueOf(archiveId));
        }
    }

    /** 校验附件新增行的必填登记名及全部已提交属性修改权。 */
    private void requireAttachmentCreatePermissions(PartnerSupplierAttachmentAddDTO.Row row) {
        fieldAccess.requireEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_NAME);
        for (String field : row.submittedFields()) {
            fieldAccess.requireEdit(RESOURCE_ATTACHMENT, field);
        }
    }

    /** 构造新增供应商附件列表实体（固定绑定 supplierId 与 fileType=2 并验文件绑定）。 */
    private PartnerAttachmentEntity buildNewAttachmentEntity(Long supplierId,
                                                             PartnerSupplierAttachmentAddDTO.Row row,
                                                             int fallbackOrder,
                                                             Long operatorId,
                                                             LocalDateTime now) {
        String name = StringUtils.trimToNull(row.getName());
        if (name == null || name.length() > 160) {
            throw businessError(UserErrorCode.PARAM_ERROR, "附件登记名称不能为空且长度不能超过 160 个字符",
                    "attachment", String.valueOf(supplierId));
        }
        Integer sortOrder = row.getSortOrder() == null ? fallbackOrder : row.getSortOrder();
        if (sortOrder < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "附件序号不能小于 0", "attachment", String.valueOf(supplierId));
        }
        int isErect = row.getIsErect() == null ? PartnerArchiveEnum.FLAG_NO : row.getIsErect();
        validateBinaryFlag(isErect, "图片竖向标志", "attachment");
        String remark = StringUtils.trimToNull(row.getRemark());
        if (remark != null && remark.length() > 500) {
            throw businessError(UserErrorCode.PARAM_ERROR, "附件备注长度不能超过 500 个字符",
                    "attachment", String.valueOf(supplierId));
        }
        if (row.getFileId() != null) {
            if (row.getFileId() <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "附件文件 ID 不合法",
                        "attachment", String.valueOf(row.getFileId()));
            }
            partnerArchiveService.verifyBinding(
                    row.getFileId(), supplierId, PartnerArchiveService.FIELD_SUPPLIER_ATTACHMENT_FILE_ID);
        }

        PartnerAttachmentEntity entity = new PartnerAttachmentEntity();
        entity.setSupplierId(supplierId);
        entity.setAgreementId(null);
        entity.setChangeId(null);
        entity.setFileType(PartnerSupplierEnum.ATTACHMENT_FILE_TYPE_FILE);
        entity.setSortOrder(sortOrder);
        entity.setName(name);
        entity.setFileId(row.getFileId());
        entity.setIsErect(isErect);
        entity.setRemark(remark);
        entity.setUploadBy(operatorId);
        entity.setUploadTime(now);
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /** 按主键升序锁定并核验目标附件全部属于当前供应商且为附件列表类别（file_type=2）。 */
    private Map<Long, PartnerAttachmentEntity> lockAndVerifyAttachments(Long supplierId,
                                                                        List<Long> ids,
                                                                        String action) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Long> sortedIds = new ArrayList<>(ids);
        Collections.sort(sortedIds);
        List<PartnerAttachmentEntity> locked = super.baseMapper.lockSupplierAttachments(supplierId, sortedIds);
        if (locked == null || locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "附件记录不存在或不属于当前供应商附件列表",
                    action, String.valueOf(supplierId));
        }
        Map<Long, PartnerAttachmentEntity> map = new LinkedHashMap<>(locked.size());
        for (PartnerAttachmentEntity item : locked) {
            map.put(item.getId(), item);
        }
        return map;
    }

    /** 按字段修改权合并已有供应商附件行变更并在更换文件时校验绑定授权。 */
    private PartnerAttachmentEntity mergeExistingAttachment(Long supplierId,
                                                            PartnerAttachmentEntity before,
                                                            PartnerSupplierAttachmentUpdateDTO.Row row,
                                                            Long operatorId,
                                                            LocalDateTime now) {
        PartnerAttachmentEntity merged = new PartnerAttachmentEntity();
        merged.setId(before.getId());
        merged.setSupplierId(before.getSupplierId());
        merged.setFileType(before.getFileType());
        merged.setSortOrder(before.getSortOrder());
        merged.setName(before.getName());
        merged.setFileId(before.getFileId());
        merged.setIsErect(before.getIsErect());
        merged.setRemark(before.getRemark());
        merged.setUploadBy(before.getUploadBy());
        merged.setUploadTime(before.getUploadTime());
        merged.setVersion(before.getVersion());

        if (row.hasSubmitted(PartnerSupplierAttachmentAddDTO.Row.PROP_SORT_ORDER)
                && fieldAccess.canEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_SORT_ORDER)) {
            Integer nextOrder = row.getSortOrder() == null ? 0 : row.getSortOrder();
            if (nextOrder < 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, "附件序号不能小于 0",
                        "updateAttachments", String.valueOf(before.getId()));
            }
            merged.setSortOrder(nextOrder);
        }
        if (row.hasSubmitted(PartnerSupplierAttachmentAddDTO.Row.PROP_NAME)
                && fieldAccess.canEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_NAME)) {
            String nextName = StringUtils.trimToNull(row.getName());
            if (nextName == null || nextName.length() > 160) {
                throw businessError(UserErrorCode.PARAM_ERROR, "附件登记名称不能为空且长度不能超过 160 个字符",
                        "updateAttachments", String.valueOf(before.getId()));
            }
            merged.setName(nextName);
        }
        if (row.hasSubmitted(PartnerSupplierAttachmentAddDTO.Row.PROP_FILE_ID)
                && fieldAccess.canEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_FILE_ID)) {
            Long nextFileId = row.getFileId();
            if (nextFileId != null) {
                if (nextFileId <= 0) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "附件文件 ID 不合法",
                            "updateAttachments", String.valueOf(before.getId()));
                }
                if (!Objects.equals(before.getFileId(), nextFileId)) {
                    partnerArchiveService.verifyBinding(
                            nextFileId, supplierId, PartnerArchiveService.FIELD_SUPPLIER_ATTACHMENT_FILE_ID);
                }
            }
            if (!Objects.equals(before.getFileId(), nextFileId)) {
                merged.setFileId(nextFileId);
                merged.setUploadBy(operatorId);
                merged.setUploadTime(now);
            }
        }
        if (row.hasSubmitted(PartnerSupplierAttachmentAddDTO.Row.PROP_IS_ERECT)
                && fieldAccess.canEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_IS_ERECT)) {
            int nextErect = row.getIsErect() == null ? PartnerArchiveEnum.FLAG_NO : row.getIsErect();
            validateBinaryFlag(nextErect, "图片竖向标志", "updateAttachments");
            merged.setIsErect(nextErect);
        }
        if (row.hasSubmitted(PartnerSupplierAttachmentAddDTO.Row.PROP_REMARK)
                && fieldAccess.canEdit(RESOURCE_ATTACHMENT, PartnerSupplierAttachmentAddDTO.Row.PROP_REMARK)) {
            String nextRemark = StringUtils.trimToNull(row.getRemark());
            if (nextRemark != null && nextRemark.length() > 500) {
                throw businessError(UserErrorCode.PARAM_ERROR, "附件备注长度不能超过 500 个字符",
                        "updateAttachments", String.valueOf(before.getId()));
            }
            merged.setRemark(nextRemark);
        }
        return merged;
    }

    /** 差异持久化单条供应商附件列表行并校验乐观锁版本号。 */
    private void persistAttachmentDiff(PartnerAttachmentEntity before, PartnerAttachmentEntity after, boolean dynamicEdit) {
        PartnerAttachmentEntity updateEntity = new PartnerAttachmentEntity();
        LambdaUpdateWrapper<PartnerAttachmentEntity> wrapper = Wrappers.lambdaUpdate(PartnerAttachmentEntity.class)
                .eq(PartnerAttachmentEntity::getId, before.getId())
                .eq(PartnerAttachmentEntity::getSupplierId, before.getSupplierId())
                .eq(PartnerAttachmentEntity::getFileType, PartnerSupplierEnum.ATTACHMENT_FILE_TYPE_FILE);
        boolean changed = false;
        if (!Objects.equals(before.getSortOrder(), after.getSortOrder())) {
            updateEntity.setSortOrder(after.getSortOrder());
            changed = true;
        }
        if (!Objects.equals(before.getName(), after.getName())) {
            updateEntity.setName(after.getName());
            changed = true;
        }
        changed |= diffNullableField(before.getFileId(), after.getFileId(),
                updateEntity::setFileId, wrapper, PartnerAttachmentEntity::getFileId);
        if (!Objects.equals(before.getIsErect(), after.getIsErect())) {
            updateEntity.setIsErect(after.getIsErect());
            changed = true;
        }
        changed |= diffNullableField(before.getRemark(), after.getRemark(),
                updateEntity::setRemark, wrapper, PartnerAttachmentEntity::getRemark);
        if (!Objects.equals(before.getUploadBy(), after.getUploadBy())) {
            updateEntity.setUploadBy(after.getUploadBy());
            changed = true;
        }
        if (!Objects.equals(before.getUploadTime(), after.getUploadTime())) {
            updateEntity.setUploadTime(after.getUploadTime());
            changed = true;
        }
        if (!changed && !dynamicEdit) {
            return;
        }
        updateEntity.setVersion(before.getVersion());
        updateEntity.setUpdateBy(RequestUtil.getRequestUserId());
        updateEntity.setUpdateTime(DateUtil.now());
        int affected = partnerSupplierAttachmentDao.update(updateEntity, wrapper);
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "附件记录已变更，请刷新后重试",
                    "persistAttachmentDiff", String.valueOf(before.getId()));
        }
    }

    /** 判断导入行是否完整填写了一/二/三级分类名称。 */
    private static boolean isFullImportCategoryPath(PartnerSupplierImportDTO row) {
        return StringUtils.isNotBlank(row.getFirstCategoryName())
                && StringUtils.isNotBlank(row.getSecondCategoryName())
                && StringUtils.isNotBlank(row.getThirdCategoryName());
    }

    /** 在导入锁内逐行重验本次写入涉及的全部供应商字段修改权。 */
    private void requireImportTouchedFields(PartnerSupplierImportDTO row,
                                            boolean createMode,
                                            boolean hasCategoryPath) {
        Set<String> touched = new HashSet<>();
        if (createMode) {
            touched.add("supplierType");
            touched.add("name");
            touched.add("code");
        }
        addFieldIfNotBlank(touched, "supplierType", row.getSupplierType());
        addFieldIfNotBlank(touched, "name", row.getName());
        addFieldIfNotBlank(touched, "code", row.getCode());
        addFieldIfNotBlank(touched, "shortName", row.getShortName());
        addFieldIfNotBlank(touched, "bankName1", row.getBankName1());
        addFieldIfNotBlank(touched, "bankAccount1", row.getBankAccount1());
        addFieldIfNotBlank(touched, "payee", row.getPayee());
        addFieldIfNotBlank(touched, "contactPhone", row.getContactPhone());
        addFieldIfNotBlank(touched, "address", row.getAddress());
        addFieldIfNotBlank(touched, "remark", row.getRemark());
        addFieldIfNotBlank(touched, "supplierCategory", row.getSupplierCategory());
        addFieldIfNotBlank(touched, "contactName", row.getContactName());
        addFieldIfNotBlank(touched, "taxRate", row.getTaxRate());
        addFieldIfNotBlank(touched, "payTypeId", row.getPayType());
        addFieldIfNotBlank(touched, "invoiceTax", row.getInvoiceTax());
        addFieldIfNotBlank(touched, "enterpriseTaxNumber", row.getEnterpriseTaxNumber());
        addFieldIfNotBlank(touched, "invoiceTypeId", row.getInvoiceType());
        addFieldIfNotBlank(touched, "extendStr1", row.getExtendStr1());
        addFieldIfNotBlank(touched, "deliveryType", row.getDeliveryType());
        if (hasCategoryPath) {
            touched.add("categoryIds");
        }
        for (String fieldCode : touched) {
            fieldAccess.requireEdit(RESOURCE_SUPPLIER, fieldCode);
        }
    }

    /** 原始文本非空白时登记目标字段权限标识。 */
    private static void addFieldIfNotBlank(Set<String> touched, String fieldCode, String rawValue) {
        if (StringUtils.isNotBlank(rawValue)) {
            touched.add(fieldCode);
        }
    }

    /** 若导入行完整填写了一/二/三级分类名称，则在同事务调用 T3 解析或补建并返回末级 ID。 */
    private Long resolveImportCategoryLeaf(PartnerSupplierImportDTO row) {
        String first = StringUtils.trimToNull(row.getFirstCategoryName());
        String second = StringUtils.trimToNull(row.getSecondCategoryName());
        String third = StringUtils.trimToNull(row.getThirdCategoryName());
        if (first == null || second == null || third == null) {
            return null;
        }
        List<String> names = List.of(first, second, third);
        List<String> codes = new ArrayList<>(3);
        codes.add(StringUtils.trimToNull(row.getFirstCategoryCode()));
        codes.add(StringUtils.trimToNull(row.getSecondCategoryCode()));
        codes.add(StringUtils.trimToNull(row.getThirdCategoryCode()));
        return partnerCategoryService.resolveOrCreatePath(PartnerArchiveEnum.SUPPLIER, names, codes);
    }

    /** 构造导入新建供应商主档候选实体。 */
    private PartnerArchiveEntity buildImportedArchiveForCreate(PartnerSupplierImportDTO row,
                                                               String code,
                                                               Map<String, Long> enabledPayTypes,
                                                               Map<String, Long> enabledInvoiceTypes) {
        PartnerArchiveEntity archive = new PartnerArchiveEntity();
        archive.setArchiveType(PartnerArchiveEnum.SUPPLIER.getValue());
        archive.setCode(code);
        archive.setName(StringUtils.trimToNull(row.getName()));
        archive.setShortName(StringUtils.trimToNull(row.getShortName()));
        archive.setBankName1(StringUtils.trimToNull(row.getBankName1()));
        archive.setBankAccount1(StringUtils.trimToNull(row.getBankAccount1()));
        archive.setPayee(StringUtils.trimToNull(row.getPayee()));
        archive.setContactPhone(StringUtils.trimToNull(row.getContactPhone()));
        archive.setAddress(StringUtils.trimToNull(row.getAddress()));
        archive.setRemark(StringUtils.trimToNull(row.getRemark()));
        archive.setContactName(StringUtils.trimToNull(row.getContactName()));
        archive.setTaxRate(parseOptionalDecimal(row.getTaxRate()));
        archive.setInvoiceTax(parseOptionalDecimal(row.getInvoiceTax()));
        archive.setExtendStr1(StringUtils.trimToNull(row.getExtendStr1()));
        archive.setIsInvoice(PartnerArchiveEnum.FLAG_NO);
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        basicReferences.applyImport(archive, row, false);
        applyImportPayType(archive, StringUtils.trimToNull(row.getPayType()), enabledPayTypes);
        applyImportInvoiceType(archive, StringUtils.trimToNull(row.getInvoiceType()), enabledInvoiceTypes);
        return archive;
    }

    /** 持久化导入新建的供应商主档、扩展表与可选末级分类，并投递审计事件。 */
    private PartnerArchiveEntity persistImportedNewSupplier(PartnerArchiveEntity archive,
                                                            PartnerSupplierImportDTO row,
                                                            Long leafCategoryId,
                                                            int sortOrder, Long subject) {
        String normalizedTax = StringUtils.trimToNull(row.getEnterpriseTaxNumber());
        validateEnterpriseTaxUniqueness(normalizedTax, archive.getBankAccount1(), null, null);

        List<Long> categoryIds = leafCategoryId == null ? List.of() : List.of(leafCategoryId);
        Long archiveId = partnerArchiveService.create(archive, categoryIds);
        pageFields.save("partnerSupplier", archiveId, null, true);
        archive.setId(archiveId);

        PartnerSupplierEntity ext = new PartnerSupplierEntity();
        ext.setId(archiveId);
        ext.setSupplierType(PartnerSupplierEnum.parseImportSupplierType(row.getSupplierType()));
        ext.setVoucherSubjectId(subject);
        ext.setSupplierCategory(StringUtils.trimToNull(row.getSupplierCategory()));
        ext.setSortOrder(sortOrder);
        ext.setEnterpriseTaxNumber(normalizedTax);
        ext.setDeliveryType(StringUtils.trimToNull(row.getDeliveryType()));
        ext.setIsSpecified(PartnerArchiveEnum.FLAG_NO);
        ext.setIsProviderBarcode(PartnerArchiveEnum.FLAG_NO);
        ext.setCspVsPsConsistency(PartnerArchiveEnum.FLAG_NO);
        ext.setCheckState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setFinanceState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setFilesState(PartnerSupplierEnum.AUDIT_UNCHECKED);
        ext.setVersion(0);
        ext.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        insertExtensionWithConflictHandling(ext);

        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.SUPPLIER, archiveId, DataChangeLogActionEnum.INSERT, "导入新建供应商档案", List.of());
        return archive;
    }

    /** 按非空白覆盖原则将 31 列导入值合入既有供应商主档与扩展副本。 */
    private void applyImportedRowUpdates(PartnerArchiveEntity deltaArchive,
                                         PartnerSupplierEntity deltaExt,
                                         PartnerSupplierImportDTO row,
                                         Map<String, Long> enabledPayTypes,
                                         Map<String, Long> enabledInvoiceTypes) {
        Integer parsedType = PartnerSupplierEnum.parseImportSupplierType(row.getSupplierType());
        if (parsedType != null) {
            deltaExt.setSupplierType(parsedType);
        }
        if (StringUtils.isNotBlank(row.getName())) {
            deltaArchive.setName(row.getName().trim());
        }
        if (StringUtils.isNotBlank(row.getShortName())) {
            deltaArchive.setShortName(row.getShortName().trim());
        }
        if (StringUtils.isNotBlank(row.getBankName1())) {
            deltaArchive.setBankName1(row.getBankName1().trim());
        }
        // 旧档覆盖导入不允许重写账号，空列不参与更新。
        PartnerAccountService.requireUnchanged(deltaArchive,
                StringUtils.isBlank(row.getBankAccount1()) ? deltaArchive.getBankAccount1() : row.getBankAccount1().trim(),
                deltaArchive.getBankAccount2(), deltaArchive.getAlipayAccount());
        if (StringUtils.isNotBlank(row.getPayee())) {
            deltaArchive.setPayee(row.getPayee().trim());
        }
        if (StringUtils.isNotBlank(row.getContactPhone())) {
            deltaArchive.setContactPhone(row.getContactPhone().trim());
        }
        if (StringUtils.isNotBlank(row.getAddress())) {
            deltaArchive.setAddress(row.getAddress().trim());
        }
        if (StringUtils.isNotBlank(row.getRemark())) {
            deltaArchive.setRemark(row.getRemark().trim());
        }
        if (StringUtils.isNotBlank(row.getSupplierCategory())) {
            deltaExt.setSupplierCategory(row.getSupplierCategory().trim());
        }
        if (StringUtils.isNotBlank(row.getContactName())) {
            deltaArchive.setContactName(row.getContactName().trim());
        }
        if (StringUtils.isNotBlank(row.getTaxRate())) {
            deltaArchive.setTaxRate(parseOptionalDecimal(row.getTaxRate()));
        }
        if (StringUtils.isNotBlank(row.getPayType())) {
            applyImportPayType(deltaArchive, row.getPayType().trim(), enabledPayTypes);
        }
        if (StringUtils.isNotBlank(row.getInvoiceTax())) {
            deltaArchive.setInvoiceTax(parseOptionalDecimal(row.getInvoiceTax()));
        }
        if (StringUtils.isNotBlank(row.getEnterpriseTaxNumber())) {
            deltaExt.setEnterpriseTaxNumber(row.getEnterpriseTaxNumber().trim());
        }
        if (StringUtils.isNotBlank(row.getInvoiceType())) {
            applyImportInvoiceType(deltaArchive, row.getInvoiceType().trim(), enabledInvoiceTypes);
        }
        if (StringUtils.isNotBlank(row.getExtendStr1())) {
            deltaArchive.setExtendStr1(row.getExtendStr1().trim());
        }
        if (StringUtils.isNotBlank(row.getDeliveryType())) {
            deltaExt.setDeliveryType(row.getDeliveryType().trim());
        }
    }

    /** 三级路径完整时追加末级分类至原多选分类末尾（去重不覆盖原项）；路径不完整返回 null 不改原关系。 */
    private List<Long> resolveUpdatedImportCategories(Long archiveId, Long leafCategoryId) {
        if (leafCategoryId == null) {
            return null;
        }
        List<Long> existingCats = partnerArchiveService.queryCategoryIds(archiveId);
        LinkedHashSet<Long> mergedCats = new LinkedHashSet<>(existingCats == null ? List.of() : existingCats);
        mergedCats.add(leafCategoryId);
        return new ArrayList<>(mergedCats);
    }

    /** 检查表头筛选中是否包含禁止本页调序的供货类型或供应商分类条件。 */
    private static boolean hasOrderBlockedHeaderFilter(PartnerSupplierQueryDTO query) {
        if (query == null || query.getHeaderFilters() == null) {
            return false;
        }
        for (PageParam.HeaderFilter filter : query.getHeaderFilters()) {
            if (filter == null) {
                continue;
            }
            if ("supplierType".equals(filter.getField()) || "supplierCategory".equals(filter.getField())) {
                return true;
            }
        }
        return false;
    }

    /** 复制查询对象并对模糊查询入参中的通配符（反斜杠、百分号、下划线）进行字面量转义，配合 SQL ESCAPE '\\'。 */
    private PartnerSupplierQueryDTO copyQueryWithEscapedLikes(PartnerSupplierQueryDTO source) {
        PartnerSupplierQueryDTO copy = new PartnerSupplierQueryDTO();
        copy.setPageNum(source.getPageNum());
        copy.setPageSize(source.getPageSize());
        copy.setSearchCount(source.getSearchCount());
        copy.setSortItemList(source.getSortItemList());
        basicReferences.verifyQuery(source);
        if (source.getHeaderSort() != null && "voucherSubjectName".equals(source.getHeaderSort().getField())
                || source.getHeaderFilters() != null && source.getHeaderFilters().stream()
                .anyMatch(filter -> filter != null && "voucherSubjectName".equals(filter.getField()))) {
            supply.verify(SupplyKind.Subject, null);
        }
        copy.setHeaderSort(source.getHeaderSort());
        copy.setKeyword(escapeLike(source.getKeyword()));
        copy.setCategoryId(source.getCategoryId());
        copy.setSupplierType(source.getSupplierType());
        copy.setSupplierCategory(source.getSupplierCategory());
        copy.setStatus(source.getStatus());
        copy.setCheckState(source.getCheckState());
        copy.setFinanceState(source.getFinanceState());
        copy.setFilesState(source.getFilesState());
        if (source.getHeaderFilters() != null) {
            List<PageParam.HeaderFilter> escapedFilters = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    continue;
                }
                PageParam.HeaderFilter item = new PageParam.HeaderFilter();
                item.setField(filter.getField());
                boolean exactFilter = "supplierType".equals(filter.getField())
                        || "status".equals(filter.getField())
                        || "checkState".equals(filter.getField())
                        || "financeState".equals(filter.getField())
                        || "filesState".equals(filter.getField());
                item.setValue(exactFilter ? filter.getValue() : escapeLike(filter.getValue()));
                escapedFilters.add(item);
            }
            copy.setHeaderFilters(escapedFilters);
        }
        return copy;
    }

    /** 转义 SQL LIKE 通配符，防止用户输入 % / _ / \ 改变匹配语义。 */
    private static String escapeLike(String raw) {
        if (StringUtils.isEmpty(raw)) {
            return raw;
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 导入付款方式处理：匹配启用字典写 payTypeId 并清 payTypeName，未匹配写原名并清 ID。 */
    private void applyImportPayType(PartnerArchiveEntity archive, String payTypeText, Map<String, Long> enabledPayTypes) {
        if (payTypeText == null) {
            return;
        }
        Long dictDataId = enabledPayTypes.get(payTypeText);
        if (dictDataId != null) {
            archive.setPayTypeId(dictDataId);
            archive.setPayTypeName(null);
        } else {
            archive.setPayTypeId(null);
            archive.setPayTypeName(payTypeText);
        }
    }

    /** 导入发票类型处理：按启用字典显示名或值匹配并写入 invoiceTypeId。 */
    private void applyImportInvoiceType(PartnerArchiveEntity archive, String invoiceTypeText, Map<String, Long> enabledInvoiceTypes) {
        if (invoiceTypeText == null) {
            return;
        }
        Long dictDataId = enabledInvoiceTypes.get(invoiceTypeText);
        if (dictDataId == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "发票类型不存在或已停用", "saveImported", invoiceTypeText);
        }
        archive.setInvoiceTypeId(dictDataId);
    }

    /**
     * 将单条供应商视图对象转换为服务端已完成文字转换的普通导出行模型。
     *
     * <p>执行流程：步骤一 -> 逐列拷贝文本并转换供货类型、启停、三组审核、布尔标志、字典值、日期时间与数值。</p>
     *
     * @param vo        已装配的供应商视图
     * @param dictMaps  字典编码 -> (字典值 -> 字典名称) 映射
     * @return 文字化后的普通导出模型
     */
    private PartnerSupplierExcelVO convertToExcelVo(PartnerSupplierVO vo, Map<String, Map<String, String>> dictMaps) {
        PartnerSupplierExcelVO excel = new PartnerSupplierExcelVO();
        excel.setCode(vo.getCode());
        excel.setExternalCode(vo.getExternalCode());
        excel.setName(vo.getName());
        excel.setShortName(vo.getShortName());
        PartnerSupplierEnum typeEnum = PartnerSupplierEnum.fromSupplierType(vo.getSupplierType());
        excel.setSupplierType(typeEnum == null ? "" : typeEnum.getDesc());
        excel.setSupplierCategory(resolveDictLabel(dictMaps, DICT_SUPPLIER_CATEGORY, vo.getSupplierCategory()));
        excel.setCategoryNames(joinNonBlank(vo.getCategoryNames()));
        excel.setSortOrder(vo.getSortOrder() == null ? "" : String.valueOf(vo.getSortOrder()));
        excel.setNameTw(vo.getNameTw());
        excel.setNameEn(vo.getNameEn());
        excel.setNameVi(vo.getNameVi());
        excel.setNameJa(vo.getNameJa());
        excel.setStatus(describeStatus(vo.getStatus()));
        excel.setCheckState(PartnerSupplierEnum.describeAuditState(vo.getCheckState()));
        excel.setCheckByName(vo.getCheckByName());
        excel.setCheckTime(formatDateTime(vo.getCheckTime()));
        excel.setFinanceState(PartnerSupplierEnum.describeAuditState(vo.getFinanceState()));
        excel.setFinanceName(vo.getFinanceName());
        excel.setFinanceTime(formatDateTime(vo.getFinanceTime()));
        excel.setFilesState(PartnerSupplierEnum.describeAuditState(vo.getFilesState()));
        excel.setFilesName(vo.getFilesName());
        excel.setFilesTime(formatDateTime(vo.getFilesTime()));
        excel.setEmail(vo.getEmail());
        excel.setContactName(vo.getContactName());
        excel.setContactPhone(vo.getContactPhone());
        excel.setContactEmail(vo.getContactEmail());
        excel.setContactPosition(vo.getContactPosition());
        excel.setContactRemark(vo.getContactRemark());
        excel.setAddress(vo.getAddress());
        excel.setOtherAddress(vo.getOtherAddress());
        excel.setWechat(vo.getWechat());
        excel.setQq(vo.getQq());
        excel.setCreditCode(vo.getCreditCode());
        excel.setFax(vo.getFax());
        excel.setPurchasePeriod(formatDecimal(vo.getPurchasePeriod()));
        excel.setDeliveryType(resolveDictLabel(dictMaps, DICT_DELIVERY_TYPE, vo.getDeliveryType()));
        excel.setDeliveryCycle(vo.getDeliveryCycle());
        excel.setMinimumOrderQuantity(vo.getMinimumOrderQuantity());
        excel.setPlaceOrigin(vo.getPlaceOrigin());
        excel.setIsSpecified(describeBinaryFlag(vo.getIsSpecified()));
        excel.setIsProviderBarcode(describeBinaryFlag(vo.getIsProviderBarcode()));
        excel.setBindType(PartnerSupplierEnum.describeBindType(vo.getBindType()));
        excel.setPayee(vo.getPayee());
        excel.setBankName1(vo.getBankName1());
        excel.setBankCode(vo.getBankCode());
        excel.setBankNumber(vo.getBankNumber());
        excel.setBankAccount1(vo.getBankAccount1());
        excel.setBankAccount2(vo.getBankAccount2());
        excel.setAlipayAccount(vo.getAlipayAccount());
        excel.setPayUnit(vo.getPayUnit());
        excel.setPayTypeName(vo.getPayTypeName());
        excel.setExchangeRate(vo.getExchangeRate() == null ? null : vo.getExchangeRate().stripTrailingZeros().toPlainString());
        excel.setOrderCompanyNames(vo.getOrderCompanyNames());
        excel.setCovenantName(vo.getCovenantName());
        excel.setVoucherSubjectName(vo.getVoucherSubjectName());
        excel.setCurrencyName(vo.getCurrencyName());
        excel.setCountryName(vo.getCountryName());
        excel.setDiscountRate(formatDecimal(vo.getDiscountRate()));
        excel.setInvoiceTypeName(vo.getInvoiceTypeName());
        excel.setInvoiceTax(formatDecimal(vo.getInvoiceTax()));
        excel.setIsInvoice(describeBinaryFlag(vo.getIsInvoice()));
        excel.setTaxRate(formatDecimal(vo.getTaxRate()));
        excel.setEnterpriseTaxNumber(vo.getEnterpriseTaxNumber());
        excel.setTaxpayerNumber(vo.getTaxpayerNumber());
        excel.setVatRegNumber(vo.getVatRegNumber());
        excel.setTrade(resolveDictLabel(dictMaps, DICT_TRADE, vo.getTrade()));
        excel.setPayTaxType(resolveDictLabel(dictMaps, DICT_PAY_TAX_TYPE, vo.getPayTaxType()));
        excel.setTaxCreditEvaluation(vo.getTaxCreditEvaluation());
        excel.setCspVsPsConsistency(describeBinaryFlag(vo.getCspVsPsConsistency()));
        excel.setIsSpecify(resolveDictLabel(dictMaps, DICT_IS_SPECIFY, vo.getIsSpecify()));
        excel.setDevelopmentCapability(resolveDictLabel(dictMaps, DICT_DEV_CAP, vo.getDevelopmentCapability()));
        excel.setCooperationDegree(resolveDictLabel(dictMaps, DICT_COOP_DEGREE, vo.getCooperationDegree()));
        excel.setQualityGrade(resolveMultiDictLabels(dictMaps, DICT_QUALITY_GRADE, vo.getQualityGrade()));
        excel.setPriceTier(resolveMultiDictLabels(dictMaps, DICT_PRICE_TIER, vo.getPriceTier()));
        excel.setScore(formatDecimal(vo.getScore()));
        excel.setGrade(resolveDictLabel(dictMaps, DICT_GRADE, vo.getGrade()));
        excel.setPcRoleNames(joinNonBlank(vo.getPcRoleNames()));
        excel.setExtendStr1(vo.getExtendStr1());
        excel.setExtendStr2(vo.getExtendStr2());
        excel.setExtendStr3(vo.getExtendStr3());
        excel.setRemark(vo.getRemark());
        excel.setSourceTenantId(vo.getSourceTenantId());
        excel.setCreateByName(vo.getCreateByName());
        excel.setCreateTime(formatDateTime(vo.getCreateTime()));
        excel.setUpdateByName(vo.getUpdateByName());
        excel.setUpdateTime(formatDateTime(vo.getUpdateTime()));
        return excel;
    }

    /** 批量加载导出字典编码对应的 字典值 -> 显示名 映射表。 */
    private Map<String, Map<String, String>> loadExportValueLabelMaps() {
        Map<String, Map<String, String>> maps = new HashMap<>(EXPORT_VALUE_DICT_CODES.size());
        for (String dictCode : EXPORT_VALUE_DICT_CODES) {
            DictEntity dict = dictDao.selectByCode(dictCode);
            if (dict == null || DeletedEnum.DELETED.equalsValue(dict.getDeleted())) {
                continue;
            }
            List<DictDataVO> items = dictDataDao.queryByDictId(dict.getId());
            if (items == null || items.isEmpty()) {
                continue;
            }
            Map<String, String> valueToLabel = new HashMap<>(items.size());
            for (DictDataVO item : items) {
                if (item != null && StringUtils.isNotBlank(item.getDataValue()) && StringUtils.isNotBlank(item.getDataLabel())) {
                    valueToLabel.putIfAbsent(item.getDataValue().trim(), item.getDataLabel().trim());
                }
            }
            maps.put(dictCode, valueToLabel);
        }
        return maps;
    }

    /** 按字典编码解析单个字典值的中文显示名，未命中回退原值。 */
    private String resolveDictLabel(Map<String, Map<String, String>> dictMaps, String dictCode, String rawValue) {
        if (StringUtils.isBlank(rawValue)) {
            return "";
        }
        Map<String, String> map = dictMaps.get(dictCode);
        if (map == null) {
            return rawValue;
        }
        return map.getOrDefault(rawValue.trim(), rawValue);
    }

    /** 按字典编码解析多选字典值列表并按顿号拼接为可读文字。 */
    private String resolveMultiDictLabels(Map<String, Map<String, String>> dictMaps, String dictCode, List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        List<String> labels = new ArrayList<>(values.size());
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                labels.add(resolveDictLabel(dictMaps, dictCode, value));
            }
        }
        return joinNonBlank(labels);
    }

    /** 加载指定字典目录下全部启用项的 名称 -> 主键 索引。 */
    private Map<String, Long> loadEnabledDictLabelToIdMap(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag()) || DeletedEnum.DELETED.equalsValue(dict.getDeleted())) {
            return Map.of();
        }
        List<DictDataVO> items = dictDataDao.queryByDictId(dict.getId());
        if (items == null || items.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> map = new LinkedHashMap<>();
        for (DictDataVO item : items) {
            if (item != null && !Boolean.TRUE.equals(item.getDisabledFlag()) && StringUtils.isNotBlank(item.getDataLabel())) {
                map.putIfAbsent(item.getDataLabel().trim(), item.getId());
            }
        }
        return map;
    }

    /** 加载指定字典目录下全部启用项的 名称及项值 -> 主键 索引。 */
    private Map<String, Long> loadEnabledDictLabelAndValueMap(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag()) || DeletedEnum.DELETED.equalsValue(dict.getDeleted())) {
            return Map.of();
        }
        List<DictDataVO> items = dictDataDao.queryByDictId(dict.getId());
        if (items == null || items.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> map = new LinkedHashMap<>();
        for (DictDataVO item : items) {
            if (item == null || Boolean.TRUE.equals(item.getDisabledFlag())) {
                continue;
            }
            if (StringUtils.isNotBlank(item.getDataLabel())) {
                map.putIfAbsent(item.getDataLabel().trim(), item.getId());
            }
            if (StringUtils.isNotBlank(item.getDataValue())) {
                map.putIfAbsent(item.getDataValue().trim(), item.getId());
            }
        }
        return map;
    }

    /** 按主键批量加载有效分类名称映射。 */
    private Map<Long, String> loadCategoryNameMap(Collection<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Map.of();
        }
        List<PartnerCategoryEntity> categories = partnerCategoryService.list(
                Wrappers.<PartnerCategoryEntity>lambdaQuery()
                        .select(PartnerCategoryEntity::getId, PartnerCategoryEntity::getName)
                        .in(PartnerCategoryEntity::getId, categoryIds));
        Map<Long, String> map = new HashMap<>();
        if (categories != null) {
            for (PartnerCategoryEntity category : categories) {
                map.put(category.getId(), category.getName());
            }
        }
        return map;
    }

    /** 按主键批量加载未删除公共文件实体映射。 */
    private Map<Long, FileEntity> loadActiveFileMap(Collection<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Map.of();
        }
        List<FileEntity> files = fileDao.selectBatchIds(fileIds);
        Map<Long, FileEntity> map = new HashMap<>();
        if (files != null) {
            for (FileEntity file : files) {
                if (file != null && !DeletedEnum.DELETED.equalsValue(file.getDeleted())) {
                    map.put(file.getId(), file);
                }
            }
        }
        return map;
    }

    /** 按主键批量加载未删除角色名称映射。 */
    private Map<Long, String> loadActiveRoleNameMap(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Map.of();
        }
        List<RoleEntity> roles = roleDao.selectBatchIds(roleIds);
        Map<Long, String> map = new HashMap<>();
        if (roles != null) {
            for (RoleEntity role : roles) {
                if (role != null && !DeletedEnum.DELETED.equalsValue(role.getDeleted())) {
                    map.put(role.getId(), role.getRoleName());
                }
            }
        }
        return map;
    }

    /** 按主键批量加载字典项显示名称映射。 */
    private Map<Long, String> loadDictLabelByIdMap(Collection<Long> dictDataIds) {
        if (dictDataIds == null || dictDataIds.isEmpty()) {
            return Map.of();
        }
        List<DictDataVO> items = dictDataDao.selectByDictDataIds(dictDataIds);
        Map<Long, String> map = new HashMap<>();
        if (items != null) {
            for (DictDataVO item : items) {
                if (item != null && item.getId() != null) {
                    map.put(item.getId(), item.getDataLabel());
                }
            }
        }
        return map;
    }

    /** 按主键批量加载员工姓名映射。 */
    private Map<Long, String> loadUserRealNameMap(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<UserVO> users = userDao.getUserByIds(userIds);
        Map<Long, String> map = new HashMap<>();
        if (users != null) {
            for (UserVO user : users) {
                if (user != null && user.getId() != null) {
                    map.put(user.getId(), user.getRealName());
                }
            }
        }
        return map;
    }

    /** 通过实体 autoResultMap 批量加载供应商主表其他联系人列表。 */
    private Map<Long, List<PartnerContactBO>> loadContactsMap(Collection<Long> archiveIds) {
        if (archiveIds == null || archiveIds.isEmpty()) {
            return Map.of();
        }
        List<PartnerArchiveEntity> rows = partnerArchiveService.list(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getOtherContacts)
                        .in(PartnerArchiveEntity::getId, archiveIds));
        Map<Long, List<PartnerContactBO>> map = new HashMap<>();
        if (rows != null) {
            for (PartnerArchiveEntity row : rows) {
                map.put(row.getId(), row.getOtherContacts() == null ? List.of() : row.getOtherContacts());
            }
        }
        return map;
    }

    /** 浅拷贝主档实体（含集合副本），避免污染已锁定原值。 */
    private PartnerArchiveEntity copyArchiveEntity(PartnerArchiveEntity source) {
        PartnerArchiveEntity copy = new PartnerArchiveEntity();
        copy.setId(source.getId());
        copy.setArchiveType(source.getArchiveType());
        copy.setCode(source.getCode());
        copy.setExternalCode(source.getExternalCode());
        copy.setErpId(source.getErpId());
        copy.setErpSubsidiaryId(source.getErpSubsidiaryId());
        copy.setSourceTenantId(source.getSourceTenantId());
        copy.setExternalMode(source.getExternalMode());
        copy.setExternalBasis(source.getExternalBasis());
        // 资料变更、导入与来源同步共享底稿，保留独立的本地停用决定。
        copy.setLocalDisabled(source.getLocalDisabled());
        copy.setSourceId(source.getSourceId());
        copy.setName(source.getName());
        copy.setShortName(source.getShortName());
        copy.setEmail(source.getEmail());
        copy.setContactName(source.getContactName());
        copy.setContactPhone(source.getContactPhone());
        copy.setContactEmail(source.getContactEmail());
        copy.setContactPosition(source.getContactPosition());
        copy.setContactRemark(source.getContactRemark());
        copy.setOtherContacts(source.getOtherContacts() == null ? null : new ArrayList<>(source.getOtherContacts()));
        copy.setAddress(source.getAddress());
        copy.setOtherAddress(source.getOtherAddress());
        copy.setWechat(source.getWechat());
        copy.setQq(source.getQq());
        copy.setCreditCode(source.getCreditCode());
        copy.setFax(source.getFax());
        copy.setPayee(source.getPayee());
        copy.setPayTypeName(source.getPayTypeName());
        copy.setPayTypeId(source.getPayTypeId());
        copy.setDiscountRate(source.getDiscountRate());
        copy.setBankName1(source.getBankName1());
        copy.setBankAccount1(source.getBankAccount1());
        copy.setBankAccount2(source.getBankAccount2());
        copy.setInvoiceTypeId(source.getInvoiceTypeId());
        copy.setInvoiceTax(source.getInvoiceTax());
        copy.setAlipayAccount(source.getAlipayAccount());
        copy.setCovenantId(source.getCovenantId());
        copy.setCountryId(source.getCountryId());
        copy.setTrade(source.getTrade());
        copy.setPayTaxType(source.getPayTaxType());
        copy.setVatRegNumber(source.getVatRegNumber());
        copy.setIsInvoice(source.getIsInvoice());
        copy.setCurrencyId(source.getCurrencyId());
        copy.setCurrencyName(source.getCurrencyName());
        copy.setTaxRate(source.getTaxRate());
        copy.setExchangeRate(source.getExchangeRate());
        copy.setOrderCompanyIds(source.getOrderCompanyIds() == null ? null : new ArrayList<>(source.getOrderCompanyIds()));
        copy.setImageFileId1(source.getImageFileId1());
        copy.setImageFileId2(source.getImageFileId2());
        copy.setImageFileId3(source.getImageFileId3());
        copy.setPcRoleIds(source.getPcRoleIds() == null ? null : new ArrayList<>(source.getPcRoleIds()));
        copy.setMobileRoleIds(source.getMobileRoleIds() == null ? null : new ArrayList<>(source.getMobileRoleIds()));
        copy.setExtendStr1(source.getExtendStr1());
        copy.setExtendStr2(source.getExtendStr2());
        copy.setExtendStr3(source.getExtendStr3());
        copy.setRemark(source.getRemark());
        copy.setStatus(source.getStatus());
        copy.setVersion(source.getVersion());
        copy.setDeleted(source.getDeleted());
        return copy;
    }

    /** 浅拷贝供应商扩展实体（含 JSON 字符串列表副本）。 */
    private PartnerSupplierEntity copyExtensionEntity(PartnerSupplierEntity source) {
        PartnerSupplierEntity copy = new PartnerSupplierEntity();
        copy.setId(source.getId());
        copy.setSupplierType(source.getSupplierType());
        copy.setSupplierCategory(source.getSupplierCategory());
        copy.setSortOrder(source.getSortOrder());
        copy.setNameEn(source.getNameEn());
        copy.setNameTw(source.getNameTw());
        copy.setNameVi(source.getNameVi());
        copy.setNameJa(source.getNameJa());
        copy.setPurchasePeriod(source.getPurchasePeriod());
        copy.setDeliveryType(source.getDeliveryType());
        copy.setDeliveryCycle(source.getDeliveryCycle());
        copy.setMinimumOrderQuantity(source.getMinimumOrderQuantity());
        copy.setPlaceOrigin(source.getPlaceOrigin());
        copy.setIsSpecified(source.getIsSpecified());
        copy.setIsProviderBarcode(source.getIsProviderBarcode());
        copy.setBindType(source.getBindType());
        copy.setPayUnit(source.getPayUnit());
        copy.setVoucherSubjectId(source.getVoucherSubjectId());
        copy.setBankCode(source.getBankCode());
        copy.setBankNumber(source.getBankNumber());
        copy.setEnterpriseTaxNumber(source.getEnterpriseTaxNumber());
        copy.setTaxpayerNumber(source.getTaxpayerNumber());
        copy.setTaxCreditEvaluation(source.getTaxCreditEvaluation());
        copy.setCspVsPsConsistency(source.getCspVsPsConsistency());
        copy.setIsSpecify(source.getIsSpecify());
        copy.setDevelopmentCapability(source.getDevelopmentCapability());
        copy.setCooperationDegree(source.getCooperationDegree());
        copy.setQualityGrade(source.getQualityGrade() == null ? null : new ArrayList<>(source.getQualityGrade()));
        copy.setPriceTier(source.getPriceTier() == null ? null : new ArrayList<>(source.getPriceTier()));
        copy.setScore(source.getScore());
        copy.setGrade(source.getGrade());
        copy.setAttachmentFileId(source.getAttachmentFileId());
        copy.setCheckState(source.getCheckState());
        copy.setCheckBy(source.getCheckBy());
        copy.setCheckTime(source.getCheckTime());
        copy.setFinanceState(source.getFinanceState());
        copy.setFinanceName(source.getFinanceName());
        copy.setFinanceTime(source.getFinanceTime());
        copy.setFilesState(source.getFilesState());
        copy.setFilesName(source.getFilesName());
        copy.setFilesTime(source.getFilesTime());
        copy.setVersion(source.getVersion());
        copy.setDeleted(source.getDeleted());
        return copy;
    }

    /** 将更新后的档案替换进同批查重快照列表中，确保后续行能看见前序行的新名称与新简称。 */
    private void replaceSnapshotRow(List<PartnerArchiveEntity> snapshot, PartnerArchiveEntity updated) {
        for (int i = 0; i < snapshot.size(); i++) {
            if (Objects.equals(snapshot.get(i).getId(), updated.getId())) {
                snapshot.set(i, updated);
                return;
            }
        }
        snapshot.add(updated);
    }

    /** 清洗字符串列表：去首尾空白、去空项、保序去重。 */
    private List<String> cleanStringList(List<String> rawList) {
        if (rawList == null) {
            return null;
        }
        LinkedHashSet<String> cleaned = new LinkedHashSet<>();
        for (String item : rawList) {
            String trimmed = StringUtils.trimToNull(item);
            if (trimmed != null) {
                cleaned.add(trimmed);
            }
        }
        return new ArrayList<>(cleaned);
    }

    /** 解析可空数值文本为 BigDecimal。 */
    private BigDecimal parseOptionalDecimal(String rawText) {
        String trimmed = StringUtils.trimToNull(rawText);
        if (trimmed == null) {
            return null;
        }
        return new BigDecimal(trimmed);
    }

    /** 判断当前用户是否具备指定供应商主档字段修改权。 */
    private boolean canEditSupplier(String fieldCode) {
        return fieldAccess.canEdit(RESOURCE_SUPPLIER, fieldCode);
    }

    /** 详情按钮与实际写入共用操作授权规则。 */
    private boolean hasOperationPermission(String permissionCode) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /** 强制校验当前用户具备指定操作权限码，无权抛 30005。 */
    private void requireOperationPermission(String permissionCode, String message) {
        if (hasOperationPermission(permissionCode)) return;
        BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        log.error("供应商档案 - 缺少操作权限, permissionCode: {}", permissionCode, exception);
        throw exception;
    }

    /** 解析当前操作人显示姓名快照（供财审人、附件审核人写入）。 */
    private String resolveOperatorDisplayName() {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && StringUtils.isNotBlank(user.getUserName())) {
            return user.getUserName().trim();
        }
        Long userId = RequestUtil.getRequestUserId();
        if (userId != null) {
            Map<Long, String> names = loadUserRealNameMap(List.of(userId));
            String realName = names.get(userId);
            if (StringUtils.isNotBlank(realName)) {
                return realName.trim();
            }
        }
        return DEFAULT_OPERATOR_NAME;
    }

    /**
     * 普通维护入口先检查实际调用端与锁定档案的来源 -> 非授权的开放应用拒绝 -> 本地沿用业务权限和审核规则。
     *
     * @param archive 已核对版本的供应商主档
     * @param action 触发校验的操作，仅用于审计定位
     * @throws BusinessException 开放应用通过普通入口写入已有外部来源的档案时拒绝
     */
    private void requireNativeWrite(PartnerArchiveEntity archive, String action) {
        // 来源专用调用在 updateExternal 中单独校验应用、来源键和版本。
        if (PartnerArchiveService.blocksOpenWrite(archive)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "开放应用不能通过普通接口修改外部来源供应商",
                    action, String.valueOf(archive.getId()));
        }
    }

    /** 比较两个 BigDecimal 是否数值相等。 */
    private static boolean isDecimalEqual(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    /** 将启停状态转换为可读文字。 */
    private static String describeStatus(Integer status) {
        if (status == null) {
            return "";
        }
        return Objects.equals(status, PartnerArchiveEnum.STATUS_ENABLED) ? TEXT_ENABLED : TEXT_DISABLED;
    }

    /** 将 0/1 标志位转换为“是”/“否”。 */
    private static String describeBinaryFlag(Integer flag) {
        if (flag == null) {
            return "";
        }
        return Objects.equals(flag, PartnerArchiveEnum.FLAG_YES) ? TEXT_YES : TEXT_NO;
    }

    /** 将日期时间统一格式化为 {@code yyyy-MM-dd HH:mm:ss} 文本。 */
    private static String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return DateUtil.format(dateTime, DateFormatterEnum.YMD_HMS);
    }

    /** 将 BigDecimal 格式化为无科学计数法字符串。 */
    private static String formatDecimal(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    /** 按顿号拼接非空文本列表。 */
    private static String joinNonBlank(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        List<String> nonBlank = new ArrayList<>(values.size());
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                nonBlank.add(value.trim());
            }
        }
        return String.join(NAME_JOIN_DELIMITER, nonBlank);
    }

    /** 构造业务异常并按统一日志规范记录错误定位信息（仅输出单个动作占位符，绝不打印敏感字段）。 */
    private BusinessException businessError(UserErrorCode code, String message, String action, String key) {
        BusinessException exception = new BusinessException(code, message);
        log.error("供应商档案 - 业务处理失败, action: {}", action, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}
