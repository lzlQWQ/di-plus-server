package com.diluxue.diplus.boot.module.business.partner.archive.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import org.apache.commons.lang3.StringUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 往来单位共用档案核心服务接口。
 *
 * <p>集中封装加工厂与供应商共用的身份锁、主表与分类关系事务写入、平台统一自动编号、
 * 企业运行配置读取、受控操作日志摘要查询、私有文件访问与绑定授权校验、
 * 联系人按槽位合并过滤及批量审计提交后投递能力，供分类、账户、加工厂与供应商模块复用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerArchiveService extends IService<PartnerArchiveEntity> {

    /**
     * 判断当前写入上下文。先核对绑定的应用身份 -> 身份缺失时仍按请求入口识别开放调用。
     *
     * @return 应用自身、代办或开放入口调用时为 true
     */
    static boolean isOpenRequest() {
        // 与下游操作授权一致，代办人员保留应用身份，入口异常时按开放请求处理。
        return RequestUtil.getOpenAccount() != null || RequestUtil.getInterfaceEntry() == ApiEntryEnum.OPEN_API;
    }

    /**
     * 普通业务接口的来源隔离。校验服务端来源标记 -> 识别开放应用账户或开放入口 -> 返回是否拦截。
     * 本地仍由调用方复核操作、字段、状态和范围。来源应用的专用同步单独校验归属与来源版本。
     *
     * @param external 从数据库或可信业务投影读取的外部来源标记
     * @return 开放入口改写外部档案时为 true，应用身份缺失也不能降级为本地调用
     */
    static boolean blocksOpenWrite(boolean external) {
        // 平台专用身份不能用普通写入口跳过来源绑定和版本检查。
        return external && isOpenRequest();
    }

    /**
     * 兼容旧下发数据。检查企业与原记录标识 -> 任一非空即按外部来源核对普通接口。
     *
     * @param sourceTenantId 来源企业标识
     * @param sourceId 来源记录标识
     * @return 当前应用不能经普通入口写入该记录时为 true
     */
    static boolean blocksOpenWrite(String sourceTenantId, String sourceId) {
        // 兼容仅保存单边来源标识的历史资料。
        return blocksOpenWrite(!StringUtils.isAllBlank(sourceTenantId, sourceId));
    }

    /**
     * 识别往来单位来源。检查接入状态及历史来源键 -> 仅对开放平台普通写入实施来源隔离。
     *
     * @param archive 服务端获取的往来单位记录
     * @return 当前应用不能经普通入口改写该主档时为 true
     */
    static boolean blocksOpenWrite(PartnerArchiveEntity archive) {
        // 即使历史数据缺失来源键，也不得由普通开放接口接管外部供应商。
        return archive.getExternalMode() != null ? isOpenRequest()
                : blocksOpenWrite(archive.getSourceTenantId(), archive.getSourceId());
    }

    /**
     * 核验启用资格。未设外部接入状态沿用原流程 -> 已接入须获物料或采购资格，其他状态拒绝启用。
     *
     * @param archive 已锁定的原始主档
     * @return 允许继续校验本地启用条件时为 true，不代表已授予启用权
     */
    static boolean allowsEnable(PartnerArchiveEntity archive) {
        // 本地停用允许经授权后解除，来源撤回或暂停仍不可由本地启用。
        String mode = archive.getExternalMode();
        // 只接受已登记的业务资格，未知状态禁止启用。
        return mode == null || ExternalSupplierMode.MATERIAL.equalsValue(mode) || ExternalSupplierMode.PURCHASE.equalsValue(mode);
    }

    /**
     * 本地启停动作同步维护本地限制。非接入档案跳过该列 -> 启用清除限制，停用或清退设为受限。
     *
     * @param archive 已锁定原档，仅按外部接入标记区分
     * @param newStatus 业务校验后的启停状态
     * @return 接入档案应写的本地标记，其他档案返回 null 交由实体局部更新保留原值
     */
    static Integer localDisabled(PartnerArchiveEntity archive, Integer newStatus) {
        // 本地档案和旧下发档案不使用本地限制列。
        if (archive.getExternalMode() == null) {
            return null;
        }
        return newStatus == PartnerArchiveEnum.STATUS_ENABLED ? PartnerArchiveEnum.FLAG_NO : PartnerArchiveEnum.FLAG_YES;
    }

    /** 往来单位当前公司共享，业务引用另需查询及名称权限，加工厂还需编码权限。 */
    boolean canReference(PartnerArchiveEnum type);

    /** 绑定前锁定真实身份、校验启用状态并读取可信名称。 */
    String referenceName(PartnerArchiveEnum type, Long id);

    /** 物料和供应商地址允许关联仅获物料使用权的外部供方，不可据此下采购单。 */
    String referenceMaterialSupplier(Long id);

    /** 系统参数键：供应商是否允许重名，未配置默认关闭。 */
    String CONFIG_KEY_SUPPLIER_ALLOW_DUPLICATE_NAME = "partner.supplier.allow_duplicate_name";

    /** 系统参数键：是否启用往来单位多语言，未配置默认关闭。 */
    String CONFIG_KEY_USE_INTL = "partner.use_intl";

    /** 供应商附件列表字段权限资源标识。 */
    String RESOURCE_SUPPLIER_ATTACHMENT = "partnerSupplierAttachment";

    /** 员工姓名字段权限来源资源标识。 */
    String RESOURCE_SYSTEM_USER = "systemUser";

    /** 员工姓名字段权限来源字段标识。 */
    String FIELD_SYSTEM_USER_REAL_NAME = "realName";

    /** 主表基本图片一字段标识。 */
    String FIELD_IMAGE_FILE_ID_1 = "imageFileId1";

    /** 主表基本图片二字段标识。 */
    String FIELD_IMAGE_FILE_ID_2 = "imageFileId2";

    /** 主表基本图片三字段标识。 */
    String FIELD_IMAGE_FILE_ID_3 = "imageFileId3";

    /** 供应商基本资料主附件字段标识。 */
    String FIELD_ATTACHMENT_FILE_ID = "attachmentFileId";

    /** 供应商附件列表文件字段标识。 */
    String FIELD_SUPPLIER_ATTACHMENT_FILE_ID = "fileId";

    /** 其他联系人字段标识：集合整体与槽位权限。 */
    String FIELD_OTHER_CONTACT_SLOT = "otherContactSlot";

    /** 其他联系人字段标识：姓名。 */
    String FIELD_OTHER_CONTACT_NAME = "otherContactName";

    /** 其他联系人字段标识：电话。 */
    String FIELD_OTHER_CONTACT_PHONE = "otherContactPhone";

    /** 其他联系人字段标识：邮箱。 */
    String FIELD_OTHER_CONTACT_EMAIL = "otherContactEmail";

    /** 其他联系人字段标识：职务。 */
    String FIELD_OTHER_CONTACT_POSITION = "otherContactPosition";

    /** 其他联系人字段标识：备注。 */
    String FIELD_OTHER_CONTACT_REMARK = "otherContactRemark";

    /**
     * 按可信身份锁定有效档案主表记录、核对单一身份扩展并校验乐观锁版本号。
     *
     * @param type    可信业务身份枚举，禁止由请求指定
     * @param id      目标档案主键标识
     * @param version 客户端提交的期望主表版本号；传 {@code null} 时仅校验存在、单一扩展与身份并加锁
     * @return 已锁定并补齐 {@code otherContacts} 的最新有效档案实体
     */
    PartnerArchiveEntity lock(PartnerArchiveEnum type, Long id, Integer version);

    /**
     * 断言目标往来单位档案不存在对侧身份的有效扩展记录，存在双重身份扩展时抛出冲突异常拒绝操作。
     *
     * @param type 可信业务身份枚举
     * @param id   目标档案主键标识
     */
    void assertSingleExtension(PartnerArchiveEnum type, Long id);

    /**
     * 校验单一身份扩展后锁定本侧有效扩展表记录并按需核对扩展版本号，供父档及下挂收款账户写入口复用。
     *
     * @param type                    可信业务身份枚举
     * @param id                      目标档案主键标识
     * @param expectedExtensionVersion 客户端提交的期望扩展表版本号；传 {@code null} 时仅校验存在并加锁
     * @return 当前已锁定的本侧扩展表版本号
     */
    Integer lockExtensionVersion(PartnerArchiveEnum type, Long id, Integer expectedExtensionVersion);

    /**
     * 在当前事务中按可信身份对有效档案执行范围锁定读（含空范围插入间隙），供名称与启用简称查重使用。
     *
     * @param type 可信业务身份枚举
     * @return 按主键升序锁定的同身份全部有效档案查重行列表
     */
    List<PartnerArchiveEntity> lockIdentityRange(PartnerArchiveEnum type);

    /**
     * 在同一事务内新增往来单位主档记录并同步多选分类顺序关系。
     *
     * @param row         待插入的主档实体（须已设定可信 {@code archiveType}、编码与名称）
     * @param categoryIds 可选的多选分类 ID 列表；为空时不写分类关系，非空时按首次出现顺序校验身份并从 1 连续编号
     * @return 新建生成的主档雪花主键 ID
     */
    Long create(PartnerArchiveEntity row, List<Long> categoryIds);

    /**
     * 在同一事务内按最新锁定原值更新往来单位主档并按需同步分类关系；仅关系变化时同步推进主表版本。
     *
     * @param before      经 {@link #lock(PartnerArchiveEnum, Long, Integer)} 锁定的最新数据库原值实体
     * @param delta       经最新原值合并后的目标主档实体（与 {@code before} 对比差异，可空字段变为 {@code null} 时显式置空）
     * @param categoryIds 目标分类 ID 列表；传 {@code null} 表示未提交并保留原关系，传空列表表示清空关系，非空按序同步并恢复软删原键
     */
    void update(PartnerArchiveEntity before, PartnerArchiveEntity delta, List<Long> categoryIds);

    /**
     * 混合编辑时合并动态字段、主档和分类变化，同一版本最多递增一次。
     * @param before 已锁定主档
     * @param delta 合并后的目标主档
     * @param categoryIds 目标分类，未提交时为空引用
     * @param extensionsChanged 调用方在本事务中已实际写入动态字段
     */
    void update(PartnerArchiveEntity before, PartnerArchiveEntity delta, List<Long> categoryIds, boolean extensionsChanged);

    /**
     * 仅服务于首次新建且编码留空时的平台统一自动编码分配，并核对不与同身份有效编码碰撞。
     *
     * @param type 可信业务身份枚举（工厂使用 PF 前缀，供应商使用 PS 前缀）
     * @return 18 位同身份未占用的业务档案编码
     */
    String generateCode(PartnerArchiveEnum type);

    /**
     * 读取指定入口生效的往来单位配置条件及已确认的导入模板契约，不回传底层系统参数原值。
     *
     * @param type     可信业务身份枚举
     * @param category 是否为分类树入口（分类入口固定不开放导入）
     * @return 当前生效的页面配置视图对象
     */
    PartnerConfigurationVO queryConfiguration(PartnerArchiveEnum type, boolean category);

    /**
     * 按可信身份与档案主键分页查询受控操作摘要日志，不透传原始快照及字段差异明细。
     *
     * @param type  可信业务身份枚举
     * @param id    目标档案主键标识
     * @param query 分页与筛选参数（内部强制覆盖 {@code businessType} 与 {@code targetDataId}）
     * @return 受控操作日志分页结果
     */
    PageResult<PartnerLogVO> queryLogs(PartnerArchiveEnum type, Long id, DataChangeLogQueryDTO query);

    /**
     * 校验当前请求对文件对象键（支持单个或逗号分隔多键）的访问权限；普通文件不受影响，
     * 任一往来单位档案私有键无权时整体拒绝。
     *
     * @param fileKeys 单个文件对象键或逗号分隔的多个对象键
     */
    void checkFileAccess(String fileKeys);

    /**
     * 校验待绑定文件是否属于档案私有目录、归属当前上传人或已绑定当前档案的目标字段，防止越权盗用他人文件。
     *
     * @param fileId    公共文件主键标识
     * @param archiveId 当前编辑的档案主键标识；新建场景传 {@code null}
     * @param fieldCode 目标文件字段标识（如 {@code imageFileId1}、{@code attachmentFileId}、{@code fileId}）
     */
    void verifyBinding(Long fileId, Long archiveId, String fieldCode);

    /**
     * 查询指定档案当前有效的分类 ID 有序列表（按选择顺序升序）。
     *
     * @param archiveId 档案主键标识
     * @return 按 {@code sort_order} 升序排列的有效分类 ID 列表
     */
    List<Long> queryCategoryIds(Long archiveId);

    /**
     * 批量查询多个档案当前有效的分类 ID 有序列表，避免分页列表组装产生 N+1 查询。
     *
     * @param archiveIds 档案主键集合
     * @return 按档案主键分组的有序分类 ID 映射
     */
    Map<Long, List<Long>> queryCategoryIdMap(Collection<Long> archiveIds);

    /**
     * 基于范围锁定读结果校验同身份下名称及供应商启用记录非空简称唯一性。
     *
     * @param lockedRows         经 {@link #lockIdentityRange(PartnerArchiveEnum)} 锁定的同身份有效档案列表
     * @param candidate          待校验的目标档案实体（须包含可信 {@code archiveType}、{@code name}、可选 {@code shortName} 及编辑时的自身 {@code id}）
     * @param allowDuplicateName 供应商是否允许重名（加工厂恒不允许重名）
     */
    void validateUniqueNameAndShortName(List<PartnerArchiveEntity> lockedRows,
                                        PartnerArchiveEntity candidate,
                                        boolean allowDuplicateName);

    /**
     * 在启用事务内按当前企业配置检查供应商名称和生效后的非空简称。
     *
     * @param supplierIds 已核对操作权、身份和版本并持有行锁的待启用供应商主键
     * @throws BusinessException 名称、已启用简称或同批简称冲突时拒绝整笔操作
     */
    void validateSupplierEnable(Set<Long> supplierIds);

    /**
     * 按槽位（{@code slot}）合并并校验其他联系人列表，逐项核对字段查看与修改权限，保留历史空位且不压缩槽位号。
     *
     * @param type       可信业务身份枚举
     * @param existing   数据库中当前保存的其他联系人列表
     * @param incoming   本次提交的其他联系人列表；传 {@code null} 表示未提交并原样保留
     * @param createMode 是否为新建档案场景
     * @return 合并、校验并按 {@code slot} 升序排列后的联系人列表
     */
    List<PartnerContactBO> mergeContacts(PartnerArchiveEnum type,
                                         List<PartnerContactBO> existing,
                                         List<PartnerContactBO> incoming,
                                         boolean createMode);

    /**
     * 按当前请求字段查看权限裁剪其他联系人展示列表，不修改入参原对象。
     *
     * @param type     可信业务身份枚举
     * @param contacts 原始联系人列表
     * @return 无位置查看权返回 {@code null}；否则返回仅含可见字段的新副本列表
     */
    List<PartnerContactBO> filterVisibleContacts(PartnerArchiveEnum type, List<PartnerContactBO> contacts);

    /**
     * 在当前事务提交后投递单条往来单位档案数据变更审计事件，供批量动作与导入逐档记账，事务回滚时不投递。
     *
     * @param type      可信业务身份枚举
     * @param archiveId 目标档案主键标识
     * @param action    数据变更动作枚举
     * @param operation 受控中文业务操作名称
     * @param fields    脱敏或安全的字段级变更项列表，可为空
     */
    void publishBatchAuditEvent(PartnerArchiveEnum type,
                                Long archiveId,
                                DataChangeLogActionEnum action,
                                String operation,
                                List<AuditFieldChange> fields);
    /** 列表和详情共用两端查询权及准入字段查看权。 */
    boolean canViewAdmission(PartnerArchiveEnum type);

    /**
     * 在已查询到的本页供应商或加工厂范围内批量补充准入状态。
     * @param type 来源档案身份
     * @param archiveIds 已按该身份过滤的公司共享档案主键
     * @return 有权查看时逐档返回状态，缺少来源、准入或字段权限时返回空映射
     */
    Map<Long, Boolean> admissionStates(PartnerArchiveEnum type, Collection<Long> archiveIds);

    /**
     * 内部计算详情的改码及供货类型编辑能力，仅在调用方已核对操作和字段修改权时调用。
     * @param archiveId 已按身份读取的有效主档编号
     * @return 档案可直接维护编码与类型时为 true，仅用于表单，提交时还需锁内复核
     */
    boolean allowsIdentityEdit(Long archiveId);

    /** 主档加锁后判断 SRM 准入状态，禁止绕过整档审批或改码。 */
    void requireUnmanaged(Long archiveId);
}
