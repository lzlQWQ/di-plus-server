package com.diluxue.diplus.boot.module.business.partner.factory.service.impl;

import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.system.design.PartnerRows;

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
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.dao.PartnerCategoryDao;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryLineDao;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryTypeDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryActionDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryExportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryLineEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryTypeService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleEntity;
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
 * 加工厂档案与生产线核心业务服务实现。
 *
 * <p>主档写入、多选分类、自动发号 PF、名称范围锁查重、联系人槽位权合并、文件绑定核验及批量审计投递
 * 均复用共用档案服务 {@link PartnerArchiveService}；加工类型锁校验复用 {@link PartnerFactoryTypeService}；
 * 本实现聚焦加工厂扩展资料、加工类型顺序关系、26 列导入单事务落库、当前页受控导出及生产线明细。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerFactoryServiceImpl extends ServiceImpl<PartnerFactoryDao, PartnerFactoryEntity>
        implements PartnerFactoryService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 单条条件更新或删除语句期望受影响的行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    /** 新建记录初始乐观锁版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** 生产线厂区名称最大字符长度。 */
    private static final int MAX_LINE_PREMISES_LENGTH = 100;

    /** 生产线组别名称最大字符长度。 */
    private static final int MAX_LINE_GROUP_LENGTH = 100;

    /** 生产线备注最大字符长度。 */
    private static final int MAX_LINE_REMARK_LENGTH = 500;

    /** 导入加工类型多值拆分正则（支持中英文逗号与分号）。 */
    private static final String IMPORT_TYPE_SPLIT_REGEX = "[,，;；]+";

    /** 导出中文拼接分隔符。 */
    private static final String EXPORT_JOIN_SEPARATOR = "、";

    /** 历史已停用关联外发工序的展示标注后缀。 */
    private static final String OUTSOURCE_DISABLED_SUFFIX = "（已停用）";

    /** 加工厂查询操作权限码（用于反查接口服务层前置验权）。 */
    private static final String PERM_FACTORY_QUERY = "partner:factory:query";

    /** 加工厂生产节点受控字段标识。 */
    private static final String FIELD_NODE_IDS = "nodeIds";

    /** 加工厂编辑新增生产节点差异属性名。 */
    private static final String FIELD_ADDED_NODE_IDS = "addedNodeIds";

    /** 加工厂编辑移除生产节点差异属性名。 */
    private static final String FIELD_REMOVED_NODE_IDS = "removedNodeIds";

    /** 生产节点名称受控字段标识。 */
    private static final String FIELD_APS_NODE_NAME = "name";

    /** 生产线新增必填受控字段标识与中文名称有序映射。 */
    private static final Map<String, String> LINE_REQUIRED_CREATE_FIELDS = createLineRequiredFieldsMap();

    private final PartnerArchiveService partnerArchiveService;
    @jakarta.annotation.Resource
    private PartnerBasicReferences basicReferences;
    private final PartnerArchiveDao partnerArchiveDao;
    private final PartnerCategoryService partnerCategoryService;
    private final PartnerCategoryDao partnerCategoryDao;
    private final PartnerFactoryTypeService partnerFactoryTypeService;
    private final PartnerFactoryTypeDao partnerFactoryTypeDao;
    private final PartnerFactoryLineDao partnerFactoryLineDao;
    private final ScheduleCapacityDao scheduleCapacityDao;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final RoleDao roleDao;
    private final FileDao fileDao;
    private final FieldAccess fieldAccess;
    private final CustomerArchiveService customerArchiveService;
    private final ProcessOutsourceDao processOutsourceDao;
    private final ApsNodeService apsNodeService;
    private final ApsNodeDao apsNodeDao;
    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 构造生产线新增必填字段有序映射，用于在缺权时按稳定顺序一次性提示。
     *
     * <p>执行流程：步骤一 -> 依次登记厂区与组别字段标识及中文名并返回。</p>
     *
     * @return 生产线必填受控字段映射
     */
    private static Map<String, String> createLineRequiredFieldsMap() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(PartnerFactoryLineAddDTO.Row.PROP_FACTORY_PREMISES, "厂区");
        fields.put(PartnerFactoryLineAddDTO.Row.PROP_GROUP_NAME, "组别");
        return fields;
    }

    /**
     * 按筛选条件、左侧加工类型或分类树、表头过滤与排序分页查询加工厂档案列表。
     *
     * <p>执行流程：步骤一 -> 构造转义后的安全查询副本并展开加工厂分类子树 ->
     * 步骤二 -> 通过 PageUtil.convert2PageQuery 校验表头白名单与实时字段查看权 ->
     * 步骤三 -> 调用 DAO 同源分页 SQL 获取主档与扩展列 ->
     * 步骤四 -> 按字段查看权批量补齐加工类型、分类、字典名称、PC 角色、三张图片、其他联系人及操作人姓名后返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 加工厂档案分页结果
     */
    @Override
    public PageResult<PartnerFactoryVO> queryPage(PartnerFactoryQueryDTO query) {
        log.info("加工厂档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 构造安全查询副本并转义 LIKE 通配符，同时展开所选分类的整棵有效子树
        PartnerFactoryQueryDTO safeQuery = prepareSafeQuery(query);
        // 统一执行表头过滤与表头排序的白名单与字段权限校验
        Page<PartnerFactoryVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 执行同源分页查询（主档与扩展内连接，分类与类型用 EXISTS 避免重复计行）
        safeQuery.prepareFilters(pageFields, "partnerFactory", query==null ? null : query.getExtensionFilter());
        List<PartnerFactoryVO> records = super.baseMapper.queryPage(page, safeQuery);
        if (!records.isEmpty()) {
            // 批量组装有序关联名称、受控图片与受控其他联系人，避免 N+1 查询
            enrichFactoryVos(records, false);
            // 以本页已获权的主档为边界，无准入查看权限时保持空值。
            var states = partnerArchiveService.admissionStates(PartnerArchiveEnum.FACTORY,
                    records.stream().map(PartnerFactoryVO::getId).toList());
            records.forEach(row -> row.setAdmitted(states.get(row.getId())));
        // 主档旧账号无论页面、关联或导出均只允许尾号。
        records.forEach(row -> {
            row.setBankAccount1(PartnerAccountService.masked(row.getBankAccount1()));
            row.setBankAccount2(PartnerAccountService.masked(row.getBankAccount2()));
            row.setAlipayAccount(PartnerAccountService.masked(row.getAlipayAccount()));
        });
        auditUsers.fillAuditNames(records, PartnerFactoryEnum.RESOURCE_FACTORY, false);
        }
        return PageUtil.convert2PageResult(page, records);
    }

    /**
     * 按主键查询单个有效加工厂档案详情（含完整受控主档、扩展、多选关系、三张图片及受控联系人）。
     *
     * <p>执行流程：步骤一 -> 校验主键非空并复核当前请求会话 ->
     * 步骤二 -> 按固定加工厂身份读取有效主档，调用 assertSingleExtension 拒绝双重扩展脏数据，再读取工厂扩展 ->
     * 步骤三 -> 合并主档与扩展，管理端按权限取当前准入状态，复用已知状态计算编辑能力 ->
     * 步骤四 -> 补齐关联名称、图片预览与受控其他联系人后返回。</p>
     *
     * @param id 加工厂档案主键 ID
     * @return 加工厂详情视图对象
     */
    @Override
    public PartnerFactoryVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工厂主键 ID 不合法", "queryDetail", String.valueOf(id));
        }
        log.info("加工厂档案 - 查询详情, factoryId: {}", id);
        // 详情读取前复核当前登录会话有效性
        RequestUtil.verifyCurrentSession();
        // 严格限定加工厂身份读取未删除主档，禁止跨身份读取供应商档案
        PartnerArchiveEntity archive = partnerArchiveService.lambdaQuery()
                .eq(PartnerArchiveEntity::getId, id)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                .one();
        if (archive == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工厂档案不存在或不可访问", "queryDetail", String.valueOf(id));
        }
        // 核验当前主档仅存在加工厂单身份扩展，拒绝同时挂有有效供应商扩展的冲突脏数据
        partnerArchiveService.assertSingleExtension(PartnerArchiveEnum.FACTORY, id);
        // 读取共用同一主键的有效加工厂扩展资料
        PartnerFactoryEntity extension = super.lambdaQuery()
                .eq(PartnerFactoryEntity::getId, id)
                .one();
        if (extension == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工厂扩展资料不存在", "queryDetail", String.valueOf(id));
        }
        // 从同一份主档及扩展生成详情，编辑能力仍按客户绑定和各字段权限独立判定。
        PartnerFactoryVO vo = assembleSingleFactoryVo(archive, extension);
        // 开放应用及其代办均沿用原详情契约，不借加工厂详情读取准入状态。
        if (!PartnerArchiveService.isOpenRequest()) {
            // 仅查已核验的本档。共用服务复核两端查询权和准入字段，无权时不查库，缺失键保持未知。
            vo.setAdmitted(partnerArchiveService.admissionStates(PartnerArchiveEnum.FACTORY, List.of(id)).get(id));
        }
        fillEditCapabilities(vo, extension);
        // 详情场景完整补齐关联名称、图片预览及受控其他联系人
        enrichFactoryVos(List.of(vo), true);
        auditUsers.fillAuditNames(List.of(vo), PartnerFactoryEnum.RESOURCE_FACTORY, true);
        // 使用已读主档上的完整联系人列表按字段查看权裁剪（保留空位）
        vo.setOtherContacts(partnerArchiveService.filterVisibleContacts(
                PartnerArchiveEnum.FACTORY, archive.getOtherContacts()));
        return vo;
    }

    /**
     * 仅按当前调用者能修改的字段给出详情编辑能力，不能用隐藏的客户或准入状态作默认值。
     *
     * @param detail 已验证身份的详情
     * @param extension 加工厂扩展，关联状态以客户主键为准
     */
    private void fillEditCapabilities(PartnerFactoryVO detail, PartnerFactoryEntity extension) {
        if (!hasOperationPermission(PartnerFactoryEnum.PERM_UPDATE)) return;
        String resource = PartnerFactoryEnum.RESOURCE_FACTORY;
        // 同步客户编码或名称需对应客户权限。具备解绑权限时还可先在表单取消绑定。
        boolean independent = extension.getCustomerId() == null || (hasOperationPermission(PartnerFactoryEnum.PERM_GEN_CUSTOMER)
                && fieldAccess.canEdit(resource, "isGenCustomer"));
        boolean canSync = !independent && hasOperationPermission(CustomerStatusEnum.PERM_UPDATE);
        if (fieldAccess.canEdit(resource, "code")) {
            boolean allowed = independent || (canSync && fieldAccess.canEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "code"));
            // 准入与改码按同一次读取判定。状态不可见时仅内部核对，不回填准入字段。
            detail.setCodeWritable(allowed && (detail.getAdmitted() == null
                    ? partnerArchiveService.allowsIdentityEdit(detail.getId()) : !detail.getAdmitted()));
        }
        if (hasOperationPermission(PartnerFactoryEnum.PERM_RENAME) && fieldAccess.canEdit(resource, "name")) {
            detail.setNameWritable(independent || (canSync && fieldAccess.canEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "name")));
        }
    }

    /**
     * 在可重复读事务内新增加工厂主档、扩展资料、多选分类与有序加工类型关系。
     *
     * <p>执行流程：步骤一 -> 校验 6 项标星必填、手工交接点范围、生产效率、字典项、角色及三张图片绑定 ->
     * 步骤二 -> 处理编码（留空自动生成 PF 编号，手填保留原码）、合并受控其他联系人并补齐排产默认值 ->
     * 步骤三 -> 在可重复读事务内加范围锁校验加工厂名称唯一，并锁定校验所选加工类型 ->
     * 步骤四 -> 委托共用档案服务写主档与多选分类，再以同一主键写加工厂扩展与加工类型关系并返回 ID。</p>
     *
     * @param input 加工厂新增请求参数
     * @return 新建加工厂档案雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新增加工厂档案"
    )
    public Long create(PartnerFactoryAddDTO input) {
        log.info("加工厂档案 - 新增加工厂, hasManualCode: {}", StringUtils.isNotBlank(input.getCode()));
        // 校验旧生产 6 项恒定标星必填（名称、简称、邮箱、主联系人、联系电话、联系地址）
        String name = normalizeRequiredText(input.getName(), "加工厂名称");
        String shortName = normalizeRequiredText(input.getShortName(), "加工厂简称");
        String email = normalizeRequiredText(input.getEmail(), "邮箱地址");
        String contactName = normalizeRequiredText(input.getContactName(), "主联系人姓名");
        String contactPhone = normalizeRequiredText(input.getContactPhone(), "主联系人电话");
        String address = normalizeRequiredText(input.getAddress(), "联系地址");

        // 编码留空时走平台 PF 自动发号；手工填码时去除首尾空白并保留原码
        ProfileServiceImpl.validateCode(input.getCode());
        String manualCode = StringUtils.trimToNull(input.getCode());
        String finalCode = manualCode != null
                ? manualCode
                : partnerArchiveService.generateCode(PartnerArchiveEnum.FACTORY);

        // 校验加工厂扩展业务规则：手工交接点仅限 2/4/7/8、生产效率 (0, 2]、字典与角色有效性
        validateManualHandoverPoint(input.getHandoverPoint(), "create");
        validateProduceEfficiency(input.getProduceEfficiency(), "create");
        validateDictionaryItem(PartnerFactoryEnum.DICT_PAY_TYPE, input.getPayTypeId(), "付款方式", "create");
        validateDictionaryItem(PartnerFactoryEnum.DICT_INVOICE_TYPE, input.getInvoiceTypeId(), "发票类型", "create");
        String produceUnitLabel = resolveProduceUnitLabel(input.getProduceUnit());
        List<Long> normalizedRoleIds = validateAndDeduplicateRoles(input.getPcRoleIds(), "create");
        // 若提交了外发工序列表（含显式空列表），校验跨模块查询权与字段查看权并核验全部为启用态外发工序
        List<Long> validProcessIds = resolveCreateOutsourceProcessIds(input);
        // 若提交了生产节点列表（含显式空列表），先核验跨模块权限并拦截重复或非法主键
        List<Long> createNodeIds = resolveCreateApsNodeIds(input);

        // 校验三张基本图片属于档案私有目录且归属当前上传人
        verifyNewImageBinding(input.getImageFileId1(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        verifyNewImageBinding(input.getImageFileId2(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        verifyNewImageBinding(input.getImageFileId3(), null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);

        // 表单新建勾选生成客户时须同时具备生成客户操作权与字段修改权（防止绕过专用授权）
        boolean wantGenCustomer = Objects.equals(input.getIsGenCustomer(), PartnerArchiveEnum.FLAG_YES);
        if (wantGenCustomer) {
            requireOperationPermission(PartnerFactoryEnum.PERM_GEN_CUSTOMER, "缺少加工厂生成客户权限", "create", "genCustomer");
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "isGenCustomer");
        }

        // 按槽位与子属性权限校验其他联系人列表（保留原位号，不压缩空位）
        List<PartnerContactBO> mergedContacts = partnerArchiveService.mergeContacts(
                PartnerArchiveEnum.FACTORY, null, input.getOtherContacts(), true);

        // 构造主档实体并固定加工厂身份与新建启用状态
        PartnerArchiveEntity archive = new PartnerArchiveEntity();
        archive.setArchiveType(PartnerArchiveEnum.FACTORY.getValue());
        archive.setCode(finalCode);
        archive.setExternalCode(StringUtils.trimToNull(input.getExternalCode()));
        archive.setName(name);
        archive.setShortName(shortName);
        archive.setEmail(email);
        archive.setContactName(contactName);
        archive.setContactPhone(contactPhone);
        archive.setContactEmail(StringUtils.trimToNull(input.getContactEmail()));
        archive.setContactPosition(StringUtils.trimToNull(input.getContactPosition()));
        archive.setContactRemark(StringUtils.trimToNull(input.getContactRemark()));
        archive.setOtherContacts(mergedContacts);
        archive.setAddress(address);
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
        archive.setIsInvoice(defaultFlag(input.getIsInvoice()));
        archive.setTaxRate(input.getTaxRate());

        archive.setImageFileId1(input.getImageFileId1());
        archive.setImageFileId2(input.getImageFileId2());
        archive.setImageFileId3(input.getImageFileId3());
        archive.setPcRoleIds(normalizedRoleIds);
        archive.setMobileRoleIds(List.of());
        archive.setExtendStr1(StringUtils.trimToNull(input.getExtendStr1()));
        archive.setExtendStr2(StringUtils.trimToNull(input.getExtendStr2()));
        archive.setExtendStr3(StringUtils.trimToNull(input.getExtendStr3()));
        archive.setRemark(StringUtils.trimToNull(input.getRemark()));
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);

        // 若新建勾选生成客户，遵循全局锁序：在加任何加工厂锁之前先无锁预探同码同名客户并排他锁行
        Set<Long> lockedCustomerIds = Collections.emptySet();
        if (wantGenCustomer) {
            Long preProbedCustomerId = customerArchiveService.findActiveIdByCodeAndName(finalCode, name);
            if (preProbedCustomerId != null) {
                lockedCustomerIds = lockCustomersInOrder(List.of(preProbedCustomerId));
            }
        }

        // 可重复读事务内对加工厂身份加范围锁校验名称唯一（加工厂恒不允许重名）
        List<PartnerArchiveEntity> lockedRange = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY);
        partnerArchiveService.validateUniqueNameAndShortName(lockedRange, archive, false);

        // 锁定并校验加工类型全部属于专管目录有效项，返回按首次选择顺序去重后的 ID 列表
        List<Long> validTypeIds = partnerFactoryTypeService.lockAndValidateTypeIds(input.getTypeIds());

        // 遵循全局无环锁序（customer -> partner_archive -> partner_factory -> aps_node -> partner_factory_node），
        // 在锁住加工厂范围后按主键升序锁住拟关联生产节点并校验有效性及当前用户可见范围
        if (!createNodeIds.isEmpty()) {
            lockAndValidateApsNodes(createNodeIds, "create", "new");
        }

        // 委托共用档案服务在当前事务落库主档与多选分类关系（内部含会话复核与编码唯一兜底）
        Long factoryId = partnerArchiveService.create(archive, input.getCategoryIds());

        // 若新建时开启生成客户，锁后通过 FOR SHARE NOWAIT 当前读穿透 RR ReadView 防并发漂移，再同事务复用或新建客户
        Long boundCustomerId = null;
        if (wantGenCustomer) {
            Long currentMatchedCustomerId = customerArchiveService.findActiveIdByCodeAndNameCurrentRead(finalCode, name);
            if (currentMatchedCustomerId != null && !lockedCustomerIds.contains(currentMatchedCustomerId)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户状态已变更，请刷新后重试",
                        "create", String.valueOf(factoryId));
            }
            boundCustomerId = customerArchiveService.bindOrGenerateForFactory(factoryId, finalCode, name, null);
        }

        // 构造共享同一主键的加工厂扩展实体，按业务默认初始化排产 7 项与后置非空 JSON 列
        PartnerFactoryEntity extension = new PartnerFactoryEntity();
        extension.setId(factoryId);
        extension.setHandoverPoint(input.getHandoverPoint());
        extension.setProduceEfficiency(input.getProduceEfficiency());
        extension.setScheduleCount(input.getScheduleCount());
        extension.setApsIdx(input.getApsIdx() == null ? 0 : input.getApsIdx());
        extension.setIsAutoAps(defaultFlag(input.getIsAutoAps()));
        extension.setSendRefuse(defaultFlag(input.getSendRefuse()));
        extension.setReturnRefuse(defaultFlag(input.getReturnRefuse()));
        extension.setIsGroupSchedule(defaultFlag(input.getIsGroupSchedule()));
        extension.setIsFactorySchedule(defaultFlag(input.getIsFactorySchedule()));
        extension.setProcessIds(validProcessIds);
        extension.setBankName2(StringUtils.trimToNull(input.getBankName2()));
        extension.setTaxNumber(StringUtils.trimToNull(input.getTaxNumber()));
        basicReferences.payment(extension, input.getPayCompanyId());
        extension.setCountryRegion(input.getCountryId() == null ? StringUtils.trimToNull(input.getCountryRegion()) : null);
        extension.setCustomerId(boundCustomerId);
        extension.setIsGenCustomer(derivedIsGenCustomer(boundCustomerId));
        extension.setDailyQty(input.getDailyQty());
        extension.setProduceUnit(produceUnitLabel);
        extension.setCpm(input.getCpm());
        extension.setOutsourceType(input.getOutsourceType());
        extension.setIsMaterial(input.getIsMaterial());
        extension.setCertificationRequire(deduplicateTexts(input.getCertificationRequire()));
        extension.setQualityRequirement(deduplicateTexts(input.getQualityRequirement()));
        extension.setWorkLineQty(input.getWorkLineQty());
        extension.setLatheOperatorQty(input.getLatheOperatorQty());
        extension.setOtherStaffQty(input.getOtherStaffQty());
        extension.setTotalStaffQty(input.getTotalStaffQty());
        extension.setVersion(INITIAL_VERSION);
        extension.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 插入共用主键的工厂扩展记录并校验持久化成功（uk_active_customer 兜底一对一唯一绑定）
        try {
            boolean extSaved = super.save(extension);
            if (!extSaved) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存加工厂扩展资料失败，请重试",
                        "create", String.valueOf(factoryId));
            }
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("加工厂档案 - 新建保存扩展触发客户绑定唯一键冲突, factoryId: {}", factoryId, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂与客户绑定关系冲突");
        }

        // 按首次选择顺序从 1 连续写入加工厂加工类型关系
        insertFactoryTypes(factoryId, validTypeIds);
        // 写入本次新建关联的加工厂生产节点关系
        if (!createNodeIds.isEmpty()) {
            insertFactoryNodes(factoryId, createNodeIds);
        }
        log.info("加工厂档案 - 新增加工厂成功, factoryId: {}", factoryId);
        var createdId = factoryId;
        pageFields.save("partnerFactory",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 在可重复读事务内编辑加工厂档案，按字段权限合并差异并同步主档、扩展、分类与加工类型关系。
     *
     * <p>执行流程：步骤一 -> 按顺序锁定主档与加工厂扩展并核对两级版本号 ->
     * 步骤二 -> 构造未脱敏原值 UpdateDTO 并调用 fieldAccess.merge 合并且校验已提交可写字段 ->
     * 步骤三 -> 校验改名权（名称或简称实际变化）、名称范围锁查重、交接点新选限制、生产效率、字典、角色与新图片绑定 ->
     * 步骤四 -> 保持存量 NULL 排产开关与未开放后置列不被改写，分别同步主档/分类与扩展/加工类型关系。</p>
     *
     * @param input 加工厂编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "修改加工厂档案"
    )
    public void update(PartnerFactoryUpdateDTO input) {
        Long factoryId = input.getId();
        log.info("加工厂档案 - 编辑加工厂, factoryId: {}", factoryId);
        // 遵循全局锁序（先 customer_archive 后 partner_archive -> partner_factory）：
        // 若本次涉及客户绑定/解绑或改码改名，先无锁预探当前绑定或候选复用客户并按主键升序锁客户行
        Set<String> submittedProps = RequestUtil.getSubmittedProperties(input);
        boolean codeSubmitted = submittedProps == null ? input.getCode() != null : isPropertySubmitted(input, "code");
        boolean nameSubmitted = submittedProps == null ? input.getName() != null : isPropertySubmitted(input, "name");
        boolean isGenSubmitted = submittedProps == null
                ? input.getIsGenCustomer() != null : isPropertySubmitted(input, "isGenCustomer");
        Set<Long> lockedCustomerIds = Collections.emptySet();
        if (codeSubmitted || nameSubmitted || isGenSubmitted) {
            List<PartnerFactoryVO> precheckList = super.baseMapper.selectBindingPrecheckByIds(List.of(factoryId));
            PartnerFactoryVO preSnap = (precheckList == null || precheckList.isEmpty()) ? null : precheckList.get(0);
            if (preSnap != null) {
                Set<Long> preLockCustomerIds = new LinkedHashSet<>();
                if (preSnap.getCustomerId() != null) {
                    preLockCustomerIds.add(preSnap.getCustomerId());
                } else if (isGenSubmitted && Objects.equals(input.getIsGenCustomer(), PartnerArchiveEnum.FLAG_YES)) {
                    String probeCode = codeSubmitted && StringUtils.isNotBlank(input.getCode())
                            ? StringUtils.trimToNull(input.getCode())
                            : StringUtils.trimToNull(preSnap.getCode());
                    String probeName = nameSubmitted && StringUtils.isNotBlank(input.getName())
                            ? StringUtils.trimToNull(input.getName())
                            : StringUtils.trimToNull(preSnap.getName());
                    if (probeCode != null && probeName != null) {
                        Long candidateCustomerId = customerArchiveService.findActiveIdByCodeAndName(probeCode, probeName);
                        if (candidateCustomerId != null) {
                            preLockCustomerIds.add(candidateCustomerId);
                        }
                    }
                }
                lockedCustomerIds = lockCustomersInOrder(preLockCustomerIds);
            }
        }

        // 严格按主档 -> 扩展顺序加行锁并核对两级乐观锁版本号
        PartnerArchiveEntity beforeArchive = partnerArchiveService.lock(
                PartnerArchiveEnum.FACTORY, factoryId, input.getVersion());
        PartnerFactoryEntity beforeExt = lockAndCheckExtension(factoryId, input.getExtensionVersion(), "update");

        // 读取当前有序分类与加工类型列表，构造与输入同类型的数据库原值 DTO 供 FieldAccess.merge 使用
        List<Long> currentCategoryIds = partnerArchiveService.queryCategoryIds(factoryId);
        List<Long> currentTypeIds = queryFactoryTypeIds(factoryId);
        PartnerFactoryUpdateDTO original = buildOriginalUpdateDto(beforeArchive, beforeExt, currentCategoryIds, currentTypeIds);
        PartnerFactoryUpdateDTO merged = fieldAccess.merge(original, input);

        // 编码与名称在全部入口（含导入）均必非空；其余 5 项表单标星字段仅在本次合法提交修改时禁止改为空白，
        // 允许对导入或历史缺项加工厂及字段受限账号执行局部编辑保存
        String nextCode = normalizeRequiredText(merged.getCode(), "加工厂编码");
        String nextName = normalizeRequiredText(merged.getName(), "加工厂名称");
        String nextShortName = normalizeEditableRequiredField(
                input, "shortName", beforeArchive.getShortName(), merged.getShortName(), "加工厂简称");
        String nextEmail = normalizeEditableRequiredField(
                input, "email", beforeArchive.getEmail(), merged.getEmail(), "邮箱地址");
        String nextContactName = normalizeEditableRequiredField(
                input, "contactName", beforeArchive.getContactName(), merged.getContactName(), "主联系人姓名");
        String nextContactPhone = normalizeEditableRequiredField(
                input, "contactPhone", beforeArchive.getContactPhone(), merged.getContactPhone(), "主联系人电话");
        String nextAddress = normalizeEditableRequiredField(
                input, "address", beforeArchive.getAddress(), merged.getAddress(), "联系地址");

        boolean codeChanged = !Objects.equals(StringUtils.trimToNull(beforeArchive.getCode()), nextCode);
        boolean nameChanged = !Objects.equals(StringUtils.trimToNull(beforeArchive.getName()), nextName);
        boolean shortNameChanged = !Objects.equals(
                StringUtils.trimToNull(beforeArchive.getShortName()), StringUtils.trimToNull(nextShortName));
        if (nameChanged || shortNameChanged) {
            // 实际修改加工厂名称或简称时额外校验改名操作权限
            requireOperationPermission(PartnerFactoryEnum.PERM_RENAME, "缺少加工厂改名权限", "update", String.valueOf(factoryId));
        }

        // 单一事实源：一律以 partner_factory.customer_id IS NOT NULL 判定当前绑定状态；
        // B02 四分支授权矩阵：表单开启或取消「是否生成客户」均须同时具备生成操作权与字段修改权
        Long beforeCustomerId = beforeExt.getCustomerId();
        int beforeIsGen = derivedIsGenCustomer(beforeCustomerId);
        int nextIsGen = merged.getIsGenCustomer() == null ? beforeIsGen : merged.getIsGenCustomer();
        boolean genFlagChanged = beforeIsGen != nextIsGen;
        if (genFlagChanged) {
            requireOperationPermission(PartnerFactoryEnum.PERM_GEN_CUSTOMER, "缺少加工厂生成客户权限", "update", String.valueOf(factoryId));
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "isGenCustomer");
        }

        // 锁后重查防并发漂移：凡需写/锁客户行但目标客户未在预锁集合内，严禁回头加锁，直接抛 30038 回滚重试
        boolean needBindCustomer = nextIsGen == PartnerArchiveEnum.FLAG_YES
                && (beforeCustomerId == null || codeChanged || nameChanged);
        boolean needUnbindCustomer = nextIsGen == PartnerArchiveEnum.FLAG_NO && beforeCustomerId != null;
        if (needBindCustomer) {
            if (beforeCustomerId != null) {
                if (!lockedCustomerIds.contains(beforeCustomerId)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户绑定状态已变更，请刷新后重试",
                            "update", String.valueOf(factoryId));
                }
            } else {
                // 锁厂后通过 FOR SHARE NOWAIT 当前读穿透 RR ReadView，防止并发新提交同码同名客户绕过漂移检测
                Long currentMatchedCustomerId = customerArchiveService.findActiveIdByCodeAndNameCurrentRead(nextCode, nextName);
                if (currentMatchedCustomerId != null && !lockedCustomerIds.contains(currentMatchedCustomerId)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户状态已变更，请刷新后重试",
                            "update", String.valueOf(factoryId));
                }
            }
        } else if (needUnbindCustomer && !lockedCustomerIds.contains(beforeCustomerId)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户绑定状态已变更，请刷新后重试",
                    "update", String.valueOf(factoryId));
        }

        // 交接点未变更时允许保留历史 1/3/5；仅当新值不同于旧值且非空时限制必须为 2/4/7/8
        Integer nextHandoverPoint = merged.getHandoverPoint();
        if (!Objects.equals(beforeExt.getHandoverPoint(), nextHandoverPoint)) {
            validateManualHandoverPoint(nextHandoverPoint, "update");
        }
        if (!equalsDecimal(beforeExt.getProduceEfficiency(), merged.getProduceEfficiency())) {
            validateProduceEfficiency(merged.getProduceEfficiency(), "update");
        }

        // 仅当付款方式、发票类型、生产单位或角色实际发生变化时核对外部字典与角色有效性
        Long nextPayTypeId = merged.getPayTypeId();
        boolean payTypeChanged = !Objects.equals(beforeArchive.getPayTypeId(), nextPayTypeId);
        if (payTypeChanged) {
            validateDictionaryItem(PartnerFactoryEnum.DICT_PAY_TYPE, nextPayTypeId, "付款方式", "update");
        }
        Long nextInvoiceTypeId = merged.getInvoiceTypeId();
        if (!Objects.equals(beforeArchive.getInvoiceTypeId(), nextInvoiceTypeId)) {
            validateDictionaryItem(PartnerFactoryEnum.DICT_INVOICE_TYPE, nextInvoiceTypeId, "发票类型", "update");
        }
        String nextProduceUnit = Objects.equals(beforeExt.getProduceUnit(), merged.getProduceUnit())
                ? beforeExt.getProduceUnit()
                : resolveProduceUnitLabel(merged.getProduceUnit());

        // 集合类属性按契约区分省略/null（保留原值）与空数组 []（清空）
        List<Long> nextPcRoleIds = resolveSubmittedIdList(
                input, "pcRoleIds", beforeArchive.getPcRoleIds(), merged.getPcRoleIds());
        if (!Objects.equals(beforeArchive.getPcRoleIds(), nextPcRoleIds)) {
            nextPcRoleIds = validateAndDeduplicateRoles(nextPcRoleIds, "update");
        }
        List<Long> categoryIdsToSync = resolveSubmittedRelationIds(input, "categoryIds", merged.getCategoryIds());
        List<Long> typeIdsToSync = resolveSubmittedRelationIds(input, "typeIds", merged.getTypeIds());
        List<String> nextCertRequire = resolveSubmittedStringList(
                input, "certificationRequire", beforeExt.getCertificationRequire(), merged.getCertificationRequire());
        List<String> nextQualityReq = resolveSubmittedStringList(
                input, "qualityRequirement", beforeExt.getQualityRequirement(), merged.getQualityRequirement());
        // 外发工序列表按跨模块授权门禁解析：未提交保留原值含历史停用项，显式提交须有外发工序查询权且新增项为启用态
        List<Long> nextProcessIds = resolveUpdateOutsourceProcessIds(input, beforeExt.getProcessIds(), merged.getProcessIds());

        // 三张图片发生替换且目标非空时核验私有目录与归属/上传人
        if (!Objects.equals(beforeArchive.getImageFileId1(), merged.getImageFileId1())) {
            verifyNewImageBinding(merged.getImageFileId1(), factoryId, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        }
        if (!Objects.equals(beforeArchive.getImageFileId2(), merged.getImageFileId2())) {
            verifyNewImageBinding(merged.getImageFileId2(), factoryId, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        }
        if (!Objects.equals(beforeArchive.getImageFileId3(), merged.getImageFileId3())) {
            verifyNewImageBinding(merged.getImageFileId3(), factoryId, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);
        }

        // 其他联系人按槽位与子属性权限合并（未提交时保留原值）
        List<PartnerContactBO> incomingContacts = isPropertySubmitted(input, "otherContacts")
                ? input.getOtherContacts() : null;
        List<PartnerContactBO> nextContacts = partnerArchiveService.mergeContacts(
                PartnerArchiveEnum.FACTORY, beforeArchive.getOtherContacts(), incomingContacts, false);

        // 组装合并后的主档目标实体（保留全部未开放列原值与原启停状态）
        PartnerArchiveEntity deltaArchive = copyArchiveAllFields(beforeArchive);
        deltaArchive.setCode(nextCode);
        deltaArchive.setExternalCode(normalizeChangedText(beforeArchive.getExternalCode(), merged.getExternalCode()));
        deltaArchive.setName(nextName);
        deltaArchive.setShortName(nextShortName);
        deltaArchive.setEmail(nextEmail);
        deltaArchive.setContactName(nextContactName);
        deltaArchive.setContactPhone(nextContactPhone);
        deltaArchive.setContactEmail(normalizeChangedText(beforeArchive.getContactEmail(), merged.getContactEmail()));
        deltaArchive.setContactPosition(normalizeChangedText(beforeArchive.getContactPosition(), merged.getContactPosition()));
        deltaArchive.setContactRemark(normalizeChangedText(beforeArchive.getContactRemark(), merged.getContactRemark()));
        deltaArchive.setOtherContacts(nextContacts);
        deltaArchive.setAddress(nextAddress);
        deltaArchive.setOtherAddress(normalizeChangedText(beforeArchive.getOtherAddress(), merged.getOtherAddress()));
        deltaArchive.setWechat(normalizeChangedText(beforeArchive.getWechat(), merged.getWechat()));
        deltaArchive.setQq(normalizeChangedText(beforeArchive.getQq(), merged.getQq()));
        deltaArchive.setCreditCode(normalizeChangedText(beforeArchive.getCreditCode(), merged.getCreditCode()));
        deltaArchive.setFax(normalizeChangedText(beforeArchive.getFax(), merged.getFax()));
        deltaArchive.setPayee(normalizeChangedText(beforeArchive.getPayee(), merged.getPayee()));
        deltaArchive.setPayTypeId(nextPayTypeId);
        basicReferences.covenant(deltaArchive, merged.getCovenantId());
        basicReferences.apply(deltaArchive, merged.getCountryId(), merged.getCurrencyId(),
                merged.getExchangeRate(), merged.getOrderCompanyIds());
        // 显式调整付款方式字典 ID 时清空历史未匹配原名，维持两者互斥
        if (payTypeChanged) {
            deltaArchive.setPayTypeName(null);
        }
        deltaArchive.setDiscountRate(merged.getDiscountRate());
        // 历史账号只读，不能使用主档编辑绕过逐户复核。
        PartnerAccountService.requireUnchanged(beforeArchive, merged.getBankAccount1(), merged.getBankAccount2(), merged.getAlipayAccount());
        deltaArchive.setBankName1(normalizeChangedText(beforeArchive.getBankName1(), merged.getBankName1()));
        deltaArchive.setInvoiceTypeId(nextInvoiceTypeId);
        deltaArchive.setInvoiceTax(merged.getInvoiceTax());
        deltaArchive.setTrade(normalizeChangedText(beforeArchive.getTrade(), merged.getTrade()));
        deltaArchive.setPayTaxType(normalizeChangedText(beforeArchive.getPayTaxType(), merged.getPayTaxType()));
        deltaArchive.setVatRegNumber(normalizeChangedText(beforeArchive.getVatRegNumber(), merged.getVatRegNumber()));
        if (merged.getIsInvoice() != null) {
            deltaArchive.setIsInvoice(merged.getIsInvoice());
        }
        deltaArchive.setTaxRate(merged.getTaxRate());
        deltaArchive.setImageFileId1(merged.getImageFileId1());
        deltaArchive.setImageFileId2(merged.getImageFileId2());
        deltaArchive.setImageFileId3(merged.getImageFileId3());
        deltaArchive.setPcRoleIds(nextPcRoleIds);
        deltaArchive.setExtendStr1(normalizeChangedText(beforeArchive.getExtendStr1(), merged.getExtendStr1()));
        deltaArchive.setExtendStr2(normalizeChangedText(beforeArchive.getExtendStr2(), merged.getExtendStr2()));
        deltaArchive.setExtendStr3(normalizeChangedText(beforeArchive.getExtendStr3(), merged.getExtendStr3()));
        deltaArchive.setRemark(normalizeChangedText(beforeArchive.getRemark(), merged.getRemark()));

        // 名称发生变化时在可重复读事务内范围锁定加工厂并校验唯一性
        if (nameChanged) {
            List<PartnerArchiveEntity> lockedRange = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY);
            partnerArchiveService.validateUniqueNameAndShortName(lockedRange, deltaArchive, false);
        }

        // 构造合并后的工厂扩展目标实体（严格保护未开放列与存量 NULL 排产开关不被误改）
        PartnerFactoryEntity deltaExt = copyExtensionAllFields(beforeExt);
        deltaExt.setHandoverPoint(nextHandoverPoint);
        deltaExt.setProduceEfficiency(merged.getProduceEfficiency());
        deltaExt.setScheduleCount(merged.getScheduleCount());
        if (merged.getApsIdx() != null) {
            deltaExt.setApsIdx(merged.getApsIdx());
        }
        if (merged.getIsAutoAps() != null) {
            deltaExt.setIsAutoAps(merged.getIsAutoAps());
        }
        if (merged.getSendRefuse() != null) {
            deltaExt.setSendRefuse(merged.getSendRefuse());
        }
        if (merged.getReturnRefuse() != null) {
            deltaExt.setReturnRefuse(merged.getReturnRefuse());
        }
        // 存量 isGroupSchedule / isFactorySchedule 为 NULL 且本次未提交时保持 NULL 不改写
        if (isPropertySubmitted(input, "isGroupSchedule")) {
            deltaExt.setIsGroupSchedule(merged.getIsGroupSchedule());
        }
        if (isPropertySubmitted(input, "isFactorySchedule")) {
            deltaExt.setIsFactorySchedule(merged.getIsFactorySchedule());
        }
        deltaExt.setBankName2(normalizeChangedText(beforeExt.getBankName2(), merged.getBankName2()));
        deltaExt.setTaxNumber(normalizeChangedText(beforeExt.getTaxNumber(), merged.getTaxNumber()));
        basicReferences.payment(deltaExt, merged.getPayCompanyId());
        // 旧行可能同时记录地区主键和原文。只有主动变更地区时才替换历史文字。
        if (!Objects.equals(beforeArchive.getCountryId(), merged.getCountryId())) {
            deltaExt.setCountryRegion(merged.getCountryId() == null && fieldAccess.submitted(input, "countryRegion")
                    ? StringUtils.trimToNull(merged.getCountryRegion()) : null);
        } else if (merged.getCountryId() == null) {
            deltaExt.setCountryRegion(normalizeChangedText(beforeExt.getCountryRegion(), merged.getCountryRegion()));
        }
        deltaExt.setDailyQty(merged.getDailyQty());
        deltaExt.setProduceUnit(nextProduceUnit);
        deltaExt.setCpm(merged.getCpm());
        deltaExt.setOutsourceType(merged.getOutsourceType());
        deltaExt.setIsMaterial(merged.getIsMaterial());
        deltaExt.setCertificationRequire(nextCertRequire);
        deltaExt.setQualityRequirement(nextQualityReq);
        deltaExt.setProcessIds(nextProcessIds);
        deltaExt.setWorkLineQty(merged.getWorkLineQty());
        deltaExt.setLatheOperatorQty(merged.getLatheOperatorQty());
        deltaExt.setOtherStaffQty(merged.getOtherStaffQty());
        deltaExt.setTotalStaffQty(merged.getTotalStaffQty());

        // 若提交了加工类型数组则锁定校验全部目标类型并检查关系差异
        List<Long> validTypeIds = typeIdsToSync == null
                ? null
                : partnerFactoryTypeService.lockAndValidateTypeIds(typeIdsToSync);

        // 按新增/移除差异解析加工厂生产节点变更：拒绝同键增删、重复键、无效或无权节点，严禁误清跨部门隐藏节点
        List<Long> requestedAddNodes = resolveUpdateApsNodeDelta(input, FIELD_ADDED_NODE_IDS, merged.getAddedNodeIds());
        List<Long> requestedRemoveNodes = resolveUpdateApsNodeDelta(input, FIELD_REMOVED_NODE_IDS, merged.getRemovedNodeIds());
        boolean nodeDeltaSubmitted = requestedAddNodes != null || requestedRemoveNodes != null;
        List<Long> nodesToInsert = List.of();
        List<Long> nodesToDelete = List.of();
        if (nodeDeltaSubmitted) {
            List<Long> validatedAdd = validateUniqueNodeIds(requestedAddNodes, "新增生产节点", "update", String.valueOf(factoryId));
            List<Long> validatedRemove = validateUniqueNodeIds(requestedRemoveNodes, "移除生产节点", "update", String.valueOf(factoryId));
            assertDisjointNodeIds(validatedAdd, validatedRemove, String.valueOf(factoryId));
            if (!validatedAdd.isEmpty() || !validatedRemove.isEmpty()) {
                // 汇总本次拟增删的全部节点主键并按固定表序加排他锁及核验节点数据范围
                List<Long> allDeltaNodeIds = new ArrayList<>(validatedAdd.size() + validatedRemove.size());
                allDeltaNodeIds.addAll(validatedAdd);
                allDeltaNodeIds.addAll(validatedRemove);
                lockAndValidateApsNodes(allDeltaNodeIds, "update", String.valueOf(factoryId));
                // 读取当前工厂全部有效节点关联（含对当前用户不可见的隐藏节点），仅计算精准增删差集
                Set<Long> existingNodeIds = queryExistingFactoryNodeIdSet(factoryId);
                nodesToInsert = validatedAdd.stream()
                        .filter(nodeId -> !existingNodeIds.contains(nodeId))
                        .toList();
                nodesToDelete = validatedRemove.stream()
                        .filter(existingNodeIds::contains)
                        .toList();
            }
        }
        boolean nodesChanged = !nodesToInsert.isEmpty() || !nodesToDelete.isEmpty();

        // 先判主档与分类是否存在实际变更，用于后续判断仅扩展变化时是否需显式补齐审计事件
        boolean mainOrCategoryChanged = hasMainOrCategoryChanges(
                beforeArchive, deltaArchive, currentCategoryIds, categoryIdsToSync);

        // 委托共用档案服务同步主档差异与多选分类关系
        // 共享本次锁定的主记录与版本，动态字段或生产节点关联变化也须推进主版本号（同时触发受控快照审计）。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("partnerFactory", beforeArchive.getId(), input.getExtensions(), false);
        if (extensionsChanged || nodesChanged) {
            partnerArchiveService.update(beforeArchive, deltaArchive, categoryIdsToSync, true);
        } else {
            partnerArchiveService.update(beforeArchive, deltaArchive, categoryIdsToSync);
        }

        // 同事务执行 B02 客户绑定、原客户码名同步或精准解绑，并由 customer_id 原子派生同步 is_gen_customer
        if (needBindCustomer) {
            Long boundCustomerId = customerArchiveService.bindOrGenerateForFactory(
                    factoryId, nextCode, nextName, beforeCustomerId);
            deltaExt.setCustomerId(boundCustomerId);
            deltaExt.setIsGenCustomer(derivedIsGenCustomer(boundCustomerId));
        } else if (needUnbindCustomer) {
            customerArchiveService.unbindFromFactory(factoryId, beforeCustomerId);
            deltaExt.setCustomerId(null);
            deltaExt.setIsGenCustomer(PartnerArchiveEnum.FLAG_NO);
        } else {
            // 维持原绑定不变时也保证 deltaExt 的 is_gen_customer 与单一事实源 customer_id 一致
            deltaExt.setCustomerId(beforeCustomerId);
            deltaExt.setIsGenCustomer(derivedIsGenCustomer(beforeCustomerId));
        }

        // 同步加工厂扩展表差异与加工类型关系（完全无变化时不写扩展表也不推进扩展版本）
        boolean bindingChanged = !Objects.equals(beforeExt.getCustomerId(), deltaExt.getCustomerId())
                || (beforeExt.getIsGenCustomer() != null
                && !Objects.equals(beforeExt.getIsGenCustomer(), deltaExt.getIsGenCustomer()));
        boolean extOrTypeUpdated = updateExtensionAndTypes(beforeExt, deltaExt, validTypeIds);
        // 同步加工厂生产节点关联增删差异（不触碰未列及跨部门隐藏关系）
        if (nodesChanged) {
            syncFactoryNodeDiff(factoryId, nodesToInsert, nodesToDelete);
        }
        // 仅非快照扩展列或加工类型变化且主档版本、动态字段、生产节点及客户绑定均未变化时，切面会因空差异跳过，显式补记单条审计且避免重复记账
        if (!mainOrCategoryChanged && !bindingChanged && !extensionsChanged && !nodesChanged && extOrTypeUpdated) {
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.FACTORY, factoryId, DataChangeLogActionEnum.UPDATE, "修改加工厂档案", List.of());
        }
        log.info("加工厂档案 - 编辑加工厂成功, factoryId: {}", factoryId);
    }

    /**
     * 批量切换加工厂启停状态（严格 0→1 或 1→0，不改收款账户），任一目标不合法整批回滚。
     *
     * <p>执行流程：步骤一 -> 校验动作参数隔离（仅允许 targets 与 status=0/1），复核精确启停操作权与 status 修改权 ->
     * 步骤二 -> 按主键升序锁定全部目标主档与扩展核对两级版本，并校验全体处于严格对立前置状态 ->
     * 步骤三 -> 复核会话，逐条执行带前置状态与旧版本条件更新并校验影响行数 ->
     * 步骤四 -> 逐档注册事务提交后受控审计事件。</p>
     *
     * @param input 批量启停动作参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(PartnerFactoryActionDTO input) {
        Integer targetStatus = input.getStatus();
        if (targetStatus == null
                || (targetStatus != PartnerArchiveEnum.STATUS_DISABLED
                && targetStatus != PartnerArchiveEnum.STATUS_ENABLED)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标启停状态仅支持 0（停用）或 1（启用）",
                    "changeStatus", String.valueOf(targetStatus));
        }
        if (input.isExtendStr1Submitted() || input.getTypeId() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "启停加工厂不接受备用字段或加工类型参数",
                    "changeStatus", String.valueOf(targetStatus));
        }
        log.info("加工厂档案 - 批量启停, targetStatus: {}", targetStatus);

        // 按目标状态严格复核启用权或停用权，并核对状态字段修改权（缺权报 30005）
        String requiredPerm = targetStatus == PartnerArchiveEnum.STATUS_ENABLED
                ? PartnerFactoryEnum.PERM_ENABLE : PartnerFactoryEnum.PERM_DISABLE;
        String permMsg = targetStatus == PartnerArchiveEnum.STATUS_ENABLED
                ? "缺少启用加工厂权限" : "缺少停用加工厂权限";
        requireOperationPermission(requiredPerm, permMsg, "changeStatus", String.valueOf(targetStatus));
        fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "status");

        // 校验目标不重复并按主键升序加锁，防止批量并发死锁
        List<PartnerFactoryActionDTO.Target> sortedTargets = sortAndValidateUniqueTargets(input.getTargets(), "changeStatus");
        int expectedStatus = targetStatus == PartnerArchiveEnum.STATUS_ENABLED
                ? PartnerArchiveEnum.STATUS_DISABLED : PartnerArchiveEnum.STATUS_ENABLED;

        // 全批先锁定并预检版本与前置状态，任一目标处于同态即整批拒绝
        List<PartnerArchiveEntity> lockedArchives = new ArrayList<>(sortedTargets.size());
        for (PartnerFactoryActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.FACTORY, target.getId(), target.getVersion());
            lockAndCheckExtension(target.getId(), target.getExtensionVersion(), "changeStatus");
            // 已准入记录必须通过整档流程。
            partnerArchiveService.requireUnmanaged(archive.getId());
            if (!Objects.equals(archive.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选加工厂已处于目标状态，请刷新后重试",
                        "changeStatus", String.valueOf(target.getId()));
            }
            lockedArchives.add(archive);
        }

        // 写库前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = targetStatus == PartnerArchiveEnum.STATUS_ENABLED ? "启用加工厂档案" : "停用加工厂档案";
        for (PartnerArchiveEntity archive : lockedArchives) {
            PartnerArchiveEntity patch = new PartnerArchiveEntity();
            patch.setId(archive.getId());
            patch.setStatus(targetStatus);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateArchiveStatus(patch, expectedStatus, archive.getVersion());
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂状态已变更，请刷新后重试",
                        "changeStatus", String.valueOf(archive.getId()));
            }
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.FACTORY, archive.getId(), DataChangeLogActionEnum.UPDATE, operation, List.of());
        }
        log.info("加工厂档案 - 批量启停成功, count: {}", lockedArchives.size());
    }

    /**
     * 批量快捷修改加工厂备用字段 1（仅改 {@code extendStr1}，验 {@code partnerFactory.extendStr1} 修改权）。
     *
     * <p>执行流程：步骤一 -> 校验参数隔离（必须显式提交 extendStr1 且禁止 status/typeId），核对 extendStr1 修改权 ->
     * 步骤二 -> 按主键升序锁定目标主档与扩展核对两级版本 ->
     * 步骤三 -> 仅对备用字段 1 发生实际变化的记录复核会话并按旧版本原子更新，同时注册提交后审计事件。</p>
     *
     * @param input 快捷修改备用字段 1 动作参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeExtension(PartnerFactoryActionDTO input) {
        if (!input.isExtendStr1Submitted()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "请提供要修改的备用字段1", "changeExtension", "missing");
        }
        if (input.getStatus() != null || input.getTypeId() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "修改备用字段1 不接受状态或加工类型参数",
                    "changeExtension", "extraParam");
        }
        log.info("加工厂档案 - 批量修改备用字段1, targetCount: {}", input.getTargets().size());
        // 专用快捷动作强制校验目标字段修改权限，缺权直接返回 30005
        fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "extendStr1");

        String nextExtendStr1 = StringUtils.trimToNull(input.getExtendStr1());
        List<PartnerFactoryActionDTO.Target> sortedTargets = sortAndValidateUniqueTargets(input.getTargets(), "changeExtension");

        // 全批锁定主档与扩展并筛选真正发生变化的记录
        List<PartnerArchiveEntity> changedArchives = new ArrayList<>();
        for (PartnerFactoryActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.FACTORY, target.getId(), target.getVersion());
            lockAndCheckExtension(target.getId(), target.getExtensionVersion(), "changeExtension");
            if (!Objects.equals(archive.getExtendStr1(), nextExtendStr1)) {
                changedArchives.add(archive);
            }
        }
        if (changedArchives.isEmpty()) {
            return;
        }

        // 写库前复核会话并逐条按旧版本原子更新 extend_str1
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (PartnerArchiveEntity archive : changedArchives) {
            PartnerArchiveEntity patch = new PartnerArchiveEntity();
            patch.setId(archive.getId());
            patch.setExtendStr1(nextExtendStr1);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateArchiveExtendStr1(patch, archive.getVersion());
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂档案已变更，请刷新后重试",
                        "changeExtension", String.valueOf(archive.getId()));
            }
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.FACTORY, archive.getId(), DataChangeLogActionEnum.UPDATE, "修改备用字段1", List.of());
        }
        log.info("加工厂档案 - 批量修改备用字段1 成功, changedCount: {}", changedArchives.size());
    }

    /**
     * 批量移动所选加工厂的加工类型：将原加工类型全部替换为单一目标 {@code typeId}，不改动分类关系。
     *
     * <p>执行流程：步骤一 -> 校验参数隔离（必须传单一正整数 typeId，拒绝 status/extendStr1），核对 typeIds 修改权 ->
     * 步骤二 -> 锁定校验目标加工类型属于专管目录有效项 ->
     * 步骤三 -> 按主键升序锁定目标主档与扩展核对两级版本 ->
     * 步骤四 -> 复核会话，逐厂替换全部加工类型关系为单一目标项并推进扩展版本，同时投递提交后审计事件。</p>
     *
     * @param input 移动加工类型动作参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveTypes(PartnerFactoryActionDTO input) {
        Long targetTypeId = input.getTypeId();
        if (targetTypeId == null || targetTypeId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标加工类型不能为空", "moveTypes", String.valueOf(targetTypeId));
        }
        if (input.getStatus() != null || input.isExtendStr1Submitted()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动加工类型不接受状态或备用字段参数",
                    "moveTypes", String.valueOf(targetTypeId));
        }
        log.info("加工厂档案 - 批量移动加工类型, typeId: {}", targetTypeId);
        // 专用移动类型动作必须校验加工类型字段修改权
        fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "typeIds");

        // 与加工类型删除共用字典行锁，确保目标加工类型有效且属于专管目录
        List<Long> targetTypeList = partnerFactoryTypeService.lockAndValidateTypeIds(List.of(targetTypeId));
        List<PartnerFactoryActionDTO.Target> sortedTargets = sortAndValidateUniqueTargets(input.getTargets(), "moveTypes");

        // 全批锁定主档与扩展，核验归属与两级版本号
        List<PartnerFactoryEntity> lockedExtensions = new ArrayList<>(sortedTargets.size());
        for (PartnerFactoryActionDTO.Target target : sortedTargets) {
            partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, target.getId(), target.getVersion());
            lockedExtensions.add(lockAndCheckExtension(target.getId(), target.getExtensionVersion(), "moveTypes"));
        }

        // 写库前复核当前会话有效性
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int changedCount = 0;
        for (PartnerFactoryEntity extension : lockedExtensions) {
            // 锁定该厂全部历史与有效加工类型关系行，无差异时跳过写入
            List<PartnerFactoryTypeEntity> lockedTypes = super.baseMapper.selectAllFactoryTypesForUpdate(extension.getId());
            if (!hasFactoryTypeChanges(lockedTypes, targetTypeList)) {
                continue;
            }
            // 原地同步为单一目标加工类型，绝不触碰 partner_archive_category 分类关系
            syncFactoryTypes(extension.getId(), lockedTypes, targetTypeList);
            int bumped = super.baseMapper.bumpExtensionVersion(
                    extension.getId(), extension.getVersion(), operatorId, now);
            if (bumped != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂档案已变更，请刷新后重试",
                        "moveTypes", String.valueOf(extension.getId()));
            }
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.FACTORY, extension.getId(), DataChangeLogActionEnum.UPDATE, "移动加工类型", List.of());
            changedCount++;
        }
        log.info("加工厂档案 - 批量移动加工类型成功, changedCount: {}", changedCount);
    }

    /**
     * 批量将所选加工厂生成或复用绑定为客户档案（单事务按主键升序锁厂并双向绑定，任一失败整体回滚）。
     *
     * <p>执行流程：步骤一 -> 校验参数隔离（仅允许 targets，拒绝 status/extendStr1/typeId），
     * 复核 partner:factory:genCustomer 操作权与 isGenCustomer 字段修改权 ->
     * 步骤二 -> 按主键升序锁定全部目标加工厂主档与扩展并核对两级版本号 ->
     * 步骤三 -> 复核会话，逐厂调用 bindOrGenerateForFactory 执行绑定/复用/新建 ->
     * 步骤四 -> 对绑定状态或客户 ID 变化的加工厂按旧扩展版本原子更新并校验影响行数，投递加工厂侧提交后审计事件。</p>
     *
     * @param input 仅含目标加工厂定位列表的批量动作参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void genCustomer(PartnerFactoryActionDTO input) {
        if (input.getStatus() != null || input.isExtendStr1Submitted() || input.getTypeId() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生成客户不接受状态、备用字段或加工类型参数",
                    "genCustomer", "extraParam");
        }
        log.info("加工厂档案 - 批量生成客户, targetCount: {}", input.getTargets().size());
        // 批量生成客户强制校验生成操作权与 isGenCustomer 字段修改权
        requireOperationPermission(PartnerFactoryEnum.PERM_GEN_CUSTOMER, "缺少加工厂生成客户权限", "genCustomer", "batch");
        fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "isGenCustomer");

        // 校验目标不重复并先无锁预探全部目标厂的已绑客户及候选同码同名客户，按主键升序一次性锁客户行
        List<PartnerFactoryActionDTO.Target> sortedTargets = sortAndValidateUniqueTargets(input.getTargets(), "genCustomer");
        List<Long> sortedFactoryIds = sortedTargets.stream()
                .map(PartnerFactoryActionDTO.Target::getId)
                .toList();
        List<PartnerFactoryVO> precheckList = super.baseMapper.selectBindingPrecheckByIds(sortedFactoryIds);
        Set<Long> preLockCustomerIds = new LinkedHashSet<>();
        if (precheckList != null) {
            for (PartnerFactoryVO preSnap : precheckList) {
                if (preSnap.getCustomerId() != null) {
                    preLockCustomerIds.add(preSnap.getCustomerId());
                } else {
                    String probeCode = StringUtils.trimToNull(preSnap.getCode());
                    String probeName = StringUtils.trimToNull(preSnap.getName());
                    if (probeCode != null && probeName != null) {
                        Long candidateCustomerId = customerArchiveService.findActiveIdByCodeAndName(probeCode, probeName);
                        if (candidateCustomerId != null) {
                            preLockCustomerIds.add(candidateCustomerId);
                        }
                    }
                }
            }
        }
        Set<Long> lockedCustomerIds = lockCustomersInOrder(preLockCustomerIds);

        // 再按厂 ID 升序锁定全部目标厂主档与扩展，并在锁内复核 customerId 未漂移（防 AB-BA 死锁）
        List<PartnerArchiveEntity> lockedArchives = new ArrayList<>(sortedTargets.size());
        List<PartnerFactoryEntity> lockedExtensions = new ArrayList<>(sortedTargets.size());
        for (PartnerFactoryActionDTO.Target target : sortedTargets) {
            PartnerArchiveEntity archive = partnerArchiveService.lock(
                    PartnerArchiveEnum.FACTORY, target.getId(), target.getVersion());
            PartnerFactoryEntity ext = lockAndCheckExtension(
                    target.getId(), target.getExtensionVersion(), "genCustomer");
            Long currentCustomerId = ext.getCustomerId();
            if (currentCustomerId != null) {
                if (!lockedCustomerIds.contains(currentCustomerId)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户绑定状态已变更，请刷新后重试",
                            "genCustomer", String.valueOf(target.getId()));
                }
            } else {
                // 锁厂后通过 FOR SHARE NOWAIT 当前读穿透 RR ReadView，检出并发新提交同码同名客户或行锁冲突
                Long currentMatchedCustomerId = customerArchiveService.findActiveIdByCodeAndNameCurrentRead(
                        StringUtils.trimToNull(archive.getCode()), StringUtils.trimToNull(archive.getName()));
                if (currentMatchedCustomerId != null && !lockedCustomerIds.contains(currentMatchedCustomerId)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户状态已变更，请刷新后重试",
                            "genCustomer", String.valueOf(target.getId()));
                }
            }
            lockedArchives.add(archive);
            lockedExtensions.add(ext);
        }

        // 写库前复核当前会话有效性
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int updatedCount = 0;
        for (int index = 0; index < sortedTargets.size(); index++) {
            PartnerArchiveEntity archive = lockedArchives.get(index);
            PartnerFactoryEntity ext = lockedExtensions.get(index);
            Long beforeCustomerId = ext.getCustomerId();
            int beforeIsGen = derivedIsGenCustomer(beforeCustomerId);
            Long boundCustomerId = customerArchiveService.bindOrGenerateForFactory(
                    archive.getId(), archive.getCode(), archive.getName(), beforeCustomerId);
            int targetIsGen = derivedIsGenCustomer(boundCustomerId);
            boolean extNeedsUpdate = !Objects.equals(ext.getIsGenCustomer(), targetIsGen)
                    || !Objects.equals(beforeCustomerId, boundCustomerId);
            if (!extNeedsUpdate) {
                continue;
            }
            try {
                int affected = super.baseMapper.updateCustomerBinding(
                        ext.getId(), targetIsGen, boundCustomerId,
                        ext.getVersion(), operatorId, now);
                if (affected != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂扩展资料已变更，请刷新后重试",
                            "genCustomer", String.valueOf(ext.getId()));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("加工厂档案 - 批量生成客户触发唯一键冲突, factoryId: {}", ext.getId(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂与客户绑定关系冲突");
            }
            List<AuditFieldChange> auditFields = new ArrayList<>(2);
            if (beforeIsGen != targetIsGen) {
                auditFields.add(AuditFieldChange.builder()
                        .field("isGenCustomer")
                        .label("是否生成客户")
                        .before(String.valueOf(beforeIsGen))
                        .after(String.valueOf(targetIsGen))
                        .build());
            }
            if (!Objects.equals(beforeCustomerId, boundCustomerId)) {
                auditFields.add(AuditFieldChange.builder()
                        .field("customerId")
                        .label("关联客户")
                        .before(beforeCustomerId == null ? null : String.valueOf(beforeCustomerId))
                        .after(String.valueOf(boundCustomerId))
                        .build());
            }
            partnerArchiveService.publishBatchAuditEvent(
                    PartnerArchiveEnum.FACTORY, ext.getId(), DataChangeLogActionEnum.UPDATE, "加工厂生成客户", auditFields);
            updatedCount++;
        }
        log.info("加工厂档案 - 批量生成客户成功, updatedCount: {}", updatedCount);
    }

    /**
     * 按同一读视图重查当前页，严格校验提交行集无重复、无页外或过期行后按提交顺序转换为导出模型。
     *
     * <p>执行流程：步骤一 -> 校验 rowIds 与 columnKeys 无重复并复核会话 ->
     * 步骤二 -> 调用 queryPage 重查当前页记录并建立主键索引 ->
     * 步骤三 -> 校验当前页非空且提交的 rowIds 集合与当前页记录集合完全一致 ->
     * 步骤四 -> 严格按提交的 rowIds 顺序将枚举、字典、布尔、集合与日期转换为导出文字返回。</p>
     *
     * @param exportDTO 当前页受控导出请求体
     * @return 按请求行序排列的导出视图列表
     */
    @Override
    public List<PartnerFactoryExcelVO> queryExport(PartnerFactoryExportDTO exportDTO) {
        log.info("加工厂档案 - 当前页导出, rowCount: {}", exportDTO.getRowIds().size());
        // 拦截重复行 ID 与重复列键，防止客户端构造异常导出负载
        Set<Long> uniqueRowIds = new LinkedHashSet<>(exportDTO.getRowIds());
        if (uniqueRowIds.size() != exportDTO.getRowIds().size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出行列表中包含重复的加工厂 ID", "queryExport", "duplicateRow");
        }
        Set<String> uniqueCols = new LinkedHashSet<>(exportDTO.getColumnKeys());
        if (uniqueCols.size() != exportDTO.getColumnKeys().size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出列列表中包含重复列键", "queryExport", "duplicateCol");
        }
        RequestUtil.verifyCurrentSession();

        // 按提交的同页查询条件、表头过滤、排序与分页重新查库
        PageResult<PartnerFactoryVO> pageResult = queryPage(exportDTO.getQuery());
        List<PartnerFactoryVO> pageRecords = pageResult.getList();
        if (pageRecords == null || pageRecords.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前页暂无可导出的加工厂数据", "queryExport", "empty");
        }
        Map<Long, PartnerFactoryVO> recordById = new HashMap<>(pageRecords.size());
        for (PartnerFactoryVO item : pageRecords) {
            recordById.put(item.getId(), item);
        }
        // 严格核对客户端提交行集与当前页真实记录集一致，拒绝页外 ID 或过期行集
        if (uniqueRowIds.size() != recordById.size() || !recordById.keySet().containsAll(uniqueRowIds)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "当前页数据已变化，请刷新页面后重新导出",
                    "queryExport", String.valueOf(uniqueRowIds.size()));
        }

        // 严格按前端当前页顺序投影，由服务端统一转换所有枚举、字典、集合与日期文本
        List<PartnerFactoryExcelVO> result = new ArrayList<>(exportDTO.getRowIds().size());
        for (Long rowId : exportDTO.getRowIds()) {
            result.add(toExcelVo(recordById.get(rowId)));
        }
        return result;
    }

    /**
     * 在单事务可重复读隔离级别下加锁重验并保存整批 26 列加工厂导入数据，任一失败全部回滚。
     *
     * <p>执行流程：步骤一 -> 复核会话、校验整批非空并再次校验批内编码与名称唯一 ->
     * 步骤二 -> 范围锁锁定全部有效加工厂，加载专管加工类型、付款方式与发票类型有效字典 ->
     * 步骤三 -> 锁内重验每一行的操作权（新建/编辑/改名）、字段修改权、跨行最终名称唯一性与字典映射 ->
     * 步骤四 -> 逐行新建或按非空列增量更新（空白不覆盖原值），同步加工类型并注册提交后审计事件。</p>
     *
     * @param rows 已通过预检的 26 列加工厂导入行列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public void saveImported(List<PartnerFactoryImportDTO> rows) {
        if (rows == null || rows.isEmpty()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导入数据不能为空", "saveImported", "empty");
        }
        log.info("加工厂档案 - 开始单事务保存导入批次, count: {}", rows.size());
        // 写库前复核当前登录会话有效性
        RequestUtil.verifyCurrentSession();

        // 遵循全局锁序（先 customer_archive 后 partner_archive）：
        // 在锁加工厂范围之前，先无锁预查本批拟改名既有加工厂的当前绑定客户，去重按升序一次性锁客户行
        Map<String, String> incomingNameByCode = new LinkedHashMap<>(rows.size());
        for (PartnerFactoryImportDTO row : rows) {
            String rowCode = StringUtils.trimToNull(row.getCode());
            if (rowCode != null) {
                incomingNameByCode.putIfAbsent(rowCode, StringUtils.trimToNull(row.getName()));
            }
        }
        Set<Long> lockedCustomerIds = Collections.emptySet();
        if (!incomingNameByCode.isEmpty()) {
            List<PartnerFactoryVO> precheckList = super.baseMapper.selectBindingPrecheckByCodes(
                    new ArrayList<>(incomingNameByCode.keySet()));
            Set<Long> preLockCustomerIds = new LinkedHashSet<>();
            if (precheckList != null) {
                for (PartnerFactoryVO preSnap : precheckList) {
                    if (preSnap.getCustomerId() == null) {
                        continue;
                    }
                    String incomingName = incomingNameByCode.get(StringUtils.trimToNull(preSnap.getCode()));
                    if (incomingName != null
                            && !Objects.equals(StringUtils.trimToNull(preSnap.getName()), incomingName)) {
                        preLockCustomerIds.add(preSnap.getCustomerId());
                    }
                }
            }
            lockedCustomerIds = lockCustomersInOrder(preLockCustomerIds);
        }

        // 可重复读事务内范围锁定加工厂身份全部有效记录，防止并发同名或同码竞争
        List<PartnerArchiveEntity> lockedRange = partnerArchiveService.lockIdentityRange(PartnerArchiveEnum.FACTORY);
        Map<String, PartnerArchiveEntity> existingByCode = new HashMap<>(lockedRange.size());
        Map<Long, String> finalNameById = new HashMap<>(lockedRange.size());
        for (PartnerArchiveEntity entity : lockedRange) {
            String existCode = StringUtils.trimToNull(entity.getCode());
            if (existCode != null) {
                existingByCode.put(existCode, entity);
            }
            String existName = StringUtils.trimToNull(entity.getName());
            if (existName != null) {
                finalNameById.put(entity.getId(), existName);
            }
        }

        // 加载本批所需的三类有效字典映射：专管加工类型、付款方式、发票类型
        Map<String, Long> factoryTypeIdByName = loadDictIdMapByLabel(PartnerFactoryEnum.DICT_FACTORY_TYPE);
        Map<String, Long> payTypeIdByKey = loadDictIdMapByLabelAndValue(PartnerFactoryEnum.DICT_PAY_TYPE);
        Map<String, Long> invoiceTypeIdByKey = loadDictIdMapByLabelAndValue(PartnerFactoryEnum.DICT_INVOICE_TYPE);

        // 先在锁内完成全批二次核验（批内唯一、操作权、字段修改权、字典存在性与最终名称唯一性）
        Set<String> batchCodes = new HashSet<>(rows.size());
        Set<String> batchNames = new HashSet<>(rows.size());
        Set<Long> allReferencedTypeIds = new LinkedHashSet<>();
        for (PartnerFactoryImportDTO row : rows) {
            String code = normalizeRequiredText(row.getCode(), "编码");
            String name = normalizeRequiredText(row.getName(), "名称");
            if (!batchCodes.add(code)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "导入批次内存在重复编码：" + code, "saveImported", code);
            }
            if (!batchNames.add(name)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "导入批次内存在重复名称", "saveImported", code);
            }
            PartnerArchiveEntity matched = existingByCode.get(code);
            checkImportRowPermissionsInLock(row, matched);
            if (matched != null) {
                finalNameById.put(matched.getId(), name);
            }
            allReferencedTypeIds.addAll(parseImportFactoryTypeIds(row.getFactoryType(), factoryTypeIdByName));
        }

        // 检查整批落库后的最终加工厂名称在全量记录内无重复
        Set<String> existingFinalNames = new HashSet<>();
        for (String existingName : finalNameById.values()) {
            if (!existingFinalNames.add(existingName)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "加工厂名称与其他档案冲突，请核对后重试",
                        "saveImported", "duplicateName");
            }
        }
        for (PartnerFactoryImportDTO row : rows) {
            String code = StringUtils.trimToNull(row.getCode());
            String name = StringUtils.trimToNull(row.getName());
            if (!existingByCode.containsKey(code) && existingFinalNames.contains(name)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "加工厂名称已存在", "saveImported", code);
            }
        }

        // 按升序锁定本批引用的全部专管加工类型，与加工类型删除串行化
        if (!allReferencedTypeIds.isEmpty()) {
            partnerFactoryTypeService.lockAndValidateTypeIds(allReferencedTypeIds);
        }

        // 全批校验通过后逐行落库，任一异常整体回滚
        for (PartnerFactoryImportDTO row : rows) {
            String code = StringUtils.trimToNull(row.getCode());
            PartnerArchiveEntity matched = existingByCode.get(code);
            List<Long> parsedTypeIds = StringUtils.isBlank(row.getFactoryType())
                    ? null
                    : parseImportFactoryTypeIds(row.getFactoryType(), factoryTypeIdByName);
            if (matched == null) {
                ProfileServiceImpl.validateCode(row.getCode());
                insertImportedFactory(row, parsedTypeIds, payTypeIdByKey, invoiceTypeIdByKey);
            } else {
                updateImportedFactory(
                        matched.getId(), row, parsedTypeIds, payTypeIdByKey, invoiceTypeIdByKey, lockedCustomerIds);
            }
        }
        log.info("加工厂档案 - 单事务保存导入批次成功, count: {}", rows.size());
    }

    /**
     * 查询指定加工厂下的全部有效生产线明细列表（按序号升序、创建时间与主键降序）。
     *
     * <p>执行流程：步骤一 -> 校验加工厂主键有效且属于加工厂身份 ->
     * 步骤二 -> 查询本厂有效生产线并按序号、创建时间与主键排序 ->
     * 步骤三 -> 转换为受控 PartnerFactoryLineVO 并按查看权补齐操作人姓名。</p>
     *
     * @param id 加工厂档案主键 ID
     * @return 该加工厂全部有效生产线列表
     */
    @Override
    public List<PartnerFactoryLineVO> queryLines(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工厂主键 ID 不合法", "queryLines", String.valueOf(id));
        }
        log.info("加工厂生产线 - 查询列表, factoryId: {}", id);
        // 核验目标档案存在且属于加工厂身份，阻止跨身份窥探
        boolean exists = partnerArchiveService.lambdaQuery()
                .select(PartnerArchiveEntity::getId)
                .eq(PartnerArchiveEntity::getId, id)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工厂档案不存在或不可访问", "queryLines", String.valueOf(id));
        }
        // 按序号升序（空序号靠后）、创建时间降序、主键降序读取有效生产线
        List<PartnerFactoryLineEntity> rows = partnerFactoryLineDao.selectList(
                Wrappers.<PartnerFactoryLineEntity>lambdaQuery()
                        .eq(PartnerFactoryLineEntity::getFactoryId, id)
                        .orderByAsc(PartnerFactoryLineEntity::getSortOrder)
                        .orderByDesc(PartnerFactoryLineEntity::getCreateTime, PartnerFactoryLineEntity::getId));
        List<PartnerFactoryLineVO> result = BeanUtil.copyList(rows, PartnerFactoryLineVO.class);
        pageFields.fillRows("partnerFactory", id, "lines", result, PartnerFactoryLineVO::getId);
        auditUsers.fillAuditNames(result, PartnerFactoryEnum.RESOURCE_FACTORY_LINE, false);
        return result;
    }

    /**
     * 批量新增加工厂生产线明细，不修改加工厂基本信息 {@code workLineQty}。
     *
     * <p>执行流程：步骤一 -> 拦截嵌套行未知属性并一次性校验厂区、组别修改权 ->
     * 步骤二 -> 锁定所属加工厂主档与扩展核对两级版本号 ->
     * 步骤三 -> 逐行校验厂区、组别与四项两位小数指标并构造实体 ->
     * 步骤四 -> 复核会话后批量插入，并向父档投递提交后审计事件。</p>
     *
     * @param input 生产线批量新增请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createLines(PartnerFactoryLineAddDTO input) {
        Long factoryId = input.getArchiveId();
        log.info("加工厂生产线 - 新增生产线, factoryId: {}", factoryId);
        rejectUnknownLineFields(input.getRows(), "createLines");
        requireLineCreateFieldPermissions();

        // 锁定父档主表与工厂扩展表核对两级版本，确保归属有效加工厂
        partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, factoryId, input.getVersion());
        lockAndCheckExtension(factoryId, input.getExtensionVersion(), "createLines");

        // 先在内存完成整批校验与实体构造，确保任一行失败不落库
        List<PartnerFactoryLineEntity> entities = new ArrayList<>(input.getRows().size());
        for (PartnerFactoryLineAddDTO.Row row : input.getRows()) {
            entities.add(buildNewLineEntity(factoryId, row));
        }

        RequestUtil.verifyCurrentSession();
        for (PartnerFactoryLineEntity entity : entities) {
            int inserted = partnerFactoryLineDao.insert(entity);
            if (inserted != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "新增生产线失败，请刷新后重试",
                        "createLines", String.valueOf(factoryId));
            }
        }
        PartnerRows.LINES.add(pageFields, factoryId, input.getRows(),
                entities.stream().map(PartnerFactoryLineEntity::getId).toList());
        // 新增生产线不反写 partner_factory.work_line_qty，仅向父档记录审计摘要
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.FACTORY,
                factoryId,
                DataChangeLogActionEnum.INSERT,
                "新增生产线（" + entities.size() + " 条）",
                List.of()
        );
        log.info("加工厂生产线 - 新增生产线成功, count: {}", entities.size());
    }

    /**
     * 批量保存加工厂生产线明细（支持编辑已有行与混合新增行），逐行按 setter 痕迹核验字段权限。
     *
     * <p>执行流程：步骤一 -> 拦截未知属性并分离已有更新行与混合新增行（核验行版本完整性与 ID 唯一性） ->
     * 步骤二 -> 若存在混合新增行另验 lineCreate 操作权与厂区/组别修改权 ->
     * 步骤三 -> 锁定父档主表、扩展与按升序锁定全部已有生产线行，核对归属与行版本 ->
     * 步骤四 -> 逐行合并有修改权的差异字段，有实际变更时复核会话写库并投递父档提交后审计事件。</p>
     *
     * @param input 生产线批量保存请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLines(PartnerFactoryLineUpdateDTO input) {
        Long factoryId = input.getArchiveId();
        log.info("加工厂生产线 - 保存生产线, factoryId: {}", factoryId);
        rejectUnknownLineFields(input.getRows(), "updateLines");

        List<PartnerFactoryLineUpdateDTO.Row> existingRows = new ArrayList<>();
        List<PartnerFactoryLineUpdateDTO.Row> newRows = new ArrayList<>();
        Set<Long> uniqueIds = new HashSet<>();
        for (PartnerFactoryLineUpdateDTO.Row row : input.getRows()) {
            if (row.getId() == null) {
                if (row.getVersion() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增生产线行不得传入版本号",
                            "updateLines", String.valueOf(factoryId));
                }
                newRows.add(row);
            } else {
                if (row.getVersion() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "已有生产线行必须提供版本号",
                            "updateLines", String.valueOf(row.getId()));
                }
                if (!uniqueIds.add(row.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的生产线",
                            "updateLines", String.valueOf(row.getId()));
                }
                existingRows.add(row);
            }
        }
        if (!newRows.isEmpty()) {
            requireOperationPermission(PartnerFactoryEnum.PERM_LINE_CREATE, "缺少新增生产线权限",
                    "updateLines", String.valueOf(factoryId));
            requireLineCreateFieldPermissions();
        }

        // 锁定父档两级表，再按升序锁定全部待编辑生产线行并校验归属与行乐观锁版本
        partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, factoryId, input.getVersion());
        lockAndCheckExtension(factoryId, input.getExtensionVersion(), "updateLines");
        Map<Long, PartnerFactoryLineEntity> lockedMap = existingRows.isEmpty()
                ? Map.of()
                : lockAndValidateExistingLines(factoryId, existingRows);

        List<PartnerFactoryLineEntity> toInsert = new ArrayList<>(newRows.size());
        for (PartnerFactoryLineUpdateDTO.Row newRow : newRows) {
            toInsert.add(buildNewLineEntity(factoryId, newRow));
        }
        List<PartnerFactoryLineEntity> lockedToUpdate = new ArrayList<>();
        List<PartnerFactoryLineEntity> targetToUpdate = new ArrayList<>();
        for (PartnerFactoryLineUpdateDTO.Row editRow : existingRows) {
            PartnerFactoryLineEntity locked = lockedMap.get(editRow.getId());
            PartnerFactoryLineEntity merged = mergeExistingLine(locked, editRow);
            // 动态列单独修改也推进本行乐观锁，防止旧工作簿覆盖。
            if (hasLineBusinessChanges(locked, merged)
                    || editRow.getRowExtensions() != null && !editRow.getRowExtensions().isEmpty()) {
                lockedToUpdate.add(locked);
                targetToUpdate.add(merged);
            }
        }
        if (toInsert.isEmpty() && lockedToUpdate.isEmpty()) {
            return;
        }

        RequestUtil.verifyCurrentSession();
        for (PartnerFactoryLineEntity entity : toInsert) {
            int inserted = partnerFactoryLineDao.insert(entity);
            if (inserted != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "新增生产线失败，请刷新后重试",
                        "updateLines", String.valueOf(factoryId));
            }
        }
        for (int index = 0; index < lockedToUpdate.size(); index++) {
            persistLineDiff(factoryId, lockedToUpdate.get(index), targetToUpdate.get(index));
        }

        PartnerRows.LINES.save(pageFields, factoryId, input.getRows(),
                input.getRows().stream().map(PartnerFactoryLineUpdateDTO.Row::getId).toList(),
                toInsert.stream().map(PartnerFactoryLineEntity::getId).toList());
        int totalAffected = toInsert.size() + lockedToUpdate.size();
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.FACTORY,
                factoryId,
                DataChangeLogActionEnum.UPDATE,
                "修改生产线（" + totalAffected + " 条）",
                List.of()
        );
        log.info("加工厂生产线 - 保存生产线成功, affectedCount: {}", totalAffected);
    }

    /**
     * 批量逻辑删除加工厂生产线明细，不修改基本信息 {@code workLineQty}。
     *
     * <p>执行流程：步骤一 -> 校验删除行仅包含定位 ID 与版本号，拒绝夹带业务变更字段及重复 ID ->
     * 步骤二 -> 锁定父档两级表与按升序锁定目标生产线行，核对归属与版本 ->
     * 步骤三 -> 复核会话，日容量或排产已引用时整批拒绝，否则逐条条件逻辑删除并校验影响行数 ->
     * 步骤四 -> 向父档投递提交后审计事件。</p>
     *
     * @param input 生产线批量删除请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteLines(PartnerFactoryLineUpdateDTO input) {
        Long factoryId = input.getArchiveId();
        log.info("加工厂生产线 - 删除生产线, factoryId: {}", factoryId);
        rejectUnknownLineFields(input.getRows(), "deleteLines");

        Set<Long> uniqueIds = new HashSet<>();
        for (PartnerFactoryLineUpdateDTO.Row row : input.getRows()) {
            if (row.getId() == null || row.getVersion() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除生产线必须提供主键与版本号",
                        "deleteLines", String.valueOf(factoryId));
            }
            if (!row.submittedFields().isEmpty() || row.getRowExtensions() != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除生产线仅允许提供定位主键与版本号",
                        "deleteLines", String.valueOf(row.getId()));
            }
            if (!uniqueIds.add(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复的生产线",
                        "deleteLines", String.valueOf(row.getId()));
            }
        }

        // 锁定父档两级表及目标生产线行并核对归属与乐观锁版本
        partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, factoryId, input.getVersion());
        lockAndCheckExtension(factoryId, input.getExtensionVersion(), "deleteLines");
        Map<Long, PartnerFactoryLineEntity> lockedMap = lockAndValidateExistingLines(factoryId, input.getRows());

        RequestUtil.verifyCurrentSession();
        // 复用日容量写入时的产线锁，整批检查已设置但尚未排产的日期，不回传配置详情。
        if (scheduleCapacityDao.referencesLines(lockedMap.keySet())) {
            // 仅提示存在引用，避免透露未授权的产能和排期。
            throw businessError(UserErrorCode.PARAM_ERROR, "所选生产线已有日产能设置，无法删除",
                    "deleteLines", String.valueOf(factoryId));
        }
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (PartnerFactoryLineUpdateDTO.Row row : input.getRows()) {
            PartnerFactoryLineEntity locked = lockedMap.get(row.getId());
            if (super.baseMapper.referencedBySupply(locked.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR,"生产线已有排产记录，无法删除","deleteLines",String.valueOf(locked.getId()));
            }
            int affected = super.baseMapper.logicDeleteLine(
                    locked.getId(), factoryId, locked.getVersion(), operatorId, now);
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产线已变更，请刷新后重试",
                        "deleteLines", String.valueOf(locked.getId()));
            }
        }
        PartnerRows.LINES.remove(pageFields, factoryId, uniqueIds);
        // 删除生产线不反写 partner_factory.work_line_qty，仅投递父档审计摘要
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.FACTORY,
                factoryId,
                DataChangeLogActionEnum.DELETE,
                "删除生产线（" + input.getRows().size() + " 条）",
                List.of()
        );
        log.info("加工厂生产线 - 删除生产线成功, count: {}", input.getRows().size());
    }

    /**
     * 构造安全查询副本：清理空白、转义 LIKE 通配符、复制表头条件并展开所选加工厂分类子树。
     *
     * <p>执行流程：步骤一 -> 复制分页、排序与基础筛选条件并转义模糊搜索词 ->
     * 步骤二 -> 若提供 categoryId 则委托分类服务查询加工厂有效子树 ID 列表，未命中标记短路 ->
     * 步骤三 -> 复制并转义表头过滤值后返回副本。</p>
     *
     * @param source 原始请求查询参数
     * @return 安全可交给 XML 执行的查询副本
     */
    private PartnerFactoryQueryDTO prepareSafeQuery(PartnerFactoryQueryDTO source) {
        PartnerFactoryQueryDTO copy = new PartnerFactoryQueryDTO();
        copy.setPageNum(source.getPageNum());
        copy.setPageSize(source.getPageSize());
        copy.setSearchCount(source.getSearchCount());
        copy.setSortItemList(source.getSortItemList());
        basicReferences.verifyQuery(source);
        copy.setHeaderSort(source.getHeaderSort());
        copy.setKeyword(escapeLikeTerm(source.getKeyword()));
        copy.setCode(escapeLikeTerm(source.getCode()));
        copy.setName(escapeLikeTerm(source.getName()));
        copy.setExternalCode(escapeLikeTerm(source.getExternalCode()));
        copy.setStatus(source.getStatus());
        copy.setTypeId(source.getTypeId());
        copy.setCategoryId(source.getCategoryId());
        copy.setIsGroupSchedule(source.getIsGroupSchedule());
        copy.setHandoverPoint(source.getHandoverPoint());
        if (source.getProcessId() != null) {
            // 按外发工序筛选须同时满足加工厂字段查看权、外发工序查询权及外发工序编码或名称查看权
            requireOutsourceReadAccess("queryPage", String.valueOf(source.getProcessId()));
            copy.setProcessId(source.getProcessId());
        }
        if (source.getNodeId() != null) {
            // 按生产节点反查须先验加工厂查询权、nodeIds 查看权、节点查询权/名称查看权及节点存在性与可见范围
            verifyNodeFilterAccess(source.getNodeId());
            copy.setNodeId(source.getNodeId());
        }

        if (source.getHeaderFilters() != null && !source.getHeaderFilters().isEmpty()) {
            List<PageParam.HeaderFilter> escapedFilters = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    escapedFilters.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                // 转义反斜杠与通配符，既防止 LIKE 注入又不改变中文枚举/状态精确字面值
                cloned.setValue(escapeLikeRaw(filter.getValue()));
                escapedFilters.add(cloned);
            }
            copy.setHeaderFilters(escapedFilters);
        }

        if (source.getCategoryId() != null) {
            List<Long> subtreeIds = partnerCategoryService.querySubtreeIds(
                    PartnerArchiveEnum.FACTORY, source.getCategoryId());
            if (subtreeIds == null || subtreeIds.isEmpty()) {
                copy.setCategoryNotFound(true);
            } else {
                copy.setCategorySubtreeIds(subtreeIds);
            }
        }
        return copy;
    }

    /**
     * 批量补齐加工厂视图列表中的关联有序 ID 与显示名称、图片预览文件、受控联系人与操作人姓名。
     *
     * <p>执行流程：步骤一 -> 收集本批加工厂主键及涉及的字典、角色、文件、用户 ID ->
     * 步骤二 -> 仅对当前具备查看权的受控关联执行单次批量 IN 查询（无查看权不发无用关联查询） ->
     * 步骤三 -> 按有序关系逐条回填到每个 PartnerFactoryVO 实例。</p>
     *
     * @param records         待补齐的加工厂视图列表
     * @param skipContactLoad 是否跳过从主表补查其他联系人（详情场景已直接加载主档实体）
     */
    private void enrichFactoryVos(List<PartnerFactoryVO> records, boolean skipContactLoad) {
        basicReferences.fill(records);
        List<Long> factoryIds = new ArrayList<>(records.size());
        for (PartnerFactoryVO vo : records) {
            factoryIds.add(vo.getId());
        }

        boolean canViewTypes = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "typeIds");
        boolean canViewCategories = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "categoryIds");
        boolean canViewPayType = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "payTypeId");
        boolean canViewInvoiceType = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "invoiceTypeId");
        boolean canViewRoles = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "pcRoleIds");
        boolean canViewImg1 = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        boolean canViewImg2 = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, PartnerArchiveService.FIELD_IMAGE_FILE_ID_2);
        boolean canViewImg3 = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, PartnerArchiveService.FIELD_IMAGE_FILE_ID_3);
        boolean canViewContacts = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, PartnerArchiveService.FIELD_OTHER_CONTACT_SLOT);
        boolean hasCustomerQuery = hasOperationPermission(CustomerStatusEnum.PERM_QUERY);
        boolean canViewCustomerCode = hasCustomerQuery
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        boolean canViewCustomerName = hasCustomerQuery
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
        boolean canViewProcessIds = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "processIds");
        boolean hasOutsourceQuery = hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY);
        boolean canViewOutsourceCode = hasOutsourceQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "code");
        boolean canViewOutsourceName = hasOutsourceQuery
                && fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name");
        boolean canAccessOutsource = canViewProcessIds && hasOutsourceQuery
                && (canViewOutsourceCode || canViewOutsourceName);
        boolean canViewNodeIds = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, FIELD_NODE_IDS);
        boolean hasApsNodeQuery = hasOperationPermission(ApsNodeEntity.PERM_QUERY);
        boolean canViewApsNodeName = hasApsNodeQuery
                && fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_APS_NODE_NAME);
        boolean canAccessApsNode = canViewNodeIds && hasApsNodeQuery && canViewApsNodeName;

        // 1. 批量查询加工类型有序映射与字典项名称
        Map<Long, List<Long>> typeIdsByFactory = canViewTypes ? queryFactoryTypeIdMap(factoryIds) : Collections.emptyMap();
        // 2. 批量查询加工厂分类有序映射与分类名称
        Map<Long, List<Long>> catIdsByFactory = canViewCategories
                ? partnerArchiveService.queryCategoryIdMap(factoryIds) : Collections.emptyMap();
        // 3. 仅在具备完整生产节点查看权限时批量查询加工厂关联的生产节点关系
        Map<Long, List<Long>> nodeIdsByFactory = canAccessApsNode
                ? queryFactoryNodeIdMap(factoryIds) : Collections.emptyMap();

        // 收集待批量解析的字典项、分类、角色、文件及用户主键
        Set<Long> dictDataIds = new LinkedHashSet<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        Set<Long> roleIds = new LinkedHashSet<>();
        Set<Long> fileIds = new LinkedHashSet<>();
        Set<Long> customerIds = new LinkedHashSet<>();
        Set<Long> outsourceIds = new LinkedHashSet<>();
        Set<Long> apsNodeIds = new LinkedHashSet<>();

        for (List<Long> ids : typeIdsByFactory.values()) {
            dictDataIds.addAll(ids);
        }
        for (List<Long> ids : catIdsByFactory.values()) {
            categoryIds.addAll(ids);
        }
        for (List<Long> ids : nodeIdsByFactory.values()) {
            apsNodeIds.addAll(ids);
        }
        for (PartnerFactoryVO vo : records) {
            if (canViewPayType && vo.getPayTypeId() != null) {
                dictDataIds.add(vo.getPayTypeId());
            }
            if (canViewInvoiceType && vo.getInvoiceTypeId() != null) {
                dictDataIds.add(vo.getInvoiceTypeId());
            }
            if (canViewRoles && vo.getPcRoleIds() != null) {
                roleIds.addAll(vo.getPcRoleIds());
            }
            if (canViewImg1 && vo.getImageFileId1() != null) {
                fileIds.add(vo.getImageFileId1());
            }
            if (canViewImg2 && vo.getImageFileId2() != null) {
                fileIds.add(vo.getImageFileId2());
            }
            if (canViewImg3 && vo.getImageFileId3() != null) {
                fileIds.add(vo.getImageFileId3());
            }
            if (!hasCustomerQuery) {
                // 缺少客户查询权限时不返回客户关联键与码名，也不执行客户反查
                vo.setCustomerId(null);
                vo.setCustomerCode(null);
                vo.setCustomerName(null);
            } else if ((canViewCustomerCode || canViewCustomerName) && vo.getCustomerId() != null) {
                customerIds.add(vo.getCustomerId());
            }
            if (!canAccessOutsource) {
                // 缺少外发工序查询权或必要查看权时不返回该列且不执行外发工序反查
                vo.setProcessIds(null);
                vo.setProcessNames(null);
            } else if (canViewOutsourceName && vo.getProcessIds() != null && !vo.getProcessIds().isEmpty()) {
                outsourceIds.addAll(vo.getProcessIds());
            }
        }

        Map<Long, String> dictLabelMap = queryDictLabelMapByIds(dictDataIds);
        Map<Long, String> categoryNameMap = queryCategoryNameMapByIds(categoryIds);
        Map<Long, String> roleNameMap = queryRoleNameMapByIds(roleIds);
        Map<Long, FileVO> fileVoMap = queryFileVoMapByIds(fileIds);
        Map<Long, CustomerArchiveEntity> customerMap = customerIds.isEmpty()
                ? Collections.emptyMap() : customerArchiveService.queryBasicMapByIds(customerIds);
        Map<Long, ProcessOutsourceEntity> outsourceMap = queryOutsourceBasicMapByIds(outsourceIds);
        // 借助 ApsNodeService.queryReferences 按当前用户 APS_NODE 数据范围批量过滤并取回可见节点名称
        Map<Long, String> visibleApsNodeNameMap = queryVisibleApsNodeNameMap(apsNodeIds);

        // 列表场景仅在具备其他联系人查看权时通过实体映射批量补齐受控联系人
        Map<Long, List<PartnerContactBO>> contactsByFactory = Collections.emptyMap();
        if (!skipContactLoad && canViewContacts) {
            contactsByFactory = queryVisibleContactsMap(factoryIds);
        }

        // 逐条回填各视图对象的关联有序集合与名称
        for (PartnerFactoryVO vo : records) {
            if (canViewTypes) {
                List<Long> tIds = typeIdsByFactory.getOrDefault(vo.getId(), List.of());
                vo.setTypeIds(tIds);
                vo.setTypeNames(resolveNamesInOrder(tIds, dictLabelMap));
            }
            if (canViewCategories) {
                List<Long> cIds = catIdsByFactory.getOrDefault(vo.getId(), List.of());
                vo.setCategoryIds(cIds);
                vo.setCategoryNames(resolveNamesInOrder(cIds, categoryNameMap));
            }
            if (canViewPayType && vo.getPayTypeId() != null) {
                String dictLabel = dictLabelMap.get(vo.getPayTypeId());
                if (dictLabel != null) {
                    vo.setPayTypeName(dictLabel);
                }
            }
            if (canViewInvoiceType && vo.getInvoiceTypeId() != null) {
                vo.setInvoiceTypeName(dictLabelMap.get(vo.getInvoiceTypeId()));
            }
            if (canViewRoles) {
                List<Long> rIds = vo.getPcRoleIds() == null ? List.of() : vo.getPcRoleIds();
                vo.setPcRoleIds(rIds);
                vo.setPcRoleNames(resolveNamesInOrder(rIds, roleNameMap));
            }
            if (canViewImg1 && vo.getImageFileId1() != null) {
                vo.setImageFile1(fileVoMap.get(vo.getImageFileId1()));
            }
            if (canViewImg2 && vo.getImageFileId2() != null) {
                vo.setImageFile2(fileVoMap.get(vo.getImageFileId2()));
            }
            if (canViewImg3 && vo.getImageFileId3() != null) {
                vo.setImageFile3(fileVoMap.get(vo.getImageFileId3()));
            }
            if (!skipContactLoad && canViewContacts) {
                vo.setOtherContacts(contactsByFactory.getOrDefault(vo.getId(), List.of()));
            }
            if (hasCustomerQuery && vo.getCustomerId() != null && (canViewCustomerCode || canViewCustomerName)) {
                CustomerArchiveEntity customer = customerMap.get(vo.getCustomerId());
                if (customer != null) {
                    vo.setCustomerCode(canViewCustomerCode ? customer.getCode() : null);
                    vo.setCustomerName(canViewCustomerName ? customer.getName() : null);
                }
            }
            if (canAccessOutsource) {
                List<Long> pIds = vo.getProcessIds() == null ? List.of() : vo.getProcessIds();
                vo.setProcessIds(pIds);
                vo.setProcessNames(canViewOutsourceName ? resolveOutsourceNamesInOrder(pIds, outsourceMap) : null);
            }
            if (!canAccessApsNode) {
                // 缺少生产节点查看权或节点查询权时彻底省略键，不泄露任何关联 ID 或名称
                vo.setNodeIds(null);
                vo.setNodeNames(null);
            } else {
                // 仅回显落入当前用户节点数据范围的有效生产节点 ID 及一一对应名称，隐藏跨部门节点
                List<Long> rawNodeIds = nodeIdsByFactory.getOrDefault(vo.getId(), List.of());
                List<Long> visibleIds = new ArrayList<>(rawNodeIds.size());
                List<String> visibleNames = new ArrayList<>(rawNodeIds.size());
                for (Long nodeId : rawNodeIds) {
                    String nodeName = visibleApsNodeNameMap.get(nodeId);
                    if (nodeName != null) {
                        visibleIds.add(nodeId);
                        visibleNames.add(nodeName);
                    }
                }
                vo.setNodeIds(visibleIds);
                vo.setNodeNames(visibleNames);
            }
        }
    }

    /**
     * 将主档实体与加工厂扩展实体合并组装为单个展示视图对象。
     *
     * <p>执行流程：步骤一 -> 复制主档开放字段 -> 步骤二 -> 复制加工厂扩展开放字段与两级版本号后返回。</p>
     *
     * @param archive   有效往来单位主档实体
     * @param extension 有效加工厂扩展实体
     * @return 组装后的加工厂展示视图对象
     */
    private PartnerFactoryVO assembleSingleFactoryVo(PartnerArchiveEntity archive, PartnerFactoryEntity extension) {
        PartnerFactoryVO vo = new PartnerFactoryVO();
        vo.setId(archive.getId());
        vo.setVersion(archive.getVersion());
        vo.setExtensionVersion(extension.getVersion());
        vo.setArchiveType(archive.getArchiveType());
        vo.setCode(archive.getCode());
        vo.setExternalCode(archive.getExternalCode());
        vo.setSourceTenantId(archive.getSourceTenantId());
        vo.setSourceId(archive.getSourceId());
        vo.setName(archive.getName());
        vo.setShortName(archive.getShortName());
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
        vo.setPayee(archive.getPayee());
        vo.setPayTypeId(archive.getPayTypeId());
        vo.setCountryId(archive.getCountryId());
        vo.setCovenantId(archive.getCovenantId());
        vo.setCurrencyId(archive.getCurrencyId());
        vo.setExchangeRate(archive.getExchangeRate());
        vo.setOrderCompanyIds(archive.getOrderCompanyIds());
        vo.setCurrencyName(archive.getCurrencyName());
        vo.setPayTypeName(archive.getPayTypeName());
        vo.setDiscountRate(archive.getDiscountRate());
        vo.setBankName1(archive.getBankName1());
        vo.setBankAccount1(PartnerAccountService.masked(archive.getBankAccount1()));
        vo.setBankName2(extension.getBankName2());
        vo.setBankAccount2(PartnerAccountService.masked(archive.getBankAccount2()));
        vo.setInvoiceTypeId(archive.getInvoiceTypeId());
        vo.setInvoiceTax(archive.getInvoiceTax());
        vo.setAlipayAccount(PartnerAccountService.masked(archive.getAlipayAccount()));
        vo.setTrade(archive.getTrade());
        vo.setPayTaxType(archive.getPayTaxType());
        vo.setVatRegNumber(archive.getVatRegNumber());
        vo.setIsInvoice(archive.getIsInvoice());
        vo.setTaxRate(archive.getTaxRate());
        vo.setImageFileId1(archive.getImageFileId1());
        vo.setImageFileId2(archive.getImageFileId2());
        vo.setImageFileId3(archive.getImageFileId3());
        vo.setPcRoleIds(archive.getPcRoleIds() == null ? List.of() : archive.getPcRoleIds());
        vo.setExtendStr1(archive.getExtendStr1());
        vo.setExtendStr2(archive.getExtendStr2());
        vo.setExtendStr3(archive.getExtendStr3());
        vo.setRemark(archive.getRemark());
        vo.setStatus(archive.getStatus());
        vo.setHandoverPoint(extension.getHandoverPoint());
        vo.setProduceEfficiency(extension.getProduceEfficiency());
        vo.setScheduleCount(extension.getScheduleCount());
        vo.setApsIdx(extension.getApsIdx());
        vo.setIsAutoAps(extension.getIsAutoAps());
        vo.setSendRefuse(extension.getSendRefuse());
        vo.setReturnRefuse(extension.getReturnRefuse());
        vo.setIsGroupSchedule(extension.getIsGroupSchedule());
        vo.setIsFactorySchedule(extension.getIsFactorySchedule());
        vo.setTaxNumber(extension.getTaxNumber());
        vo.setCountryRegion(extension.getCountryRegion());
        vo.setPayCompanyId(extension.getPayCompanyId());
        vo.setDailyQty(extension.getDailyQty());
        vo.setProduceUnit(extension.getProduceUnit());
        vo.setCpm(extension.getCpm());
        vo.setOutsourceType(extension.getOutsourceType());
        vo.setIsMaterial(extension.getIsMaterial());
        vo.setCertificationRequire(extension.getCertificationRequire() == null
                ? List.of() : extension.getCertificationRequire());
        vo.setQualityRequirement(extension.getQualityRequirement() == null
                ? List.of() : extension.getQualityRequirement());
        vo.setProcessIds(extension.getProcessIds() == null ? List.of() : extension.getProcessIds());
        vo.setWorkLineQty(extension.getWorkLineQty());
        vo.setLatheOperatorQty(extension.getLatheOperatorQty());
        vo.setOtherStaffQty(extension.getOtherStaffQty());
        vo.setTotalStaffQty(extension.getTotalStaffQty());
        vo.setIsGenCustomer(derivedIsGenCustomer(extension.getCustomerId()));
        vo.setCustomerId(extension.getCustomerId());
        vo.setCreateBy(archive.getCreateBy());
        vo.setCreateTime(archive.getCreateTime());
        vo.setUpdateBy(archive.getUpdateBy());
        vo.setUpdateTime(archive.getUpdateTime());
        return vo;
    }

    /**
     * 将加工厂展示视图转换为服务端文本化后的 Excel 导出模型。
     *
     * <p>执行流程：步骤一 -> 逐项将枚举、布尔标志、集合列表、数值与日期格式化为可读文字并写入 ExcelVO 返回。</p>
     *
     * @param vo 加工厂视图对象
     * @return 转换后的导出行对象
     */
    private PartnerFactoryExcelVO toExcelVo(PartnerFactoryVO vo) {
        PartnerFactoryExcelVO excel = new PartnerFactoryExcelVO();
        excel.setCode(vo.getCode());
        excel.setExternalCode(vo.getExternalCode());
        excel.setName(vo.getName());
        excel.setShortName(vo.getShortName());
        excel.setTypeNames(joinTexts(vo.getTypeNames()));
        excel.setCategoryNames(joinTexts(vo.getCategoryNames()));
        PartnerFactoryEnum.HandoverPoint point = PartnerFactoryEnum.HandoverPoint.fromValue(vo.getHandoverPoint());
        excel.setHandoverPoint(point == null ? null : point.getDesc());
        excel.setStatus(formatStatusText(vo.getStatus()));
        excel.setEmail(vo.getEmail());
        excel.setContactName(vo.getContactName());
        excel.setContactPhone(vo.getContactPhone());
        excel.setContactEmail(vo.getContactEmail());
        excel.setContactPosition(vo.getContactPosition());
        excel.setContactRemark(vo.getContactRemark());
        excel.setAddress(vo.getAddress());
        excel.setOtherAddress(vo.getOtherAddress());
        excel.setCountryRegion(vo.getCountryRegion());
        excel.setWechat(vo.getWechat());
        excel.setQq(vo.getQq());
        excel.setCreditCode(vo.getCreditCode());
        excel.setFax(vo.getFax());
        excel.setPayee(vo.getPayee());
        excel.setBankName1(vo.getBankName1());
        excel.setBankAccount1(vo.getBankAccount1());
        excel.setBankName2(vo.getBankName2());
        excel.setBankAccount2(vo.getBankAccount2());
        excel.setAlipayAccount(vo.getAlipayAccount());
        excel.setPayTypeName(vo.getPayTypeName());
        excel.setPayCompanyName(vo.getPayCompanyName());
        excel.setExchangeRate(vo.getExchangeRate() == null ? null : vo.getExchangeRate().stripTrailingZeros().toPlainString());
        excel.setOrderCompanyNames(vo.getOrderCompanyNames());
        excel.setCovenantName(vo.getCovenantName());
        excel.setCurrencyName(vo.getCurrencyName());
        excel.setDiscountRate(formatDecimal(vo.getDiscountRate()));
        excel.setTaxNumber(vo.getTaxNumber());
        excel.setInvoiceTypeName(vo.getInvoiceTypeName());
        excel.setInvoiceTax(formatDecimal(vo.getInvoiceTax()));
        excel.setTaxRate(formatDecimal(vo.getTaxRate()));
        excel.setIsInvoice(formatYesNo(vo.getIsInvoice()));
        excel.setVatRegNumber(vo.getVatRegNumber());
        excel.setTrade(vo.getTrade());
        excel.setPayTaxType(vo.getPayTaxType());
        excel.setProduceEfficiency(formatDecimal(vo.getProduceEfficiency()));
        excel.setDailyQty(formatInteger(vo.getDailyQty()));
        excel.setProduceUnit(vo.getProduceUnit());
        excel.setCpm(formatDecimal(vo.getCpm()));
        PartnerFactoryEnum.OutsourceType outsource = PartnerFactoryEnum.OutsourceType.fromValue(vo.getOutsourceType());
        excel.setOutsourceType(outsource == null ? null : outsource.getDesc());
        excel.setIsMaterial(formatYesNo(vo.getIsMaterial()));
        excel.setCertificationRequire(joinTexts(vo.getCertificationRequire()));
        excel.setQualityRequirement(joinTexts(vo.getQualityRequirement()));
        excel.setWorkLineQty(formatInteger(vo.getWorkLineQty()));
        excel.setLatheOperatorQty(formatInteger(vo.getLatheOperatorQty()));
        excel.setOtherStaffQty(formatInteger(vo.getOtherStaffQty()));
        excel.setTotalStaffQty(formatInteger(vo.getTotalStaffQty()));
        excel.setScheduleCount(formatInteger(vo.getScheduleCount()));
        excel.setApsIdx(formatInteger(vo.getApsIdx()));
        excel.setIsAutoAps(formatYesNo(vo.getIsAutoAps()));
        excel.setSendRefuse(formatYesNo(vo.getSendRefuse()));
        excel.setReturnRefuse(formatYesNo(vo.getReturnRefuse()));
        excel.setIsGroupSchedule(formatYesNo(vo.getIsGroupSchedule()));
        excel.setIsFactorySchedule(formatYesNo(vo.getIsFactorySchedule()));
        excel.setPcRoleNames(joinTexts(vo.getPcRoleNames()));
        excel.setExtendStr1(vo.getExtendStr1());
        excel.setExtendStr2(vo.getExtendStr2());
        excel.setExtendStr3(vo.getExtendStr3());
        excel.setRemark(vo.getRemark());
        excel.setCreateByName(vo.getCreateByName());
        excel.setCreateTime(formatDateTime(vo.getCreateTime()));
        excel.setUpdateByName(vo.getUpdateByName());
        excel.setUpdateTime(formatDateTime(vo.getUpdateTime()));
        excel.setIsGenCustomer(formatYesNo(vo.getIsGenCustomer()));
        excel.setCustomerCode(vo.getCustomerCode());
        excel.setCustomerName(vo.getCustomerName());
        excel.setProcessNames(joinTexts(vo.getProcessNames()));
        return excel;
    }

    /**
     * 锁定有效加工厂扩展记录并核对客户端期望扩展版本号。
     *
     * <p>执行流程：步骤一 -> 调用 DAO lockExtension 加行锁 ->
     * 步骤二 -> 不存在抛出 DATA_NOT_EXIST，提供期望版本号且不一致抛出 AUTHORIZATION_CONFLICT。</p>
     *
     * @param id              加工厂主键 ID
     * @param expectedVersion 期望扩展版本号，传 {@code null} 时仅校验存在
     * @param action          操作标识
     * @return 已加行锁的有效加工厂扩展实体
     */
    private PartnerFactoryEntity lockAndCheckExtension(Long id, Integer expectedVersion, String action) {
        PartnerFactoryEntity locked = super.baseMapper.lockExtension(id);
        if (locked == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工厂扩展资料不存在或已删除", action, String.valueOf(id));
        }
        if (expectedVersion != null && !Objects.equals(expectedVersion, locked.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂资料已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return locked;
    }

    /**
     * 按最新锁定的主档、扩展、分类与加工类型构造同类型更新 DTO，供 {@link FieldAccess#merge} 使用。
     *
     * <p>执行流程：步骤一 -> 将主档、扩展与关联有序 ID 全量回填到新的 PartnerFactoryUpdateDTO 中返回。</p>
     *
     * @param archive     已锁定主档原值
     * @param ext         已锁定工厂扩展原值
     * @param categoryIds 当前有序分类 ID 列表
     * @param typeIds     当前有序加工类型 ID 列表
     * @return 承载数据库原值的更新 DTO
     */
    private PartnerFactoryUpdateDTO buildOriginalUpdateDto(PartnerArchiveEntity archive,
                                                           PartnerFactoryEntity ext,
                                                           List<Long> categoryIds,
                                                           List<Long> typeIds) {
        PartnerFactoryUpdateDTO dto = new PartnerFactoryUpdateDTO();
        dto.setId(archive.getId());
        dto.setVersion(archive.getVersion());
        dto.setExtensionVersion(ext.getVersion());
        dto.setCode(archive.getCode());
        dto.setExternalCode(archive.getExternalCode());
        dto.setName(archive.getName());
        dto.setShortName(archive.getShortName());
        dto.setTypeIds(typeIds);
        dto.setCategoryIds(categoryIds);
        dto.setEmail(archive.getEmail());
        dto.setContactName(archive.getContactName());
        dto.setContactPhone(archive.getContactPhone());
        dto.setContactEmail(archive.getContactEmail());
        dto.setContactPosition(archive.getContactPosition());
        dto.setContactRemark(archive.getContactRemark());
        dto.setOtherContacts(archive.getOtherContacts());
        dto.setAddress(archive.getAddress());
        dto.setOtherAddress(archive.getOtherAddress());
        dto.setCountryRegion(ext.getCountryRegion());
        dto.setPayCompanyId(ext.getPayCompanyId());
        dto.setWechat(archive.getWechat());
        dto.setQq(archive.getQq());
        dto.setCreditCode(archive.getCreditCode());
        dto.setFax(archive.getFax());
        dto.setPayee(archive.getPayee());
        dto.setPayTypeId(archive.getPayTypeId());
        dto.setCountryId(archive.getCountryId());
        dto.setCovenantId(archive.getCovenantId());
        dto.setCurrencyId(archive.getCurrencyId());
        dto.setExchangeRate(archive.getExchangeRate());
        dto.setOrderCompanyIds(archive.getOrderCompanyIds());
        dto.setDiscountRate(archive.getDiscountRate());
        dto.setBankName1(archive.getBankName1());
        dto.setBankAccount1(archive.getBankAccount1());
        dto.setBankName2(ext.getBankName2());
        dto.setBankAccount2(archive.getBankAccount2());
        dto.setAlipayAccount(archive.getAlipayAccount());
        dto.setTaxNumber(ext.getTaxNumber());
        dto.setInvoiceTypeId(archive.getInvoiceTypeId());
        dto.setInvoiceTax(archive.getInvoiceTax());
        dto.setTaxRate(archive.getTaxRate());
        dto.setIsInvoice(archive.getIsInvoice());
        dto.setVatRegNumber(archive.getVatRegNumber());
        dto.setTrade(archive.getTrade());
        dto.setPayTaxType(archive.getPayTaxType());
        dto.setHandoverPoint(ext.getHandoverPoint());
        dto.setProduceEfficiency(ext.getProduceEfficiency());
        dto.setScheduleCount(ext.getScheduleCount());
        dto.setApsIdx(ext.getApsIdx());
        dto.setIsAutoAps(ext.getIsAutoAps());
        dto.setSendRefuse(ext.getSendRefuse());
        dto.setReturnRefuse(ext.getReturnRefuse());
        dto.setIsGroupSchedule(ext.getIsGroupSchedule());
        dto.setIsFactorySchedule(ext.getIsFactorySchedule());
        dto.setDailyQty(ext.getDailyQty());
        dto.setProduceUnit(ext.getProduceUnit());
        dto.setCpm(ext.getCpm());
        dto.setOutsourceType(ext.getOutsourceType());
        dto.setIsMaterial(ext.getIsMaterial());
        dto.setCertificationRequire(ext.getCertificationRequire() == null
                ? null : new ArrayList<>(ext.getCertificationRequire()));
        dto.setQualityRequirement(ext.getQualityRequirement() == null
                ? null : new ArrayList<>(ext.getQualityRequirement()));
        dto.setProcessIds(ext.getProcessIds() == null ? null : new ArrayList<>(ext.getProcessIds()));
        dto.setWorkLineQty(ext.getWorkLineQty());
        dto.setLatheOperatorQty(ext.getLatheOperatorQty());
        dto.setOtherStaffQty(ext.getOtherStaffQty());
        dto.setTotalStaffQty(ext.getTotalStaffQty());
        dto.setPcRoleIds(archive.getPcRoleIds() == null ? null : new ArrayList<>(archive.getPcRoleIds()));
        dto.setImageFileId1(archive.getImageFileId1());
        dto.setImageFileId2(archive.getImageFileId2());
        dto.setImageFileId3(archive.getImageFileId3());
        dto.setExtendStr1(archive.getExtendStr1());
        dto.setExtendStr2(archive.getExtendStr2());
        dto.setExtendStr3(archive.getExtendStr3());
        dto.setRemark(archive.getRemark());
        dto.setIsGenCustomer(derivedIsGenCustomer(ext.getCustomerId()));
        return dto;
    }

    /**
     * 对比并同步加工厂扩展表差异列与加工类型有序关系；无任何变化时不写库也不推进扩展版本。
     *
     * <p>执行流程：步骤一 -> 逐列收集扩展表非空改动与显式置 NULL 列，并独立检测客户绑定列差异 ->
     * 步骤二 -> 若提交了加工类型列表则锁定全部历史关系行并检测是否存在增删或顺序变化 ->
     * 步骤三 -> 扩展、绑定与类型均无变化直接返回 false；否则复核会话，按变更类型执行单次带旧版本条件更新，再同步类型关系返回 true。</p>
     *
     * @param beforeExt    已锁定扩展原值
     * @param deltaExt     合并后的扩展目标值
     * @param validTypeIds 已校验的有序加工类型 ID 列表（传 {@code null} 表示未提交并保留原关系）
     * @return 扩展表或加工类型实际发生写入返回 {@code true}
     */
    private boolean updateExtensionAndTypes(PartnerFactoryEntity beforeExt,
                                            PartnerFactoryEntity deltaExt,
                                            List<Long> validTypeIds) {
        PartnerFactoryEntity extPatch = new PartnerFactoryEntity();
        LambdaUpdateWrapper<PartnerFactoryEntity> extWrapper = Wrappers.lambdaUpdate(PartnerFactoryEntity.class)
                .eq(PartnerFactoryEntity::getId, beforeExt.getId());
        boolean otherExtChanged = collectExtensionChanges(beforeExt, deltaExt, extPatch, extWrapper);
        int targetIsGen = derivedIsGenCustomer(deltaExt.getCustomerId());
        deltaExt.setIsGenCustomer(targetIsGen);
        boolean bindingChanged = !Objects.equals(beforeExt.getCustomerId(), deltaExt.getCustomerId())
                || (beforeExt.getIsGenCustomer() != null
                && !Objects.equals(beforeExt.getIsGenCustomer(), targetIsGen));

        List<PartnerFactoryTypeEntity> lockedTypes = null;
        boolean typeChanged = false;
        if (validTypeIds != null) {
            lockedTypes = super.baseMapper.selectAllFactoryTypesForUpdate(beforeExt.getId());
            typeChanged = hasFactoryTypeChanges(lockedTypes, validTypeIds);
        }
        if (!otherExtChanged && !bindingChanged && !typeChanged) {
            return false;
        }

        RequestUtil.verifyCurrentSession();
        if (otherExtChanged) {
            // 将客户绑定列与其他扩展改动合入同一次带旧版本号的更新
            applyExtDiff(beforeExt.getIsGenCustomer(), deltaExt.getIsGenCustomer(),
                    PartnerFactoryEntity::getIsGenCustomer, extPatch::setIsGenCustomer, extWrapper);
            applyExtDiff(beforeExt.getCustomerId(), deltaExt.getCustomerId(),
                    PartnerFactoryEntity::getCustomerId, extPatch::setCustomerId, extWrapper);
            extPatch.setId(null);
            extPatch.setVersion(beforeExt.getVersion());
            try {
                boolean updated = super.update(extPatch, extWrapper);
                if (!updated) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂扩展资料已变更，请刷新后重试",
                            "updateExtension", String.valueOf(beforeExt.getId()));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("加工厂档案 - 更新扩展触发客户绑定唯一键冲突, factoryId: {}", beforeExt.getId(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂与客户绑定关系冲突");
            }
        } else if (bindingChanged) {
            // 仅客户绑定状态或关联客户 ID 变化时，使用带旧扩展版本的显式条件更新并校验影响行数为 1
            try {
                int affected = super.baseMapper.updateCustomerBinding(
                        beforeExt.getId(), deltaExt.getIsGenCustomer(), deltaExt.getCustomerId(),
                        beforeExt.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
                if (affected != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂扩展资料已变更，请刷新后重试",
                            "updateCustomerBinding", String.valueOf(beforeExt.getId()));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("加工厂档案 - 更新客户绑定触发唯一键冲突, factoryId: {}", beforeExt.getId(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂与客户绑定关系冲突");
            }
        } else {
            // 仅加工类型关系变化时推进扩展表版本号，防止并发覆盖关系变更
            int bumped = super.baseMapper.bumpExtensionVersion(
                    beforeExt.getId(), beforeExt.getVersion(), RequestUtil.getRequestUserId(), DateUtil.now());
            if (bumped != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂扩展资料已变更，请刷新后重试",
                        "bumpExtensionVersion", String.valueOf(beforeExt.getId()));
            }
        }
        if (typeChanged) {
            syncFactoryTypes(beforeExt.getId(), lockedTypes, validTypeIds);
        }
        return true;
    }

    /**
     * 对比加工厂扩展表全部开放列的变更，分别填充带实体补丁与显式置空条件。
     *
     * <p>执行流程：步骤一 -> 逐列比较原值与目标值（小数按数值语义比较） ->
     * 步骤二 -> 返回是否存在任意扩展列变更。</p>
     *
     * @param before  锁定原值
     * @param after   合并目标值
     * @param patch   承载非空改动列的补丁实体
     * @param wrapper 承载显式置 NULL 列的更新条件器
     * @return 存在任意扩展列变化返回 {@code true}
     */
    private boolean collectExtensionChanges(PartnerFactoryEntity before,
                                            PartnerFactoryEntity after,
                                            PartnerFactoryEntity patch,
                                            LambdaUpdateWrapper<PartnerFactoryEntity> wrapper) {
        boolean changed = false;
        changed |= applyExtDiff(before.getHandoverPoint(), after.getHandoverPoint(),
                PartnerFactoryEntity::getHandoverPoint, patch::setHandoverPoint, wrapper);
        changed |= applyExtDecimalDiff(before.getProduceEfficiency(), after.getProduceEfficiency(),
                PartnerFactoryEntity::getProduceEfficiency, patch::setProduceEfficiency, wrapper);
        changed |= applyExtDiff(before.getScheduleCount(), after.getScheduleCount(),
                PartnerFactoryEntity::getScheduleCount, patch::setScheduleCount, wrapper);
        changed |= applyExtDiff(before.getIsAutoAps(), after.getIsAutoAps(),
                PartnerFactoryEntity::getIsAutoAps, patch::setIsAutoAps, wrapper);
        changed |= applyExtDiff(before.getApsIdx(), after.getApsIdx(),
                PartnerFactoryEntity::getApsIdx, patch::setApsIdx, wrapper);
        changed |= applyExtDiff(before.getBankName2(), after.getBankName2(),
                PartnerFactoryEntity::getBankName2, patch::setBankName2, wrapper);
        changed |= applyExtDiff(before.getTaxNumber(), after.getTaxNumber(),
                PartnerFactoryEntity::getTaxNumber, patch::setTaxNumber, wrapper);
        changed |= applyExtDiff(before.getPayCompanyId(), after.getPayCompanyId(),
                PartnerFactoryEntity::getPayCompanyId, patch::setPayCompanyId, wrapper);
        changed |= applyExtDiff(before.getCountryRegion(), after.getCountryRegion(),
                PartnerFactoryEntity::getCountryRegion, patch::setCountryRegion, wrapper);
        changed |= applyExtDiff(before.getSendRefuse(), after.getSendRefuse(),
                PartnerFactoryEntity::getSendRefuse, patch::setSendRefuse, wrapper);
        changed |= applyExtDiff(before.getReturnRefuse(), after.getReturnRefuse(),
                PartnerFactoryEntity::getReturnRefuse, patch::setReturnRefuse, wrapper);
        changed |= applyExtDiff(before.getDailyQty(), after.getDailyQty(),
                PartnerFactoryEntity::getDailyQty, patch::setDailyQty, wrapper);
        changed |= applyExtDiff(before.getProduceUnit(), after.getProduceUnit(),
                PartnerFactoryEntity::getProduceUnit, patch::setProduceUnit, wrapper);
        changed |= applyExtDecimalDiff(before.getCpm(), after.getCpm(),
                PartnerFactoryEntity::getCpm, patch::setCpm, wrapper);
        changed |= applyExtDiff(before.getOutsourceType(), after.getOutsourceType(),
                PartnerFactoryEntity::getOutsourceType, patch::setOutsourceType, wrapper);
        changed |= applyExtDiff(before.getIsMaterial(), after.getIsMaterial(),
                PartnerFactoryEntity::getIsMaterial, patch::setIsMaterial, wrapper);
        changed |= applyExtDiff(before.getCertificationRequire(), after.getCertificationRequire(),
                PartnerFactoryEntity::getCertificationRequire, patch::setCertificationRequire, wrapper);
        changed |= applyExtDiff(before.getQualityRequirement(), after.getQualityRequirement(),
                PartnerFactoryEntity::getQualityRequirement, patch::setQualityRequirement, wrapper);
        changed |= applyExtDiff(before.getWorkLineQty(), after.getWorkLineQty(),
                PartnerFactoryEntity::getWorkLineQty, patch::setWorkLineQty, wrapper);
        changed |= applyExtDiff(before.getLatheOperatorQty(), after.getLatheOperatorQty(),
                PartnerFactoryEntity::getLatheOperatorQty, patch::setLatheOperatorQty, wrapper);
        changed |= applyExtDiff(before.getOtherStaffQty(), after.getOtherStaffQty(),
                PartnerFactoryEntity::getOtherStaffQty, patch::setOtherStaffQty, wrapper);
        changed |= applyExtDiff(before.getTotalStaffQty(), after.getTotalStaffQty(),
                PartnerFactoryEntity::getTotalStaffQty, patch::setTotalStaffQty, wrapper);
        changed |= applyExtDiff(before.getIsGroupSchedule(), after.getIsGroupSchedule(),
                PartnerFactoryEntity::getIsGroupSchedule, patch::setIsGroupSchedule, wrapper);
        changed |= applyExtDiff(before.getIsFactorySchedule(), after.getIsFactorySchedule(),
                PartnerFactoryEntity::getIsFactorySchedule, patch::setIsFactorySchedule, wrapper);
        List<Long> beforeProcessIds = before.getProcessIds() == null ? List.of() : before.getProcessIds();
        List<Long> afterProcessIds = after.getProcessIds() == null ? List.of() : after.getProcessIds();
        if (!Objects.equals(beforeProcessIds, afterProcessIds)) {
            // process_ids 为非空 JSON 列，变化时交由 LongJsonListTypeHandler 写回有序数组
            patch.setProcessIds(afterProcessIds);
            changed = true;
        }
        return changed;
    }

    /**
     * 写入单条新增的导入加工厂记录（主档、默认排产扩展、可选加工类型与提交后审计）。
     *
     * <p>执行流程：步骤一 -> 解析交接点、付款方式、税率/票点与发票类型 ->
     * 步骤二 -> 调用共用档案服务新建主档（默认启用） ->
     * 步骤三 -> 共享主键插入扩展资料与加工类型关系并投递提交后 INSERT 审计事件。</p>
     *
     * @param row                当前导入行
     * @param typeIds            解析后的加工类型 ID 列表，可为空
     * @param payTypeIdByKey     付款方式字典映射
     * @param invoiceTypeIdByKey 发票类型字典映射
     */
    private void insertImportedFactory(PartnerFactoryImportDTO row,
                                       List<Long> typeIds,
                                       Map<String, Long> payTypeIdByKey,
                                       Map<String, Long> invoiceTypeIdByKey) {
        PartnerArchiveEntity archive = new PartnerArchiveEntity();
        archive.setArchiveType(PartnerArchiveEnum.FACTORY.getValue());
        archive.setCode(StringUtils.trimToNull(row.getCode()));
        archive.setName(StringUtils.trimToNull(row.getName()));
        archive.setShortName(StringUtils.trimToNull(row.getShortName()));
        archive.setBankName1(StringUtils.trimToNull(row.getBankName1()));
        archive.setBankAccount1(StringUtils.trimToNull(row.getBankAccount1()));
        archive.setBankAccount2(StringUtils.trimToNull(row.getBankAccount2()));
        archive.setPayee(StringUtils.trimToNull(row.getPayee()));
        archive.setContactPhone(StringUtils.trimToNull(row.getContactPhone()));
        archive.setAddress(StringUtils.trimToNull(row.getAddress()));
        archive.setContactName(StringUtils.trimToNull(row.getContactName()));
        applyImportPayType(archive, row.getPayType(), payTypeIdByKey);
        archive.setTaxRate(parseImportRate(row.getTaxRate(), "税率"));
        archive.setInvoiceTax(parseImportRate(row.getInvoiceTax(), "票点"));
        archive.setInvoiceTypeId(resolveImportInvoiceTypeId(row.getInvoiceType(), invoiceTypeIdByKey));
        archive.setExtendStr1(StringUtils.trimToNull(row.getExtendStr1()));
        archive.setExtendStr3(StringUtils.trimToNull(row.getExtendStr3()));
        archive.setIsInvoice(PartnerArchiveEnum.FLAG_NO);
        archive.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        archive.setOtherContacts(List.of());
        basicReferences.applyImport(archive, row, false);
        archive.setPcRoleIds(List.of());
        archive.setMobileRoleIds(List.of());

        Long factoryId = partnerArchiveService.create(archive, null);
        pageFields.save("partnerFactory", factoryId, null, true);

        PartnerFactoryEntity extension = new PartnerFactoryEntity();
        extension.setId(factoryId);
        // 严格按 4a 规则映射交接点：洗水/成衣外购及其他未识别非空值一律落为 1
        basicReferences.importExtension(extension, row);
        extension.setHandoverPoint(PartnerFactoryEnum.HandoverPoint.fromImportText(row.getHandoverPoint()));
        extension.setBankName2(StringUtils.trimToNull(row.getBankName2()));
        extension.setTaxNumber(StringUtils.trimToNull(row.getTaxNumber()));
        extension.setApsIdx(0);
        extension.setIsAutoAps(PartnerArchiveEnum.FLAG_NO);
        extension.setSendRefuse(PartnerArchiveEnum.FLAG_NO);
        extension.setReturnRefuse(PartnerArchiveEnum.FLAG_NO);
        extension.setIsGroupSchedule(PartnerArchiveEnum.FLAG_NO);
        extension.setIsFactorySchedule(PartnerArchiveEnum.FLAG_NO);
        extension.setCustomerId(null);
        extension.setIsGenCustomer(PartnerArchiveEnum.FLAG_NO);
        extension.setProcessIds(List.of());
        extension.setCertificationRequire(List.of());
        extension.setQualityRequirement(List.of());
        extension.setVersion(INITIAL_VERSION);
        extension.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        if (!super.save(extension)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "导入保存加工厂扩展资料失败",
                    "saveImported", String.valueOf(factoryId));
        }
        if (typeIds != null && !typeIds.isEmpty()) {
            insertFactoryTypes(factoryId, typeIds);
        }
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.FACTORY, factoryId, DataChangeLogActionEnum.INSERT, "Excel 导入新增加工厂档案", List.of());
    }

    /**
     * 按非空列增量更新已有导入加工厂记录（空白单元格绝不覆盖原有字段，不动分类关系）。
     *
     * <p>执行流程：步骤一 -> 锁定该加工厂主档与扩展资料 ->
     * 步骤二 -> 仅将本次导入的非空白列覆盖到副本实体，保留全部空白列与未开放列原值 ->
     * 步骤三 -> 同步主档差异（分类传 null 保留原关系）、扩展差异与加工类型关系并投递提交后审计事件。</p>
     *
     * @param factoryId          已匹配加工厂主键 ID
     * @param row                当前导入行
     * @param typeIds            解析后的加工类型 ID 列表（空白时为 {@code null} 表示保留原类型）
     * @param payTypeIdByKey     付款方式字典映射
     * @param invoiceTypeIdByKey 发票类型字典映射
     */
    private void updateImportedFactory(Long factoryId,
                                       PartnerFactoryImportDTO row,
                                       List<Long> typeIds,
                                       Map<String, Long> payTypeIdByKey,
                                       Map<String, Long> invoiceTypeIdByKey,
                                       Set<Long> lockedCustomerIds) {
        PartnerArchiveEntity beforeArchive = partnerArchiveService.lock(PartnerArchiveEnum.FACTORY, factoryId, null);
        PartnerFactoryEntity beforeExt = lockAndCheckExtension(factoryId, null, "saveImported");

        PartnerArchiveEntity deltaArchive = copyArchiveAllFields(beforeArchive);
        String nextName = StringUtils.trimToNull(row.getName());
        if (nextName != null) {
            deltaArchive.setName(nextName);
        }
        // 单一事实源：以 partner_factory.customer_id IS NOT NULL 判定已绑定客户；
        // 锁后重查防漂移：若需联动改名但真实绑定客户不在预锁集合内，严禁回头锁客户，立即抛 30038 整批回滚重试
        boolean importNameChanged = nextName != null
                && !Objects.equals(StringUtils.trimToNull(beforeArchive.getName()), nextName);
        Long boundCustomerId = beforeExt.getCustomerId();
        if (importNameChanged && boundCustomerId != null && !lockedCustomerIds.contains(boundCustomerId)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户绑定状态已变更，请刷新后重试",
                    "saveImported", String.valueOf(factoryId));
        }
        String nextShortName = StringUtils.trimToNull(row.getShortName());
        if (nextShortName != null) {
            deltaArchive.setShortName(nextShortName);
        }
        String nextBankName1 = StringUtils.trimToNull(row.getBankName1());
        if (nextBankName1 != null) {
            deltaArchive.setBankName1(nextBankName1);
        }
        // 旧档覆盖导入不允许重写账号，空列不参与更新。
        PartnerAccountService.requireUnchanged(deltaArchive,
                StringUtils.isBlank(row.getBankAccount1()) ? deltaArchive.getBankAccount1() : row.getBankAccount1().trim(),
                StringUtils.isBlank(row.getBankAccount2()) ? deltaArchive.getBankAccount2() : row.getBankAccount2().trim(), deltaArchive.getAlipayAccount());
        String nextPayee = StringUtils.trimToNull(row.getPayee());
        if (nextPayee != null) {
            deltaArchive.setPayee(nextPayee);
        }
        String nextPhone = StringUtils.trimToNull(row.getContactPhone());
        if (nextPhone != null) {
            deltaArchive.setContactPhone(nextPhone);
        }
        String nextAddress = StringUtils.trimToNull(row.getAddress());
        if (nextAddress != null) {
            deltaArchive.setAddress(nextAddress);
        }
        String nextContactName = StringUtils.trimToNull(row.getContactName());
        if (nextContactName != null) {
            deltaArchive.setContactName(nextContactName);
        }
        if (StringUtils.isNotBlank(row.getPayType())) {
            applyImportPayType(deltaArchive, row.getPayType(), payTypeIdByKey);
        }
        BigDecimal nextTaxRate = parseImportRate(row.getTaxRate(), "税率");
        if (nextTaxRate != null) {
            deltaArchive.setTaxRate(nextTaxRate);
        }
        BigDecimal nextInvoiceTax = parseImportRate(row.getInvoiceTax(), "票点");
        if (nextInvoiceTax != null) {
            deltaArchive.setInvoiceTax(nextInvoiceTax);
        }
        Long nextInvoiceTypeId = resolveImportInvoiceTypeId(row.getInvoiceType(), invoiceTypeIdByKey);
        if (nextInvoiceTypeId != null) {
            deltaArchive.setInvoiceTypeId(nextInvoiceTypeId);
        }
        String nextExtend1 = StringUtils.trimToNull(row.getExtendStr1());
        if (nextExtend1 != null) {
            deltaArchive.setExtendStr1(nextExtend1);
        }
        String nextExtend3 = StringUtils.trimToNull(row.getExtendStr3());
        if (nextExtend3 != null) {
            deltaArchive.setExtendStr3(nextExtend3);
        }

        PartnerFactoryEntity deltaExt = copyExtensionAllFields(beforeExt);
        basicReferences.applyImport(deltaArchive, row, true);
        basicReferences.importExtension(deltaExt, row);
        Integer nextHandover = PartnerFactoryEnum.HandoverPoint.fromImportText(row.getHandoverPoint());
        if (nextHandover != null) {
            deltaExt.setHandoverPoint(nextHandover);
        }
        String nextBankName2 = StringUtils.trimToNull(row.getBankName2());
        if (nextBankName2 != null) {
            deltaExt.setBankName2(nextBankName2);
        }
        String nextTaxNumber = StringUtils.trimToNull(row.getTaxNumber());
        if (nextTaxNumber != null) {
            deltaExt.setTaxNumber(nextTaxNumber);
        }

        // 26 列模板不含分类列，传 null 保持已有加工厂分类关系不变
        partnerArchiveService.update(beforeArchive, deltaArchive, null);
        // 导入改名时若该厂已绑定客户，同事务联动同步原客户名称（遵循客户审核锁，冲突整批回滚）
        if (importNameChanged && boundCustomerId != null) {
            customerArchiveService.bindOrGenerateForFactory(
                    factoryId, beforeArchive.getCode(), nextName, boundCustomerId);
        }
        updateExtensionAndTypes(beforeExt, deltaExt, typeIds);
        partnerArchiveService.publishBatchAuditEvent(
                PartnerArchiveEnum.FACTORY, factoryId, DataChangeLogActionEnum.UPDATE, "Excel 导入更新加工厂档案", List.of());
    }

    /**
     * 锁内重验单行导入的操作权与全部非空写入列的字段修改权，防止预检到落库间权限变更。
     *
     * <p>执行流程：步骤一 -> 按是否为既有档案校验新建/编辑/改名操作权 ->
     * 步骤二 -> 对本次所有非空白列调用 fieldAccess.requireEdit 核验修改权。</p>
     *
     * @param row     当前导入行
     * @param matched 已锁定库内同编码记录（新建为 {@code null}）
     */
    private void checkImportRowPermissionsInLock(PartnerFactoryImportDTO row, PartnerArchiveEntity matched) {
        String code = StringUtils.trimToNull(row.getCode());
        if (matched == null) {
            requireOperationPermission(PartnerFactoryEnum.PERM_CREATE, "缺少新增加工厂操作权限", "saveImported", code);
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "code");
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "name");
        } else {
            requireOperationPermission(PartnerFactoryEnum.PERM_UPDATE, "缺少编辑加工厂操作权限", "saveImported", code);
            String nextName = StringUtils.trimToNull(row.getName());
            String nextShortName = StringUtils.trimToNull(row.getShortName());
            boolean nameChanged = nextName != null && !Objects.equals(nextName, StringUtils.trimToNull(matched.getName()));
            boolean shortNameChanged = nextShortName != null
                    && !Objects.equals(nextShortName, StringUtils.trimToNull(matched.getShortName()));
            if (nameChanged || shortNameChanged) {
                requireOperationPermission(PartnerFactoryEnum.PERM_RENAME, "缺少加工厂改名权限", "saveImported", code);
            }
            if (nameChanged) {
                fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "name");
            }
        }
        requireFieldEditIfFilled(row.getShortName(), "shortName");
        requireFieldEditIfFilled(row.getHandoverPoint(), "handoverPoint");
        requireFieldEditIfFilled(row.getFactoryType(), "typeIds");
        requireFieldEditIfFilled(row.getBankName1(), "bankName1");
        requireFieldEditIfFilled(row.getBankAccount1(), "bankAccount1");
        requireFieldEditIfFilled(row.getBankName2(), "bankName2");
        requireFieldEditIfFilled(row.getBankAccount2(), "bankAccount2");
        requireFieldEditIfFilled(row.getPayee(), "payee");
        requireFieldEditIfFilled(row.getContactPhone(), "contactPhone");
        requireFieldEditIfFilled(row.getAddress(), "address");
        requireFieldEditIfFilled(row.getContactName(), "contactName");
        requireFieldEditIfFilled(row.getTaxNumber(), "taxNumber");
        requireFieldEditIfFilled(row.getPayType(), "payTypeId");
        requireFieldEditIfFilled(row.getTaxRate(), "taxRate");
        requireFieldEditIfFilled(row.getInvoiceTax(), "invoiceTax");
        requireFieldEditIfFilled(row.getInvoiceType(), "invoiceTypeId");
        requireFieldEditIfFilled(row.getExtendStr1(), "extendStr1");
        requireFieldEditIfFilled(row.getExtendStr3(), "extendStr3");
    }

    /**
     * 按首次出现顺序解析并插入加工厂加工类型关系行。
     *
     * <p>执行流程：步骤一 -> 列表为空直接返回 ->
     * 步骤二 -> 从 sortOrder = 1 起逐条构造关系实体并插入。</p>
     *
     * @param factoryId 加工厂主键 ID
     * @param typeIds   去重保序的有效加工类型 ID 列表
     */
    private void insertFactoryTypes(Long factoryId, List<Long> typeIds) {
        if (typeIds == null || typeIds.isEmpty()) {
            return;
        }
        int sortOrder = 1;
        for (Long typeId : typeIds) {
            PartnerFactoryTypeEntity relation = new PartnerFactoryTypeEntity();
            relation.setFactoryId(factoryId);
            relation.setTypeId(typeId);
            relation.setSortOrder(sortOrder++);
            relation.setVersion(INITIAL_VERSION);
            relation.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            partnerFactoryTypeDao.insert(relation);
        }
    }

    /**
     * 同步指定加工厂的加工类型多选关系：移除项逻辑删除，软删原键原地恢复，顺序变化更新，新项插入。
     *
     * <p>执行流程：步骤一 -> 按 typeId 建立全量历史与有效关系索引 ->
     * 步骤二 -> 逻辑删除不在目标集合中的有效关系 ->
     * 步骤三 -> 按目标顺序从 1 起遍历，分别执行新增、原键恢复或顺序更新。</p>
     *
     * @param factoryId       加工厂主键 ID
     * @param lockedRelations 已锁定的全部加工类型关系（含已逻辑删除行）
     * @param targetIds       去重保序的目标加工类型 ID 列表
     */
    private void syncFactoryTypes(Long factoryId,
                                  List<PartnerFactoryTypeEntity> lockedRelations,
                                  List<Long> targetIds) {
        Map<Long, PartnerFactoryTypeEntity> existingByType = new HashMap<>();
        if (lockedRelations != null) {
            for (PartnerFactoryTypeEntity row : lockedRelations) {
                existingByType.put(row.getTypeId(), row);
            }
        }
        Set<Long> targetSet = new HashSet<>(targetIds);
        for (PartnerFactoryTypeEntity existing : existingByType.values()) {
            if (DeletedEnum.NOT_DELETED.equalsValue(existing.getDeleted())
                    && !targetSet.contains(existing.getTypeId())) {
                int removed = partnerFactoryTypeDao.deleteById(existing.getId());
                if (removed != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型关系已变更，请刷新后重试",
                            "syncFactoryTypes", String.valueOf(factoryId));
                }
            }
        }
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (int index = 0; index < targetIds.size(); index++) {
            Long typeId = targetIds.get(index);
            int sortOrder = index + 1;
            PartnerFactoryTypeEntity existing = existingByType.get(typeId);
            if (existing == null) {
                PartnerFactoryTypeEntity created = new PartnerFactoryTypeEntity();
                created.setFactoryId(factoryId);
                created.setTypeId(typeId);
                created.setSortOrder(sortOrder);
                created.setVersion(INITIAL_VERSION);
                created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                partnerFactoryTypeDao.insert(created);
            } else if (DeletedEnum.DELETED.equalsValue(existing.getDeleted())) {
                // 恢复原软删键避免触发 uk_factory_type 唯一键冲突
                int restored = super.baseMapper.restoreFactoryType(
                        existing.getId(), sortOrder, existing.getVersion(), operatorId, now);
                if (restored != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型关系已变更，请刷新后重试",
                            "restoreFactoryType", String.valueOf(factoryId));
                }
            } else if (!Objects.equals(existing.getSortOrder(), sortOrder)) {
                PartnerFactoryTypeEntity updateRow = new PartnerFactoryTypeEntity();
                updateRow.setId(existing.getId());
                updateRow.setSortOrder(sortOrder);
                updateRow.setVersion(existing.getVersion());
                int updated = partnerFactoryTypeDao.updateById(updateRow);
                if (updated != EXPECTED_AFFECTED_ROWS) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工类型关系已变更，请刷新后重试",
                            "updateFactoryType", String.valueOf(factoryId));
                }
            }
        }
    }

    /**
     * 判断当前有效加工类型顺序列表与目标列表是否存在任意增删或顺序差异。
     *
     * <p>执行流程：步骤一 -> 筛选有效关系行并按 sortOrder 升序排序 ->
     * 步骤二 -> 与目标列表逐位比对 typeId 与 sortOrder 返回结果。</p>
     *
     * @param lockedRelations 已锁定的全部关系行
     * @param targetIds       目标有序类型 ID 列表
     * @return 存在差异返回 {@code true}
     */
    private boolean hasFactoryTypeChanges(List<PartnerFactoryTypeEntity> lockedRelations, List<Long> targetIds) {
        List<PartnerFactoryTypeEntity> active = new ArrayList<>();
        if (lockedRelations != null) {
            for (PartnerFactoryTypeEntity row : lockedRelations) {
                if (DeletedEnum.NOT_DELETED.equalsValue(row.getDeleted())) {
                    active.add(row);
                }
            }
        }
        active.sort(Comparator.comparing(PartnerFactoryTypeEntity::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(PartnerFactoryTypeEntity::getId));
        if (active.size() != targetIds.size()) {
            return true;
        }
        for (int index = 0; index < targetIds.size(); index++) {
            PartnerFactoryTypeEntity row = active.get(index);
            if (!Objects.equals(row.getTypeId(), targetIds.get(index))
                    || !Objects.equals(row.getSortOrder(), index + 1)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 构造待新增的生产线持久化实体并逐项校验字段修改权、必填厂区组别与数值精度。
     *
     * <p>执行流程：步骤一 -> 校验厂区与组别必填及长度 ->
     * 步骤二 -> 按字段修改权校验并填充序号、人数、四项两位小数指标与备注，初始化版本与有效标记。</p>
     *
     * @param factoryId 所属加工厂主键 ID
     * @param row       单条生产线新增行
     * @return 待插入的生产线实体
     */
    private PartnerFactoryLineEntity buildNewLineEntity(Long factoryId, PartnerFactoryLineAddDTO.Row row) {
        String premises = normalizeRequiredLength(row.getFactoryPremises(), MAX_LINE_PREMISES_LENGTH, "厂区");
        String groupName = normalizeRequiredLength(row.getGroupName(), MAX_LINE_GROUP_LENGTH, "组别");

        PartnerFactoryLineEntity entity = new PartnerFactoryLineEntity();
        entity.setFactoryId(factoryId);
        entity.setFactoryPremises(premises);
        entity.setGroupName(groupName);
        entity.setSortOrder(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_SORT_ORDER)
                ? validateNonNegativeInt(row.getSortOrder(), "序号") : null);
        entity.setPeopleQty(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_PEOPLE_QTY)
                ? validateNonNegativeInt(row.getPeopleQty(), "人数") : null);
        entity.setDefaultWorkingHours(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_WORKING_HOURS)
                ? validateLineMetric(row.getDefaultWorkingHours(), "默认工时") : null);
        entity.setDefaultDays(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_DAYS)
                ? validateLineMetric(row.getDefaultDays(), "默认天数") : null);
        entity.setDefaultAttendanceRate(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_ATTENDANCE_RATE)
                ? validateLineMetric(row.getDefaultAttendanceRate(), "默认出勤率") : null);
        entity.setAverageEfficiency(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_AVERAGE_EFFICIENCY)
                ? validateLineMetric(row.getAverageEfficiency(), "平均效率") : null);
        entity.setRemark(canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_REMARK)
                ? normalizeOptionalLength(row.getRemark(), MAX_LINE_REMARK_LENGTH, "备注") : null);
        entity.setVersion(INITIAL_VERSION);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 以数据库锁定生产线原行为基准，按嵌套行 setter 痕迹与逐项字段修改权合并本次更新结果。
     *
     * <p>执行流程：步骤一 -> 复制原行全部业务字段 ->
     * 步骤二 -> 逐项检查属性是否到达且当前具备修改权，符合则校验格式后覆盖目标值，否则保留原值。</p>
     *
     * @param locked 已锁定生产线原值实体
     * @param row    提交的编辑行
     * @return 合并后的目标生产线实体
     */
    private PartnerFactoryLineEntity mergeExistingLine(PartnerFactoryLineEntity locked,
                                                       PartnerFactoryLineUpdateDTO.Row row) {
        PartnerFactoryLineEntity target = new PartnerFactoryLineEntity();
        target.setId(locked.getId());
        target.setFactoryId(locked.getFactoryId());
        target.setSortOrder(locked.getSortOrder());
        target.setFactoryPremises(locked.getFactoryPremises());
        target.setGroupName(locked.getGroupName());
        target.setPeopleQty(locked.getPeopleQty());
        target.setDefaultWorkingHours(locked.getDefaultWorkingHours());
        target.setDefaultDays(locked.getDefaultDays());
        target.setDefaultAttendanceRate(locked.getDefaultAttendanceRate());
        target.setAverageEfficiency(locked.getAverageEfficiency());
        target.setRemark(locked.getRemark());

        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_SORT_ORDER)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_SORT_ORDER)) {
            target.setSortOrder(validateNonNegativeInt(row.getSortOrder(), "序号"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_FACTORY_PREMISES)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_FACTORY_PREMISES)) {
            target.setFactoryPremises(normalizeRequiredLength(row.getFactoryPremises(), MAX_LINE_PREMISES_LENGTH, "厂区"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_GROUP_NAME)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_GROUP_NAME)) {
            target.setGroupName(normalizeRequiredLength(row.getGroupName(), MAX_LINE_GROUP_LENGTH, "组别"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_PEOPLE_QTY)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_PEOPLE_QTY)) {
            target.setPeopleQty(validateNonNegativeInt(row.getPeopleQty(), "人数"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_WORKING_HOURS)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_WORKING_HOURS)) {
            target.setDefaultWorkingHours(validateLineMetric(row.getDefaultWorkingHours(), "默认工时"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_DAYS)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_DAYS)) {
            target.setDefaultDays(validateLineMetric(row.getDefaultDays(), "默认天数"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_ATTENDANCE_RATE)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_DEFAULT_ATTENDANCE_RATE)) {
            target.setDefaultAttendanceRate(validateLineMetric(row.getDefaultAttendanceRate(), "默认出勤率"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_AVERAGE_EFFICIENCY)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_AVERAGE_EFFICIENCY)) {
            target.setAverageEfficiency(validateLineMetric(row.getAverageEfficiency(), "平均效率"));
        }
        if (row.hasSubmitted(PartnerFactoryLineAddDTO.Row.PROP_REMARK)
                && canEditLineField(PartnerFactoryLineAddDTO.Row.PROP_REMARK)) {
            target.setRemark(normalizeOptionalLength(row.getRemark(), MAX_LINE_REMARK_LENGTH, "备注"));
        }
        return target;
    }

    /**
     * 判断生产线合并目标相对数据库锁定原值是否存在实际业务变化。
     *
     * <p>执行流程：步骤一 -> 逐列比较 9 个可写属性（小数按数值语义比较）并返回布尔结果。</p>
     *
     * @param before 原值
     * @param after  目标值
     * @return 存在真实变更返回 {@code true}
     */
    private boolean hasLineBusinessChanges(PartnerFactoryLineEntity before, PartnerFactoryLineEntity after) {
        return !Objects.equals(before.getSortOrder(), after.getSortOrder())
                || !Objects.equals(before.getFactoryPremises(), after.getFactoryPremises())
                || !Objects.equals(before.getGroupName(), after.getGroupName())
                || !Objects.equals(before.getPeopleQty(), after.getPeopleQty())
                || !equalsDecimal(before.getDefaultWorkingHours(), after.getDefaultWorkingHours())
                || !equalsDecimal(before.getDefaultDays(), after.getDefaultDays())
                || !equalsDecimal(before.getDefaultAttendanceRate(), after.getDefaultAttendanceRate())
                || !equalsDecimal(before.getAverageEfficiency(), after.getAverageEfficiency())
                || !Objects.equals(before.getRemark(), after.getRemark());
    }

    /**
     * 按差异列与旧乐观锁版本号持久化单条生产线更新，支持可空字段显式置 NULL。
     *
     * <p>执行流程：步骤一 -> 收集变化列至实体补丁与显式置空包装器 ->
     * 步骤二 -> 带旧版本号执行带实体更新并校验影响行数等于 1。</p>
     *
     * @param factoryId 所属加工厂主键 ID
     * @param before    锁定原值
     * @param after     目标值
     */
    private void persistLineDiff(Long factoryId, PartnerFactoryLineEntity before, PartnerFactoryLineEntity after) {
        PartnerFactoryLineEntity patch = new PartnerFactoryLineEntity();
        LambdaUpdateWrapper<PartnerFactoryLineEntity> wrapper = Wrappers.lambdaUpdate(PartnerFactoryLineEntity.class)
                .eq(PartnerFactoryLineEntity::getId, before.getId())
                .eq(PartnerFactoryLineEntity::getFactoryId, factoryId);
        applyLineDiff(before.getSortOrder(), after.getSortOrder(), PartnerFactoryLineEntity::getSortOrder, patch::setSortOrder, wrapper);
        applyLineDiff(before.getFactoryPremises(), after.getFactoryPremises(), PartnerFactoryLineEntity::getFactoryPremises, patch::setFactoryPremises, wrapper);
        applyLineDiff(before.getGroupName(), after.getGroupName(), PartnerFactoryLineEntity::getGroupName, patch::setGroupName, wrapper);
        applyLineDiff(before.getPeopleQty(), after.getPeopleQty(), PartnerFactoryLineEntity::getPeopleQty, patch::setPeopleQty, wrapper);
        applyLineDecimalDiff(before.getDefaultWorkingHours(), after.getDefaultWorkingHours(), PartnerFactoryLineEntity::getDefaultWorkingHours, patch::setDefaultWorkingHours, wrapper);
        applyLineDecimalDiff(before.getDefaultDays(), after.getDefaultDays(), PartnerFactoryLineEntity::getDefaultDays, patch::setDefaultDays, wrapper);
        applyLineDecimalDiff(before.getDefaultAttendanceRate(), after.getDefaultAttendanceRate(), PartnerFactoryLineEntity::getDefaultAttendanceRate, patch::setDefaultAttendanceRate, wrapper);
        applyLineDecimalDiff(before.getAverageEfficiency(), after.getAverageEfficiency(), PartnerFactoryLineEntity::getAverageEfficiency, patch::setAverageEfficiency, wrapper);
        applyLineDiff(before.getRemark(), after.getRemark(), PartnerFactoryLineEntity::getRemark, patch::setRemark, wrapper);

        patch.setId(null);
        patch.setVersion(before.getVersion());
        int affected = partnerFactoryLineDao.update(patch, wrapper);
        if (affected != EXPECTED_AFFECTED_ROWS) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产线已变更，请刷新后重试",
                    "updateLines", String.valueOf(before.getId()));
        }
    }

    /**
     * 按主键升序锁定本厂全部目标已有生产线并核对归属与行乐观锁版本。
     *
     * <p>执行流程：步骤一 -> 升序排序主键集合并调用 DAO lockLineRows 加行锁 ->
     * 步骤二 -> 逐行核对记录存在且行版本匹配后返回主键映射。</p>
     *
     * @param factoryId 所属加工厂主键 ID
     * @param rows      待处理已有行列表
     * @return 按主键索引的已锁定生产线映射
     */
    private Map<Long, PartnerFactoryLineEntity> lockAndValidateExistingLines(Long factoryId,
                                                                             List<PartnerFactoryLineUpdateDTO.Row> rows) {
        List<Long> sortedIds = rows.stream()
                .map(PartnerFactoryLineUpdateDTO.Row::getId)
                .sorted(Comparator.naturalOrder())
                .toList();
        List<PartnerFactoryLineEntity> lockedList = super.baseMapper.lockLineRows(factoryId, sortedIds);
        Map<Long, PartnerFactoryLineEntity> lockedMap = new HashMap<>(lockedList.size());
        for (PartnerFactoryLineEntity entity : lockedList) {
            lockedMap.put(entity.getId(), entity);
        }
        for (PartnerFactoryLineUpdateDTO.Row row : rows) {
            PartnerFactoryLineEntity locked = lockedMap.get(row.getId());
            if (locked == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "生产线不存在或不属于当前加工厂",
                        "lockLineRows", String.valueOf(row.getId()));
            }
            if (!Objects.equals(row.getVersion(), locked.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "生产线已变更，请刷新后重试",
                        "lockLineRows", String.valueOf(row.getId()));
            }
        }
        return lockedMap;
    }

    /**
     * 拦截生产线嵌套行中的未知 JSON 属性并返回 30001 参数错误。
     *
     * <p>执行流程：步骤一 -> 遍历全部提交行 -> 步骤二 -> 发现非空未知键集合时立即抛 PARAM_ERROR。</p>
     *
     * @param rows   生产线提交行列表
     * @param action 操作标识
     */
    private void rejectUnknownLineFields(List<? extends PartnerFactoryLineAddDTO.Row> rows, String action) {
        for (PartnerFactoryLineAddDTO.Row row : rows) {
            if (!row.unknownFields().isEmpty()) {
                String unknown = String.join("、", row.unknownFields());
                throw businessError(UserErrorCode.PARAM_ERROR, "存在不支持的生产线字段：" + unknown, action, unknown);
            }
        }
    }

    /**
     * 一次性校验新增生产线必需的厂区与组别修改权限，缺权时合并提示并返回 30005。
     *
     * <p>执行流程：步骤一 -> 遍历必填受控字段映射收集缺失项 ->
     * 步骤二 -> 若存在缺失项抛出 NO_PERMISSION。</p>
     */
    private void requireLineCreateFieldPermissions() {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> entry : LINE_REQUIRED_CREATE_FIELDS.entrySet()) {
            if (!canEditLineField(entry.getKey())) {
                missing.add(entry.getValue());
            }
        }
        if (!missing.isEmpty()) {
            throw businessError(UserErrorCode.NO_PERMISSION,
                    "缺少新增生产线必填字段修改权限：" + String.join("、", missing),
                    "createLines", String.join(",", missing));
        }
    }

    /**
     * 判断当前请求是否具备生产线指定字段的修改权限。
     *
     * <p>执行流程：步骤一 -> 委托 fieldAccess.canEdit(partnerFactoryLine, fieldCode) 返回结果。</p>
     *
     * @param fieldCode 生产线字段权限标识
     * @return 具备修改权返回 {@code true}
     */
    private boolean canEditLineField(String fieldCode) {
        return fieldAccess.canEdit(PartnerFactoryEnum.RESOURCE_FACTORY_LINE, fieldCode);
    }

    /**
     * 按主键升序排序批量动作目标并校验批内不存在重复主键。
     *
     * <p>执行流程：步骤一 -> 检查目标列表无重复主键 ->
     * 步骤二 -> 返回按主键自然升序排列的新列表用于防死锁加锁。</p>
     *
     * @param targets 原始目标定位列表
     * @param action  操作标识
     * @return 升序无重复目标列表
     */
    private List<PartnerFactoryActionDTO.Target> sortAndValidateUniqueTargets(
            List<PartnerFactoryActionDTO.Target> targets, String action) {
        Set<Long> seen = new HashSet<>(targets.size());
        for (PartnerFactoryActionDTO.Target target : targets) {
            if (!seen.add(target.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "批量目标中包含重复的加工厂 ID",
                        action, String.valueOf(target.getId()));
            }
        }
        List<PartnerFactoryActionDTO.Target> sorted = new ArrayList<>(targets);
        sorted.sort(Comparator.comparing(PartnerFactoryActionDTO.Target::getId));
        return sorted;
    }

    /**
     * 校验手工选择交接点必须为空或属于 2（裁片加工）、4（外发加工）、7（洗水）、8（成衣外购）。
     *
     * <p>执行流程：步骤一 -> 值为空直接放行 ->
     * 步骤二 -> 非手工可选项（含历史 1/3/5）抛出 PARAM_ERROR。</p>
     *
     * @param handoverPoint 交接点编码
     * @param action        操作标识
     */
    private void validateManualHandoverPoint(Integer handoverPoint, String action) {
        if (handoverPoint == null) {
            return;
        }
        if (!PartnerFactoryEnum.HandoverPoint.isManualSelectableValue(handoverPoint)) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "交接点仅支持选择裁片加工(2)、外发加工(4)、洗水(7)或成衣外购(8)",
                    action, String.valueOf(handoverPoint));
        }
    }

    /**
     * 校验生产效率有值时必须严格大于 0 且不超过 2，最多保留 2 位小数。
     *
     * <p>执行流程：步骤一 -> 值为空直接放行 ->
     * 步骤二 -> 核验 > 0、<= 2 且有效小数位 <= 2，否则抛出 PARAM_ERROR。</p>
     *
     * @param efficiency 生产效率值
     * @param action     操作标识
     */
    private void validateProduceEfficiency(BigDecimal efficiency, String action) {
        if (efficiency == null) {
            return;
        }
        int scale = Math.max(0, efficiency.stripTrailingZeros().scale());
        if (efficiency.compareTo(BigDecimal.ZERO) <= 0
                || efficiency.compareTo(PartnerFactoryEnum.MAX_PRODUCE_EFFICIENCY) > 0
                || scale > PartnerFactoryEnum.SCALE_TWO) {
            throw businessError(UserErrorCode.PARAM_ERROR, "生产效率必须大于 0 且不超过 2（最多 2 位小数）",
                    action, efficiency.toPlainString());
        }
    }

    /**
     * 校验指定字典项 ID 属于目标字典目录且处于启用状态。
     *
     * <p>执行流程：步骤一 -> 字典项 ID 为空直接返回 ->
     * 步骤二 -> 查目录与启用字典项，缺失或跨目录则抛出 PARAM_ERROR。</p>
     *
     * @param dictCode 字典编码
     * @param itemId   字典项主键 ID
     * @param label    业务字段中文名
     * @param action   操作标识
     */
    private void validateDictionaryItem(String dictCode, Long itemId, String label, String action) {
        if (itemId == null) {
            return;
        }
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "字典未启用", action, dictCode);
        }
        DictDataEntity item = dictDataDao.selectOne(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId)
                .eq(DictDataEntity::getId, itemId)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false));
        if (item == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选" + label + "不存在或已停用",
                    action, String.valueOf(itemId));
        }
    }

    /**
     * 解析生产单位文本为字典显示文字（如传入字典编码或主键文本则映射为 dataLabel，避免把选项 ID 落库）。
     *
     * <p>执行流程：步骤一 -> 空文本返回 null ->
     * 步骤二 -> 若生产单位字典存在匹配项则返回其 dataLabel，否则保留规范化后的显示文字。</p>
     *
     * @param rawUnit 原始生产单位文本
     * @return 规范化后的生产单位显示文字
     */
    private String resolveProduceUnitLabel(String rawUnit) {
        String trimmed = StringUtils.trimToNull(rawUnit);
        if (trimmed == null) {
            return null;
        }
        DictEntity dict = dictDao.selectByCode(PartnerFactoryEnum.DICT_PRODUCE_UNIT);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return trimmed;
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataValue, DictDataEntity::getDataLabel)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false));
        for (DictDataEntity item : items) {
            if (trimmed.equals(item.getDataLabel())
                    || trimmed.equals(item.getDataValue())
                    || trimmed.equals(String.valueOf(item.getId()))) {
                return StringUtils.trimToNull(item.getDataLabel()) != null
                        ? item.getDataLabel().trim() : trimmed;
            }
        }
        return trimmed;
    }

    /**
     * 去重保序并校验所选 PC 端角色全部存在且未删除。
     *
     * <p>执行流程：步骤一 -> 去重保序提取非空角色 ID ->
     * 步骤二 -> 批量查 role 表校验数量一致，缺失则抛出 PARAM_ERROR。</p>
     *
     * @param roleIds 原始角色 ID 列表
     * @param action  操作标识
     * @return 去重保序的有效角色 ID 列表
     */
    private List<Long> validateAndDeduplicateRoles(List<Long> roleIds, String action) {
        List<Long> unique = deduplicateIds(roleIds);
        if (unique.isEmpty()) {
            return List.of();
        }
        List<RoleEntity> found = roleDao.selectList(Wrappers.lambdaQuery(RoleEntity.class)
                .select(RoleEntity::getId)
                .in(RoleEntity::getId, unique));
        if (found == null || found.size() != unique.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选 PC 角色不存在或已删除", action, String.valueOf(unique.size()));
        }
        return unique;
    }

    /**
     * 校验三张基本图片在非空时满足私有目录与归属/上传人约束。
     *
     * <p>执行流程：步骤一 -> 文件 ID 非空时委托 partnerArchiveService.verifyBinding 执行绑定校验。</p>
     *
     * @param fileId    文件主键 ID
     * @param archiveId 档案主键 ID（新建为 {@code null}）
     * @param fieldCode 目标图片位字段标识
     */
    private void verifyNewImageBinding(Long fileId, Long archiveId, String fieldCode) {
        if (fileId != null) {
            partnerArchiveService.verifyBinding(fileId, archiveId, fieldCode);
        }
    }

    /**
     * 规范化编辑态下表单标星字段：仅当本次请求合法提交且具备该字段修改权时禁止改为空白，
     * 未提交或无修改权时原样保留数据库原值（兼容导入及历史缺项工厂局部编辑）。
     *
     * <p>执行流程：步骤一 -> 判断字段是否处于本次已提交且具备修改权范围 ->
     * 步骤二 -> 若是则校验非空并返回去空白值，否则直接返回原值。</p>
     *
     * @param input       加工厂编辑请求体
     * @param fieldName   字段属性标识
     * @param beforeValue 数据库原值
     * @param mergedValue 合并后值
     * @param label       字段中文提示名
     * @return 校验规范化后的字段值
     */
    private String normalizeEditableRequiredField(PartnerFactoryUpdateDTO input,
                                                  String fieldName,
                                                  String beforeValue,
                                                  String mergedValue,
                                                  String label) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        boolean activelyEdited = submitted != null
                ? fieldAccess.submitted(input, fieldName)
                        && fieldAccess.canEdit(PartnerFactoryEnum.RESOURCE_FACTORY, fieldName)
                : !Objects.equals(beforeValue, mergedValue)
                        && fieldAccess.canEdit(PartnerFactoryEnum.RESOURCE_FACTORY, fieldName);
        if (activelyEdited) {
            return normalizeRequiredText(mergedValue, label);
        }
        return beforeValue;
    }

    /**
     * 判断编辑 DTO 中指定属性是否实际被提交（兼顾 HTTP 绑定痕迹与直接 Java 构造调用）。
     *
     * <p>执行流程：步骤一 -> 若当前请求存在 FieldRequestAdvice 记录的提交属性集，则以该集合为准 ->
     * 步骤二 -> 否则仅在直接单元测试调用且字段非空时返回 true。</p>
     *
     * @param input    更新 DTO 实例
     * @param property 属性名
     * @return 实际提交返回 {@code true}
     */
    private boolean isPropertySubmitted(PartnerFactoryUpdateDTO input, String property) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        if (submitted != null) {
            return fieldAccess.submitted(input, property);
        }
        return switch (property) {
            case "isGroupSchedule" -> input.getIsGroupSchedule() != null;
            case "isFactorySchedule" -> input.getIsFactorySchedule() != null;
            case "otherContacts" -> input.getOtherContacts() != null;
            case "categoryIds" -> input.getCategoryIds() != null;
            case "typeIds" -> input.getTypeIds() != null;
            case "pcRoleIds" -> input.getPcRoleIds() != null;
            case "certificationRequire" -> input.getCertificationRequire() != null;
            case "qualityRequirement" -> input.getQualityRequirement() != null;
            case "processIds" -> input.getProcessIds() != null;
            case FIELD_ADDED_NODE_IDS -> input.getAddedNodeIds() != null;
            case FIELD_REMOVED_NODE_IDS -> input.getRemovedNodeIds() != null;
            default -> false;
        };
    }

    /**
     * 解析编辑请求提交的关联 ID 列表（仅当显式提交且非 null 时才同步；传 [] 清空，省略或 null 保留原关系）。
     *
     * <p>执行流程：步骤一 -> 未提交或合并后为 null 时返回 null（保留原关系） ->
     * 步骤二 -> 返回去重保序的 ID 列表。</p>
     *
     * @param input    原始编辑 DTO
     * @param property 属性名
     * @param merged   经 FieldAccess.merge 合并后的列表
     * @return 需同步的列表；保留原关系时返回 {@code null}
     */
    private List<Long> resolveSubmittedRelationIds(PartnerFactoryUpdateDTO input, String property, List<Long> merged) {
        if (!isPropertySubmitted(input, property)) {
            return null;
        }
        List<Long> raw = "categoryIds".equals(property) ? input.getCategoryIds() : input.getTypeIds();
        if (raw == null || merged == null) {
            return null;
        }
        return deduplicateIds(merged);
    }

    /**
     * 解析编辑请求提交的普通 ID 数组字段（传 [] 清空，省略或 null 保留原值）。
     *
     * <p>执行流程：步骤一 -> 未提交或提交为 null 时返回原列表 -> 步骤二 -> 返回去重保序的新列表。</p>
     *
     * @param input    原始编辑 DTO
     * @param property 属性名
     * @param existing 原有 ID 列表
     * @param merged   合并后 ID 列表
     * @return 最终 ID 列表
     */
    private List<Long> resolveSubmittedIdList(PartnerFactoryUpdateDTO input,
                                              String property,
                                              List<Long> existing,
                                              List<Long> merged) {
        if (!isPropertySubmitted(input, property) || merged == null) {
            return existing;
        }
        return deduplicateIds(merged);
    }

    /**
     * 解析编辑请求提交的字符串数组字段（传 [] 清空，省略或 null 保留原值）。
     *
     * <p>执行流程：步骤一 -> 未提交或提交为 null 时返回原列表 -> 步骤二 -> 返回去重保序的新列表。</p>
     *
     * @param input    原始编辑 DTO
     * @param property 属性名
     * @param existing 原有字符串列表
     * @param merged   合并后字符串列表
     * @return 最终字符串列表
     */
    private List<String> resolveSubmittedStringList(PartnerFactoryUpdateDTO input,
                                                    String property,
                                                    List<String> existing,
                                                    List<String> merged) {
        if (!isPropertySubmitted(input, property) || merged == null) {
            return existing;
        }
        return deduplicateTexts(merged);
    }

    /**
     * 查询单个加工厂的有效加工类型有序 ID 列表。
     *
     * <p>执行流程：步骤一 -> 按 sortOrder 升序、主键升序查询本厂有效类型关联并提取 typeId 列表。</p>
     *
     * @param factoryId 加工厂主键 ID
     * @return 按首次选择顺序排列的加工类型 ID 列表
     */
    private List<Long> queryFactoryTypeIds(Long factoryId) {
        List<PartnerFactoryTypeEntity> rows = partnerFactoryTypeDao.selectList(
                Wrappers.<PartnerFactoryTypeEntity>lambdaQuery()
                        .select(PartnerFactoryTypeEntity::getTypeId)
                        .eq(PartnerFactoryTypeEntity::getFactoryId, factoryId)
                        .orderByAsc(PartnerFactoryTypeEntity::getSortOrder)
                        .orderByAsc(PartnerFactoryTypeEntity::getId));
        List<Long> ids = new ArrayList<>(rows.size());
        for (PartnerFactoryTypeEntity row : rows) {
            ids.add(row.getTypeId());
        }
        return ids;
    }

    /**
     * 批量查询多个加工厂各自有序的有效加工类型 ID 映射。
     *
     * <p>执行流程：步骤一 -> 主键集合为空返回空映射 ->
     * 步骤二 -> 单次 IN 查询全部有效加工类型关联并按 factoryId 保序分组。</p>
     *
     * @param factoryIds 加工厂主键集合
     * @return 按加工厂主键索引的有序加工类型 ID 映射
     */
    private Map<Long, List<Long>> queryFactoryTypeIdMap(Collection<Long> factoryIds) {
        if (factoryIds == null || factoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<PartnerFactoryTypeEntity> rows = partnerFactoryTypeDao.selectList(
                Wrappers.<PartnerFactoryTypeEntity>lambdaQuery()
                        .select(PartnerFactoryTypeEntity::getFactoryId, PartnerFactoryTypeEntity::getTypeId)
                        .in(PartnerFactoryTypeEntity::getFactoryId, factoryIds)
                        .orderByAsc(PartnerFactoryTypeEntity::getFactoryId)
                        .orderByAsc(PartnerFactoryTypeEntity::getSortOrder)
                        .orderByAsc(PartnerFactoryTypeEntity::getId));
        Map<Long, List<Long>> grouped = new LinkedHashMap<>();
        for (PartnerFactoryTypeEntity row : rows) {
            grouped.computeIfAbsent(row.getFactoryId(), ignored -> new ArrayList<>()).add(row.getTypeId());
        }
        return grouped;
    }

    /**
     * 批量查询字典项 ID 到显示名称映射。
     *
     * <p>执行流程：步骤一 -> 集合为空返回空映射 -> 步骤二 -> 单次 IN 查询并建立 ID 到 dataLabel 映射。</p>
     *
     * @param ids 字典项主键集合
     * @return 字典项 ID 到显示名称映射
     */
    private Map<Long, String> queryDictLabelMapByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<DictDataEntity> rows = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataLabel)
                .in(DictDataEntity::getId, ids));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (DictDataEntity row : rows) {
            map.put(row.getId(), row.getDataLabel());
        }
        return map;
    }

    /**
     * 批量查询加工厂分类 ID 到分类名称映射。
     *
     * <p>执行流程：步骤一 -> 集合为空返回空映射 -> 步骤二 -> 单次 IN 查询并建立 ID 到名称映射。</p>
     *
     * @param ids 分类主键集合
     * @return 分类 ID 到名称映射
     */
    private Map<Long, String> queryCategoryNameMapByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<PartnerCategoryEntity> rows = partnerCategoryDao.selectList(Wrappers.lambdaQuery(PartnerCategoryEntity.class)
                .select(PartnerCategoryEntity::getId, PartnerCategoryEntity::getName)
                .eq(PartnerCategoryEntity::getCategoryType, PartnerArchiveEnum.FACTORY.getValue())
                .in(PartnerCategoryEntity::getId, ids));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (PartnerCategoryEntity row : rows) {
            map.put(row.getId(), row.getName());
        }
        return map;
    }

    /**
     * 批量查询角色 ID 到角色名称映射。
     *
     * <p>执行流程：步骤一 -> 集合为空返回空映射 -> 步骤二 -> 单次 IN 查询未删除角色并建立映射。</p>
     *
     * @param ids 角色主键集合
     * @return 角色 ID 到名称映射
     */
    private Map<Long, String> queryRoleNameMapByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<RoleEntity> rows = roleDao.selectList(Wrappers.lambdaQuery(RoleEntity.class)
                .select(RoleEntity::getId, RoleEntity::getRoleName)
                .in(RoleEntity::getId, ids));
        Map<Long, String> map = new HashMap<>(rows.size());
        for (RoleEntity row : rows) {
            map.put(row.getId(), row.getRoleName());
        }
        return map;
    }

    /**
     * 批量查询有效文件元数据并组装为 FileVO 映射，供三张基本图片回显与预览使用。
     *
     * <p>执行流程：步骤一 -> 集合为空返回空映射 ->
     * 步骤二 -> 单次 IN 查询有效文件记录并构造 FileVO 映射返回。</p>
     *
     * @param ids 文件主键集合
     * @return 文件 ID 到 FileVO 映射
     */
    private Map<Long, FileVO> queryFileVoMapByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<FileEntity> rows = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                .select(FileEntity::getId,
                        FileEntity::getFolderType,
                        FileEntity::getBusinessId,
                        FileEntity::getFileName,
                        FileEntity::getFileSize,
                        FileEntity::getFileType,
                        FileEntity::getFileKey,
                        FileEntity::getCreateBy,
                        FileEntity::getCreatorName,
                        FileEntity::getCreatorUserType,
                        FileEntity::getCreateTime)
                .in(FileEntity::getId, ids));
        Map<Long, FileVO> map = new HashMap<>(rows.size());
        for (FileEntity entity : rows) {
            FileVO vo = new FileVO();
            vo.setId(entity.getId());
            vo.setFolderType(entity.getFolderType());
            vo.setBusinessId(entity.getBusinessId());
            vo.setFileName(entity.getFileName());
            vo.setFileSize(entity.getFileSize() == null ? null : entity.getFileSize().intValue());
            vo.setFileType(entity.getFileType());
            vo.setFileKey(entity.getFileKey());
            vo.setCreateBy(entity.getCreateBy());
            vo.setCreatorName(entity.getCreatorName());
            vo.setCreatorUserType(entity.getCreatorUserType());
            vo.setCreateTime(entity.getCreateTime());
            map.put(entity.getId(), vo);
        }
        return map;
    }

    /**
     * 批量读取加工厂实体的其他联系人并按当前字段查看权裁剪后按主键索引返回。
     *
     * <p>执行流程：步骤一 -> 通过主档实体 autoResultMap 批量查回 otherContacts ->
     * 步骤二 -> 逐条调用 partnerArchiveService.filterVisibleContacts 裁剪并返回映射。</p>
     *
     * @param factoryIds 加工厂主键集合
     * @return 按加工厂主键索引的受控联系人列表映射
     */
    private Map<Long, List<PartnerContactBO>> queryVisibleContactsMap(Collection<Long> factoryIds) {
        List<PartnerArchiveEntity> rows = partnerArchiveDao.selectList(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getOtherContacts)
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                        .in(PartnerArchiveEntity::getId, factoryIds));
        Map<Long, List<PartnerContactBO>> map = new HashMap<>(rows.size());
        for (PartnerArchiveEntity row : rows) {
            List<PartnerContactBO> filtered = partnerArchiveService.filterVisibleContacts(
                    PartnerArchiveEnum.FACTORY, row.getOtherContacts());
            if (filtered != null) {
                map.put(row.getId(), filtered);
            }
        }
        return map;
    }

    /**
     * 加载指定字典目录下全部启用字典项的显示名称到主键 ID 映射。
     *
     * <p>执行流程：步骤一 -> 查字典目录，不存在或停用返回空映射 ->
     * 步骤二 -> 查启用项并按 dataLabel 建索引返回。</p>
     *
     * @param dictCode 字典编码
     * @return 名称到字典项主键映射
     */
    private Map<String, Long> loadDictIdMapByLabel(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return Map.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataLabel)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false)
                .orderByAsc(DictDataEntity::getSortOrder, DictDataEntity::getId));
        Map<String, Long> map = new LinkedHashMap<>();
        for (DictDataEntity item : items) {
            String label = StringUtils.trimToNull(item.getDataLabel());
            if (label != null) {
                map.putIfAbsent(label, item.getId());
            }
        }
        return map;
    }

    /**
     * 加载指定字典目录下全部启用字典项的显示名称及项值到主键 ID 映射。
     *
     * <p>执行流程：步骤一 -> 查字典目录，不存在或停用返回空映射 ->
     * 步骤二 -> 查启用项并同时索引 dataLabel 与 dataValue。</p>
     *
     * @param dictCode 字典编码
     * @return 名称或项值到字典项主键映射
     */
    private Map<String, Long> loadDictIdMapByLabelAndValue(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return Map.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getId, DictDataEntity::getDataLabel, DictDataEntity::getDataValue)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false)
                .orderByAsc(DictDataEntity::getSortOrder, DictDataEntity::getId));
        Map<String, Long> map = new LinkedHashMap<>();
        for (DictDataEntity item : items) {
            String label = StringUtils.trimToNull(item.getDataLabel());
            String value = StringUtils.trimToNull(item.getDataValue());
            if (label != null) {
                map.putIfAbsent(label, item.getId());
            }
            if (value != null) {
                map.putIfAbsent(value, item.getId());
            }
        }
        return map;
    }

    /**
     * 解析导入行加工类型文本为去重保序的专管加工类型主键列表。
     *
     * <p>执行流程：步骤一 -> 空白返回空列表 ->
     * 步骤二 -> 按逗号/分号拆分并查名称映射，任一项不存在抛出 PARAM_ERROR。</p>
     *
     * @param rawValue            导入类型文本
     * @param factoryTypeIdByName 专管加工类型名称到主键映射
     * @return 保序去重的加工类型主键列表
     */
    private List<Long> parseImportFactoryTypeIds(String rawValue, Map<String, Long> factoryTypeIdByName) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return List.of();
        }
        Set<Long> ordered = new LinkedHashSet<>();
        for (String part : trimmed.split(IMPORT_TYPE_SPLIT_REGEX)) {
            String token = StringUtils.trimToNull(part);
            if (token == null) {
                continue;
            }
            Long id = factoryTypeIdByName.get(token);
            if (id == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "加工类型不存在：" + token, "saveImported", token);
            }
            ordered.add(id);
        }
        return new ArrayList<>(ordered);
    }

    /**
     * 解析并应用导入行的付款方式：命中字典写 {@code payTypeId} 并清 {@code payTypeName}，未命中存原名。
     *
     * <p>执行流程：步骤一 -> 空白不处理 ->
     * 步骤二 -> 命中字典映射写 ID 清原名；否则清 ID 存未匹配原名。</p>
     *
     * @param archive        目标主档实体
     * @param rawPayType     导入付款方式文本
     * @param payTypeIdByKey 付款方式字典映射
     */
    private void applyImportPayType(PartnerArchiveEntity archive,
                                    String rawPayType,
                                    Map<String, Long> payTypeIdByKey) {
        String trimmed = StringUtils.trimToNull(rawPayType);
        if (trimmed == null) {
            return;
        }
        Long matchedId = payTypeIdByKey.get(trimmed);
        if (matchedId != null) {
            archive.setPayTypeId(matchedId);
            archive.setPayTypeName(null);
        } else {
            archive.setPayTypeId(null);
            archive.setPayTypeName(trimmed);
        }
    }

    /**
     * 解析导入行的发票类型主键，非空但未命中启用字典时抛出业务异常。
     *
     * <p>执行流程：步骤一 -> 空白返回 null -> 步骤二 -> 查字典映射，未命中抛 PARAM_ERROR。</p>
     *
     * @param rawInvoiceType     导入发票类型文本
     * @param invoiceTypeIdByKey 发票类型字典映射
     * @return 匹配的字典项主键 ID 或 {@code null}
     */
    private Long resolveImportInvoiceTypeId(String rawInvoiceType, Map<String, Long> invoiceTypeIdByKey) {
        String trimmed = StringUtils.trimToNull(rawInvoiceType);
        if (trimmed == null) {
            return null;
        }
        Long matched = invoiceTypeIdByKey.get(trimmed);
        if (matched == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "发票类型不存在：" + trimmed, "saveImported", trimmed);
        }
        return matched;
    }

    /**
     * 解析导入行的税率或票点百分数字符串，严格核验非负及 decimal(10,4) 精度边界。
     *
     * <p>执行流程：步骤一 -> 空白返回 null ->
     * 步骤二 -> 解析 BigDecimal 并校验非负、小数位 <= 4、整数位 <= 6。</p>
     *
     * @param rawValue 原始文本
     * @param label    字段中文名
     * @return 解析后的 BigDecimal 或 {@code null}
     */
    private BigDecimal parseImportRate(String rawValue, String label) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(trimmed);
            BigDecimal normalized = value.stripTrailingZeros();
            int scale = Math.max(0, normalized.scale());
            int integerDigits = normalized.precision() - normalized.scale();
            if (value.compareTo(BigDecimal.ZERO) < 0
                    || scale > PartnerFactoryEnum.SCALE_FOUR
                    || integerDigits > PartnerFactoryEnum.MAX_RATE_INTEGER_DIGITS) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "必须为非负数字，最多 6 位整数和 4 位小数",
                        "saveImported", label);
            }
            return value;
        } catch (NumberFormatException exception) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "格式不规范", "saveImported", label);
        }
    }

    /**
     * 校验导入单元格非空白时对应受控字段的修改权限。
     *
     * <p>执行流程：步骤一 -> 单元格非空白时调用 fieldAccess.requireEdit 校验字段修改权。</p>
     *
     * @param cellValue 单元格文本
     * @param fieldCode 字段权限标识
     */
    private void requireFieldEditIfFilled(String cellValue, String fieldCode) {
        if (StringUtils.isNotBlank(cellValue)) {
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, fieldCode);
        }
    }

    /**
     * 校验当前请求具备指定操作权限码（超级管理员默认通过）。
     *
     * <p>执行流程：步骤一 -> 超级管理员直接返回 ->
     * 步骤二 -> 核对权限快照是否包含目标操作码，缺失抛出 NO_PERMISSION。</p>
     *
     * @param permissionCode 目标操作权限码
     * @param message        缺权提示文案
     * @param action         操作标识
     * @param target         定位键值
     */
    /**
     * 判断当前登录用户是否具备指定操作权限码（超级管理员默认放行）。
     *
     * <p>执行流程：步骤一 -> 超级管理员返回 true ->
     * 步骤二 -> 检查当前权限快照是否包含目标权限码并返回结果。</p>
     *
     * @param permissionCode 目标操作权限码
     * @return 具备权限返回 {@code true}
     */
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

    /**
     * 判断加工厂主档开放列或多选分类关系是否存在实际变更，供仅扩展变更补齐审计事件使用。
     *
     * <p>执行流程：步骤一 -> 校验分类关系是否提交且有变动 ->
     * 步骤二 -> 逐项比较主档全部可编辑开放列（小数按数值语义比较），任一变化返回 true。</p>
     *
     * @param before             主档锁定原值
     * @param after              合并后的主档目标值
     * @param currentCategoryIds 原有序分类 ID 列表
     * @param categoryIdsToSync  待同步分类 ID 列表（{@code null} 表示未提交）
     * @return 主档或分类关系发生实际变更返回 {@code true}
     */
    private boolean hasMainOrCategoryChanges(PartnerArchiveEntity before,
                                             PartnerArchiveEntity after,
                                             List<Long> currentCategoryIds,
                                             List<Long> categoryIdsToSync) {
        if (categoryIdsToSync != null && !Objects.equals(currentCategoryIds, deduplicateIds(categoryIdsToSync))) {
            return true;
        }
        return !Objects.equals(before.getCode(), after.getCode())
                || !Objects.equals(before.getExternalCode(), after.getExternalCode())
                || !Objects.equals(before.getName(), after.getName())
                || !Objects.equals(before.getShortName(), after.getShortName())
                || !Objects.equals(before.getEmail(), after.getEmail())
                || !Objects.equals(before.getContactName(), after.getContactName())
                || !Objects.equals(before.getContactPhone(), after.getContactPhone())
                || !Objects.equals(before.getContactEmail(), after.getContactEmail())
                || !Objects.equals(before.getContactPosition(), after.getContactPosition())
                || !Objects.equals(before.getContactRemark(), after.getContactRemark())
                || !Objects.equals(
                        before.getOtherContacts() == null ? List.of() : before.getOtherContacts(),
                        after.getOtherContacts() == null ? List.of() : after.getOtherContacts())
                || !Objects.equals(before.getAddress(), after.getAddress())
                || !Objects.equals(before.getOtherAddress(), after.getOtherAddress())
                || !Objects.equals(before.getWechat(), after.getWechat())
                || !Objects.equals(before.getQq(), after.getQq())
                || !Objects.equals(before.getCreditCode(), after.getCreditCode())
                || !Objects.equals(before.getFax(), after.getFax())
                || !Objects.equals(before.getPayee(), after.getPayee())
                || !Objects.equals(before.getPayTypeId(), after.getPayTypeId())
                || !Objects.equals(before.getPayTypeName(), after.getPayTypeName())
                || !equalsDecimal(before.getDiscountRate(), after.getDiscountRate())
                || !Objects.equals(before.getBankName1(), after.getBankName1())
                || !Objects.equals(before.getBankAccount1(), after.getBankAccount1())
                || !Objects.equals(before.getBankAccount2(), after.getBankAccount2())
                || !Objects.equals(before.getInvoiceTypeId(), after.getInvoiceTypeId())
                || !equalsDecimal(before.getInvoiceTax(), after.getInvoiceTax())
                || !Objects.equals(before.getAlipayAccount(), after.getAlipayAccount())
                || !Objects.equals(before.getTrade(), after.getTrade())
                || !Objects.equals(before.getPayTaxType(), after.getPayTaxType())
                || !Objects.equals(before.getVatRegNumber(), after.getVatRegNumber())
                || !Objects.equals(before.getIsInvoice(), after.getIsInvoice())
                || !equalsDecimal(before.getTaxRate(), after.getTaxRate())
                || !Objects.equals(before.getImageFileId1(), after.getImageFileId1())
                || !Objects.equals(before.getImageFileId2(), after.getImageFileId2())
                || !Objects.equals(before.getImageFileId3(), after.getImageFileId3())
                || !Objects.equals(
                        before.getPcRoleIds() == null ? List.of() : before.getPcRoleIds(),
                        after.getPcRoleIds() == null ? List.of() : after.getPcRoleIds())
                || !Objects.equals(before.getExtendStr1(), after.getExtendStr1())
                || !Objects.equals(before.getExtendStr2(), after.getExtendStr2())
                || !Objects.equals(before.getExtendStr3(), after.getExtendStr3())
                || !Objects.equals(before.getRemark(), after.getRemark());
    }

    private void requireOperationPermission(String permissionCode, String message, String action, String target) {
        if (hasOperationPermission(permissionCode)) {
            return;
        }
        throw businessError(UserErrorCode.NO_PERMISSION, message, action, target);
    }

    /**
     * 复制往来单位主档全部持久化字段生成独立副本，保护未开放列与原审计状态不被意外改动。
     *
     * <p>执行流程：步骤一 -> 逐项复制主档全部列至新实体返回。</p>
     *
     * @param source 原主档实体
     * @return 独立主档副本
     */
    private PartnerArchiveEntity copyArchiveAllFields(PartnerArchiveEntity source) {
        PartnerArchiveEntity copy = new PartnerArchiveEntity();
        copy.setId(source.getId());
        copy.setArchiveType(source.getArchiveType());
        copy.setCode(source.getCode());
        copy.setExternalCode(source.getExternalCode());
        copy.setErpId(source.getErpId());
        copy.setErpSubsidiaryId(source.getErpSubsidiaryId());
        copy.setSourceTenantId(source.getSourceTenantId());
        copy.setSourceId(source.getSourceId());
        copy.setName(source.getName());
        copy.setShortName(source.getShortName());
        copy.setEmail(source.getEmail());
        copy.setContactName(source.getContactName());
        copy.setContactPhone(source.getContactPhone());
        copy.setContactEmail(source.getContactEmail());
        copy.setContactPosition(source.getContactPosition());
        copy.setContactRemark(source.getContactRemark());
        copy.setOtherContacts(source.getOtherContacts());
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
        copy.setOrderCompanyIds(source.getOrderCompanyIds());
        copy.setImageFileId1(source.getImageFileId1());
        copy.setImageFileId2(source.getImageFileId2());
        copy.setImageFileId3(source.getImageFileId3());
        copy.setPcRoleIds(source.getPcRoleIds());
        copy.setMobileRoleIds(source.getMobileRoleIds());
        copy.setExtendStr1(source.getExtendStr1());
        copy.setExtendStr2(source.getExtendStr2());
        copy.setExtendStr3(source.getExtendStr3());
        copy.setRemark(source.getRemark());
        copy.setStatus(source.getStatus());
        copy.setVersion(source.getVersion());
        return copy;
    }

    /**
     * 复制加工厂扩展全部持久化字段生成独立副本，保护后置保留列原值不被清空或覆盖。
     *
     * <p>执行流程：步骤一 -> 逐项复制扩展实体全部列至新实例返回。</p>
     *
     * @param source 原扩展实体
     * @return 独立扩展副本
     */
    private PartnerFactoryEntity copyExtensionAllFields(PartnerFactoryEntity source) {
        PartnerFactoryEntity copy = new PartnerFactoryEntity();
        copy.setId(source.getId());
        copy.setHandoverPoint(source.getHandoverPoint());
        copy.setProduceEfficiency(source.getProduceEfficiency());
        copy.setScheduleCount(source.getScheduleCount());
        copy.setIsAutoAps(source.getIsAutoAps());
        copy.setApsIdx(source.getApsIdx());
        copy.setProcessIds(source.getProcessIds());
        copy.setBankName2(source.getBankName2());
        copy.setTaxNumber(source.getTaxNumber());
        copy.setCountryRegion(source.getCountryRegion());
        copy.setOutTenantId(source.getOutTenantId());
        copy.setPayCompanyId(source.getPayCompanyId());
        copy.setDeliveryPortId(source.getDeliveryPortId());
        copy.setIsGenCustomer(source.getIsGenCustomer());
        copy.setCustomerId(source.getCustomerId());
        copy.setSendRefuse(source.getSendRefuse());
        copy.setReturnRefuse(source.getReturnRefuse());
        copy.setDailyQty(source.getDailyQty());
        copy.setProduceUnit(source.getProduceUnit());
        copy.setCpm(source.getCpm());
        copy.setOutsourceType(source.getOutsourceType());
        copy.setIsMaterial(source.getIsMaterial());
        copy.setCertificationRequire(source.getCertificationRequire());
        copy.setQualityRequirement(source.getQualityRequirement());
        copy.setWorkLineQty(source.getWorkLineQty());
        copy.setLatheOperatorQty(source.getLatheOperatorQty());
        copy.setOtherStaffQty(source.getOtherStaffQty());
        copy.setTotalStaffQty(source.getTotalStaffQty());
        copy.setIsGroupSchedule(source.getIsGroupSchedule());
        copy.setIsFactorySchedule(source.getIsFactorySchedule());
        copy.setVersion(source.getVersion());
        return copy;
    }

    /**
     * 比较并记录单个工厂扩展普通列的变更（非空写补丁实体，显式置空写 Wrapper）。
     *
     * <p>执行流程：步骤一 -> 值相等返回 false -> 步骤二 -> 非空写实体，空值写 Wrapper 并返回 true。</p>
     *
     * @param oldValue 原值
     * @param newValue 新值
     * @param column   实体列 Lambda 引用
     * @param setter   补丁写入方法
     * @param wrapper  显式置空包装器
     * @param <V>      列类型
     * @return 是否发生变更
     */
    private <V> boolean applyExtDiff(V oldValue,
                                     V newValue,
                                     SFunction<PartnerFactoryEntity, V> column,
                                     Consumer<V> setter,
                                     LambdaUpdateWrapper<PartnerFactoryEntity> wrapper) {
        if (Objects.equals(oldValue, newValue)) {
            return false;
        }
        if (newValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
        return true;
    }

    /**
     * 按数值语义比较并记录工厂扩展 BigDecimal 列的变更。
     *
     * <p>执行流程：步骤一 -> 数值等价返回 false -> 步骤二 -> 非空写补丁实体，空值写 Wrapper 返回 true。</p>
     *
     * @param oldValue 原值
     * @param newValue 新值
     * @param column   实体列 Lambda 引用
     * @param setter   补丁写入方法
     * @param wrapper  显式置空包装器
     * @return 是否发生数值变更
     */
    private boolean applyExtDecimalDiff(BigDecimal oldValue,
                                        BigDecimal newValue,
                                        SFunction<PartnerFactoryEntity, BigDecimal> column,
                                        Consumer<BigDecimal> setter,
                                        LambdaUpdateWrapper<PartnerFactoryEntity> wrapper) {
        if (equalsDecimal(oldValue, newValue)) {
            return false;
        }
        if (newValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
        return true;
    }

    /**
     * 比较并记录单条生产线普通列的变更。
     *
     * <p>执行流程：步骤一 -> 值相等直接返回 -> 步骤二 -> 非空写实体，空值写 Wrapper。</p>
     *
     * @param oldValue 原值
     * @param newValue 新值
     * @param column   列引用
     * @param setter   写入回调
     * @param wrapper  条件包装器
     * @param <V>      列类型
     */
    private <V> void applyLineDiff(V oldValue,
                                   V newValue,
                                   SFunction<PartnerFactoryLineEntity, V> column,
                                   Consumer<V> setter,
                                   LambdaUpdateWrapper<PartnerFactoryLineEntity> wrapper) {
        if (Objects.equals(oldValue, newValue)) {
            return;
        }
        if (newValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
    }

    /**
     * 按数值语义比较并记录单条生产线 BigDecimal 列的变更。
     *
     * <p>执行流程：步骤一 -> 数值等价直接返回 -> 步骤二 -> 非空写实体，空值写 Wrapper。</p>
     *
     * @param oldValue 原值
     * @param newValue 新值
     * @param column   列引用
     * @param setter   写入回调
     * @param wrapper  条件包装器
     */
    private void applyLineDecimalDiff(BigDecimal oldValue,
                                      BigDecimal newValue,
                                      SFunction<PartnerFactoryLineEntity, BigDecimal> column,
                                      Consumer<BigDecimal> setter,
                                      LambdaUpdateWrapper<PartnerFactoryLineEntity> wrapper) {
        if (equalsDecimal(oldValue, newValue)) {
            return;
        }
        if (newValue == null) {
            wrapper.set(column, null);
        } else {
            setter.accept(newValue);
        }
    }

    /**
     * 规范化必填字符串，去首尾空白后为空时抛出参数错误。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白 -> 步骤二 -> 为空抛 PARAM_ERROR，否则返回。</p>
     *
     * @param raw   原始文本
     * @param label 字段中文名
     * @return 非空规范化文本
     */
    private String normalizeRequiredText(String raw, String label) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能为空", "validate", label);
        }
        return trimmed;
    }

    /**
     * 规范化必填字符串并校验字符最大长度。
     *
     * <p>执行流程：步骤一 -> 校验非空 -> 步骤二 -> 校验长度不超上限后返回。</p>
     *
     * @param raw       原始文本
     * @param maxLength 最大字符长度
     * @param label     字段中文名
     * @return 非空且长度合规文本
     */
    private String normalizeRequiredLength(String raw, int maxLength, String label) {
        String trimmed = normalizeRequiredText(raw, label);
        if (trimmed.length() > maxLength) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "长度不能超过 " + maxLength + " 字符", "validate", label);
        }
        return trimmed;
    }

    /**
     * 规范化可选字符串并校验字符最大长度。
     *
     * <p>执行流程：步骤一 -> 空白转 null -> 步骤二 -> 非空时校验长度上限后返回。</p>
     *
     * @param raw       原始文本
     * @param maxLength 最大字符长度
     * @param label     字段中文名
     * @return 规范化文本或 {@code null}
     */
    private String normalizeOptionalLength(String raw, int maxLength, String label) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed != null && trimmed.length() > maxLength) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "长度不能超过 " + maxLength + " 字符", "validate", label);
        }
        return trimmed;
    }

    /**
     * 校验非负整数。
     *
     * <p>执行流程：步骤一 -> 非空且小于 0 时抛 PARAM_ERROR，否则原样返回。</p>
     *
     * @param value 整数值
     * @param label 字段中文名
     * @return 合法非负整数或 {@code null}
     */
    private Integer validateNonNegativeInt(Integer value, String label) {
        if (value != null && value < 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能小于 0", "validateLine", label);
        }
        return value;
    }

    /**
     * 校验生产线四项工时/天数/出勤率/平均效率指标为非负且满足 decimal(16,2) 精度契约。
     *
     * <p>执行流程：步骤一 -> 为空返回 null ->
     * 步骤二 -> 校验 >= 0、小数位 <= 2、整数位 <= 14，否则抛出 PARAM_ERROR。</p>
     *
     * @param value 指标数值
     * @param label 字段中文名
     * @return 合法数值或 {@code null}
     */
    private BigDecimal validateLineMetric(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.stripTrailingZeros();
        int scale = Math.max(0, normalized.scale());
        int integerDigits = normalized.precision() - normalized.scale();
        if (value.compareTo(BigDecimal.ZERO) < 0
                || scale > PartnerFactoryEnum.SCALE_TWO
                || integerDigits > PartnerFactoryEnum.MAX_LINE_METRIC_INTEGER_DIGITS) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "必须为非负数值，最多保留 2 位小数",
                    "validateLine", label);
        }
        return value;
    }

    /**
     * 仅对相对原值发生变化的文本执行去空白与空串转 null 规范化。
     *
     * <p>执行流程：步骤一 -> 与原值相等原样返回 -> 步骤二 -> 否则返回 trimToNull 结果。</p>
     *
     * @param original  原值
     * @param candidate 候选值
     * @return 规范化结果
     */
    private String normalizeChangedText(String original, String candidate) {
        if (Objects.equals(original, candidate)) {
            return original;
        }
        return StringUtils.trimToNull(candidate);
    }

    /**
     * 将可选布尔标志空值归一为默认值 0（否）。
     *
     * <p>执行流程：步骤一 -> 传入 null 返回 0，否则原样返回。</p>
     *
     * @param flag 标志值
     * @return 0 或 1
     */
    private int defaultFlag(Integer flag) {
        return flag == null ? PartnerArchiveEnum.FLAG_NO : flag;
    }

    /**
     * 按首次出现顺序去重并过滤空值或非正数 ID 列表。
     *
     * <p>执行流程：步骤一 -> 空集合返回空列表 -> 步骤二 -> 使用 LinkedHashSet 去重保序返回。</p>
     *
     * @param ids 原始主键列表
     * @return 去重保序的主键列表
     */
    private List<Long> deduplicateIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && id > 0) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    /**
     * 按首次出现顺序去重并过滤空白字符串列表。
     *
     * <p>执行流程：步骤一 -> 空集合返回空列表 -> 步骤二 -> 去除首尾空白并保序去重返回。</p>
     *
     * @param values 原始文本列表
     * @return 去重保序的非空文本列表
     */
    private List<String> deduplicateTexts(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String value : values) {
            String trimmed = StringUtils.trimToNull(value);
            if (trimmed != null) {
                unique.add(trimmed);
            }
        }
        return new ArrayList<>(unique);
    }

    /**
     * 按主键列表原序从名称映射中提取可读名称列表。
     *
     * <p>执行流程：步骤一 -> 逐个读取映射名称，过滤缺失项后按原序返回。</p>
     *
     * @param orderedIds 有序主键列表
     * @param nameMap    主键到名称映射
     * @return 有序名称列表
     */
    private List<String> resolveNamesInOrder(List<Long> orderedIds, Map<Long, String> nameMap) {
        if (orderedIds == null || orderedIds.isEmpty()) {
            return List.of();
        }
        List<String> names = new ArrayList<>(orderedIds.size());
        for (Long id : orderedIds) {
            String name = nameMap.get(id);
            if (name != null) {
                names.add(name);
            }
        }
        return names;
    }

    /**
     * 按数值语义比较两个 BigDecimal 是否相等。
     *
     * <p>执行流程：步骤一 -> 同时为空返回 true -> 步骤二 -> 同时非空且 compareTo 为 0 返回 true。</p>
     *
     * @param left  左值
     * @param right 右值
     * @return 数值相等返回 {@code true}
     */
    private boolean equalsDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        return left != null && right != null && left.compareTo(right) == 0;
    }

    /**
     * 清理首尾空白并转义 SQL LIKE 通配符，空白返回 null。
     *
     * <p>执行流程：步骤一 -> 去首尾空白 -> 步骤二 -> 非空时转义反斜杠、百分号和下划线。</p>
     *
     * @param raw 原始查询词
     * @return 安全 LIKE 匹配词或 {@code null}
     */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.trimToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /**
     * 转义字符串中的 SQL LIKE 特殊字符。
     *
     * <p>执行流程：步骤一 -> 依次转义反斜杠、百分号与下划线。</p>
     *
     * @param raw 原始字符串
     * @return 转义后字符串
     */
    private String escapeLikeRaw(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 拼接导出文本集合为中文顿号分隔字符串。
     *
     * <p>执行流程：步骤一 -> 空集合返回 null，否则使用中文顿号拼接返回。</p>
     *
     * @param items 文本列表
     * @return 拼接结果或 {@code null}
     */
    private String joinTexts(List<String> items) {
        return items == null || items.isEmpty() ? null : String.join(EXPORT_JOIN_SEPARATOR, items);
    }

    /**
     * 格式化启停状态为导出中文文本。
     *
     * <p>执行流程：步骤一 -> 1 转「启用」，0 转「停用」，空值返回 null。</p>
     *
     * @param status 状态码
     * @return 中文状态文本
     */
    private String formatStatusText(Integer status) {
        if (status == null) {
            return null;
        }
        return status == PartnerArchiveEnum.STATUS_ENABLED ? "启用" : "停用";
    }

    /**
     * 格式化 0/1 标志为导出中文文本（空值返回 null，不冒充「否」）。
     *
     * <p>执行流程：步骤一 -> 1 转「是」，0 转「否」，空值返回 null。</p>
     *
     * @param flag 标志值
     * @return 中文是/否文本
     */
    private String formatYesNo(Integer flag) {
        if (flag == null) {
            return null;
        }
        return flag == PartnerArchiveEnum.FLAG_YES ? "是" : "否";
    }

    /**
     * 格式化 BigDecimal 为非科学计数法导出文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null，否则返回去除尾零的十进制纯文本。</p>
     *
     * @param value 小数值
     * @return 十进制文本
     */
    private String formatDecimal(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    /**
     * 格式化整数为导出文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null，否则转为十进制字符串。</p>
     *
     * @param value 整数值
     * @return 字符串或 {@code null}
     */
    private String formatInteger(Integer value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 格式化日期时间为标准年月日时分秒导出文本。
     *
     * <p>执行流程：步骤一 -> 为空返回 null，否则调用 DateUtil.format(value, YMD_HMS) 返回。</p>
     *
     * @param time 日期时间
     * @return 格式化文本
     */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? null : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /**
     * 按单一事实源 {@code partner_factory.customer_id} 派生「是否生成客户」标志（非空为 1，空为 0）。
     *
     * <p>执行流程：步骤一 -> 判断客户主键非空返回 FLAG_YES，否则返回 FLAG_NO。</p>
     *
     * @param customerId 关联客户主键 ID
     * @return 派生的是否生成客户标志（0 否、1 是）
     */
    private int derivedIsGenCustomer(Long customerId) {
        return customerId != null ? PartnerArchiveEnum.FLAG_YES : PartnerArchiveEnum.FLAG_NO;
    }

    /**
     * 对拟操作客户主键去重、按升序一次性加行锁并返回已锁客户主键集合（遵循先客后厂全局锁序）。
     *
     * <p>执行流程：步骤一 -> 过滤空值并按主键升序去重 ->
     * 步骤二 -> 非空时调用 customerArchiveService.lockByIds 加排他锁并返回已锁集合。</p>
     *
     * @param customerIds 候选客户主键集合
     * @return 已按升序加排他锁的客户主键集合
     */
    private Set<Long> lockCustomersInOrder(Collection<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> sortedIds = customerIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (sortedIds.isEmpty()) {
            return Collections.emptySet();
        }
        customerArchiveService.lockByIds(sortedIds);
        return new LinkedHashSet<>(sortedIds);
    }

    /**
     * 校验跨模块读取或筛选加工厂外发工序所需的操作权与字段查看权，缺权直接抛出 NO_PERMISSION。
     *
     * <p>执行流程：步骤一 -> 依次核验 partnerFactory.processIds 查看权、process:outsource:query 操作权、
     * 以及 processOutsource.code 或 processOutsource.name 至少一项查看权 ->
     * 步骤二 -> 任一项不满足抛出 NO_PERMISSION（30005）。</p>
     *
     * @param action 当前业务操作标识
     * @param target 安全定位键值
     */
    private void requireOutsourceReadAccess(String action, String target) {
        boolean canViewField = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, "processIds");
        boolean hasQueryPerm = hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY);
        boolean canViewSource = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "code")
                || fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name");
        if (!canViewField || !hasQueryPerm || !canViewSource) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少外发工序查询或字段查看权限", action, target);
        }
    }

    /**
     * 校验新建加工厂提交的外发工序有序列表（显式提交含空集合均须具备外发工序访问权限，新选限启用态）。
     *
     * <p>执行流程：步骤一 -> 判定客户端是否显式提交了 processIds，未提交直接返回空列表 ->
     * 步骤二 -> 显式提交时校验外发工序查询权与码名查看权 ->
     * 步骤三 -> 去重保序并核验全部外发工序存在且处于启用态后返回。</p>
     *
     * @param input 加工厂新增请求参数
     * @return 去重保序的有效外发工序 ID 列表
     */
    private List<Long> resolveCreateOutsourceProcessIds(PartnerFactoryAddDTO input) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        boolean processIdsSubmitted = submitted != null
                ? submitted.contains("processIds")
                : input.getProcessIds() != null;
        if (!processIdsSubmitted) {
            return List.of();
        }
        // 无外发工序查询权或码名查看权时，显式提交空集合或列表一律拒绝
        requireOutsourceWriteAccess("create", "processIds");
        List<Long> ordered = deduplicateIds(input.getProcessIds());
        if (ordered.isEmpty()) {
            return List.of();
        }
        validateOutsourceProcessIds(ordered, Collections.emptySet(), "create");
        return ordered;
    }

    /**
     * 校验编辑加工厂提交的外发工序有序列表（未提交保留原值含历史停用项，显式提交须有外发工序权限且新增项为启用态）。
     *
     * <p>执行流程：步骤一 -> 读取原外发工序有序列表；未提交时直接原样返回保留历史项 ->
     * 步骤二 -> 显式提交时核验外发工序查询权与码名查看权（无权提交空集合或列表均直接拒绝） ->
     * 步骤三 -> 提交值为 null 时保留原值，非 null 时去重保序并仅对新增项要求启用态。</p>
     *
     * @param input    原始加工厂更新请求
     * @param existing 数据库当前外发工序有序 ID 列表
     * @param merged   经字段权限合并后的外发工序 ID 列表
     * @return 最终持久化的外发工序有序 ID 列表
     */
    private List<Long> resolveUpdateOutsourceProcessIds(PartnerFactoryUpdateDTO input,
                                                        List<Long> existing,
                                                        List<Long> merged) {
        List<Long> currentIds = existing == null ? List.of() : existing;
        if (!isPropertySubmitted(input, "processIds")) {
            return currentIds;
        }
        // 显式提交 processIds（含 [] 或 null）必须具备外发工序查询权与来源码名查看权
        requireOutsourceWriteAccess("update", String.valueOf(input.getId()));
        if (merged == null) {
            return currentIds;
        }
        List<Long> ordered = deduplicateIds(merged);
        if (ordered.isEmpty()) {
            return List.of();
        }
        Set<Long> retainedLegacySet = new HashSet<>(currentIds);
        validateOutsourceProcessIds(ordered, retainedLegacySet, "update");
        return ordered;
    }

    /**
     * 校验加工厂写入外发工序列表所需的跨模块查询权与来源字段查看权。
     *
     * <p>执行流程：步骤一 -> 校验具备 process:outsource:query 以及 processOutsource.code 或 name 查看权 ->
     * 步骤二 -> 不满足时抛出 NO_PERMISSION（30005）。</p>
     *
     * @param action 操作标识
     * @param target 安全定位键值
     */
    private void requireOutsourceWriteAccess(String action, String target) {
        boolean hasQueryPerm = hasOperationPermission(ProcessEnums.PERM_OUTSOURCE_QUERY);
        boolean canViewSource = fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "code")
                || fieldAccess.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name");
        if (!hasQueryPerm || !canViewSource) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少外发工序查询权限，无法维护加工厂外发工序", action, target);
        }
    }

    /**
     * 核验外发工序 ID 列表有效性：新增项必须存在未删除且为启用态，已关联历史项允许保留停用态。
     *
     * <p>执行流程：步骤一 -> 批量查询外发工序最小投影映射 ->
     * 步骤二 -> 逐项检查存在性，并对不在历史保留集合中的新增项校验 status == 1。</p>
     *
     * @param orderedIds        待核验去重有序外发工序 ID 列表
     * @param retainedLegacyIds 原加工厂已关联的历史外发工序 ID 集合
     * @param action            操作标识
     */
    private void validateOutsourceProcessIds(List<Long> orderedIds, Set<Long> retainedLegacyIds, String action) {
        Map<Long, ProcessOutsourceEntity> foundMap = queryOutsourceBasicMapByIds(orderedIds);
        for (Long processId : orderedIds) {
            ProcessOutsourceEntity outsource = foundMap.get(processId);
            if (outsource == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选外发工序不存在或已删除",
                        action, String.valueOf(processId));
            }
            boolean isAdded = !retainedLegacyIds.contains(processId);
            if (isAdded && !Objects.equals(outsource.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "外发工序【" + outsource.getName() + "】已停用，不可新选关联",
                        action, String.valueOf(processId));
            }
        }
    }

    /**
     * 批量查询外发工序最小基础字段（id、code、name、status），供加工厂回显与写入校验复用。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空映射 ->
     * 步骤二 -> 按主键集合查询未删除外发工序最小投影并构建主键映射返回。</p>
     *
     * @param outsourceIds 外发工序主键集合
     * @return 主键到外发工序精简实体映射
     */
    private Map<Long, ProcessOutsourceEntity> queryOutsourceBasicMapByIds(Collection<Long> outsourceIds) {
        if (outsourceIds == null || outsourceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ProcessOutsourceEntity> rows = processOutsourceDao.selectList(
                Wrappers.<ProcessOutsourceEntity>lambdaQuery()
                        .select(
                                ProcessOutsourceEntity::getId,
                                ProcessOutsourceEntity::getCode,
                                ProcessOutsourceEntity::getName,
                                ProcessOutsourceEntity::getStatus
                        )
                        .in(ProcessOutsourceEntity::getId, outsourceIds));
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, ProcessOutsourceEntity> map = new HashMap<>(rows.size());
        for (ProcessOutsourceEntity row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 按主键列表原序组装外发工序显示名称列表，历史已停用外发工序追加停用标注。
     *
     * <p>执行流程：步骤一 -> 空集合返回空列表 ->
     * 步骤二 -> 逐项读取名称，若状态为停用则追加“（已停用）”后缀，按原选择顺序返回。</p>
     *
     * @param orderedIds   有序外发工序主键列表
     * @param outsourceMap 外发工序精简实体映射
     * @return 有序外发工序显示名称列表
     */
    private List<String> resolveOutsourceNamesInOrder(List<Long> orderedIds,
                                                      Map<Long, ProcessOutsourceEntity> outsourceMap) {
        if (orderedIds == null || orderedIds.isEmpty()) {
            return List.of();
        }
        List<String> names = new ArrayList<>(orderedIds.size());
        for (Long id : orderedIds) {
            ProcessOutsourceEntity outsource = outsourceMap.get(id);
            if (outsource != null && outsource.getName() != null) {
                boolean disabled = Objects.equals(outsource.getStatus(), ProcessEnums.EnableStatus.DISABLED.getValue());
                names.add(disabled ? outsource.getName() + OUTSOURCE_DISABLED_SUFFIX : outsource.getName());
            }
        }
        return names;
    }

    /**
     * 校验按生产节点反查加工厂所需的操作权、字段查看权及目标节点在当前数据范围内的存在性。
     *
     * <p>执行流程：步骤一 -> 依次核验 partner:factory:query、partnerFactory.nodeIds、aps:node:query 与 apsNode.name 查看权，
     * 缺任一项抛出 NO_PERMISSION ->
     * 步骤二 -> 调用 apsNodeService.queryReferences 核验目标节点存在、未删除且在当前用户节点数据范围内，
     * 不满足抛出 DATA_NOT_EXIST。</p>
     *
     * @param nodeId 反查目标生产节点主键 ID
     */
    private void verifyNodeFilterAccess(Long nodeId) {
        // 当前用户是否具备加工厂档案查询操作权
        boolean hasFactoryQuery = hasOperationPermission(PERM_FACTORY_QUERY);
        // 当前用户是否具备加工厂生产节点字段查看权
        boolean canViewNodeIds = fieldAccess.canView(PartnerFactoryEnum.RESOURCE_FACTORY, FIELD_NODE_IDS);
        // 当前用户是否具备生产节点档案查询操作权
        boolean hasNodeQuery = hasOperationPermission(ApsNodeEntity.PERM_QUERY);
        // 当前用户是否具备生产节点名称查看权
        boolean canViewNodeName = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_APS_NODE_NAME);
        if (!hasFactoryQuery || !canViewNodeIds || !hasNodeQuery || !canViewNodeName) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少生产节点反查或字段查看权限",
                    "queryPage", String.valueOf(nodeId));
        }
        // 在当前用户节点数据范围内解析目标节点，用于拦截不存在、已删除或越界节点反查
        List<ApsNodeVO> visibleNodes = apsNodeService.queryReferences(List.of(nodeId), null);
        if (visibleNodes == null || visibleNodes.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选生产节点不存在或无权访问",
                    "queryPage", String.valueOf(nodeId));
        }
    }

    /**
     * 校验加工厂维护生产节点关联所需的跨模块查询权与来源字段查看权。
     *
     * <p>执行流程：步骤一 -> 检查具备 aps:node:query 与 apsNode.name 查看权 ->
     * 步骤二 -> 任一项不满足抛出 NO_PERMISSION（30005）。</p>
     *
     * @param action 操作标识
     * @param target 安全定位键值
     */
    private void requireApsNodeWriteAccess(String action, String target) {
        // 当前用户是否具备生产节点档案查询操作权
        boolean hasNodeQuery = hasOperationPermission(ApsNodeEntity.PERM_QUERY);
        // 当前用户是否具备生产节点名称查看权
        boolean canViewNodeName = fieldAccess.canView(ApsNodeEntity.RESOURCE, FIELD_APS_NODE_NAME);
        if (!hasNodeQuery || !canViewNodeName) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少生产节点查询或名称查看权限，无法维护加工厂生产节点",
                    action, target);
        }
    }

    /**
     * 解析并校验新建加工厂请求中提交的生产节点 ID 列表（无字段写权时忽略，有写权且显式提交时验跨模块权限与唯一正整数）。
     *
     * <p>执行流程：步骤一 -> 判断本次是否提交了 nodeIds，未提交返回空列表 ->
     * 步骤二 -> 若无 partnerFactory.nodeIds 修改权则按普通表单原则忽略返回空列表 ->
     * 步骤三 -> 校验跨模块节点查询与名称查看权，并拒绝空元素、非正数及重复键后返回。</p>
     *
     * @param input 加工厂新增请求参数
     * @return 通过格式与唯一性校验的生产节点 ID 列表
     */
    private List<Long> resolveCreateApsNodeIds(PartnerFactoryAddDTO input) {
        // HTTP 过滤阶段记录的已提交属性集合，用于区分显式提交与省略
        Set<String> submitted = RequestUtil.getSubmittedProperties(input);
        // 标记本次新建请求是否显式提交了生产节点列表
        boolean nodeIdsSubmitted = submitted != null
                ? submitted.contains(FIELD_NODE_IDS)
                : input.getNodeIds() != null;
        if (!nodeIdsSubmitted) {
            return List.of();
        }
        // 普通表单缺少 partnerFactory.nodeIds 修改权时忽略提交值，避免阻断其他合法字段新建
        if (!fieldAccess.canEdit(PartnerFactoryEnum.RESOURCE_FACTORY, FIELD_NODE_IDS)) {
            return List.of();
        }
        // 显式提交生产节点（含空数组）时校验跨模块节点查询与名称查看权
        requireApsNodeWriteAccess("create", FIELD_NODE_IDS);
        return validateUniqueNodeIds(input.getNodeIds(), "生产节点", "create", FIELD_NODE_IDS);
    }

    /**
     * 解析加工厂编辑请求中提交的单侧生产节点差异列表（新增或移除）。
     *
     * <p>执行流程：步骤一 -> 未提交或缺少 partnerFactory.nodeIds 修改权时返回 null（保持原关系） ->
     * 步骤二 -> 显式提交时校验跨模块节点查询与名称查看权，并返回合并后的列表（null 视为空差异）。</p>
     *
     * @param input    原始编辑请求参数
     * @param property 差异属性名（{@code addedNodeIds} 或 {@code removedNodeIds}）
     * @param merged   经字段权限合并后的节点列表
     * @return 显式提交时的节点 ID 列表（空差异返回空列表）；未提交或无字段写权返回 {@code null}
     */
    private List<Long> resolveUpdateApsNodeDelta(PartnerFactoryUpdateDTO input, String property, List<Long> merged) {
        // 未提交该差异字段或缺少字段修改权时忽略，保护已有与受限节点关系
        if (!isPropertySubmitted(input, property)
                || !fieldAccess.canEdit(PartnerFactoryEnum.RESOURCE_FACTORY, FIELD_NODE_IDS)) {
            return null;
        }
        // 有字段修改权且显式提交差异时校验跨模块节点查询与名称查看权
        requireApsNodeWriteAccess("update", String.valueOf(input.getId()));
        return merged == null ? List.of() : merged;
    }

    /**
     * 严格校验生产节点 ID 列表不含空元素、非正数或重复键，保留传入顺序返回。
     *
     * <p>执行流程：步骤一 -> 列表为空返回空不可变列表 ->
     * 步骤二 -> 逐项校验非空正数且未在批内重复出现，违规立即抛 PARAM_ERROR。</p>
     *
     * @param rawIds 原始节点 ID 列表
     * @param label  字段中文标签
     * @param action 业务操作标识
     * @param target 安全日志定位键值
     * @return 无重复的正数节点 ID 列表
     */
    private List<Long> validateUniqueNodeIds(List<Long> rawIds, String label, String action, String target) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        // 按提交顺序收集已出现节点主键，用于检测批内重复提交
        Set<Long> seen = new LinkedHashSet<>(rawIds.size());
        for (Long nodeId : rawIds) {
            if (nodeId == null || nodeId <= 0) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + " ID 必须为正数", action, target);
            }
            if (!seen.add(nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, label + "存在重复节点", action, String.valueOf(nodeId));
            }
        }
        return new ArrayList<>(seen);
    }

    /**
     * 校验同一生产节点不同时出现在新增与移除差异列表中。
     *
     * <p>执行流程：步骤一 -> 任一列表为空直接返回 ->
     * 步骤二 -> 构造移除集合并检查新增列表中是否存在交集，命中立即抛 PARAM_ERROR。</p>
     *
     * @param addedIds   新增生产节点列表
     * @param removedIds 移除生产节点列表
     * @param target     安全日志定位键值
     */
    private void assertDisjointNodeIds(List<Long> addedIds, List<Long> removedIds, String target) {
        if (addedIds.isEmpty() || removedIds.isEmpty()) {
            return;
        }
        // 移除目标节点主键集合，用于快速判断新增列表是否存在同键冲突
        Set<Long> removedSet = new HashSet<>(removedIds);
        for (Long nodeId : addedIds) {
            if (removedSet.contains(nodeId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "同一生产节点不能同时出现在新增和移除列表中",
                        "update", target);
            }
        }
    }

    /**
     * 在当前事务内按主键升序悲观锁定拟操作的生产节点并校验全部节点存在、未删除且落入当前用户数据范围。
     *
     * <p>执行流程：步骤一 -> 去重并按主键升序排序 ->
     * 步骤二 -> 调用 apsNodeDao.lockNodes 加排他行锁防与节点删除并发竞争 ->
     * 步骤三 -> 调用 apsNodeService.queryReferences 校验全部节点落入当前用户 APS_NODE 数据范围，
     * 任一缺失统一抛出 PARAM_ERROR 防 ID 探测。</p>
     *
     * @param nodeIds 拟校验的生产节点主键列表
     * @param action  操作标识
     * @param target  安全日志定位键值
     */
    private void lockAndValidateApsNodes(List<Long> nodeIds, String action, String target) {
        // 按主键升序去重排列后的节点列表，确保多节点加锁顺序一致无死锁
        List<Long> sortedIds = nodeIds.stream()
                .distinct()
                .sorted()
                .toList();
        if (sortedIds.isEmpty()) {
            return;
        }
        // 当前读排他锁有效节点行，防止与生产节点删除并发产生悬空关系
        List<ApsNodeEntity> lockedNodes = apsNodeDao.lockNodes(sortedIds);
        if (lockedNodes == null || lockedNodes.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选生产节点不存在或无权访问", action, target);
        }
        // 复用生产节点服务按 APS_NODE 数据范围核验全部目标节点均对当前用户可见
        List<ApsNodeVO> visibleNodes = apsNodeService.queryReferences(sortedIds, null);
        if (visibleNodes == null || visibleNodes.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选生产节点不存在或无权访问", action, target);
        }
    }

    /**
     * 批量查询指定加工厂集合在 {@code partner_factory_node} 中的有效生产节点 ID 映射（按关联行主键升序）。
     *
     * <p>执行流程：步骤一 -> 加工厂列表为空返回空映射 ->
     * 步骤二 -> 调用 DAO queryNodeIds 批量读取并按 factoryId 分组保序返回。</p>
     *
     * @param factoryIds 加工厂主键列表
     * @return 加工厂主键到有效生产节点 ID 列表的映射
     */
    private Map<Long, List<Long>> queryFactoryNodeIdMap(List<Long> factoryIds) {
        if (factoryIds == null || factoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 单次批量读取本批加工厂的有效节点关联行
        List<PartnerFactoryDao.FactoryNodeRow> rows = super.baseMapper.queryNodeIds(factoryIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        // 使用有序映射按查询结果稳定归集各加工厂的节点 ID 列表
        Map<Long, List<Long>> map = new LinkedHashMap<>(factoryIds.size());
        for (PartnerFactoryDao.FactoryNodeRow row : rows) {
            if (row != null && row.getFactoryId() != null && row.getNodeId() != null) {
                map.computeIfAbsent(row.getFactoryId(), ignored -> new ArrayList<>()).add(row.getNodeId());
            }
        }
        return map;
    }

    /**
     * 查询单个加工厂当前全部有效生产节点主键集合（含对当前用户不可见的跨部门节点，仅用于锁内计算精准差集）。
     *
     * <p>执行流程：步骤一 -> 调用 DAO queryNodeIds 读取该厂全部有效关联行 ->
     * 步骤二 -> 提取全部有效节点 ID 构成去重集合返回。</p>
     *
     * @param factoryId 加工厂主键 ID
     * @return 当前加工厂全部有效节点 ID 集合
     */
    private Set<Long> queryExistingFactoryNodeIdSet(Long factoryId) {
        // 读取锁内最新有效关联行，用于过滤重复插入并仅移除真实存在的目标绑定
        List<PartnerFactoryDao.FactoryNodeRow> rows = super.baseMapper.queryNodeIds(List.of(factoryId));
        if (rows == null || rows.isEmpty()) {
            return Collections.emptySet();
        }
        // 当前加工厂已绑定的全部有效节点主键集合（含隐藏节点）
        Set<Long> existing = new HashSet<>(rows.size());
        for (PartnerFactoryDao.FactoryNodeRow row : rows) {
            if (row != null && row.getNodeId() != null) {
                existing.add(row.getNodeId());
            }
        }
        return existing;
    }

    /**
     * 借助 {@link ApsNodeService#queryReferences(List, Integer)} 批量解析当前用户可见的生产节点主键到名称映射。
     *
     * <p>执行流程：步骤一 -> 空集合直接返回空映射 ->
     * 步骤二 -> 调用 apsNodeService.queryReferences(ids, null) 按节点数据范围过滤 ->
     * 步骤三 -> 构建可见节点 ID 到展示名称的映射返回。</p>
     *
     * @param nodeIds 候选生产节点主键集合
     * @return 当前用户可见生产节点的主键到名称映射
     */
    private Map<Long, String> queryVisibleApsNodeNameMap(Collection<Long> nodeIds) {
        if (nodeIds == null || nodeIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 传入 orderType = null 查询全部适用类型，自动执行 APS_NODE 数据范围与未删除过滤
        List<ApsNodeVO> visibleNodes = apsNodeService.queryReferences(new ArrayList<>(nodeIds), null);
        if (visibleNodes == null || visibleNodes.isEmpty()) {
            return Collections.emptyMap();
        }
        // 可见生产节点主键到节点名称的查找映射
        Map<Long, String> map = new HashMap<>(visibleNodes.size());
        for (ApsNodeVO node : visibleNodes) {
            if (node != null && node.getId() != null) {
                map.put(node.getId(), StringUtils.defaultString(node.getName()));
            }
        }
        return map;
    }

    /**
     * 在锁内按精准增删差集同步加工厂生产节点关联表，绝不触碰未列及隐藏关系。
     *
     * <p>执行流程：步骤一 -> 复核当前会话有效性 ->
     * 步骤二 -> 存在待移除节点时按 factoryId 与 nodeIds 执行逻辑删除并校验影响行数 ->
     * 步骤三 -> 存在待新增节点时批量预生成雪花主键并插入新关联行。</p>
     *
     * @param factoryId     加工厂主键 ID
     * @param nodesToInsert 待新增的生产节点 ID 列表
     * @param nodesToDelete 待逻辑删除的生产节点 ID 列表
     */
    private void syncFactoryNodeDiff(Long factoryId, List<Long> nodesToInsert, List<Long> nodesToDelete) {
        // 写关系表前复核当前请求登录态有效性
        RequestUtil.verifyCurrentSession();
        if (!nodesToDelete.isEmpty()) {
            // 当前操作人用户主键，用于写入软删审计字段
            Long operatorId = RequestUtil.getRequestUserId();
            // 上海时区当前业务时间，用于写入软删更新时间
            LocalDateTime now = DateUtil.now();
            // 仅逻辑删除明确指定且已核权的目标节点绑定，保留其他及不可见关系
            int deleted = super.baseMapper.deleteNodes(factoryId, nodesToDelete, operatorId, now);
            if (deleted != nodesToDelete.size()) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "加工厂生产节点关联已变更，请刷新后重试",
                        "syncFactoryNodeDiff", String.valueOf(factoryId));
            }
        }
        if (!nodesToInsert.isEmpty()) {
            insertFactoryNodes(factoryId, nodesToInsert);
        }
    }

    /**
     * 批量为加工厂插入 {@code partner_factory_node} 有效关联行，主键由 {@link SnowflakeIdGenerator} 预生成。
     *
     * <p>执行流程：步骤一 -> 为每个生产节点生成雪花主键并组装 FactoryNodeRow ->
     * 步骤二 -> 调用 DAO insertNodes 批量写入并校验影响行数，唯一键冲突转为 ALREADY_EXIST。</p>
     *
     * @param factoryId 加工厂主键 ID
     * @param nodeIds   待新增的无重复生产节点 ID 列表
     */
    private void insertFactoryNodes(Long factoryId, List<Long> nodeIds) {
        // 待批量插入的加工厂生产节点关联行集合
        List<PartnerFactoryDao.FactoryNodeRow> rows = new ArrayList<>(nodeIds.size());
        for (Long nodeId : nodeIds) {
            // 单条关联行载体，主键由 SnowflakeIdGenerator 统一预生成
            PartnerFactoryDao.FactoryNodeRow row = new PartnerFactoryDao.FactoryNodeRow();
            row.setId(snowflakeIdGenerator.nextLongId());
            row.setFactoryId(factoryId);
            row.setNodeId(nodeId);
            rows.add(row);
        }
        // 当前操作人用户主键，用于写入关联创建与更新人
        Long operatorId = RequestUtil.getRequestUserId();
        // 上海时区当前业务时间，用于写入关联创建与更新时间
        LocalDateTime now = DateUtil.now();
        try {
            // 批量插入有效关联行并核验全部行均成功落库
            int inserted = super.baseMapper.insertNodes(factoryId, rows, operatorId, now);
            if (inserted != rows.size()) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "保存加工厂生产节点关联失败，请重试",
                        "insertFactoryNodes", String.valueOf(factoryId));
            }
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("加工厂档案 - 写入生产节点关联触发唯一键冲突, factoryId: {}", factoryId, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂生产节点关联冲突");
        }
    }

    /**
     * 统一记录不含敏感内容的 error 日志并构造业务异常。
     *
     * <p>执行流程：步骤一 -> 构造 BusinessException -> 步骤二 -> 记录 error 日志并返回异常。</p>
     *
     * @param errorCode 错误码
     * @param message   可公开错误提示
     * @param action    业务操作名
     * @param keyValue  单个安全定位键值
     * @return 待抛出的业务异常
     */
    private BusinessException businessError(UserErrorCode errorCode, String message, String action, String keyValue) {
        BusinessException exception = new BusinessException(errorCode, message);
        log.error("加工厂档案 - {}, target: {}", action, keyValue, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}
