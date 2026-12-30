package com.diluxue.diplus.boot.module.business.partner.archive.service.impl;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import com.diluxue.diplus.boot.module.business.partner.accountchange.service.PartnerAccountChangeService;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 往来单位共用档案读写与受控输出核心服务实现。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerArchiveServiceImpl extends ServiceImpl<PartnerArchiveDao, PartnerArchiveEntity>
        implements PartnerArchiveService {

    /** 自动发号检测同身份有效编码碰撞的最大尝试次数。 */
    private static final int MAX_CODE_GENERATE_ATTEMPTS = 5;

    /** 系统配置布尔开关开启时的字符串字面值（数值形态）。 */
    private static final String CONFIG_SWITCH_ONE = "1";

    /** 系统配置布尔开关开启时的字符串字面值（布尔形态）。 */
    private static final String CONFIG_SWITCH_TRUE = "true";

    /** 加工厂 26 列普通导入模板版本号。 */
    private static final String FACTORY_IMPORT_TEMPLATE_VERSION = "partner-factory-v3-26";

    /** 供应商 30 列普通导入模板版本号。 */
    private static final String SUPPLIER_IMPORT_TEMPLATE_VERSION = "partner-supplier-v3-30";

    /** 供应商 6 列多语言导入模板版本号。 */
    private static final String SUPPLIER_TRANSLATION_TEMPLATE_VERSION = "partner-supplier-translation-v1-6";

    /** 加工厂普通导入模板固定 26 列顺序（不含 6 个分类列）。 */
    private static final List<String> FACTORY_IMPORT_COLUMNS = List.of(
            "名称", "编码", "简称", "交接点", "类型",
            "开户银行", "银行账号", "开户银行2", "银行账号2", "收款人",
            "联系电话", "联系地址", "联系人", "税号", "付款方式",
            "税率", "票点", "发票类型", "备用字段1", "备用字段3",
            "付款公司", "汇率", "接单公司", "币种", "国家地区", "合同条款"
    );

    /** 加工厂普通导入模板必填列集合。 */
    private static final List<String> FACTORY_IMPORT_REQUIRED_COLUMNS = List.of("编码", "名称");

    /** 供应商普通导入模板固定 30 列顺序。 */
    private static final List<String> SUPPLIER_IMPORT_COLUMNS = List.of(
            "类型", "名称", "编码", "简称", "开户银行",
            "银行账号", "收款人", "联系电话", "联系地址", "备注",
            "供应商分类", "一级分类", "一级分类编码", "二级分类", "二级分类编码",
            "三级分类", "三级分类编码", "联系人", "税率", "付款方式",
            "票点", "企业税号", "发票类型", "备用字段1", "交货方式",
            "汇率", "接单公司", "币种", "国家地区", "合同条款"
    );

    /** 供应商普通导入模板必填列集合。 */
    private static final List<String> SUPPLIER_IMPORT_REQUIRED_COLUMNS = List.of("类型", "编码", "名称");

    /** 供应商多语言导入模板固定 6 列顺序。 */
    private static final List<String> SUPPLIER_TRANSLATION_COLUMNS = List.of(
            "编号", "名称", "繁体中文", "英语", "越南语", "日语"
    );

    /** 供应商多语言导入模板必填列集合。 */
    private static final List<String> SUPPLIER_TRANSLATION_REQUIRED_COLUMNS = List.of("编号", "名称");

    /** 允许绑定档案私有目录文件的目标字段标识白名单。 */
    private static final Set<String> BINDABLE_FILE_FIELDS = Set.of(
            FIELD_IMAGE_FILE_ID_1,
            FIELD_IMAGE_FILE_ID_2,
            FIELD_IMAGE_FILE_ID_3,
            FIELD_ATTACHMENT_FILE_ID,
            FIELD_SUPPLIER_ATTACHMENT_FILE_ID
    );

    /** 其他联系人姓名允许的最大字符长度。 */
    private static final int CONTACT_NAME_MAX_LENGTH = 100;

    /** 其他联系人电话允许的最大字符长度。 */
    private static final int CONTACT_PHONE_MAX_LENGTH = 64;

    /** 其他联系人邮箱允许的最大字符长度。 */
    private static final int CONTACT_EMAIL_MAX_LENGTH = 255;

    /** 其他联系人职务允许的最大字符长度。 */
    private static final int CONTACT_POSITION_MAX_LENGTH = 100;

    /** 其他联系人备注允许的最大字符长度。 */
    private static final int CONTACT_REMARK_MAX_LENGTH = 500;

    private final PartnerArchiveCategoryDao partnerArchiveCategoryDao;
    private final BizNoUtil bizNoUtil;
    private final ConfigService configService;
    private final DataChangeLogDao dataChangeLogDao;
    private final FileDao fileDao;
    private final FieldAccess fieldAccess;
    private final AuditEventPublisher auditEventPublisher;
    @Autowired
    private ObjectProvider<PartnerAccountChangeService> accountReviews;

    @Autowired
    private ObjectProvider<ProfileService> profiles;

    @Override
    public boolean canReference(PartnerArchiveEnum type) {
        String resource = type.getFieldResourceCode();
        return hasOperationPermission(type.getQueryPermission()) && fieldAccess.canView(resource, "name")
                && (type != PartnerArchiveEnum.FACTORY || fieldAccess.canView(resource, "code"));
    }

    @Override
    public String referenceName(PartnerArchiveEnum type, Long id) {
        return referenceName(type, id, false);
    }

    @Override
    public String referenceMaterialSupplier(Long id) {
        return referenceName(PartnerArchiveEnum.SUPPLIER, id, true);
    }

    /** 锁定档案复核来源授权。一般业务须允许采购，物料及地址可以接受物料级授权。 */
    private String referenceName(PartnerArchiveEnum type, Long id, boolean material) {
        if (!canReference(type)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少往来单位查询或字段权限", "reference", null);
        }
        var archive = lock(type, id, null);
        lockExtensionVersion(type, id, null);
        if (!Objects.equals(archive.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "不能新关联已停用的往来单位", "reference", String.valueOf(id));
        }
        String mode = archive.getExternalMode();
        if (mode != null && !ExternalSupplierMode.PURCHASE.equalsValue(mode)
                && !(material && ExternalSupplierMode.MATERIAL.equalsValue(mode))) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "外部供应商未授权当前业务");
        }
        return archive.getName();
    }

    /**
     * 按可信身份锁定有效档案主表记录、核对单一身份扩展并校验乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 校验身份与主键非空 ->
     * 步骤二 -> 通过 XML {@code selectForUpdate} 按可信身份锁有效行，不存在则抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 若提供期望版本号则核对版本一致，不符则抛出 AUTHORIZATION_CONFLICT ->
     * 步骤四 -> 校验不存在对侧身份有效扩展，拦截双重身份异常档案 ->
     * 步骤五 -> 若 {@code otherContacts} 未由 XML 映射则在持锁事务下通过实体 autoResultMap 补齐后返回。</p>
     *
     * @param type    可信业务身份枚举
     * @param id      档案主键标识
     * @param version 期望主表版本号，可为 {@code null}
     * @return 已锁定的最新有效档案实体
     */
    @Override
    public PartnerArchiveEntity lock(PartnerArchiveEnum type, Long id, Integer version) {
        if (type == null || id == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案定位参数不能为空", "lock", String.valueOf(id));
        }
        // 按可信身份与主键锁定未删除主档行，防止跨身份越权或并发脏改
        PartnerArchiveEntity locked = super.baseMapper.selectForUpdate(type.getValue(), id);
        if (locked == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "往来单位档案不存在或不可访问", "lock", String.valueOf(id));
        }
        // 客户端提交了旧版本号时强制核对，防止基于过期快照覆写他人修改
        if (version != null && !Objects.equals(version, locked.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试", "lock", String.valueOf(id));
        }
        // 核对目标档案未同时存在对侧有效扩展，保护所有档案写入口免受双重身份脏数据影响
        assertSingleExtension(type, id);
        // XML 不直接映射泛型 otherContacts；主档行已由 selectForUpdate 锁定，此处直接通过实体 autoResultMap 补齐
        if (locked.getOtherContacts() == null) {
            PartnerArchiveEntity contactsRow = super.lambdaQuery()
                    .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getOtherContacts)
                    .eq(PartnerArchiveEntity::getId, id)
                    .one();
            List<PartnerContactBO> loadedContacts = contactsRow == null || contactsRow.getOtherContacts() == null
                    ? List.of() : contactsRow.getOtherContacts();
            locked.setOtherContacts(loadedContacts);
        }
        return locked;
    }

    /**
     * 断言目标档案不存在对侧身份的有效扩展记录。
     *
     * <p>执行流程：步骤一 -> 校验身份与主键非空 ->
     * 步骤二 -> 调用 DAO 检查对侧身份扩展表是否存在有效记录，存在则抛出 AUTHORIZATION_CONFLICT 拒绝操作。</p>
     *
     * @param type 可信业务身份枚举
     * @param id   目标档案主键标识
     */
    @Override
    public void assertSingleExtension(PartnerArchiveEnum type, Long id) {
        if (type == null || id == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案定位参数不能为空", "assertSingleExtension", String.valueOf(id));
        }
        // 禁止同一往来单位档案同时挂接加工厂与供应商两份有效扩展资料
        if (super.baseMapper.existsOppositeExtension(type.getValue(), id)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "往来单位存在双重身份扩展，禁止操作",
                    "assertSingleExtension", String.valueOf(id));
        }
    }

    /**
     * 核对单一身份扩展后锁定本侧有效扩展记录并校验乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 校验身份与主键非空并调用 assertSingleExtension 拦截双重扩展 ->
     * 步骤二 -> 按可信身份锁定本侧有效扩展表并读取版本号，缺失则抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 若提供期望扩展版本号且不一致则抛出 AUTHORIZATION_CONFLICT ->
     * 步骤四 -> 返回当前扩展版本号供调用方继续写入。</p>
     *
     * @param type                     可信业务身份枚举
     * @param id                       目标档案主键标识
     * @param expectedExtensionVersion 期望扩展表版本号，可为 {@code null}
     * @return 已锁定的本侧有效扩展表版本号
     */
    @Override
    public Integer lockExtensionVersion(PartnerArchiveEnum type, Long id, Integer expectedExtensionVersion) {
        if (type == null || id == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案定位参数不能为空", "lockExtensionVersion", String.valueOf(id));
        }
        // 先拦截双重身份扩展，避免对异常档案的扩展表加锁写入
        assertSingleExtension(type, id);
        // 锁定本侧有效扩展表记录并读取最新版本号
        Integer extensionVersion = super.baseMapper.selectExtensionVersionForUpdate(type.getValue(), id);
        if (extensionVersion == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "往来单位身份扩展资料不存在",
                    "lockExtensionVersion", String.valueOf(id));
        }
        // 核对扩展表乐观锁版本，防止基于过期扩展快照执行子资源变更
        if (expectedExtensionVersion != null && !Objects.equals(expectedExtensionVersion, extensionVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案扩展资料已变更，请刷新后重试",
                    "lockExtensionVersion", String.valueOf(id));
        }
        return extensionVersion;
    }

    /**
     * 按可信身份锁定全部有效档案范围（含插入间隙），供名称与启用简称查重使用。
     *
     * <p>执行流程：步骤一 -> 校验身份非空 -> 步骤二 -> 调用 DAO 范围锁定读并返回结果列表。</p>
     *
     * @param type 可信业务身份枚举
     * @return 同身份有效档案列表
     */
    @Override
    public List<PartnerArchiveEntity> lockIdentityRange(PartnerArchiveEnum type) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "lockIdentityRange", "null");
        }
        // 通过 idx_list 对同身份有效档案加范围锁，保证可重复读事务内名称与启用简称查重串行化
        return super.baseMapper.lockIdentityRange(type.getValue());
    }

    /**
     * 在本地事务中新增往来单位档案主表记录并按序写入多选分类关系。
     *
     * <p>执行流程：步骤一 -> 校验主档身份、必填编码名称及联动约束并补齐默认值 ->
     * 步骤二 -> 若提供分类列表则去重保序并加锁核对全部属于当前身份有效分类 ->
     * 步骤三 -> 复核当前请求会话并持久化主表记录 ->
     * 步骤四 -> 写入有序分类关系记录并返回新生成的主档 ID。</p>
     *
     * @param row         待新增主档实体
     * @param categoryIds 多选分类 ID 列表，可为空
     * @return 新建主档雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerArchiveEntity row, List<Long> categoryIds) {
        if (row == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案数据不能为空", "create", "null");
        }
        // 由实体上的可信身份枚举决定分类归属校验与唯一约束范围
        PartnerArchiveEnum type = PartnerArchiveEnum.fromValue(row.getArchiveType());
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不合法", "create", String.valueOf(row.getArchiveType()));
        }
        // 规范化必填及集合字段并校验跨字段联动规则
        normalizeAndValidateArchive(row);
        // 补齐新建默认状态与乐观锁初始版本
        if (row.getIsInvoice() == null) {
            row.setIsInvoice(PartnerArchiveEnum.FLAG_NO);
        }
        if (row.getStatus() == null) {
            row.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        }
        row.setVersion(0);
        row.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        // 去重保序并加锁核验目标分类全部有效且属于同一身份
        List<Long> normalizedCategoryIds = deduplicateIds(categoryIds);
        if (!normalizedCategoryIds.isEmpty()) {
            lockAndValidateCategories(type, normalizedCategoryIds);
        }
        // 写库前复核当前请求会话有效性，防止等锁期间授权或登录态失效
        RequestUtil.verifyCurrentSession();
        try {
            // 通过父类保存主档，由 ASSIGN_ID 自动分配主键并触发自动填充与 TypeHandler
            super.save(row);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("往来单位档案 - 新增主档触发唯一键冲突, code: {}", row.getCode(), duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "档案编码或来源标识已存在");
        }
        // 按首次选择顺序从 1 起连续保存档案分类多选关系
        int sortOrder = 1;
        for (Long categoryId : normalizedCategoryIds) {
            PartnerArchiveCategoryEntity relation = new PartnerArchiveCategoryEntity();
            relation.setArchiveId(row.getId());
            relation.setCategoryId(categoryId);
            relation.setSortOrder(sortOrder++);
            relation.setVersion(0);
            relation.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            partnerArchiveCategoryDao.insert(relation);
        }
        log.info("往来单位档案 - 新增主档成功, archiveId: {}", row.getId());
        return row.getId();
    }

    /**
     * 在本地事务中更新往来单位主档差异字段并同步多选分类关系。
     *
     * <p>执行流程：步骤一 -> 校验已锁定原值与合并目标非空且身份主键匹配 ->
     * 步骤二 -> 规范化并校验合并目标的必填与联动规则 ->
     * 步骤三 -> 对比主表差异构造带实体更新参数与显式置空列 ->
     * 步骤四 -> 若提交分类列表则锁分类并计算关系差异 ->
     * 步骤五 -> 主表与分类均无变化直接返回；否则复核会话，按主表变更带版本更新或仅关系变更推进主版本，再同步分类关系。</p>
     *
     * @param before      经 {@link #lock(PartnerArchiveEnum, Long, Integer)} 锁定的最新数据库原值
     * @param delta       以原值为基准合并最新修改后的目标实体
     * @param categoryIds 目标分类 ID 列表；{@code null} 保留原关系，空集合清空，非空按序同步并恢复软删原键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerArchiveEntity before, PartnerArchiveEntity delta, List<Long> categoryIds) {
        update(before, delta, categoryIds, false);
    }

    /** 复用主档锁与范围，主档、分类及动态值均无新变化才跳过更新。有冲突则整笔回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerArchiveEntity before, PartnerArchiveEntity delta, List<Long> categoryIds,
                       boolean extensionsChanged) {
        if (before == null || delta == null || before.getId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "更新参数不能为空", "update", "null");
        }
        PartnerArchiveEnum type = PartnerArchiveEnum.fromValue(before.getArchiveType());
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不合法", "update", String.valueOf(before.getArchiveType()));
        }
        // 确保目标实体与已锁定原值归属同一档案身份，禁止修改档案身份
        delta.setId(before.getId());
        delta.setArchiveType(before.getArchiveType());
        // 规范化目标字段并执行合并后的跨字段联动校验
        normalizeAndValidateArchive(delta);
        // 已准入档案使用稳定编码，保留旧长码但禁止重新编码。
        if (!Objects.equals(before.getCode(), delta.getCode())) requireUnmanaged(before.getId());

        // 对比主表变更，分别收集非空改动字段与需显式置 NULL 的可空字段
        PartnerArchiveEntity updateEntity = new PartnerArchiveEntity();
        LambdaUpdateWrapper<PartnerArchiveEntity> updateWrapper = Wrappers.lambdaUpdate(PartnerArchiveEntity.class)
                .eq(PartnerArchiveEntity::getId, before.getId())
                .eq(PartnerArchiveEntity::getArchiveType, before.getArchiveType());
        boolean mainChanged = collectArchiveChanges(before, delta, updateEntity, updateWrapper);

        // 仅当调用方显式提交了分类列表（非 null）时才锁分类并检查关系差异
        List<Long> normalizedCategoryIds = categoryIds == null ? null : deduplicateIds(categoryIds);
        List<PartnerArchiveCategoryEntity> lockedRelations = null;
        boolean categoryChanged = false;
        if (normalizedCategoryIds != null) {
            if (!normalizedCategoryIds.isEmpty()) {
                lockAndValidateCategories(type, normalizedCategoryIds);
            }
            // 锁定当前档案全部分类关系行（含逻辑删除行），用于原键恢复与并发版本核对
            lockedRelations = super.baseMapper.selectAllCategoriesForUpdate(before.getId());
            categoryChanged = hasCategoryChanges(lockedRelations, normalizedCategoryIds);
        }

        // 主表、分类和动态值都未变化时不推进版本号。
        if (!mainChanged && !categoryChanged && !extensionsChanged) {
            return;
        }

        // 写入前复核当前会话，防止等锁期间账号权限或登录态失效
        RequestUtil.verifyCurrentSession();
        if (mainChanged) {
            // 带旧版本号执行带实体更新，交由 @Version 拦截器核对版本并自动 +1，同时清空 id 避免误写主键列
            updateEntity.setId(null);
            updateEntity.setVersion(before.getVersion());
            try {
                boolean updated = super.update(updateEntity, updateWrapper);
                if (!updated) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试",
                            "update", String.valueOf(before.getId()));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("往来单位档案 - 更新主档触发唯一键冲突, archiveId: {}", before.getId(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "档案编码或来源标识已存在");
            }
        } else {
            // 仅分类或动态字段变化时同步推进主表版本，防止并发覆盖。
            int affected = super.baseMapper.bumpVersion(
                    before.getArchiveType(), before.getId(), before.getVersion(),
                    RequestUtil.getRequestUserId(), DateUtil.now());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试",
                        "bumpVersion", String.valueOf(before.getId()));
            }
        }

        if (categoryChanged) {
            // 按原键恢复、更新顺序、新增或逻辑删除同步分类关系
            syncCategories(before.getId(), lockedRelations, normalizedCategoryIds);
        }
        log.info("往来单位档案 - 更新主档成功, archiveId: {}", before.getId());
    }

    /**
     * 为首次新建且编码留空的往来单位分配平台统一编号，并核对同身份有效编码不碰撞。
     *
     * <p>执行流程：步骤一 -> 校验身份非空 ->
     * 步骤二 -> 最多尝试 5 次调用 BizNoUtil.generateOrderNo 生成带 PF/PS 前缀的 18 位编号 ->
     * 步骤三 -> 查询同身份未删除档案核对未碰撞即返回，耗尽次数则记录错误并抛异常。</p>
     *
     * @param type 可信业务身份枚举
     * @return 同身份未占用的 18 位业务编码
     */
    @Override
    public String generateCode(PartnerArchiveEnum type) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "generateCode", "null");
        }
        // 在最大重试上限内申请平台统一编号，排除与历史手工录入编码碰撞的极端场景
        for (int attempt = 0; attempt < MAX_CODE_GENERATE_ATTEMPTS; attempt++) {
            String candidate = bizNoUtil.generateOrderNo(type.getOrderType());
            boolean occupied = super.lambdaQuery()
                    .eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                    .eq(PartnerArchiveEntity::getCode, candidate)
                    .exists();
            if (!occupied) {
                return candidate;
            }
        }
        throw businessError(UserErrorCode.ALREADY_EXIST, "自动生成档案编码重复，请重试", "generateCode", type.name());
    }

    /**
     * 读取指定往来单位入口生效的配置条件及已确认的导入模板契约。
     *
     * <p>执行流程：步骤一 -> 校验身份非空 ->
     * 步骤二 -> 通过 ConfigService 读取多语言与供应商重名开关（未配置默认关闭） ->
     * 步骤三 -> 固定关闭供应商证书、分类无导入，并按身份组装模板版本与列序后返回。</p>
     *
     * @param type     可信业务身份枚举
     * @param category 是否为分类树入口
     * @return 页面生效配置视图
     */
    @Override
    public PartnerConfigurationVO queryConfiguration(PartnerArchiveEnum type, boolean category) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "queryConfiguration", "null");
        }
        // 经平台系统参数服务动态读取运行开关，不向业务接口回传原始参数文本
        boolean useIntl = readSwitchConfig(CONFIG_KEY_USE_INTL);
        boolean allowDuplicateName = !category && type == PartnerArchiveEnum.SUPPLIER
                && readSwitchConfig(CONFIG_KEY_SUPPLIER_ALLOW_DUPLICATE_NAME);

        PartnerConfigurationVO configuration = new PartnerConfigurationVO();
        // 分类入口无自动发号与 Excel 导入；档案入口固定启用平台 PF/PS 留空自动编号
        configuration.setAutoCodeEnabled(!category);
        configuration.setAllowDuplicateName(allowDuplicateName);
        configuration.setUseIntl(useIntl);
        // 本期定案不启用供应商证书表，固定返回 false
        configuration.setCertificateEnabled(Boolean.FALSE);
        if (category) {
            configuration.setImportEnabled(Boolean.FALSE);
            configuration.setTranslationImportEnabled(Boolean.FALSE);
            configuration.setImportTemplateVersion(null);
            configuration.setImportColumns(List.of());
            configuration.setImportRequiredColumns(List.of());
            configuration.setTranslationTemplateVersion(null);
            configuration.setTranslationColumns(List.of());
            configuration.setTranslationRequiredColumns(List.of());
            return configuration;
        }

        // 档案入口启用已确认的固定列模板
        configuration.setImportEnabled(Boolean.TRUE);
        if (type == PartnerArchiveEnum.FACTORY) {
            configuration.setTranslationImportEnabled(Boolean.FALSE);
            configuration.setImportTemplateVersion(FACTORY_IMPORT_TEMPLATE_VERSION);
            configuration.setImportColumns(FACTORY_IMPORT_COLUMNS);
            configuration.setImportRequiredColumns(FACTORY_IMPORT_REQUIRED_COLUMNS);
            configuration.setTranslationTemplateVersion(null);
            configuration.setTranslationColumns(List.of());
            configuration.setTranslationRequiredColumns(List.of());
            return configuration;
        }

        configuration.setImportTemplateVersion(SUPPLIER_IMPORT_TEMPLATE_VERSION);
        configuration.setImportColumns(SUPPLIER_IMPORT_COLUMNS);
        configuration.setImportRequiredColumns(SUPPLIER_IMPORT_REQUIRED_COLUMNS);
        configuration.setTranslationImportEnabled(useIntl);
        if (useIntl) {
            configuration.setTranslationTemplateVersion(SUPPLIER_TRANSLATION_TEMPLATE_VERSION);
            configuration.setTranslationColumns(SUPPLIER_TRANSLATION_COLUMNS);
            configuration.setTranslationRequiredColumns(SUPPLIER_TRANSLATION_REQUIRED_COLUMNS);
        } else {
            configuration.setTranslationTemplateVersion(null);
            configuration.setTranslationColumns(List.of());
            configuration.setTranslationRequiredColumns(List.of());
        }
        return configuration;
    }

    /**
     * 按可信身份与档案主键分页查询受控操作摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验参数并复核当前会话 ->
     * 步骤二 -> 核实目标档案存在且归属当前可信身份 ->
     * 步骤三 -> 复制查询参数并强制覆盖 businessType 与 targetDataId，通过 queryByTarget 仅查询摘要列 ->
     * 步骤四 -> 按 systemUser.realName 查看权限裁剪操作人姓名并返回受控分页结果。</p>
     *
     * @param type  可信业务身份枚举
     * @param id    目标档案主键标识
     * @param query 分页及筛选参数
     * @return 受控操作日志分页结果
     */
    @Override
    public PageResult<PartnerLogVO> queryLogs(PartnerArchiveEnum type, Long id, DataChangeLogQueryDTO query) {
        if (type == null || id == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "日志查询定位参数不能为空", "queryLogs", String.valueOf(id));
        }
        // 读取受控日志前先复核当前会话有效性
        RequestUtil.verifyCurrentSession();
        // 严格核验目标档案存在且属于当前可信身份，阻止跨身份窥探另一身份日志
        boolean exists = super.lambdaQuery()
                .select(PartnerArchiveEntity::getId)
                .eq(PartnerArchiveEntity::getId, id)
                .eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "往来单位档案不存在或不可访问", "queryLogs", String.valueOf(id));
        }

        // 构造隔离查询对象，强制用可信身份业务码与真实目标主键覆盖前端传入值
        DataChangeLogQueryDTO safeQuery = new DataChangeLogQueryDTO();
        if (query != null) {
            safeQuery.setPageNum(query.getPageNum());
            safeQuery.setPageSize(query.getPageSize());
            safeQuery.setSearchCount(query.getSearchCount());
            safeQuery.setKeywords(query.getKeywords());
            safeQuery.setOperatorUserId(query.getOperatorUserId());
            safeQuery.setOperatorUserName(query.getOperatorUserName());
            safeQuery.setChangeAction(query.getChangeAction());
            safeQuery.setSourceType(query.getSourceType());
            safeQuery.setStartDate(query.getStartDate());
            safeQuery.setEndDate(query.getEndDate());
        }
        safeQuery.setBusinessType(type.getAuditBusinessType().getValue());
        safeQuery.setTargetDataId(id);

        // 执行受控摘要分页查询，SQL 层不读取字段明细与前后原始快照
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        // 核对操作人姓名查看权（复用 systemUser.realName），无权时清空姓名
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_REAL_NAME);
        List<PartnerLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            PartnerLogVO vo = new PartnerLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            // 仅输出安全摘要文案，不含原始字段内容或快照
            vo.setChangeSummary(StringUtils.isNotBlank(item.getChangeSummary()) ? item.getChangeSummary() : item.getOperation());
            vo.setOperatorUserId(item.getOperatorUserId());
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 按对象键逐个检查往来单位档案私有文件的访问权限；普通文件不受影响，混入任一受限键整体拒绝。
     *
     * <p>执行流程：步骤一 -> 空白入参直接返回交由下游沿用原错误契约 ->
     * 步骤二 -> 按逗号逐键拆分、规范化并拦截涉及档案私有目录的路径穿越 ->
     * 步骤三 -> 非档案私有目录键跳过；命中私有目录键时复核会话、查文件记录并反查真实档案绑定 ->
     * 步骤四 -> 未绑定临时文件仅限上传本人；已绑定文件核验归属身份操作权及具体字段查看权，任一受限键无权则整体拒绝。</p>
     *
     * @param fileKeys 单个文件对象键或逗号分隔的多个对象键
     */
    @Override
    public void checkFileAccess(String fileKeys) {
        if (StringUtils.isBlank(fileKeys)) {
            return;
        }
        // 与 FileServiceImpl.getUrl 保持一致的逗号分隔解析规则，逐键校验防止混入受限键绕过
        List<String> rawKeys = StrUtil.split(fileKeys, StringConst.SEPARATOR);
        // 标记本次请求是否已执行过会话复核，避免多键重复复核
        boolean sessionVerified = false;
        for (String rawKey : rawKeys) {
            if (StringUtils.isBlank(rawKey)) {
                continue;
            }
            String normalizedKey = normalizeFileKey(rawKey);
            // 拦截指向档案私有目录的相对路径穿越企图
            if (normalizedKey.contains("..") && normalizedKey.contains("partner/archive")) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该档案文件", "checkFileAccess", normalizedKey);
            }
            // 普通公共或支撑目录文件保持原有契约，不做额外拦截
            if (!FileFolderTypeEnum.isPartnerArchiveKey(normalizedKey)) {
                continue;
            }
            if (!sessionVerified) {
                // 首次命中受控档案私有键时复核当前会话有效性
                RequestUtil.verifyCurrentSession();
                sessionVerified = true;
            }
            // 逐个受控私有键执行真实归属、操作权及对应字段查看权校验
            checkSinglePartnerFileKey(normalizedKey);
        }
    }

    /**
     * 校验待绑定文件是否属于档案私有目录、归属上传人或已绑定当前档案的目标字段。
     *
     * <p>执行流程：步骤一 -> 校验文件 ID 非空且目标字段属于允许绑定的白名单字段 ->
     * 步骤二 -> 通过 {@code selectByIdForUpdate} 锁定未删除文件行并核实严格归属 PARTNER_ARCHIVE 目录 ->
     * 步骤三 -> 若已绑定当前档案同一目标字段则放行 ->
     * 步骤四 -> 否则若曾被其他记录绑定则拒绝；未绑定临时文件仅限当前上传人本人绑定。</p>
     *
     * @param fileId    公共文件主键标识
     * @param archiveId 当前编辑的档案主键标识；新建场景为 {@code null}
     * @param fieldCode 目标文件字段标识
     */
    @Override
    public void verifyBinding(Long fileId, Long archiveId, String fieldCode) {
        if (fileId == null || fieldCode == null || !BINDABLE_FILE_FIELDS.contains(fieldCode)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "文件绑定参数不合法", "verifyBinding", String.valueOf(fileId));
        }
        // 绑定前先锁定未删除文件行，串行化同一临时文件的并发归属检查，不采信客户端传入的 businessId
        FileEntity file = fileDao.selectByIdForUpdate(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.PARTNER_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isPartnerArchiveKey(file.getFileKey())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "目标文件不存在或不属于往来单位档案目录",
                    "verifyBinding", String.valueOf(fileId));
        }
        // 编辑场景下文件已绑定当前档案同一目标字段时允许继续保留引用
        if (archiveId != null && isBoundToArchiveField(fileId, archiveId, fieldCode)) {
            return;
        }
        // 已绑定到其他档案、其他字段或已删记录的文件严禁跨档挪用
        if (super.baseMapper.hasAnyFileBinding(fileId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "该文件已绑定其他记录，不能重复绑定",
                    "verifyBinding", String.valueOf(fileId));
        }
        // 未绑定的临时文件仅限上传人本人绑定到档案，防止盗用他人刚上传的私有文件
        Long currentUserId = RequestUtil.getRequestUserId();
        if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的临时文件",
                    "verifyBinding", String.valueOf(fileId));
        }
    }

    /**
     * 查询单个档案的有效分类 ID 有序列表。
     *
     * <p>执行流程：步骤一 -> 档案主键为空返回空列表 ->
     * 步骤二 -> 按 sortOrder 升序、主键升序查询有效关系行并提取分类 ID 列表。</p>
     *
     * @param archiveId 档案主键标识
     * @return 按选择顺序排列的有效分类 ID 列表
     */
    @Override
    public List<Long> queryCategoryIds(Long archiveId) {
        if (archiveId == null) {
            return List.of();
        }
        // 按选择顺序升序读取当前档案有效分类关联
        List<PartnerArchiveCategoryEntity> rows = partnerArchiveCategoryDao.selectList(
                Wrappers.<PartnerArchiveCategoryEntity>lambdaQuery()
                        .select(PartnerArchiveCategoryEntity::getCategoryId)
                        .eq(PartnerArchiveCategoryEntity::getArchiveId, archiveId)
                        .orderByAsc(PartnerArchiveCategoryEntity::getSortOrder)
                        .orderByAsc(PartnerArchiveCategoryEntity::getId));
        List<Long> result = new ArrayList<>(rows.size());
        for (PartnerArchiveCategoryEntity row : rows) {
            result.add(row.getCategoryId());
        }
        return result;
    }

    /**
     * 批量查询多个档案各自有序的有效分类 ID 映射。
     *
     * <p>执行流程：步骤一 -> 主键集合为空返回空映射 ->
     * 步骤二 -> 单次 IN 查询全部有效关系行并按 archiveId 分组保序返回。</p>
     *
     * @param archiveIds 档案主键集合
     * @return 按档案主键索引的有序分类 ID 映射
     */
    @Override
    public Map<Long, List<Long>> queryCategoryIdMap(Collection<Long> archiveIds) {
        if (archiveIds == null || archiveIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 批量单次查询全部有效分类关系，按档案主键和选择顺序排序避免 N+1 查询
        List<PartnerArchiveCategoryEntity> rows = partnerArchiveCategoryDao.selectList(
                Wrappers.<PartnerArchiveCategoryEntity>lambdaQuery()
                        .select(PartnerArchiveCategoryEntity::getArchiveId, PartnerArchiveCategoryEntity::getCategoryId)
                        .in(PartnerArchiveCategoryEntity::getArchiveId, archiveIds)
                        .orderByAsc(PartnerArchiveCategoryEntity::getArchiveId)
                        .orderByAsc(PartnerArchiveCategoryEntity::getSortOrder)
                        .orderByAsc(PartnerArchiveCategoryEntity::getId));
        Map<Long, List<Long>> grouped = new LinkedHashMap<>();
        for (PartnerArchiveCategoryEntity row : rows) {
            grouped.computeIfAbsent(row.getArchiveId(), ignored -> new ArrayList<>()).add(row.getCategoryId());
        }
        return grouped;
    }

    /**
     * 基于范围锁定读结果校验同身份下名称及供应商启用记录非空简称唯一性。
     *
     * <p>执行流程：步骤一 -> 校验待检目标及身份合法 ->
     * 步骤二 -> 若为供应商且允许重名则直接放行 ->
     * 步骤三 -> 遍历同身份已锁定有效档案（排除自身），拦截重名及供应商启用记录非空简称重复。</p>
     *
     * @param lockedRows         经 {@link #lockIdentityRange(PartnerArchiveEnum)} 锁定的同身份有效档案
     * @param candidate          待校验的目标档案实体
     * @param allowDuplicateName 供应商是否允许重名
     */
    @Override
    public void validateUniqueNameAndShortName(List<PartnerArchiveEntity> lockedRows,
                                               PartnerArchiveEntity candidate,
                                               boolean allowDuplicateName) {
        if (candidate == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "待校验档案不能为空", "validateUniqueName", "null");
        }
        PartnerArchiveEnum type = PartnerArchiveEnum.fromValue(candidate.getArchiveType());
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不合法", "validateUniqueName",
                    String.valueOf(candidate.getArchiveType()));
        }
        // 仅供应商且配置允许重名时跳过名称与启用简称查重；加工厂恒校验名称唯一
        if (type == PartnerArchiveEnum.SUPPLIER && allowDuplicateName) {
            return;
        }
        if (lockedRows == null || lockedRows.isEmpty()) {
            return;
        }
        String candidateName = StringUtils.trimToNull(candidate.getName());
        String candidateShortName = StringUtils.trimToNull(candidate.getShortName());
        Long excludeId = candidate.getId();
        for (PartnerArchiveEntity existing : lockedRows) {
            if (existing == null || Objects.equals(existing.getId(), excludeId)) {
                continue;
            }
            // 同身份下名称不可与其他有效档案重复
            if (candidateName != null && candidateName.equals(StringUtils.trimToNull(existing.getName()))) {
                throw businessError(UserErrorCode.ALREADY_EXIST, type.getDesc() + "名称已存在",
                        "validateUniqueName", type.name());
            }
            // 供应商未允许重名时，非空简称不得与同身份其他启用中供应商简称重复
            if (type == PartnerArchiveEnum.SUPPLIER
                    && candidateShortName != null
                    && Objects.equals(existing.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)
                    && candidateShortName.equals(StringUtils.trimToNull(existing.getShortName()))) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "供应商简称与已启用供应商重复",
                        "validateUniqueShortName", type.name());
            }
        }
    }

    /**
     * 校验单个或同批供应商启用后的名称唯一性。
     *
     * <p>执行流程：允许重名时直接返回 -> 否则一次锁定同身份范围，复查名称和已启用简称 ->
     * 收集待启用的非空简称，同批发生冲突时拒绝整笔操作。</p>
     *
     * @param supplierIds 本次已锁定并经授权的待启用供应商主键
     * @throws BusinessException 当前范围或同批目标存在重名冲突
     */
    @Override
    public void validateSupplierEnable(Set<Long> supplierIds) {
        // 启用不变更名称，允许供应商重名时无须额外锁定其他档案。
        if (readSwitchConfig(CONFIG_KEY_SUPPLIER_ALLOW_DUPLICATE_NAME)) {
            return;
        }
        // 与新建、改名、来源核准共用同一范围锁，不能按页面快照或申请时状态判断现在是否已被占用。
        List<PartnerArchiveEntity> rows = lockIdentityRange(PartnerArchiveEnum.SUPPLIER);
        // 待启用行在数据库中均为停用，常规查重尚看不到它们互相占用的简称。
        Set<String> enablingShortNames = new HashSet<>();
        for (PartnerArchiveEntity candidate : rows) {
            // 只检查本次目标，其他历史重复记录不应阻碍无关供应商启用。
            if (!supplierIds.contains(candidate.getId())) {
                continue;
            }
            // 沿用建档时的自身排除、名称及当前启用简称规则。
            validateUniqueNameAndShortName(rows, candidate, false);
            // 空白简称可由多家供应商共用，非空简称以去除首尾空格后的值为准。
            String shortName = StringUtils.trimToNull(candidate.getShortName());
            if (shortName != null && !enablingShortNames.add(shortName)) {
                // 拒绝整批操作且不在错误信息或日志中披露未授权的档案资料。
                throw businessError(UserErrorCode.ALREADY_EXIST, "本次启用的供应商中有重复简称，请修改后再启用",
                        "validateSupplierEnable", String.valueOf(supplierIds.size()));
            }
        }
    }

    /**
     * 按槽位（{@code slot}）合并并校验其他联系人列表，逐项核验字段权限并保留历史空位。
     *
     * <p>执行流程：步骤一 -> 未提交 incoming 时保留现有联系人按 slot 升序副本 ->
     * 步骤二 -> 核验槽位查看权，无权直接抛出 NO_PERMISSION ->
     * 步骤三 -> 索引现有槽位、校验传入槽位正整数且不重复，并在增删槽位时核验槽位修改权 ->
     * 步骤四 -> 逐槽位按子属性提交痕迹与修改权合并值、校验长度并保留历史空位顺序返回。</p>
     *
     * @param type       可信业务身份枚举
     * @param existing   数据库中当前保存的其他联系人列表
     * @param incoming   本次提交的其他联系人列表；{@code null} 表示未提交
     * @param createMode 是否为新建场景
     * @return 按 slot 升序排列的合并后联系人列表
     */
    @Override
    public List<PartnerContactBO> mergeContacts(PartnerArchiveEnum type,
                                                List<PartnerContactBO> existing,
                                                List<PartnerContactBO> incoming,
                                                boolean createMode) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "mergeContacts", "null");
        }
        // 未提交其他联系人列表时保留原值（新建默认空列表）
        if (incoming == null) {
            return copySortedContacts(createMode ? null : existing);
        }
        String resource = type.getFieldResourceCode();
        // 无联系人位置查看权时禁止提交任何其他联系人子项
        if (!fieldAccess.canView(resource, FIELD_OTHER_CONTACT_SLOT)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少其他联系人查看权限，无法编辑联系人",
                    "mergeContacts", resource);
        }
        // 按原始 slot 建立现有联系人索引
        Map<Integer, PartnerContactBO> existingBySlot = new LinkedHashMap<>();
        if (!createMode && existing != null) {
            for (PartnerContactBO item : existing) {
                if (item != null && item.getSlot() != null) {
                    existingBySlot.put(item.getSlot(), item.copy());
                }
            }
        }
        // 校验本次提交的全部联系人 slot 合法且不重复，按原 slot 建索引
        Map<Integer, PartnerContactBO> incomingBySlot = new LinkedHashMap<>();
        for (PartnerContactBO item : incoming) {
            if (item == null || item.getSlot() == null || item.getSlot() < 1) {
                throw businessError(UserErrorCode.PARAM_ERROR, "其他联系人位置必须为正整数",
                        "mergeContacts", resource);
            }
            if (incomingBySlot.putIfAbsent(item.getSlot(), item) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "其他联系人位置不能重复：" + item.getSlot(),
                        "mergeContacts", resource);
            }
        }

        // 检查是否发生新增槽位或移除既有槽位；若发生结构变更须核验槽位修改权
        boolean canEditSlot = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_SLOT);
        for (Integer incomingSlot : incomingBySlot.keySet()) {
            if (!existingBySlot.containsKey(incomingSlot) && !canEditSlot) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少其他联系人位置修改权限，无法新增或调整位置",
                        "mergeContacts", resource);
            }
        }
        for (Integer existingSlot : existingBySlot.keySet()) {
            if (!incomingBySlot.containsKey(existingSlot) && !canEditSlot) {
                throw businessError(UserErrorCode.NO_PERMISSION, "缺少其他联系人位置修改权限，无法删除已有位置",
                        "mergeContacts", resource);
            }
        }

        // 预先读取各子属性修改权，逐槽位按提交痕迹合并并校验长度
        boolean canEditName = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_NAME);
        boolean canEditPhone = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_PHONE);
        boolean canEditEmail = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_EMAIL);
        boolean canEditPosition = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_POSITION);
        boolean canEditRemark = fieldAccess.canEdit(resource, FIELD_OTHER_CONTACT_REMARK);

        List<PartnerContactBO> mergedList = new ArrayList<>(incomingBySlot.size());
        for (Map.Entry<Integer, PartnerContactBO> entry : incomingBySlot.entrySet()) {
            Integer slot = entry.getKey();
            PartnerContactBO submitted = entry.getValue();
            PartnerContactBO base = existingBySlot.get(slot);
            // 构造当前槽位的合并目标，保留原有 slot 编号而不压缩历史空位
            PartnerContactBO target = base == null ? new PartnerContactBO() : base.copy();
            target.setSlot(slot);

            // 按提交痕迹与子属性修改权逐项合并，无权或未提交子项保留原值
            target.setName(resolveContactField(submitted.getName(), target.getName(), CONTACT_NAME_MAX_LENGTH,
                    canEditName && (createMode || submitted.hasSubmitted(PartnerContactBO.PROP_NAME)), "联系人姓名"));
            target.setPhone(resolveContactField(submitted.getPhone(), target.getPhone(), CONTACT_PHONE_MAX_LENGTH,
                    canEditPhone && (createMode || submitted.hasSubmitted(PartnerContactBO.PROP_PHONE)), "联系人电话"));
            target.setEmail(resolveContactField(submitted.getEmail(), target.getEmail(), CONTACT_EMAIL_MAX_LENGTH,
                    canEditEmail && (createMode || submitted.hasSubmitted(PartnerContactBO.PROP_EMAIL)), "联系人邮箱"));
            target.setPosition(resolveContactField(submitted.getPosition(), target.getPosition(), CONTACT_POSITION_MAX_LENGTH,
                    canEditPosition && (createMode || submitted.hasSubmitted(PartnerContactBO.PROP_POSITION)), "联系人职务"));
            target.setRemark(resolveContactField(submitted.getRemark(), target.getRemark(), CONTACT_REMARK_MAX_LENGTH,
                    canEditRemark && (createMode || submitted.hasSubmitted(PartnerContactBO.PROP_REMARK)), "联系人备注"));

            // 若该槽位合并后全部业务内容为空，仅在有权调整槽位或本就是新空项时丢弃该空槽
            if (target.isContentBlank()) {
                if (base != null && !canEditSlot) {
                    throw businessError(UserErrorCode.NO_PERMISSION, "缺少其他联系人位置修改权限，无法移除联系人位置",
                            "mergeContacts", resource);
                }
                continue;
            }
            mergedList.add(target.copy());
        }
        // 持久化前按 slot 严格升序排列，保持原位号不重排
        mergedList.sort(Comparator.comparing(PartnerContactBO::getSlot));
        return mergedList;
    }

    /**
     * 按当前请求字段查看权限裁剪其他联系人列表，不修改原列表对象。
     *
     * <p>执行流程：步骤一 -> 校验身份与槽位查看权，无权返回 null ->
     * 步骤二 -> 输入为空返回空列表 ->
     * 步骤三 -> 逐条构造独立副本并仅保留当前具备查看权的子属性后按 slot 升序返回。</p>
     *
     * @param type     可信业务身份枚举
     * @param contacts 原始联系人列表
     * @return 无位置查看权返回 {@code null}；否则返回可见字段副本列表
     */
    @Override
    public List<PartnerContactBO> filterVisibleContacts(PartnerArchiveEnum type, List<PartnerContactBO> contacts) {
        if (type == null) {
            return null;
        }
        String resource = type.getFieldResourceCode();
        // 无位置查看权时整体省略其他联系人集合，不泄露空位与条数
        if (!fieldAccess.canView(resource, FIELD_OTHER_CONTACT_SLOT)) {
            return null;
        }
        if (contacts == null || contacts.isEmpty()) {
            return List.of();
        }
        boolean canViewName = fieldAccess.canView(resource, FIELD_OTHER_CONTACT_NAME);
        boolean canViewPhone = fieldAccess.canView(resource, FIELD_OTHER_CONTACT_PHONE);
        boolean canViewEmail = fieldAccess.canView(resource, FIELD_OTHER_CONTACT_EMAIL);
        boolean canViewPosition = fieldAccess.canView(resource, FIELD_OTHER_CONTACT_POSITION);
        boolean canViewRemark = fieldAccess.canView(resource, FIELD_OTHER_CONTACT_REMARK);

        List<PartnerContactBO> visible = new ArrayList<>(contacts.size());
        for (PartnerContactBO source : contacts) {
            if (source == null || source.getSlot() == null) {
                continue;
            }
            PartnerContactBO item = new PartnerContactBO();
            item.setSlot(source.getSlot());
            if (canViewName) {
                item.setName(source.getName());
            }
            if (canViewPhone) {
                item.setPhone(source.getPhone());
            }
            if (canViewEmail) {
                item.setEmail(source.getEmail());
            }
            if (canViewPosition) {
                item.setPosition(source.getPosition());
            }
            if (canViewRemark) {
                item.setRemark(source.getRemark());
            }
            visible.add(item);
        }
        visible.sort(Comparator.comparing(PartnerContactBO::getSlot));
        return visible;
    }

    /**
     * 在当前事务提交后向平台审计通道投递往来单位档案数据变更事件，事务回滚时不投递。
     *
     * <p>执行流程：步骤一 -> 校验必填身份、档案 ID、动作与操作名称 ->
     * 步骤二 -> 提取或构造审计上下文与受控变更摘要（不附带原始快照） ->
     * 步骤三 -> 处于活跃事务时注册 afterCommit 回调投递，无事务时直接投递。</p>
     *
     * @param type      可信业务身份枚举
     * @param archiveId 目标档案主键标识
     * @param action    变更动作枚举
     * @param operation 受控中文操作名称
     * @param fields    安全字段变更项列表，可为空
     */
    @Override
    public void publishBatchAuditEvent(PartnerArchiveEnum type,
                                       Long archiveId,
                                       DataChangeLogActionEnum action,
                                       String operation,
                                       List<AuditFieldChange> fields) {
        if (type == null || archiveId == null || action == null || StringUtils.isBlank(operation)) {
            return;
        }
        // 复用当前请求冻结的审计上下文；非 HTTP 链路时基于当前认证用户构造最小上下文
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            RequestUser user = RequestUtil.getRequestUser();
            context = AuditContext.builder()
                    .requestId(UUID.randomUUID().toString())
                    .userId(user == null ? null : user.getUserId())
                    .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue())
                    .userName(user == null ? null : user.getUserName())
                    .occurTime(DateUtil.now())
                    .clientIp(user == null ? null : user.getIp())
                    .userAgent(user == null ? null : user.getUserAgent())
                    .build();
        }
        List<AuditFieldChange> safeFields = fields == null ? List.of() : List.copyOf(fields);
        // 变更摘要仅含受控操作名称与字段计数，不拼接任何敏感或无权字段值
        String summary = safeFields.isEmpty() ? operation : operation + "，变更字段 " + safeFields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                archiveId,
                type.getAuditBusinessType().getValue(),
                action.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                safeFields
        );
        // 仅在活跃事务真正提交后才向异步通道投递，保证事务回滚绝不记录成功日志
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditEventPublisher.publish(event);
                }
            });
            return;
        }
        auditEventPublisher.publish(event);
    }

    /**
     * 校验单个往来单位私有文件对象键的归属、操作权与字段查看权。
     *
     * <p>执行流程：步骤一 -> 查文件记录并校验归属 PARTNER_ARCHIVE 目录 ->
     * 步骤二 -> 反查有效档案归属 -> 无有效归属时检查是否曾绑定，纯临时文件仅限上传人本人 ->
     * 步骤三 -> 有有效归属时逐一核对图片位、供应商主附件与供应商附件行的操作权和字段查看权，全部无权则拒绝。</p>
     *
     * @param normalizedKey 已规范化、归属 PARTNER_ARCHIVE 目录的对象键
     */
    private void checkSinglePartnerFileKey(String normalizedKey) {
        // 必须命中有效文件记录且目录严格为 PARTNER_ARCHIVE，阻止探测不存在或非本目录文件
        FileVO fileVO = fileDao.getByFileKey(normalizedKey);
        if (fileVO == null || !FileFolderTypeEnum.PARTNER_ARCHIVE.equalsValue(fileVO.getFolderType())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该档案文件", "checkFileAccess", normalizedKey);
        }
        Long fileId = fileVO.getId();
        // 变更单影像属于独立单据，不能凭档案查看权或原上传人身份读取。
        if (accountReviews.getObject().checkEvidence(fileId)) return;
        // 已绑定的准入证照依申请或当前档案授权，不再视为上传人临时文件。
        if (profiles.getObject().checkFile(fileId)) return;
        // 按真实数据库关联反查有效档案归属，不信任 file.business_id
        List<PartnerArchiveEntity> owners = super.baseMapper.findFileOwners(fileId);
        if (owners == null || owners.isEmpty()) {
            // 曾绑定过历史已删档案或未开放协议/变更附件的文件不再按临时文件放行
            if (super.baseMapper.hasAnyFileBinding(fileId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该档案文件", "checkFileAccess", String.valueOf(fileId));
            }
            // 未绑定临时文件仅限上传人本人访问
            FileEntity fileEntity = fileDao.selectById(fileId);
            Long currentUserId = RequestUtil.getRequestUserId();
            if (fileEntity == null || currentUserId == null || !Objects.equals(fileEntity.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "临时上传文件仅限本人访问", "checkFileAccess", String.valueOf(fileId));
            }
            return;
        }

        // 反查供应商主附件与附件列表的真实有效归属集合，供逐项核权
        Set<Long> mainAttachmentOwners = toIdSet(super.baseMapper.findSupplierMainAttachmentOwners(fileId));
        Set<Long> attachmentListOwners = toIdSet(super.baseMapper.findSupplierAttachmentListOwners(fileId));

        for (PartnerArchiveEntity owner : owners) {
            PartnerArchiveEnum ownerType = PartnerArchiveEnum.fromValue(owner.getArchiveType());
            if (ownerType == null) {
                continue;
            }
            // 校验三张基本图片的档案查看操作权与对应具体图片位字段查看权
            if (canAccessArchiveField(ownerType, owner.getImageFileId1(), fileId, FIELD_IMAGE_FILE_ID_1)
                    || canAccessArchiveField(ownerType, owner.getImageFileId2(), fileId, FIELD_IMAGE_FILE_ID_2)
                    || canAccessArchiveField(ownerType, owner.getImageFileId3(), fileId, FIELD_IMAGE_FILE_ID_3)) {
                return;
            }
            // 校验供应商基本资料主附件的操作权与字段查看权
            if (ownerType == PartnerArchiveEnum.SUPPLIER
                    && mainAttachmentOwners.contains(owner.getId())
                    && hasAnyOperationPermission(ownerType.getQueryPermission(), ownerType.getDetailPermission())
                    && fieldAccess.canView(ownerType.getFieldResourceCode(), FIELD_ATTACHMENT_FILE_ID)) {
                return;
            }
            // 校验供应商附件列表行的附件查询操作权、页签权与文件字段查看权
            if (ownerType == PartnerArchiveEnum.SUPPLIER
                    && attachmentListOwners.contains(owner.getId())
                    && hasOperationPermission(ownerType.getAttachmentQueryPermission())
                    && hasOperationPermission(ownerType.getAttachmentListPermission())
                    && fieldAccess.canView(RESOURCE_SUPPLIER_ATTACHMENT, FIELD_SUPPLIER_ATTACHMENT_FILE_ID)) {
                return;
            }
        }
        throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该档案文件", "checkFileAccess", String.valueOf(fileId));
    }

    /**
     * 判断当前用户是否可通过指定档案图片位访问目标文件。
     *
     * <p>执行流程：步骤一 -> 核对图片位文件 ID 匹配目标文件 ->
     * 步骤二 -> 同时校验所属身份操作权及该具体图片位字段查看权。</p>
     *
     * @param ownerType   档案身份枚举
     * @param slotFileId  当前档案该图片位保存的文件 ID
     * @param targetId    待访问文件 ID
     * @param fieldCode   具体图片位字段标识
     * @return 有权通过该位置访问返回 {@code true}
     */
    private boolean canAccessArchiveField(PartnerArchiveEnum ownerType, Long slotFileId, Long targetId, String fieldCode) {
        return Objects.equals(slotFileId, targetId)
                && hasAnyOperationPermission(ownerType.getQueryPermission(), ownerType.getDetailPermission())
                && fieldAccess.canView(ownerType.getFieldResourceCode(), fieldCode);
    }

    /**
     * 判断指定文件是否已有效绑定在指定档案的目标字段上。
     *
     * <p>执行流程：步骤一 -> 按字段码分别查询主表图片位、供应商主附件或供应商附件列表 ->
     * 步骤二 -> 核对目标档案 ID 命中并返回结果。</p>
     *
     * @param fileId    文件主键标识
     * @param archiveId 目标档案主键标识
     * @param fieldCode 目标字段标识
     * @return 已合法绑定当前档案目标字段返回 {@code true}
     */
    private boolean isBoundToArchiveField(Long fileId, Long archiveId, String fieldCode) {
        if (FIELD_ATTACHMENT_FILE_ID.equals(fieldCode)) {
            return toIdSet(super.baseMapper.findSupplierMainAttachmentOwners(fileId)).contains(archiveId);
        }
        if (FIELD_SUPPLIER_ATTACHMENT_FILE_ID.equals(fieldCode)) {
            return toIdSet(super.baseMapper.findSupplierAttachmentListOwners(fileId)).contains(archiveId);
        }
        List<PartnerArchiveEntity> owners = super.baseMapper.findFileOwners(fileId);
        if (owners == null) {
            return false;
        }
        for (PartnerArchiveEntity owner : owners) {
            if (!Objects.equals(owner.getId(), archiveId)) {
                continue;
            }
            if (FIELD_IMAGE_FILE_ID_1.equals(fieldCode) && Objects.equals(owner.getImageFileId1(), fileId)) {
                return true;
            }
            if (FIELD_IMAGE_FILE_ID_2.equals(fieldCode) && Objects.equals(owner.getImageFileId2(), fileId)) {
                return true;
            }
            if (FIELD_IMAGE_FILE_ID_3.equals(fieldCode) && Objects.equals(owner.getImageFileId3(), fileId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断当前请求用户是否具备任一指定操作权限码。
     *
     * <p>执行流程：步骤一 -> 逐个委托 {@link #hasOperationPermission(String)} 校验，任一命中返回 true。</p>
     *
     * @param permissions 候选操作权限码列表
     * @return 具备至少一个操作权返回 {@code true}
     */
    private boolean hasAnyOperationPermission(String... permissions) {
        for (String permission : permissions) {
            if (hasOperationPermission(permission)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断当前请求用户是否具备指定操作权限码（超级管理员默认放行，普通用户与当前请求权限快照同源校验）。
     *
     * <p>执行流程：步骤一 -> 权限码为空返回 false ->
     * 步骤二 -> 超级管理员返回 true ->
     * 步骤三 -> 读取当前请求有效权限快照并检查 permissionList 是否包含目标权限码。</p>
     *
     * @param permissionCode 目标操作权限码
     * @return 具备权限返回 {@code true}
     */
    private boolean hasOperationPermission(String permissionCode) {
        if (StringUtils.isBlank(permissionCode)) {
            return false;
        }
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /**
     * 规范化并校验主档实体的必填项、互斥项、合法范围与非空 JSON 集合。
     *
     * <p>执行流程：步骤一 -> 去除编码与名称首尾空白并校验非空 ->
     * 步骤二 -> 校验付款方式字典 ID 与未匹配原名互斥、开票标志与启停状态合法 ->
     * 步骤三 -> 规范化各 JSON 数组字段确保非空且按首次出现顺序去重。</p>
     *
     * @param entity 待规范化校验的主档实体
     */
    private void normalizeAndValidateArchive(PartnerArchiveEntity entity) {
        String code = StringUtils.trimToNull(entity.getCode());
        if (code == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案编码不能为空", "validateArchive", "code");
        }
        entity.setCode(code);

        String name = StringUtils.trimToNull(entity.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案名称不能为空", "validateArchive", "name");
        }
        entity.setName(name);

        // 付款方式字典 ID 与未匹配历史原名严格互斥，不能同时非空
        if (entity.getPayTypeId() != null && StringUtils.isNotBlank(entity.getPayTypeName())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "付款方式字典项与原名不能同时赋值", "validateArchive", "payType");
        }
        if (entity.getIsInvoice() != null
                && entity.getIsInvoice() != PartnerArchiveEnum.FLAG_NO
                && entity.getIsInvoice() != PartnerArchiveEnum.FLAG_YES) {
            throw businessError(UserErrorCode.PARAM_ERROR, "是否开票取值不合法", "validateArchive", "isInvoice");
        }
        if (entity.getStatus() != null
                && entity.getStatus() != PartnerArchiveEnum.STATUS_DISABLED
                && entity.getStatus() != PartnerArchiveEnum.STATUS_ENABLED) {
            throw businessError(UserErrorCode.PARAM_ERROR, "启停状态取值不合法", "validateArchive", "status");
        }

        // JSON 集合列声明为 NOT NULL，统一规范化为非空去重有序集合
        entity.setOtherContacts(copySortedContacts(entity.getOtherContacts()));
        entity.setOrderCompanyIds(deduplicateIds(entity.getOrderCompanyIds()));
        entity.setPcRoleIds(deduplicateIds(entity.getPcRoleIds()));
        entity.setMobileRoleIds(deduplicateIds(entity.getMobileRoleIds()));
    }

    /**
     * 对比主档可变业务列差异，将非空变更写入更新实体、将显式置空列追加到更新条件器。
     *
     * <p>执行流程：步骤一 -> 逐列比较原值与目标值（小数按数值语义比较） ->
     * 步骤二 -> 有变化时非空写实体、空值写 Wrapper.set(..., null) ->
     * 步骤三 -> 返回是否存在任意主表字段变化。</p>
     *
     * @param before  锁定读取的数据库原值
     * @param after   合并后的目标值
     * @param target  承载非空更新字段的更新实体
     * @param wrapper 承载显式置空列与定位条件的更新包装器
     * @return 存在任意主表字段变更返回 {@code true}
     */
    private boolean collectArchiveChanges(PartnerArchiveEntity before,
                                          PartnerArchiveEntity after,
                                          PartnerArchiveEntity target,
                                          LambdaUpdateWrapper<PartnerArchiveEntity> wrapper) {
        // 逐列收集发生变化的字段：非空写入更新实体，空值在 Wrapper 中显式置 NULL
        boolean changed = false;
        changed |= applyDiff(before.getCode(), after.getCode(), PartnerArchiveEntity::getCode, target::setCode, wrapper);
        changed |= applyDiff(before.getExternalCode(), after.getExternalCode(), PartnerArchiveEntity::getExternalCode, target::setExternalCode, wrapper);
        changed |= applyDiff(before.getErpId(), after.getErpId(), PartnerArchiveEntity::getErpId, target::setErpId, wrapper);
        changed |= applyDiff(before.getErpSubsidiaryId(), after.getErpSubsidiaryId(), PartnerArchiveEntity::getErpSubsidiaryId, target::setErpSubsidiaryId, wrapper);
        // 来源企业与原档案键仅在创建时绑定，专用同步也只能更新原绑定的状态和依据。本地停用由独立启停流程写入。
        changed |= applyDiff(before.getExternalMode(), after.getExternalMode(), PartnerArchiveEntity::getExternalMode, target::setExternalMode, wrapper);
        changed |= applyDiff(before.getExternalBasis(), after.getExternalBasis(), PartnerArchiveEntity::getExternalBasis, target::setExternalBasis, wrapper);
        changed |= applyDiff(before.getName(), after.getName(), PartnerArchiveEntity::getName, target::setName, wrapper);
        changed |= applyDiff(before.getShortName(), after.getShortName(), PartnerArchiveEntity::getShortName, target::setShortName, wrapper);
        changed |= applyDiff(before.getEmail(), after.getEmail(), PartnerArchiveEntity::getEmail, target::setEmail, wrapper);
        changed |= applyDiff(before.getContactName(), after.getContactName(), PartnerArchiveEntity::getContactName, target::setContactName, wrapper);
        changed |= applyDiff(before.getContactPhone(), after.getContactPhone(), PartnerArchiveEntity::getContactPhone, target::setContactPhone, wrapper);
        changed |= applyDiff(before.getContactEmail(), after.getContactEmail(), PartnerArchiveEntity::getContactEmail, target::setContactEmail, wrapper);
        changed |= applyDiff(before.getContactPosition(), after.getContactPosition(), PartnerArchiveEntity::getContactPosition, target::setContactPosition, wrapper);
        changed |= applyDiff(before.getContactRemark(), after.getContactRemark(), PartnerArchiveEntity::getContactRemark, target::setContactRemark, wrapper);
        changed |= applyDiff(before.getOtherContacts(), after.getOtherContacts(), PartnerArchiveEntity::getOtherContacts, target::setOtherContacts, wrapper);
        changed |= applyDiff(before.getAddress(), after.getAddress(), PartnerArchiveEntity::getAddress, target::setAddress, wrapper);
        changed |= applyDiff(before.getOtherAddress(), after.getOtherAddress(), PartnerArchiveEntity::getOtherAddress, target::setOtherAddress, wrapper);
        changed |= applyDiff(before.getWechat(), after.getWechat(), PartnerArchiveEntity::getWechat, target::setWechat, wrapper);
        changed |= applyDiff(before.getQq(), after.getQq(), PartnerArchiveEntity::getQq, target::setQq, wrapper);
        changed |= applyDiff(before.getCreditCode(), after.getCreditCode(), PartnerArchiveEntity::getCreditCode, target::setCreditCode, wrapper);
        changed |= applyDiff(before.getFax(), after.getFax(), PartnerArchiveEntity::getFax, target::setFax, wrapper);
        changed |= applyDiff(before.getPayee(), after.getPayee(), PartnerArchiveEntity::getPayee, target::setPayee, wrapper);
        changed |= applyDiff(before.getPayTypeName(), after.getPayTypeName(), PartnerArchiveEntity::getPayTypeName, target::setPayTypeName, wrapper);
        changed |= applyDiff(before.getPayTypeId(), after.getPayTypeId(), PartnerArchiveEntity::getPayTypeId, target::setPayTypeId, wrapper);
        changed |= applyDecimalDiff(before.getDiscountRate(), after.getDiscountRate(), PartnerArchiveEntity::getDiscountRate, target::setDiscountRate, wrapper);
        changed |= applyDiff(before.getBankName1(), after.getBankName1(), PartnerArchiveEntity::getBankName1, target::setBankName1, wrapper);
        changed |= applyDiff(before.getBankAccount1(), after.getBankAccount1(), PartnerArchiveEntity::getBankAccount1, target::setBankAccount1, wrapper);
        changed |= applyDiff(before.getBankAccount2(), after.getBankAccount2(), PartnerArchiveEntity::getBankAccount2, target::setBankAccount2, wrapper);
        changed |= applyDiff(before.getInvoiceTypeId(), after.getInvoiceTypeId(), PartnerArchiveEntity::getInvoiceTypeId, target::setInvoiceTypeId, wrapper);
        changed |= applyDecimalDiff(before.getInvoiceTax(), after.getInvoiceTax(), PartnerArchiveEntity::getInvoiceTax, target::setInvoiceTax, wrapper);
        changed |= applyDiff(before.getAlipayAccount(), after.getAlipayAccount(), PartnerArchiveEntity::getAlipayAccount, target::setAlipayAccount, wrapper);
        changed |= applyDiff(before.getCovenantId(), after.getCovenantId(), PartnerArchiveEntity::getCovenantId, target::setCovenantId, wrapper);
        changed |= applyDiff(before.getCountryId(), after.getCountryId(), PartnerArchiveEntity::getCountryId, target::setCountryId, wrapper);
        changed |= applyDiff(before.getTrade(), after.getTrade(), PartnerArchiveEntity::getTrade, target::setTrade, wrapper);
        changed |= applyDiff(before.getPayTaxType(), after.getPayTaxType(), PartnerArchiveEntity::getPayTaxType, target::setPayTaxType, wrapper);
        changed |= applyDiff(before.getVatRegNumber(), after.getVatRegNumber(), PartnerArchiveEntity::getVatRegNumber, target::setVatRegNumber, wrapper);
        changed |= applyDiff(before.getIsInvoice(), after.getIsInvoice(), PartnerArchiveEntity::getIsInvoice, target::setIsInvoice, wrapper);
        changed |= applyDiff(before.getCurrencyId(), after.getCurrencyId(), PartnerArchiveEntity::getCurrencyId, target::setCurrencyId, wrapper);
        changed |= applyDiff(before.getCurrencyName(), after.getCurrencyName(), PartnerArchiveEntity::getCurrencyName, target::setCurrencyName, wrapper);
        changed |= applyDecimalDiff(before.getTaxRate(), after.getTaxRate(), PartnerArchiveEntity::getTaxRate, target::setTaxRate, wrapper);
        changed |= applyDecimalDiff(before.getExchangeRate(), after.getExchangeRate(), PartnerArchiveEntity::getExchangeRate, target::setExchangeRate, wrapper);
        changed |= applyDiff(before.getOrderCompanyIds(), after.getOrderCompanyIds(), PartnerArchiveEntity::getOrderCompanyIds, target::setOrderCompanyIds, wrapper);
        changed |= applyDiff(before.getImageFileId1(), after.getImageFileId1(), PartnerArchiveEntity::getImageFileId1, target::setImageFileId1, wrapper);
        changed |= applyDiff(before.getImageFileId2(), after.getImageFileId2(), PartnerArchiveEntity::getImageFileId2, target::setImageFileId2, wrapper);
        changed |= applyDiff(before.getImageFileId3(), after.getImageFileId3(), PartnerArchiveEntity::getImageFileId3, target::setImageFileId3, wrapper);
        changed |= applyDiff(before.getPcRoleIds(), after.getPcRoleIds(), PartnerArchiveEntity::getPcRoleIds, target::setPcRoleIds, wrapper);
        changed |= applyDiff(before.getMobileRoleIds(), after.getMobileRoleIds(), PartnerArchiveEntity::getMobileRoleIds, target::setMobileRoleIds, wrapper);
        changed |= applyDiff(before.getExtendStr1(), after.getExtendStr1(), PartnerArchiveEntity::getExtendStr1, target::setExtendStr1, wrapper);
        changed |= applyDiff(before.getExtendStr2(), after.getExtendStr2(), PartnerArchiveEntity::getExtendStr2, target::setExtendStr2, wrapper);
        changed |= applyDiff(before.getExtendStr3(), after.getExtendStr3(), PartnerArchiveEntity::getExtendStr3, target::setExtendStr3, wrapper);
        changed |= applyDiff(before.getRemark(), after.getRemark(), PartnerArchiveEntity::getRemark, target::setRemark, wrapper);
        changed |= applyDiff(before.getStatus(), after.getStatus(), PartnerArchiveEntity::getStatus, target::setStatus, wrapper);
        return changed;
    }

    /**
     * 比较单个普通属性的变更并分别写入更新实体或显式置空条件。
     *
     * <p>执行流程：步骤一 -> 值相等时返回 false ->
     * 步骤二 -> 新值非空写入实体，新值为空在 Wrapper 显式置 NULL 并返回 true。</p>
     *
     * @param oldValue 原值
     * @param newValue 目标值
     * @param column   实体列 Lambda 引用
     * @param setter   目标更新实体写入回调
     * @param wrapper  更新条件包装器
     * @param <V>      属性类型
     * @return 是否发生变更
     */
    private <V> boolean applyDiff(V oldValue,
                                  V newValue,
                                  SFunction<PartnerArchiveEntity, V> column,
                                  Consumer<V> setter,
                                  LambdaUpdateWrapper<PartnerArchiveEntity> wrapper) {
        if (Objects.equals(oldValue, newValue)) {
            return false;
        }
        if (newValue == null) {
            // 可空字段显式置 NULL 必须追加到 Wrapper，配合带实体更新生效
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
        return true;
    }

    /**
     * 按数值语义比较 BigDecimal 属性的变更，避免不同标度（如 13.00 与 13.0000）引发无效写库。
     *
     * <p>执行流程：步骤一 -> 同空或 compareTo 为 0 时返回 false ->
     * 步骤二 -> 否则按非空写实体或空值显式置 NULL 并返回 true。</p>
     *
     * @param oldValue 原数值
     * @param newValue 目标数值
     * @param column   实体列 Lambda 引用
     * @param setter   目标更新实体写入回调
     * @param wrapper  更新条件包装器
     * @return 是否发生数值变更
     */
    private boolean applyDecimalDiff(BigDecimal oldValue,
                                     BigDecimal newValue,
                                     SFunction<PartnerArchiveEntity, BigDecimal> column,
                                     Consumer<BigDecimal> setter,
                                     LambdaUpdateWrapper<PartnerArchiveEntity> wrapper) {
        if (oldValue == null && newValue == null) {
            return false;
        }
        if (oldValue != null && newValue != null && oldValue.compareTo(newValue) == 0) {
            return false;
        }
        if (newValue == null) {
            // 数值列显式清空时通过 Wrapper 置 NULL，避免被实体更新策略忽略
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
        return true;
    }

    /**
     * 锁定并核验目标分类全部有效且归属当前档案身份。
     *
     * <p>执行流程：步骤一 -> 调用 DAO 按主键升序锁定同身份有效分类 ->
     * 步骤二 -> 核对锁定数量与目标去重数量一致，缺失或跨身份则抛出业务异常。</p>
     *
     * @param type        可信档案身份枚举
     * @param categoryIds 去重后的非空分类主键列表
     */
    private void lockAndValidateCategories(PartnerArchiveEnum type, List<Long> categoryIds) {
        // 与分类删除操作共用 partner_category 行锁，阻止并发删分类时产生悬空引用
        List<Long> validIds = super.baseMapper.lockValidCategoryIds(type.getValue(), categoryIds);
        if (validIds == null || validIds.size() != categoryIds.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选分类不存在、已删除或不属于当前档案类型",
                    "lockAndValidateCategories", type.name());
        }
    }

    /**
     * 判断当前有效分类顺序列表与目标分类顺序列表是否存在任何差异。
     *
     * <p>执行流程：步骤一 -> 从已锁定全量关系行筛选有效行并按 sortOrder 升序排序 ->
     * 步骤二 -> 与目标有序分类列表逐项比对返回是否存在差异。</p>
     *
     * @param lockedRelations 已锁定的全部关系行（含已删除行）
     * @param targetIds       去重保序后的目标分类 ID 列表
     * @return 存在增删或顺序变化返回 {@code true}
     */
    private boolean hasCategoryChanges(List<PartnerArchiveCategoryEntity> lockedRelations, List<Long> targetIds) {
        List<PartnerArchiveCategoryEntity> active = new ArrayList<>();
        if (lockedRelations != null) {
            for (PartnerArchiveCategoryEntity row : lockedRelations) {
                if (DeletedEnum.NOT_DELETED.equalsValue(row.getDeleted())) {
                    active.add(row);
                }
            }
        }
        active.sort(Comparator.comparing(PartnerArchiveCategoryEntity::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(PartnerArchiveCategoryEntity::getId));
        if (active.size() != targetIds.size()) {
            return true;
        }
        for (int index = 0; index < targetIds.size(); index++) {
            PartnerArchiveCategoryEntity row = active.get(index);
            if (!Objects.equals(row.getCategoryId(), targetIds.get(index))
                    || !Objects.equals(row.getSortOrder(), index + 1)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将档案多选分类关系同步至目标有序列表：移除项逻辑删除，历史软删原键直接恢复，现存项仅顺序变化时更新，新增项插入。
     *
     * <p>执行流程：步骤一 -> 按 categoryId 索引已锁定的全部关系行 ->
     * 步骤二 -> 对不在目标集合中的有效行执行逻辑删除 ->
     * 步骤三 -> 按目标顺序从 1 连续遍历：已软删原键调用 restoreArchiveCategory 恢复，已有效且顺序变化按旧版本更新，不存在则新增。</p>
     *
     * @param archiveId       档案主键标识
     * @param lockedRelations 已锁定的全部历史与有效关系行
     * @param targetIds       去重保序后的目标分类 ID 列表
     */
    private void syncCategories(Long archiveId,
                                List<PartnerArchiveCategoryEntity> lockedRelations,
                                List<Long> targetIds) {
        Map<Long, PartnerArchiveCategoryEntity> existingByCategory = new HashMap<>();
        if (lockedRelations != null) {
            for (PartnerArchiveCategoryEntity row : lockedRelations) {
                existingByCategory.put(row.getCategoryId(), row);
            }
        }
        Set<Long> targetSet = new HashSet<>(targetIds);
        // 1. 移除不再选中的有效分类关系
        for (PartnerArchiveCategoryEntity existing : existingByCategory.values()) {
            if (DeletedEnum.NOT_DELETED.equalsValue(existing.getDeleted()) && !targetSet.contains(existing.getCategoryId())) {
                int removed = partnerArchiveCategoryDao.deleteById(existing.getId());
                if (removed != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案分类关系已变更，请刷新后重试",
                            "syncCategories", String.valueOf(archiveId));
                }
            }
        }
        // 2. 按首次选择顺序从 1 连续同步目标分类（软删原键原地恢复，避免 uk_archive_category 冲突）
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (int index = 0; index < targetIds.size(); index++) {
            Long categoryId = targetIds.get(index);
            int sortOrder = index + 1;
            PartnerArchiveCategoryEntity existing = existingByCategory.get(categoryId);
            if (existing == null) {
                PartnerArchiveCategoryEntity created = new PartnerArchiveCategoryEntity();
                created.setArchiveId(archiveId);
                created.setCategoryId(categoryId);
                created.setSortOrder(sortOrder);
                created.setVersion(0);
                created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                partnerArchiveCategoryDao.insert(created);
            } else if (DeletedEnum.DELETED.equalsValue(existing.getDeleted())) {
                // 恢复原软删键并按旧版本号推进乐观锁
                int restored = super.baseMapper.restoreArchiveCategory(
                        existing.getId(), sortOrder, existing.getVersion(), operatorId, now);
                if (restored != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案分类关系已变更，请刷新后重试",
                            "restoreArchiveCategory", String.valueOf(archiveId));
                }
            } else if (!Objects.equals(existing.getSortOrder(), sortOrder)) {
                // 已存在且顺序变化时带旧版本号更新顺序号
                PartnerArchiveCategoryEntity updateRow = new PartnerArchiveCategoryEntity();
                updateRow.setId(existing.getId());
                updateRow.setSortOrder(sortOrder);
                updateRow.setVersion(existing.getVersion());
                int updated = partnerArchiveCategoryDao.updateById(updateRow);
                if (updated != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "档案分类关系已变更，请刷新后重试",
                            "updateArchiveCategory", String.valueOf(archiveId));
                }
            }
        }
    }

    /**
     * 解析单个联系人子属性的合并结果，按是否允许生效与最大长度约束输出最终值。
     *
     * <p>执行流程：步骤一 -> 无需覆写时直接返回原值 ->
     * 步骤二 -> 去除首尾空白并校验最大字符长度 -> 步骤三 -> 返回规范化后的新值。</p>
     *
     * @param rawValue      本次提交的原始文本值
     * @param existingValue 数据库中原有文本值
     * @param maxLength     最大允许字符长度
     * @param shouldApply   是否具备修改权且已在本次提交中触达
     * @param label         中文属性名称（仅用于参数错误提示）
     * @return 合并后的最终属性值
     */
    private String resolveContactField(String rawValue,
                                       String existingValue,
                                       int maxLength,
                                       boolean shouldApply,
                                       String label) {
        if (!shouldApply) {
            return existingValue;
        }
        String normalized = StringUtils.trimToNull(rawValue);
        if (normalized != null && normalized.length() > maxLength) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "长度不能超过 " + maxLength + " 个字符",
                    "mergeContacts", label);
        }
        return normalized;
    }

    /**
     * 通过系统配置服务读取布尔开关参数，未配置或空白时默认关闭。
     *
     * <p>执行流程：步骤一 -> 调用 ConfigService.getConfig 读取配置对象 ->
     * 步骤二 -> 配置值为 "1" 或忽略大小写为 "true" 时返回 true，其余返回 false。</p>
     *
     * @param configKey 系统参数键名
     * @return 配置开启返回 {@code true}，否则返回 {@code false}
     */
    private boolean readSwitchConfig(String configKey) {
        ConfigVO config = configService.getConfig(configKey);
        if (config == null || StringUtils.isBlank(config.getConfigValue())) {
            return false;
        }
        String value = config.getConfigValue().trim();
        return CONFIG_SWITCH_ONE.equals(value) || CONFIG_SWITCH_TRUE.equalsIgnoreCase(value);
    }

    /**
     * 规范化文件对象键：去除首尾空白、反斜杠转为正斜杠并剥离前导斜杠。
     *
     * <p>执行流程：步骤一 -> 替换分隔符并循环移除前导斜杠后返回。</p>
     *
     * @param rawKey 原始对象键
     * @return 规范化后的对象键
     */
    private static String normalizeFileKey(String rawKey) {
        String normalized = rawKey.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    /**
     * 按首次出现顺序对主键列表去重并过滤空元素。
     *
     * <p>执行流程：步骤一 -> 空列表返回空不可变列表 ->
     * 步骤二 -> 经 LinkedHashSet 去重保序后返回新列表。</p>
     *
     * @param ids 原始主键列表
     * @return 去重保序后的非空主键列表
     */
    private static List<Long> deduplicateIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>(ids.size());
        for (Long id : ids) {
            if (id != null) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    /**
     * 将可空主键列表转换为哈希集合以便 O(1) 归属判断。
     *
     * <p>执行流程：步骤一 -> 列表为空返回空集合，否则包装为 HashSet 返回。</p>
     *
     * @param ids 主键列表
     * @return 非空主键集合
     */
    private static Set<Long> toIdSet(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptySet();
        }
        return new HashSet<>(ids);
    }

    /**
     * 复制联系人列表并按原始 slot 升序排序，不修改调用方传入列表。
     *
     * <p>执行流程：步骤一 -> 列表为空返回空列表 ->
     * 步骤二 -> 逐项复制非空元素并按 slot 升序排序后返回。</p>
     *
     * @param source 原始联系人列表
     * @return 独立有序副本列表
     */
    private static List<PartnerContactBO> copySortedContacts(List<PartnerContactBO> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        List<PartnerContactBO> copy = new ArrayList<>(source.size());
        for (PartnerContactBO item : source) {
            if (item != null) {
                copy.add(item.copy());
            }
        }
        copy.sort(Comparator.comparing(PartnerContactBO::getSlot, Comparator.nullsLast(Integer::compareTo)));
        return copy;
    }

    /**
     * 构造带规范错误日志的业务异常（日志仅输出单个安全定位参数，绝不输出敏感字段值）。
     *
     * <p>执行流程：步骤一 -> 创建 BusinessException ->
     * 步骤二 -> 按项目日志规范打印 error 级别日志并返回异常。</p>
     *
     * @param code      项目统一错误码
     * @param message   面向调用方的安全业务提示
     * @param action    当前业务动作名称
     * @param targetKey 单个安全定位参数值
     * @return 已记录错误日志的业务异常实例
     */
    private BusinessException businessError(UserErrorCode code, String message, String action, String targetKey) {
        BusinessException exception = new BusinessException(code, message);
        log.error("往来单位档案 - {}, target: {}", action, targetKey, exception);
        return exception;
    }
    /** 资料页和两类原档统一复核准入字段的可见性。 */
    @Override
    public boolean canViewAdmission(PartnerArchiveEnum type) {
        return type != null && hasOperationPermission(type.getQueryPermission())
                && hasOperationPermission("srm:profile:query") && fieldAccess.canView("srmProfile", "archiveType")
                && fieldAccess.canView("srmProfile", "admitted");
    }

    /** 先复核两端入口及字段权限，再仅按本页档案主键批量读取公司共享准入记录，不涉及按部门隔离的审批申请。 */
    @Override
    public Map<Long, Boolean> admissionStates(PartnerArchiveEnum type, Collection<Long> archiveIds) {
        // 与准入页的身份及字段检查保持一致，不向无权者返回可推断的真假值。
        if (archiveIds.isEmpty() || !canViewAdmission(type)) {
            return Map.of();
        }
        // 仅已获权且出现在当前页的档案可标记为未准入。
        Map<Long, Boolean> result = new HashMap<>();
        archiveIds.forEach(id -> result.put(id, false));
        // 复用准入服务，只取关联键，不加载联系方式、证照或审批记录。
        profiles.getObject().list(Wrappers.lambdaQuery(ProfileEntity.class)
                .select(ProfileEntity::getArchiveId).in(ProfileEntity::getArchiveId, archiveIds))
                .forEach(row -> result.replace(row.getArchiveId(), true));
        return result;
    }

    /** 只核对流程是否占用档案，详情不用加锁，也不对外投影准入记录。 */
    @Override
    public boolean allowsIdentityEdit(Long archiveId) {
        return archiveId != null && !profiles.getObject().exists(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getArchiveId, archiveId));
    }

    /** 先获得主档行锁 -> 以当前读确认尚未准入 -> 保护旧入口。 */
    @Override
    public void requireUnmanaged(Long archiveId) {
        if (super.baseMapper.admitted(archiveId) != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已准入档案禁止改码或改变供货类型，启停请走供方准入与变更",
                    "requireUnmanaged", String.valueOf(archiveId));
        }
    }
}
