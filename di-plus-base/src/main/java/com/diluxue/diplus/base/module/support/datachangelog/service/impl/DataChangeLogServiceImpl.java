package com.diluxue.diplus.base.module.support.datachangelog.service.impl;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.aop.WarehouseAuditAccess;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogExcelVO;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.aop.MaterialItemAuditAccess;
import com.diluxue.diplus.base.module.support.datachangelog.aop.ProductItemAuditAccess;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogConst;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.DataChangeLogDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogDiffService;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 数据变更审计日志业务服务实现。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class DataChangeLogServiceImpl extends ServiceImpl<DataChangeLogDao, DataChangeLogEntity> implements DataChangeLogService {

    /** 单次导出允许的最大记录行数上限。 */
    private static final int MAX_EXPORT_SIZE = 10_000;

    /** 原始前后快照脱敏时允许保留的最大字符长度。 */
    private static final int RAW_JSON_MAX_LENGTH = 20_000;

    /** 查询未指定起始日期时默认回溯的天数。 */
    private static final long DEFAULT_QUERY_DAYS = 7L;

    /** 单次查询或导出允许的最大时间窗口月数跨度。 */
    private static final long MAX_QUERY_MONTHS = 3L;

    @Resource
    private AuditEventPublisher auditEventPublisher;

    @Resource
    private ProductItemAuditAccess productItemAudit;

    @Resource
    private MaterialItemAuditAccess materialItemAudit;

    @Resource
    private WarehouseAuditAccess warehouseAudit;

    @Resource
    private AuditContentSanitizer auditContentSanitizer;

    @Resource
    @Qualifier(LegacyJsonConfig.LEGACY_JSON_MAPPER)
    private ObjectMapper objectMapper;

    @Resource
    private DataChangeLogDiffService dataChangeLogChangeContentService;

    /**
     * 执行流程：分别解析款号、面料、辅料与仓库的查询范围 -> 交给分页与导出共用的 SQL。
     * @return 仅当前请求可用的范围，缺少操作权时对应值为空
     */
    private Map<Integer, ResolvedDataScope> auditScopes() {
        // 范围可能为空，不能由请求参数覆盖。
        Map<Integer, ResolvedDataScope> scopes = new HashMap<>();
        // 面辅料共用日志类型，但两个目录按各自的记录范围判定。
        scopes.put(DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE, productItemAudit.readScope());
        scopes.put(DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE, materialItemAudit.readScope());
        scopes.put(DataChangeLogDao.ACCESSORY_SCOPE, materialItemAudit.accessoryScope());
        // 库位与仓库按相同范围过滤，库位动作另行校验。
        scopes.put(DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE, warehouseAudit.readScope());
        return scopes;
    }

    /** 执行流程：匹配仓库或库位 -> 交由仓库领域过滤业务字段。 */
    private boolean warehouseLog(DataChangeLogVO row) {
        // 两个类型均不属于无记录范围限制的基础资料。
        return DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE.equalsValue(row.getBusinessType())
                || DataChangeLogBusinessTypeEnum.BASIC_LOCATION.equalsValue(row.getBusinessType());
    }

    /**
     * 提取单个对象的变更摘要文本。
     *
     * 执行流程：委托差异计算服务生成单对象变更文本 -> 返回摘要字符串。
     *
     * @param object 待提取摘要的业务对象
     * @return 变更内容摘要文本
     */
    private String getChangeContent(Object object) {
        // 调用字段差异服务生成单对象内容描述
        return dataChangeLogChangeContentService.getChangeContent(object);
    }

    /**
     * 对比新旧两个对象并生成变更摘要文本。
     *
     * 执行流程：委托差异计算服务比对旧对象与新对象字段差异 -> 返回摘要字符串。
     *
     * @param oldObject 变更前对象
     * @param newObject 变更后对象
     * @return 变更差异摘要文本
     */
    private String getChangeContent(Object oldObject, Object newObject) {
        // 调用字段差异服务比对新旧对象差异
        return dataChangeLogChangeContentService.getChangeContent(oldObject, newObject);
    }

    /**
     * 对比新旧两个集合并生成变更摘要文本。
     *
     * 执行流程：委托差异计算服务比对旧集合与新集合元素差异 -> 返回摘要字符串。
     *
     * @param oldObjectList 变更前对象集合
     * @param newObjectList 变更后对象集合
     * @param <T> 集合元素类型
     * @return 集合变更差异摘要文本
     */
    private <T> String getChangeContent(List<T> oldObjectList, List<T> newObjectList) {
        // 调用字段差异服务比对新旧集合差异
        return dataChangeLogChangeContentService.getChangeContent(oldObjectList, newObjectList);
    }

    /**
     * 记录修改类型的数据变更轨迹。
     *
     * 执行流程：计算新旧对象差异摘要 -> 构建数据变更传输对象 -> 发布数据变更审计事件。
     *
     * @param dataId 被修改业务数据主键
     * @param type 业务类型枚举
     * @param oldObject 修改前对象
     * @param newObject 修改后对象
     */
    private void update(Long dataId, DataChangeLogBusinessTypeEnum type, Object oldObject, Object newObject) {
        // 计算修改前后对象的字段差异摘要文本
        String summary = dataChangeLogChangeContentService.getChangeContent(oldObject, newObject);
        // 组装手工数据变更传输表单
        DataChangeLogDTO form = DataChangeLogDTO.builder()
                .targetDataId(dataId)
                .businessType(type)
                .changeSummary(summary)
                .build();
        // 提交数据变更轨迹发布
        this.addTrace(form);
    }

    /**
     * 记录新增类型的数据变更轨迹。
     *
     * 执行流程：使用统一新增标记构建数据变更传输对象 -> 发布数据变更审计事件。
     *
     * @param dataId 新增业务数据主键
     * @param type 业务类型枚举
     */
    private void insert(Long dataId, DataChangeLogBusinessTypeEnum type) {
        // 组装新增动作的数据变更传输表单
        DataChangeLogDTO form = DataChangeLogDTO.builder()
                .targetDataId(dataId)
                .businessType(type)
                .changeSummary(DataChangeLogConst.INSERT)
                .build();
        // 提交数据变更轨迹发布
        this.addTrace(form);
    }

    /**
     * 记录删除类型的数据变更轨迹。
     *
     * 执行流程：使用统一删除标记构建数据变更传输对象 -> 发布数据变更审计事件。
     *
     * @param dataId 被删除业务数据主键
     * @param type 业务类型枚举
     */
    private void delete(Long dataId, DataChangeLogBusinessTypeEnum type) {
        // 组装删除动作的数据变更传输表单
        DataChangeLogDTO form = DataChangeLogDTO.builder()
                .targetDataId(dataId)
                .businessType(type)
                .changeSummary(DataChangeLogConst.DELETE)
                .build();
        // 提交数据变更轨迹发布
        this.addTrace(form);
    }

    /**
     * 记录携带删除前对象引用的删除类型数据变更轨迹。
     *
     * 执行流程：使用统一删除标记构建数据变更传输对象 -> 发布数据变更审计事件。
     *
     * @param dataId 被删除业务数据主键
     * @param type 业务类型枚举
     * @param object 被删除前对象引用（兼容历史调用签名）
     */
    private void delete(Long dataId, DataChangeLogBusinessTypeEnum type, Object object) {
        // 组装删除动作的数据变更传输表单
        DataChangeLogDTO form = DataChangeLogDTO.builder()
                .targetDataId(dataId)
                .businessType(type)
                .changeSummary(DataChangeLogConst.DELETE)
                .build();
        // 提交数据变更轨迹发布
        this.addTrace(form);
    }

    /**
     * 批量记录删除类型的数据变更轨迹。
     *
     * 执行流程：校验主键集合是否为空，为空直接返回 -> 将每个主键映射为删除变更表单 -> 批量发布数据变更审计事件。
     *
     * @param dataIdList 被删除业务数据主键列表
     * @param type 业务类型枚举
     */
    private void batchDelete(List<Long> dataIdList, DataChangeLogBusinessTypeEnum type) {
        // 判断待记录的主键列表是否为空以避免无意义转换
        if (CollectionUtils.isEmpty(dataIdList)) {
            return;
        }
        // 将批量删除主键列表转换为数据变更表单列表
        List<DataChangeLogDTO> formList = dataIdList.stream()
                .map(e -> DataChangeLogDTO.builder()
                        .targetDataId(e)
                        .businessType(type)
                        .changeSummary(DataChangeLogConst.DELETE)
                        .build())
                .collect(Collectors.toList());
        // 批量发布数据变更轨迹
        this.addTraceList(formList);
    }

    /**
     * 按自定义摘要内容记录单条数据变更轨迹。
     *
     * 执行流程：构建携带自定义摘要的数据变更表单 -> 发布数据变更审计事件。
     *
     * @param dataId 业务数据主键
     * @param type 业务类型枚举
     * @param content 自定义变更摘要文本
     */
    private void addTrace(Long dataId, DataChangeLogBusinessTypeEnum type, String content) {
        // 组装自定义摘要的数据变更传输表单
        DataChangeLogDTO form = DataChangeLogDTO.builder()
                .targetDataId(dataId)
                .businessType(type)
                .changeSummary(content)
                .build();
        // 提交数据变更轨迹发布
        this.addTrace(form);
    }

    /**
     * 读取当前请求用户并记录单条数据变更轨迹。
     *
     * 执行流程：从请求上下文工具读取当前请求用户 -> 委托带身份重载入口发布事件。
     *
     * @param tracerForm 数据变更传输表单
     */
    private void addTrace(DataChangeLogDTO tracerForm) {
        // 获取当前线程绑定的已认证请求用户
        RequestUser requestUser = RequestUtil.getRequestUser();
        // 携带当前请求用户身份发布变更轨迹
        this.addTrace(tracerForm, requestUser);
    }

    /**
     * 指定请求用户身份并记录单条数据变更轨迹。
     *
     * 执行流程：接收变更表单与请求用户身份 -> 统一转换并发布异步审计事件。
     *
     * @param tracerForm 数据变更传输表单
     * @param requestUser 当前请求用户身份
     */
    private void addTrace(DataChangeLogDTO tracerForm, RequestUser requestUser) {
        // 将手工表单收敛到统一异步审计事件通道发布
        publishForm(tracerForm, requestUser);
    }

    /**
     * 读取当前请求用户并批量记录数据变更轨迹。
     *
     * 执行流程：从请求上下文工具读取当前请求用户 -> 委托带身份的批量入口逐条发布。
     *
     * @param tracerFormList 数据变更传输表单列表
     */
    private void addTraceList(List<DataChangeLogDTO> tracerFormList) {
        // 获取当前线程绑定的已认证请求用户
        RequestUser requestUser = RequestUtil.getRequestUser();
        // 携带当前请求用户身份批量发布变更轨迹
        this.addTraceList(tracerFormList, requestUser);
    }

    /**
     * 指定请求用户身份并批量记录数据变更轨迹。
     *
     * 执行流程：判断表单集合是否为空，为空直接返回 -> 遍历每条表单统一发布异步审计事件。
     *
     * @param tracerFormList 数据变更传输表单列表
     * @param requestUser 当前请求用户身份
     */
    private void addTraceList(List<DataChangeLogDTO> tracerFormList, RequestUser requestUser) {
        // 空表单列表无需发布任何事件
        if (CollectionUtils.isEmpty(tracerFormList)) {
            return;
        }
        // 逐条转换为统一异步审计事件并发布
        tracerFormList.forEach(form -> publishForm(form, requestUser));
    }

    /**
     * 将手工数据变更表单收敛为统一异步审计事件并发布。
     *
     * 执行流程：校验表单必填字段，缺失时忽略 -> 读取当前线程审计上下文，若缺失则基于 {@link RequestUser} 补齐含所属商户快照的临时上下文 ->
     * 根据摘要文本推断新增/删除/更新动作编码 -> 构建数据变更审计命令并发布。
     *
     * @param form 数据变更传输表单
     * @param requestUser 当前请求用户身份，允许为空
     */
    private void publishForm(DataChangeLogDTO form, RequestUser requestUser) {
        if (form == null || form.getBusinessType() == null || form.getTargetDataId() == null) {
            return;
        }
        // 优先复用当前请求线程已冻结的审计上下文
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            // 非 HTTP 请求链路缺失上下文时，基于传入身份构造含商户归属快照的兜底审计上下文
            context = AuditContext.builder()
                    .requestId(UUID.randomUUID().toString())
                    .userId(requestUser == null ? null : requestUser.getUserId())
                    .userType(requestUser == null || requestUser.getUserType() == null ? null : requestUser.getUserType().getValue())
                    .userName(requestUser == null ? null : requestUser.getUserName())
                    .occurTime(DateUtil.now())
                    .clientIp(requestUser == null ? null : requestUser.getIp())
                    .userAgent(requestUser == null ? null : requestUser.getUserAgent())
                    .build();
        }
        // 读取人类可读变更摘要用于推导动作分类
        String summary = form.getChangeSummary();
        // 按摘要关键字映射变更动作枚举编码
        int action = summary != null && summary.contains(DataChangeLogConst.INSERT)
                ? DataChangeLogActionEnum.INSERT.getValue()
                : summary != null && summary.contains(DataChangeLogConst.DELETE)
                ? DataChangeLogActionEnum.DELETE.getValue()
                : DataChangeLogActionEnum.UPDATE.getValue();
        // 构建不可变的数据变更审计事件命令
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                form.getTargetDataId(),
                form.getBusinessType().getValue(),
                action,
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                summary,
                null,
                null,
                null,
                null,
                summary,
                List.of(),
                form.getBeforeData(),
                form.getAfterData(),
                form.getExtensionData()
        );
        // 提交异步审计事件发布器持久化
        auditEventPublisher.publish(event);
    }

    /**
     * 按筛选条件与可见商户范围分页查询数据变更审计日志。
     *
     * 执行流程：补齐默认起止日期 -> 校验查询日期跨度不超过三个月 -> 构造 MyBatis-Plus 分页对象 ->
     * 执行分页查询并清空列表项中的原始前后快照 -> 封装并返回统一分页结果。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页日志视图结果
     */
    @Override
    public PageResult<DataChangeLogVO> queryPage(DataChangeLogQueryDTO queryDTO) {
        fillDefaultDate(queryDTO);
        validateDateRange(queryDTO);
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        // 授权范围在 SQL 计数及取数之前生效，调用方不能指定范围。
        List<DataChangeLogVO> rawList = super.baseMapper.queryPage(page, queryDTO, auditScopes(), warehouseAudit.canQueryLocation());
        List<DataChangeLogVO> list = sanitizeList(rawList);
        return PageUtil.convert2PageResult(page, list);
    }

    @Override
    public DataChangeLogVO queryDetail(Long id) {
        return queryDetail(id, false);
    }

    /**
     * 查询单条数据变更日志详情，原始快照权限不能替代来源业务的记录与字段权限。
     *
     * 执行流程：步骤一 -> 按主键读取日志实体并检查存在性与业务隔离边界 ->
     * 步骤二 -> 转换为视图对象 -> 步骤三 -> 根据 includeRaw 控制清空或二次脱敏原始快照后返回。
     *
     * @param id 日志记录主键标识
     * @param includeRaw 是否允许返回脱敏后的变更前后原始快照
     * @return 数据变更日志详情视图
     * @throws BusinessException 日志不存在或仅限原业务读取时统一返回记录不存在
     */
    @Override
    public DataChangeLogVO queryDetail(Long id, boolean includeRaw) {
        // 按主键读取数据变更日志原始记录，用于存在性与业务隔离核验
        DataChangeLogEntity entity = super.baseMapper.selectById(id);
        // 库存、财务、月结等日志仅允许原业务按记录范围和字段权限读取摘要，禁止按日志主键绕过。
        boolean isolatedBusinessLog = entity != null
                && (DataChangeLogBusinessTypeEnum.TRADE_ORDER.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.COOPERATION.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.STOCK.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.FINANCE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.STOCK_MONTH.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.SALES_ORDER.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.MPS_ORDER.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.NOTICE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.STOCK_MATERIAL_MONTH.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.ORDER_TASK.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.FINISHED_INSPECTION.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.MATERIAL_PRICING.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.QUALITY_PLAN.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.SAMPLE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_CUSTOMER_PRICE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PARTNER_FACTORY.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PROCESS_GROUP.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PROCESS_OPERATION.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PROCESS_PART.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PROCESS_OUTSOURCE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_ROUTE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.MATERIAL_OVERAGE_CONTROL.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.APS_NODE.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.APS_WORKFLOW.equalsValue(entity.getBusinessType())
                || DataChangeLogBusinessTypeEnum.APS_PERIOD.equalsValue(entity.getBusinessType()));
        if (entity == null || isolatedBusinessLog || DataChangeLogQueryDTO.excludedBasicTypes().contains(entity.getBusinessType())) {
            // 不区分不存在与受隔离日志，避免通过错误码探测档案日志存在性
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            log.error("数据变更日志 - 查询详情目标不存在或受业务隔离, id: {}", id, exception);
            throw exception;
        }
        // 复制为对外展示视图对象
        DataChangeLogVO result = BeanUtil.copy(entity, DataChangeLogVO.class);
        // 操作权限与管理员身份必须同时满足。
        var actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            result.setDetailUserId(result.getOperatorUserId());
        }
        if (DataChangeLogBusinessTypeEnum.PRODUCT_ITEM.equalsValue(result.getBusinessType())) {
            int access = super.baseMapper.itemAccess(id, productItemAudit.readScope());
            if (access != 1 && access != 2) throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            return productHistory(result, access == 2);
        }
        if (DataChangeLogBusinessTypeEnum.MATERIAL_ITEM.equalsValue(result.getBusinessType())) {
            if (!super.baseMapper.canReadMaterial(id, materialItemAudit.readScope(), materialItemAudit.accessoryScope())) {
                throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            }
            materialItemAudit.filter(result);
            return result;
        }
        // 手输日志主键与分页使用同一归属检查；原始快照权限不能绕过仓库字段授权。
        if (warehouseLog(result)) {
            // 库位移动后按新仓权限检查同一条历史记录。
            if (!super.baseMapper.canReadWarehouseLog(id, warehouseAudit.readScope(), warehouseAudit.canQueryLocation())) {
                throw new BusinessException(UserErrorCode.DATA_NOT_EXIST);
            }
            // 只交付逐侧投影的结构化差异。
            warehouseAudit.filter(result);
            return result;
        }
        if (filterBasic(result)) return result;
        if (!includeRaw) {
            result.setBeforeData(null);
            result.setAfterData(null);
        } else {
            result.setBeforeData(sanitizeRawJson(result.getBeforeData()));
            result.setAfterData(sanitizeRawJson(result.getAfterData()));
        }
        return result;
    }

    /**
     * 对详情中需展示的原始 JSON 快照执行二次脱敏与长度截断。
     *
     * 执行流程：空值或空白串原样返回 -> 尝试解析为 JSON 树并按数据变更脱敏规则清洗 ->
     * 若非合法 JSON 则按异常文本规则脱敏截断 -> 返回安全文本。
     *
     * @param value 原始 JSON 字符串
     * @return 脱敏并截断后的安全文本
     */
    private String sanitizeRawJson(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        try {
            // 解析原始快照为 JSON 节点树以便递归识别敏感键名
            JsonNode node = objectMapper.readTree(value);
            // 按数据变更模式递归脱敏并限制最大长度
            return auditContentSanitizer.sanitize(node, AuditSanitizationMode.DATA_CHANGE, RAW_JSON_MAX_LENGTH).value();
        } catch (Exception exception) {
            // 非结构化文本回退至异常文本正则脱敏器清洗
            return auditContentSanitizer.sanitizeException(value, RAW_JSON_MAX_LENGTH).value();
        }
    }

    /**
     * 按筛选条件与可见商户范围查询导出数据列表，并强制校验一万条上限。
     *
     * 执行流程：补齐默认起止日期 -> 校验日期跨度不超过三个月 -> 查询导出候选数据并清空原始前后快照 ->
     * 若返回条数超过 10000 条则记录错误并抛出参数异常 -> 返回导出列表。
     *
     * @param queryDTO 导出查询条件（含服务端注入的可见商户集合）
     * @return 脱敏后的导出日志视图列表
     */
    @Override
    public List<DataChangeLogExcelVO> queryExport(DataChangeLogQueryDTO queryDTO) {
        fillDefaultDate(queryDTO);
        validateDateRange(queryDTO);
        PageUtil.validateHeaders(queryDTO);
        // 授权范围在 SQL 计数及取数之前生效，调用方不能指定范围。
        List<DataChangeLogVO> rawList = super.baseMapper.queryExport(queryDTO, auditScopes(), warehouseAudit.canQueryLocation());
        List<DataChangeLogVO> list = sanitizeList(rawList);
        int exportCount = list.size();
        if (exportCount > MAX_EXPORT_SIZE) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出数据不能超过10000条，请缩小查询范围");
            log.error("#数据变更日志 - #导出记录数超过上限, #size: {}", exportCount, exception);
            throw exception;
        }
        // 只导出已通过行级过滤与字段清洗的基础列，避免复杂对象进入 Excel 转换器。
        return list.stream().map(this::excelRow).toList();
    }

    /** 业务类型转中文，长整型编号转文本，日期沿用业务时区。 */
    private DataChangeLogExcelVO excelRow(DataChangeLogVO row) {
        var result = new DataChangeLogExcelVO();
        var occurred = row.getOccurTime() == null ? row.getCreateTime() : row.getOccurTime();
        if (occurred != null) result.setOccurred(DateUtil.format(occurred, DateFormatterEnum.YMD_HMS));
        for (var type : DataChangeLogBusinessTypeEnum.values()) {
            if (type.equalsValue(row.getBusinessType())) {
                result.setBusiness(type.getDesc());
                break;
            }
        }
        if (row.getTargetDataId() != null && !DataChangeLogBusinessTypeEnum.USER_PROFILE.equalsValue(row.getBusinessType())) {
            result.setTarget(row.getTargetDataId().toString());
        }
        result.setOperation(row.getOperation());
        result.setSummary(row.getChangeSummary());
        result.setOperator(row.getOperatorUserName());
        result.setRequestId(row.getRequestId());
        return result;
    }

    /**
     * 批量清空列表视图中的变更前后原始快照，避免分页和导出泄露大字段。
     *
     * 执行流程：遍历视图列表逐项将 {@code beforeData} 与 {@code afterData} 置空 -> 返回原列表。
     *
     * @param list 待清洗的日志视图列表
     * @return 已清空原始快照的日志视图列表
     */
    private List<DataChangeLogVO> sanitizeList(List<DataChangeLogVO> list) {
        // 逐条剥离原始前后快照字段，仅保留摘要与结构化明细
        return list.stream().map(item -> {
            if (DataChangeLogBusinessTypeEnum.PRODUCT_ITEM.equalsValue(item.getBusinessType())) {
                return productHistory(item, Boolean.TRUE.equals(item.getProductHistoryVisible()));
            }
            if (DataChangeLogBusinessTypeEnum.MATERIAL_ITEM.equalsValue(item.getBusinessType())) {
                materialItemAudit.filter(item);
            }
            // 有独立仓库范围的两类日志不走共享档案字段过滤。
            if (warehouseLog(item)) {
                warehouseAudit.filter(item);
            } else {
                filterBasic(item);
            }
            item.setBeforeData(null);
            item.setAfterData(null);
            return item;
        }).toList();
    }

    /** 无法证明前后快照均可见时仅留日志定位、通用操作和时间，防止经原文、下载或接口路径还原历史。 */
    private DataChangeLogVO productHistory(DataChangeLogVO row, boolean visible) {
        if (visible) {
            productItemAudit.filter(row);
            return row;
        }
        var result = new DataChangeLogVO();
        result.setId(row.getId());
        result.setBusinessType(row.getBusinessType());
        result.setTargetDataId(row.getTargetDataId());
        result.setOperation("款号资料变更");
        result.setChangeSummary("款号资料变更");
        result.setOccurTime(row.getOccurTime());
        result.setCreateTime(row.getCreateTime());
        return result;
    }

    /**
     * 为空缺的查询起止日期补齐最近七天默认值。
     *
     * 执行流程：校验查询对象非空，为空则记录错误并抛异常 -> 获取业务时区今日日期 ->
     * 起始日期为空时设为七天前，结束日期为空时设为今日。
     *
     * @param form 数据变更日志查询条件
     */
    private void fillDefaultDate(DataChangeLogQueryDTO form) {
        if (form == null) {
            // 创建空查询参数非法参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询参数不能为空");
            // 记录空查询参数异常日志及堆栈
            log.error("#数据变更日志 - #查询参数校验失败, #reason: {}", "查询参数不能为空", exception);
            throw exception;
        }
        // 读取上海业务时区当前日期作为默认窗口基准
        LocalDate today = DateUtil.today();
        if (form.getStartDate() == null) {
            // 计算默认回溯起始日期
            LocalDate defaultStart = today.minusDays(DEFAULT_QUERY_DAYS);
            // 回写默认起始日期
            form.setStartDate(defaultStart);
        }
        if (form.getEndDate() == null) {
            // 默认以今日作为结束日期
            form.setEndDate(today);
        }
    }

    /**
     * 校验查询日期窗口的先后顺序与最大三个月跨度约束。
     *
     * 执行流程：读取起始日期与结束日期 -> 若结束日期早于起始日期或超过起始日期加三个月则记录错误并抛异常。
     *
     * @param form 已补齐默认日期的查询条件
     */
    private void validateDateRange(DataChangeLogQueryDTO form) {
        // 读取查询窗口起始日期
        LocalDate start = form.getStartDate();
        // 读取查询窗口结束日期
        LocalDate end = form.getEndDate();
        // 计算允许的最大查询截止日期边界
        LocalDate maxAllowedEnd = start.plusMonths(MAX_QUERY_MONTHS);
        if (end.isBefore(start) || end.isAfter(maxAllowedEnd)) {
            // 拼接起止日期区间作为单关键参数审计输出
            String dateRange = start + "~" + end;
            // 创建非法查询时间范围参数异常
            IllegalArgumentException exception = new IllegalArgumentException("查询时间范围不能超过三个月且结束时间不得早于开始时间");
            // 记录非法时间跨度错误日志及异常堆栈
            log.error("#数据变更日志 - #查询日期范围非法, #dateRange: {}", dateRange, exception);
            throw exception;
        }
    }

    /** 依据当前字段授权过滤基础档案变更。原始快照和关联主键不能绕过来源权限。 */
    private boolean filterBasic(DataChangeLogVO row) {
        // 历史诊断日志可以没有业务类型，沿用原有脱敏路径。
        if (row.getBusinessType() == null) return false;
        String resource = DataChangeLogQueryDTO.BASIC_RESOURCES.get(row.getBusinessType());
        if (resource == null) return false;
        row.setBeforeData(null);
        row.setAfterData(null);
        row.setExtensionData(null);
        row.setTargetDataName(null);
        if (!StpAdminUtil.getLogic().hasPermission("support:dataChangeLog:detail")) {
            row.setChangeDetail(null);
            return true;
        }
        var detail = row.getChangeDetail();
        if (detail == null || detail.getFields() == null) return true;
        // 只投影已登记的可见业务字段，引用和印章只表明发生了变动。
        var access = FieldAccess.current();
        var visible = detail.getFields().stream()
                // 人员由操作人姓名列承担，差异明细不显示人员主键。
                .filter(field -> !"createBy".equals(field.getField()) && !"updateBy".equals(field.getField()))
                .filter(field -> access.definition(resource, field.getField()) != null && access.canView(resource, field.getField()))
                .toList();
        for (var field : visible) {
            // 自动化参数由业务模块动态登记，审计快照为键值表，展示当前授权目录的中文标签。
            if ("automation".equals(resource)) {
                field.setLabel(access.definition(resource, field.getField()).fieldName());
            }
            if (field.getField().endsWith("Id")
                    || ("partnerSupplierAddress".equals(resource) && "exchangeRate".equals(field.getField()))) {
                field.setBefore(null);
                field.setAfter("已变更");
            }
        }
        detail.setFields(visible);
        return true;
    }
}
