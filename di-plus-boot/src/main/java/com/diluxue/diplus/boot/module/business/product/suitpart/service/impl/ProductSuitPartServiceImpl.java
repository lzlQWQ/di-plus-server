package com.diluxue.diplus.boot.module.business.product.suitpart.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.suitpart.dao.ProductSuitPartDao;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.query.ProductSuitPartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity.ProductSuitPartEntity;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartExcelVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartLogVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.ProductSuitPartService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 套装部位档案核心业务服务实现。
 *
 * <p>负责单表无数据权限分页/详情查询、留空自动发 {@code SP} 码并锁码新建、四语种不自动复制中文、
 * 字段权限差异编辑、按主键升序加锁带版本批量删除、跨页全量受控导出、防泄露下拉选项与受控变更日志查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSuitPartServiceImpl extends ServiceImpl<ProductSuitPartDao, ProductSuitPartEntity>
        implements ProductSuitPartService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 日志归属业务名称常量。 */
    private static final String BIZ_NAME = "套装部位档案";

    /** 系统用户字段权限资源标识。 */
    private static final String RESOURCE_SYSTEM_USER = "systemUser";

    /** 系统用户姓名字段标识。 */
    private static final String FIELD_REAL_NAME = "realName";

    /** 套装部位编码字段标识。 */
    private static final String FIELD_CODE = "code";

    /** 套装部位名称字段标识。 */
    private static final String FIELD_NAME = "name";

    /** 表头筛选项为空白时的无命中哨兵值。 */
    private static final String HEADER_NO_MATCH = "__NO_MATCH__";

    private final FieldAccess fieldAccess;
    private final BizNoUtil bizNoUtil;
    private final UserService userService;
    private final DataChangeLogDao dataChangeLogDao;
    private final AuditEventPublisher auditEventPublisher;

    /**
     * 分页查询套装部位档案列表。
     *
     * <p>执行流程：步骤一 -> 克隆并校验静态表头筛选与排序白名单 ->
     * 步骤二 -> 执行分页 SQL 查询 -> 步骤三 -> 批量填充审计人姓名并在列表视图清除人员主键后返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 套装部位分页视图结果
     */
    @Override
    public PageResult<ProductSuitPartVO> queryPage(ProductSuitPartQueryDTO query) {
        // 规范化查询条件并触发静态表头白名单与字段查看权校验
        ProductSuitPartQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 分页查询套装部位, pageNum: {}", BIZ_NAME, safeQuery.getPageNum());
        // 构造 MyBatis-Plus 分页对象并执行带表头过滤排序的分页 SQL
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        safeQuery.prepareFilters(pageFields, "productSuitPart", query==null ? null : query.getExtensionFilter());
        List<ProductSuitPartVO> rows = super.baseMapper.queryPage(page, safeQuery);
        // 批量解析审计人姓名，列表视图不透出审计人员 ID
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SUIT_PART, false);
        return PageUtil.convert2PageResult(page, rows);
    }

    /**
     * 查询单条套装部位档案详情。
     *
     * <p>执行流程：步骤一 -> 校验主键为正整数 -> 步骤二 -> 单表查询未删除记录，不存在抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 复制详情视图并按详情口径填充审计人姓名（仅管理员详情保留审计主键）返回。</p>
     *
     * @param id 套装部位主键 ID
     * @return 套装部位详情视图
     */
    @Override
    public ProductSuitPartVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "套装部位 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询套装部位详情, suitPartId: {}", BIZ_NAME, id);
        // 按主键读取未删除套装部位实体
        ProductSuitPartEntity entity = super.baseMapper.selectOne(Wrappers.lambdaQuery(ProductSuitPartEntity.class)
                .eq(ProductSuitPartEntity::getId, id));
        if (entity == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "套装部位不存在", "查询详情", String.valueOf(id));
        }
        // 复制视图并按详情口径填充审计人员姓名
        ProductSuitPartVO vo = BeanUtil.copy(entity, ProductSuitPartVO.class);
        userService.fillAuditNames(List.of(vo), ProductArchiveEnums.RESOURCE_SUIT_PART, true);
        return vo;
    }

    /**
     * 新建套装部位档案（编码留空自动发 SP 码并永久锁定，四语种名称不自动复制中文）。
     *
     * <p>执行流程：步骤一 -> 规范化必填名称与可选编码，留空发 SP 码并标记 autoCode=1 ->
     * 步骤二 -> 核验未删除记录中编码全局唯一 ->
     * 步骤三 -> 四语种与备注按去首尾空白空串存储、不自动复制中文名 ->
     * 步骤四 -> 复核会话、落库并返回雪花主键 ID。</p>
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建记录的雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新建套装部位档案"
    )
    public Long create(ProductSuitPartAddDTO input) {
        // 规范化名称与可选编码（手填保留大小写、分隔符、汉字与前导零）
        String name = StringUtils.stripToNull(input.getName());
        if (name == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "套装部位名称不能为空", "新建套装部位", "blank");
        }
        String rawCode = StringUtils.stripToNull(input.getCode());
        boolean autoGenerated = rawCode == null;
        // 留空编码时调用统一发号器生成 18 位 SP 编码，不要求编码修改权
        String finalCode = autoGenerated ? bizNoUtil.generateOrderNo(BizOrderTypeEnum.PRODUCT_SUIT_PART) : rawCode;

        log.info("{} - 新建套装部位开始, code: {}", BIZ_NAME, finalCode);
        // 核验未删除记录中编码全局唯一性（名称不查重）
        assertUniqueCode(finalCode, null, "新建套装部位");

        // 构造持久化实体，四语种与备注按原文去首尾空白保存空串，不自动复制中文名
        ProductSuitPartEntity entity = new ProductSuitPartEntity();
        entity.setCode(finalCode);
        entity.setAutoCode(autoGenerated ? ProductArchiveEnums.FLAG_YES : ProductArchiveEnums.FLAG_NO);
        entity.setName(name);
        entity.setNameEn(normalizeOptionalText(input.getNameEn()));
        entity.setNameTw(normalizeOptionalText(input.getNameTw()));
        entity.setNameVi(normalizeOptionalText(input.getNameVi()));
        entity.setNameJa(normalizeOptionalText(input.getNameJa()));
        entity.setRemark(normalizeOptionalText(input.getRemark()));
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 写入前复核会话并依靠数据库生成列唯一索引兜底并发唯一性
        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "套装部位编码已存在", "新建套装部位", finalCode);
        }
        log.info("{} - 新建套装部位成功, suitPartId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("productSuitPart",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑套装部位档案（锁行、自动编码锁码、字段权限差异合并与乐观锁更新）。
     *
     * <p>执行流程：步骤一 -> 悲观锁定目标行并校验存在性与期望版本号 ->
     * 步骤二 -> 调用 fieldAccess.merge 合并授权输入并触发 FieldAccess.Update 校验组 ->
     * 步骤三 -> 校验自动编码不可改、变更编码全局唯一且名称非空 ->
     * 步骤四 -> 仅更新实际变化的列，无变化直接返回不改版本与更新时间。</p>
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "编辑套装部位档案"
    )
    public void update(ProductSuitPartUpdateDTO input) {
        log.info("{} - 编辑套装部位开始, suitPartId: {}", BIZ_NAME, input.getId());
        // 锁定目标行并核对乐观锁版本号
        ProductSuitPartEntity current = lockAndCheckVersion(input.getId(), input.getVersion(), "编辑套装部位");

        // 用锁后原值构造同型更新 DTO 并与绑定输入按字段修改权合并
        ProductSuitPartUpdateDTO original = BeanUtil.copy(current, ProductSuitPartUpdateDTO.class);
        ProductSuitPartUpdateDTO merged = fieldAccess.merge(original, input);

        // 规范化必填及选填文本字段，空文本列统一保存空串避免触发 NOT NULL 约束
        String nextCode = StringUtils.stripToNull(merged.getCode());
        String nextName = StringUtils.stripToNull(merged.getName());
        if (nextCode == null || nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "套装部位编码和名称不能为空",
                    "编辑套装部位", String.valueOf(current.getId()));
        }
        // 自动发号编码永久锁定不可修改
        if (Objects.equals(current.getAutoCode(), ProductArchiveEnums.FLAG_YES)
                && !Objects.equals(current.getCode(), nextCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "系统自动生成的编码不可修改",
                    "编辑套装部位", String.valueOf(current.getId()));
        }
        String nextNameEn = normalizeOptionalText(merged.getNameEn());
        String nextNameTw = normalizeOptionalText(merged.getNameTw());
        String nextNameVi = normalizeOptionalText(merged.getNameVi());
        String nextNameJa = normalizeOptionalText(merged.getNameJa());
        String nextRemark = normalizeOptionalText(merged.getRemark());

        // 仅在编码实际发生变化时检查全局唯一性
        if (!Objects.equals(current.getCode(), nextCode)) {
            assertUniqueCode(nextCode, current.getId(), "编辑套装部位");
        }

        // 逐列构造差异更新，未变化字段不写入
        LambdaUpdateWrapper<ProductSuitPartEntity> wrapper = Wrappers.lambdaUpdate(ProductSuitPartEntity.class)
                .eq(ProductSuitPartEntity::getId, current.getId());
        wrapper.set(!Objects.equals(current.getCode(), nextCode), ProductSuitPartEntity::getCode, nextCode);
        wrapper.set(!Objects.equals(current.getName(), nextName), ProductSuitPartEntity::getName, nextName);
        wrapper.set(!Objects.equals(current.getNameEn(), nextNameEn), ProductSuitPartEntity::getNameEn, nextNameEn);
        wrapper.set(!Objects.equals(current.getNameTw(), nextNameTw), ProductSuitPartEntity::getNameTw, nextNameTw);
        wrapper.set(!Objects.equals(current.getNameVi(), nextNameVi), ProductSuitPartEntity::getNameVi, nextNameVi);
        wrapper.set(!Objects.equals(current.getNameJa(), nextNameJa), ProductSuitPartEntity::getNameJa, nextNameJa);
        wrapper.set(!Objects.equals(current.getRemark(), nextRemark), ProductSuitPartEntity::getRemark, nextRemark);

        // 无任何实际变化时直接返回，不刷新版本号和更新时间
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productSuitPart", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(wrapper.getSqlSet())) {
            return;
        }

        // 传入仅带旧版本号的实体触发 @Version 乐观锁递增与审计列自动填充
        ProductSuitPartEntity patch = new ProductSuitPartEntity();
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "套装部位数据已变更，请刷新后重试",
                        "编辑套装部位", String.valueOf(current.getId()));
            }
        } catch (DuplicateKeyException duplicate) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "套装部位编码已存在",
                    "编辑套装部位", String.valueOf(current.getId()));
        }
        log.info("{} - 编辑套装部位成功, suitPartId: {}", BIZ_NAME, current.getId());
    }

    /**
     * 单条或批量带版本逻辑删除套装部位档案。
     *
     * <p>执行流程：步骤一 -> 校验批内无重复主键并按主键升序排列 ->
     * 步骤二 -> 按主键升序悲观锁定全部目标行，校验全部存在且期望版本一致 ->
     * 步骤三 -> 复核会话，逐条带版本执行逻辑删除并在事务提交后发布删除审计事件。</p>
     *
     * @param input 带版本批量定位参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductSuitPartBatchVersionDTO input) {
        // 核验批内无重复主键并按升序排序防并发死锁
        Map<Long, Integer> versionById = new LinkedHashMap<>();
        for (ProductSuitPartBatchVersionDTO.Item item : input.getItems()) {
            if (versionById.putIfAbsent(item.getId(), item.getVersion()) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "删除列表中存在重复套装部位",
                        "删除套装部位", String.valueOf(item.getId()));
            }
        }
        List<Long> sortedIds = versionById.keySet().stream().sorted().toList();
        log.info("{} - 批量删除套装部位开始, count: {}", BIZ_NAME, sortedIds.size());

        // 按主键升序悲观锁定全部目标行，缺失任意一条整批拒绝
        List<ProductSuitPartEntity> locked = super.baseMapper.selectByIdsForUpdate(sortedIds);
        if (locked.size() != sortedIds.size()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "存在已删除或不存在的套装部位，请刷新后重试",
                    "删除套装部位", String.valueOf(sortedIds.size()));
        }
        Map<Long, ProductSuitPartEntity> byId = locked.stream()
                .collect(Collectors.toMap(ProductSuitPartEntity::getId, Function.identity()));

        // 全批前置核对期望版本号，任一冲突整批回滚拒绝
        for (Long id : sortedIds) {
            ProductSuitPartEntity row = byId.get(id);
            if (!Objects.equals(row.getVersion(), versionById.get(id))) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "套装部位数据已变更，请刷新后重试",
                        "删除套装部位", String.valueOf(id));
            }
        }

        // 复核当前会话后逐条带版本执行逻辑删除并投递提交后删除审计
        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (Long id : sortedIds) {
            ProductSuitPartEntity row = byId.get(id);
            int affected = super.baseMapper.softDeleteByIdAndVersion(id, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "套装部位数据已变更，请刷新后重试",
                        "删除套装部位", String.valueOf(id));
            }
            publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "删除套装部位档案", List.of());
        }
        log.info("{} - 批量删除套装部位成功, count: {}", BIZ_NAME, sortedIds.size());
    }

    /**
     * 按当前筛选与排序条件跨页全量查询导出数据（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验表头筛选与排序白名单 ->
     * 步骤二 -> 查询 MAX_EXPORT_ROWS + 1 条判界，空数据或超限直接拒绝 ->
     * 步骤三 -> 批量填充审计人姓名并格式化日期时间转换为导出模型列表返回。</p>
     *
     * @param query 筛选与排序参数
     * @return 导出模型列表
     */
    @Override
    public List<ProductSuitPartExcelVO> queryExport(ProductSuitPartQueryDTO query) {
        ProductSuitPartQueryDTO safeQuery = prepareSafeQuery(query);
        log.info("{} - 导出套装部位开始, keyword: {}", BIZ_NAME, StringUtils.defaultString(safeQuery.getKeyword()));
        // 查询上限加 1 条以准确判断是否超出 10,000 行限制
        List<ProductSuitPartVO> rows = super.baseMapper.queryExportList(safeQuery, ProductArchiveEnums.MAX_EXPORT_ROWS + 1);
        if (rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "当前筛选条件下没有可导出的套装部位数据", "导出套装部位", "0");
        }
        if (rows.size() > ProductArchiveEnums.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR,
                    "导出数据超过上限 " + ProductArchiveEnums.MAX_EXPORT_ROWS + " 行，请缩小筛选范围后重试",
                    "导出套装部位", String.valueOf(rows.size()));
        }
        // 批量解析创建人/更新人姓名（导出不输出人员 ID）
        userService.fillAuditNames(rows, ProductArchiveEnums.RESOURCE_SUIT_PART, false);
        List<ProductSuitPartExcelVO> result = new ArrayList<>(rows.size());
        for (ProductSuitPartVO row : rows) {
            ProductSuitPartExcelVO excel = new ProductSuitPartExcelVO();
            excel.setCode(row.getCode());
            excel.setName(row.getName());
            excel.setNameEn(row.getNameEn());
            excel.setNameTw(row.getNameTw());
            excel.setNameVi(row.getNameVi());
            excel.setNameJa(row.getNameJa());
            excel.setRemark(row.getRemark());
            excel.setCreateByName(row.getCreateByName());
            excel.setCreateTime(formatDateTime(row.getCreateTime()));
            excel.setUpdateByName(row.getUpdateByName());
            excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
            result.add(excel);
        }
        return result;
    }

    /**
     * 查询套装部位下拉选项列表（按字段查看权安全拼接标签，均无查看权回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 核验 code 与 name 字段查看权 ->
     * 步骤二 -> 最小字段按默认稳定序查询全部未删除套装部位 ->
     * 步骤三 -> 按权限拼接可见文案，均不可见时回退主键 ID 字符串返回。</p>
     *
     * @return 下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        // 读取当前用户对编码与名称的查看权，杜绝越权拼接受限字段
        boolean canViewCode = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SUIT_PART, FIELD_CODE);
        boolean canViewName = fieldAccess.canView(ProductArchiveEnums.RESOURCE_SUIT_PART, FIELD_NAME);
        // 最小字段单表查询，严格遵守默认排序（create_time DESC, id DESC）
        List<ProductSuitPartEntity> rows = super.baseMapper.selectList(Wrappers.lambdaQuery(ProductSuitPartEntity.class)
                .select(ProductSuitPartEntity::getId, ProductSuitPartEntity::getCode, ProductSuitPartEntity::getName)
                .orderByDesc(ProductSuitPartEntity::getCreateTime, ProductSuitPartEntity::getId));
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (ProductSuitPartEntity row : rows) {
            String label = buildSafeOptionLabel(row.getId(),
                    canViewCode ? row.getCode() : null,
                    canViewName ? row.getName() : null);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 分页查询指定套装部位的受控变更摘要日志（强制绑定业务类型 102 与路径主键）。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性与记录存在 ->
     * 步骤二 -> 强制绑定业务类型 102 与 targetDataId 执行日志分页查询 ->
     * 步骤三 -> 按 systemUser.realName 裁剪操作人姓名及管理员专属操作人 ID 后返回。</p>
     *
     * @param id    套装部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @Override
    public PageResult<ProductSuitPartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "套装部位 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        // 核验目标套装部位存在，防止探测不存在主键的变更日志
        boolean exists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSuitPartEntity.class)
                .eq(ProductSuitPartEntity::getId, id));
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "套装部位不存在", "查询变更日志", String.valueOf(id));
        }

        // 强制绑定业务类型 102 与目标主键，防止客户端越界查询
        DataChangeLogQueryDTO safeQuery = copySafeLogQuery(query, DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE, id);
        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(RESOURCE_SYSTEM_USER, FIELD_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());

        List<ProductSuitPartLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            ProductSuitPartLogVO vo = new ProductSuitPartLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            vo.setChangeSummary(StringUtils.isNotBlank(item.getChangeSummary()) ? item.getChangeSummary() : item.getOperation());
            vo.setOperatorUserId(includeOperatorId ? item.getOperatorUserId() : null);
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 无副作用复制并规整查询参数，触发静态表头白名单与字段查看权校验并转义 LIKE 通配符。
     *
     * <p>执行流程：步骤一 -> 克隆分页、表头排序与表头筛选参数 ->
     * 步骤二 -> 调用 PageUtil.validateHeaders 核验白名单及字段查看权 ->
     * 步骤三 -> 转义顶层模糊词及表头筛选项中的 LIKE 通配符返回。</p>
     *
     * @param query 原始查询参数
     * @return 安全查询参数副本
     */
    ProductSuitPartQueryDTO prepareSafeQuery(ProductSuitPartQueryDTO query) {
        ProductSuitPartQueryDTO source = query == null ? new ProductSuitPartQueryDTO() : query;
        ProductSuitPartQueryDTO safe = new ProductSuitPartQueryDTO();
        safe.setPageNum(source.getPageNum());
        safe.setPageSize(source.getPageSize());
        safe.setSearchCount(source.getSearchCount());
        safe.setSortItemList(source.getSortItemList());
        safe.setHeaderSort(source.getHeaderSort());
        if (source.getHeaderFilters() != null) {
            List<PageParam.HeaderFilter> copied = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                if (filter == null) {
                    copied.add(null);
                    continue;
                }
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                cloned.setField(filter.getField());
                cloned.setValue(filter.getValue());
                copied.add(cloned);
            }
            safe.setHeaderFilters(copied);
        }
        // 触发静态表头白名单与字段查看权校验
        PageUtil.validateHeaders(safe);
        safe.setKeyword(escapeLikeTerm(source.getKeyword()));
        safe.setCode(escapeLikeTerm(source.getCode()));
        safe.setName(escapeLikeTerm(source.getName()));
        if (safe.getHeaderFilters() != null && !safe.getHeaderFilters().isEmpty()) {
            for (PageParam.HeaderFilter filter : safe.getHeaderFilters()) {
                if (filter != null) {
                    String trimmed = StringUtils.stripToNull(filter.getValue());
                    filter.setValue(trimmed == null ? HEADER_NO_MATCH : escapeLikeRaw(trimmed));
                }
            }
        }
        return safe;
    }

    /**
     * 校验套装部位编码在未删除记录中的全局唯一性。
     *
     * <p>执行流程：步骤一 -> 查询未删除同编码记录（排除自身） -> 步骤二 -> 命中立即抛出 ALREADY_EXIST。</p>
     *
     * @param code      待校验编码
     * @param excludeId 排除的自身主键（新增传 null）
     * @param action    日志操作描述
     */
    private void assertUniqueCode(String code, Long excludeId, String action) {
        boolean codeExists = super.baseMapper.exists(Wrappers.lambdaQuery(ProductSuitPartEntity.class)
                .eq(ProductSuitPartEntity::getCode, code)
                .ne(excludeId != null, ProductSuitPartEntity::getId, excludeId));
        if (codeExists) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "套装部位编码已存在", action, code);
        }
    }

    /**
     * 悲观锁定单条未删除套装部位并核对乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 调用 selectForUpdate 锁定记录 -> 步骤二 -> 不存在抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 版本号不一致抛出 AUTHORIZATION_CONFLICT。</p>
     *
     * @param id              套装部位主键 ID
     * @param expectedVersion 期望版本号
     * @param action          操作名称
     * @return 锁定的最新实体
     */
    private ProductSuitPartEntity lockAndCheckVersion(Long id, Integer expectedVersion, String action) {
        ProductSuitPartEntity current = super.baseMapper.selectForUpdate(id);
        if (current == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "套装部位不存在", action, String.valueOf(id));
        }
        if (!Objects.equals(current.getVersion(), expectedVersion)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "套装部位数据已变更，请刷新后重试",
                    action, String.valueOf(id));
        }
        return current;
    }

    /**
     * 规范化非空默认空串的选填文本（去首尾空白，空白统一返回空串）。
     *
     * <p>执行流程：步骤一 -> 剥离首尾空白，空或空白归一为空串返回。</p>
     *
     * @param raw 原始文本
     * @return 规范化后的非空字符串
     */
    private String normalizeOptionalText(String raw) {
        return raw == null ? "" : raw.strip();
    }

    /**
     * 清理首尾空白并转义 SQL LIKE 通配符。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白，空白返回 null -> 步骤二 -> 转义反斜杠、百分号与下划线。</p>
     *
     * @param raw 原始筛选词
     * @return 转义后的模糊匹配词
     */
    private String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.stripToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /**
     * 转义字符串中的 SQL LIKE 通配符字符。
     *
     * <p>执行流程：步骤一 -> 依次转义反斜杠、百分号和下划线后返回。</p>
     *
     * @param raw 非空文本
     * @return 转义后的文本
     */
    private String escapeLikeRaw(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 安全组装防泄露下拉标签（编码与名称按可见性拼接，均不可见时回退主键 ID）。
     *
     * <p>执行流程：步骤一 -> 按可见项拼接编码与名称 -> 步骤二 -> 均为空时返回主键字符串。</p>
     *
     * @param id   记录主键
     * @param code 有查看权时的编码
     * @param name 有查看权时的名称
     * @return 安全展示标签
     */
    private String buildSafeOptionLabel(Long id, String code, String name) {
        boolean hasCode = StringUtils.isNotBlank(code);
        boolean hasName = StringUtils.isNotBlank(name);
        if (hasCode && hasName) {
            return code + " - " + name;
        }
        if (hasName) {
            return name;
        }
        if (hasCode) {
            return code;
        }
        return String.valueOf(id);
    }

    /**
     * 复制安全的变更日志查询条件并强制绑定业务类型与目标主键。
     *
     * <p>执行流程：步骤一 -> 复制客户端允许的分页及过滤条件 -> 步骤二 -> 覆盖写入固定业务类型与路径主键。</p>
     *
     * @param source       原始查询参数
     * @param businessType 固定审计业务类型编码
     * @param targetDataId 固定路径主键
     * @return 安全查询参数
     */
    private DataChangeLogQueryDTO copySafeLogQuery(DataChangeLogQueryDTO source, int businessType, Long targetDataId) {
        DataChangeLogQueryDTO safe = new DataChangeLogQueryDTO();
        if (source != null) {
            safe.setPageNum(source.getPageNum());
            safe.setPageSize(source.getPageSize());
            safe.setSearchCount(source.getSearchCount());
            safe.setKeywords(source.getKeywords());
            safe.setOperatorUserId(source.getOperatorUserId());
            safe.setOperatorUserName(source.getOperatorUserName());
            safe.setChangeAction(source.getChangeAction());
            safe.setSourceType(source.getSourceType());
            safe.setStartDate(source.getStartDate());
            safe.setEndDate(source.getEndDate());
        }
        safe.setBusinessType(businessType);
        safe.setTargetDataId(targetDataId);
        return safe;
    }

    /**
     * 在当前事务提交后异步投递套装部位数据变更审计事件。
     *
     * <p>执行流程：步骤一 -> 获取或补建当前请求审计上下文 ->
     * 步骤二 -> 构造业务类型 102 的审计事件命令 ->
     * 步骤三 -> 活跃事务内注册 afterCommit 回调，避免事务回滚误投递。</p>
     *
     * @param targetId  目标套装部位主键 ID
     * @param action    变更动作枚举
     * @param operation 中文操作名称
     * @param fields    字段变更明细列表
     */
    private void publishAuditEventAfterCommit(Long targetId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> fields) {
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
        String summary = safeFields.isEmpty() ? operation : operation + "，变更字段 " + safeFields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                targetId,
                DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE,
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
     * 将日期时间格式化为标准导出字符串。
     *
     * <p>执行流程：步骤一 -> 空值返回空串 -> 步骤二 -> 调用 DateUtil 按 YMD_HMS 格式化返回。</p>
     *
     * @param time 日期时间
     * @return 格式化后的时间字符串
     */
    private String formatDateTime(LocalDateTime time) {
        return time == null ? "" : DateUtil.format(time, DateFormatterEnum.YMD_HMS);
    }

    /**
     * 统一记录错误日志并构造业务异常。
     *
     * <p>执行流程：步骤一 -> 按统一错误码构造 BusinessException -> 步骤二 -> 按规范打印 error 日志后返回异常。</p>
     *
     * @param code      错误码枚举
     * @param message   面向用户的中文错误提示
     * @param operation 当前操作名称
     * @param keyValue  定位关键参数值
     * @return 待抛出的业务异常
     */
    private BusinessException businessError(UserErrorCode code, String message, String operation, String keyValue) {
        BusinessException exception = new BusinessException(code, message);
        log.error("{} - {}, target: {}", BIZ_NAME, operation, keyValue, exception);
        return exception;
    }
}
