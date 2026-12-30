package com.diluxue.diplus.boot.module.business.quality.workshop.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;

import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.project.service.ProjectService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.business.quality.workshop.constant.WorkshopStatus;
import com.diluxue.diplus.boot.module.business.quality.workshop.dao.WorkshopDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo.WorkshopExcelVO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo.WorkshopVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.QUALITY_WORKSHOP;

/**
 * 车间质检。派工先锁、任务后锁，返工及工资引用同步复核。
 * @author DiPlus
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkshopService implements PageRecords.ReferenceSource {
    /** 质检授权资源。 */
    private static final String RESOURCE = "qualityWorkshop";
    /** 单次汇总或导出的授权任务上限，超限需收窄条件。 */
    private static final int LIMIT = 5000;
    /** 并发拒绝不暴露不可见任务状态。 */
    private static final String STALE = "质检任务已变化或不可用，请刷新";
    private final WorkshopDao dao;
    private final DispatchService dispatch;
    private final ObjectProvider<ProjectService> projects;
    private final TradeFeeDao fees;
    private final ObjectProvider<WorkpayService> wages;
    private final MpsService mps;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final BizNoUtil numbers;
    private final UserDao users;
    private final FileService files;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 工资专用投影，员工与生产工序以原派工为准。 */
    public record Piece(Long employeeId, String processName, String number, BigDecimal quantity, Long mpsId) {}

    /** 核实业务条件 -> 仅记录固定拒绝原因 -> 中止整笔事务。 */
    static void check(boolean valid, String message) {
        if (valid) return;
        // 不记录人员、缺陷或业务单号。
        log.error("车间质检 - 校验失败, reason: {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 来源与本单统一授权拒绝 -> 避免暴露越界单据是否存在。 */
    private static void permit(boolean valid) {
        if (valid) return;
        // 仅记录授权资源。
        log.error("车间质检 - 授权不足, resource: {}", RESOURCE);
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对质检、派工、制单及关联字段授权");
    }

    /** 读取当前经办身份 -> 复用会话权限，未登录拒绝。 */
    private static boolean granted(String permission) {
        // 来自已认证的网页或开放平台会话。
        var user = RequestUtil.getRequestUser();
        // 当前经办权限实时解析。
        var rights = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(permission));
    }

    /** 查验本页、操作和派工制单来源 -> 任一缺失拒绝。 */
    private void require(String action) {
        // 对内部调用也校验动作权限。
        permit(granted("quality:workshop:query") && granted("quality:workshop:" + action));
    }

    /** 分来源校验 -> 不将派工字段强加给项目验收人员。 */
    private boolean canDispatch() {
        return granted("dispatch:job:query") && granted("mps:order:query")
                && granted("cutting:plan:query") && granted("personnel:employee:query")
                && granted("process:operation:query") && fields.canView("processOperation", "name")
                && fields.canView("personnelEmployee", "name")
                && List.of("ticketNo", "ticketQty", "mpsLineId").stream().allMatch(key -> fields.canView("cuttingPlan", key))
                && List.of("number", "quantity", "employeeId", "processId", "ticketId", "status").stream()
                .allMatch(key -> fields.canView("dispatchJob", key));
    }

    /** 项目物料来源的可见性由项目、项目行与用料权限共同确定。 */
    private boolean canProject() {
        return granted("project:bid:query") && fields.canView("bidProject", "quantity")
                && fields.canView("bidProject", "lines") && fields.canView("bidProject", "materialId");
    }

    /**
     * 核验派工和项目来源 -> 复核项目路由收窄后的派工字段及制单范围 -> 查询前排除无权分支。
     * @param query 当前质检任务查询，附加两个独立来源的可见条件
     * @param project 真值只看项目，假值只看派工，空值分别核验两者
     * @param read 查询时允许已授予的制单关联查看，操作时仅使用原始范围
     * @throws BusinessException 必要来源接口或业务权限缺失
     */
    private void restrictSources(LambdaQueryWrapper<Workshop> query, Boolean project, boolean read) {
        // 空权限分支不发起上游读取。
        boolean factory = !Boolean.TRUE.equals(project) && canDispatch();
        // 先核验制单入口，再按派工、工票、工序及人员的应用权限求交。
        if (factory) RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        // 只保留原业务授权后的派工候选。
        var initialJobs = factory ? dispatch.visibleQualityIds() : List.<Long>of();
        // 中标单及材料接口可能收回先前的派工、制单字段。
        var beforeProject = RequestUtil.getUserPermission();
        // 项目行按项目及材料最终权限独立过滤。
        var lines = !Boolean.FALSE.equals(project) && canProject() ? projects.getObject().visibleInspectionLineIds() : List.<Long>of();
        // 仅在权限源发生变化时复核。派工失权不能影响独立获权的项目行。
        boolean narrowed = factory && beforeProject != RequestUtil.getUserPermission();
        if (narrowed) {
            factory = canDispatch() && mps.authorized("productionId") && mps.authorized("lines");
        }
        // 项目或物料路由还可能撤回工票状态、制单数量或排产字段。仅在原派工集合内按最终权限再过滤。
        var jobs = !factory || initialJobs.isEmpty() ? List.<Long>of()
                : narrowed ? dispatch.visibleIds(initialJobs) : initialJobs;
        // 最后一次才解析制单范围，确保本人关联授权也已完成求交。
        var orders = factory ? mps.visibleOrderIds(read) : List.<Long>of();
        // 两条来源链不交叉关联，任一分支缺失时仅保留有权来源。
        query.and(w -> {
            w.eq(Workshop::getId, 0L);
            if (!jobs.isEmpty() && !orders.isEmpty()) w.or(x -> x.in(Workshop::getDispatchId, jobs).in(Workshop::getMpsId, orders));
            if (!lines.isEmpty()) w.or().in(Workshop::getProjectLineId, lines);
        });
    }

    /** 先检查本页字段 -> 来源快照及派生数量还要检查源字段。 */
    private boolean view(String key) {
        if (!fields.canView(RESOURCE, key)) return false;
        // 结果必须同时具备原始件数和不良数授权。
        return switch (key) {
            case "mpsNo", "mpsId" -> mps.authorized("number");
            case "itemCode", "color", "sizeName" -> mps.authorized(key);
            case "dispatchId", "dispatchNo" -> fields.canView("dispatchJob", "number");
            case "processName" -> fields.canView("dispatchJob", "processId") && granted("process:operation:query")
                    && fields.canView("processOperation", "name");
            case "inspectorId" -> granted("system:user:query") && fields.canView("systemUser", "realName");
            case "projectId", "projectNumber" -> canProject() && fields.canView("bidProject", "number");
            case "projectLineId", "materialName" -> canProject();
            case "inspectionQty" -> canDispatch() || canProject();
            case "acceptedQty", "repairedQty" -> view("inspectionQty") && view("badQty");
            default -> true;
        };
    }

    /** 根据录入阶段选择新增或编辑目录 -> 同时要求可见。 */
    private void write(String key, boolean create) {
        // 新增字段不能以普通修改授权替代。
        permit(view(key) && fields.canEdit(create ? RESOURCE + "Create" : RESOURCE, key));
    }

    /** 仅查询本页人员 -> 按用户数据范围与姓名授权返回可显示人员。 */
    private Map<Long,String> inspectors(Collection<Long> ids, boolean active) {
        if (ids.isEmpty() || !view("inspectorId")) return Map.of();
        // 新建及委派拒绝停用人员，历史允许停用回显。
        var query = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .in(UserEntity::getId, ids).eq(UserEntity::getDeleted, 0).eq(active, UserEntity::getDisabledFlag, false);
        // 用户范围的本人含义为账号自身。
        return users.selectList(scopes.query(query, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId))
                .stream().filter(u -> StringUtils.isNotBlank(u.getRealName()))
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getRealName));
    }

    /** 取当前任务 -> 来源复核，写入先锁原派工再读任务最新版本。 */
    private Workshop find(Long id, boolean lock) {
        // 仅可见任务才可反查派工。
        var query = Wrappers.lambdaQuery(Workshop.class).eq(Workshop::getId, id);
        // 仅本人关联查看不适用于动作。
        var doc = dao.selectOne(lock ? scopes.query(query, QUALITY_WORKSHOP, Workshop::getDepartmentId)
                : scopes.read(query, QUALITY_WORKSHOP, Workshop::getDepartmentId));
        check(doc != null, STALE);
        // 派工和制单数据范围重新核实，沿用来源域的锁序。
        if (doc.projectId != null) {
            permit(canProject());
            projects.getObject().inspectionSource(doc.projectId, lock ? -1 : null, doc.projectLineId);
        } else {
            permit(canDispatch());
            RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
            dispatch.trace(doc.dispatchId, lock);
            mps.get(doc.mpsId, false);
        }
        if (!lock) return doc;
        // 先取得派工互斥，再复查任务防止等锁期间来源或版本变化。
        var current = dao.selectOne(scopes.query(Wrappers.lambdaQuery(Workshop.class).eq(Workshop::getId, id)
                .eq(doc.dispatchId != null, Workshop::getDispatchId, doc.dispatchId)
                .eq(doc.projectLineId != null, Workshop::getProjectLineId, doc.projectLineId),
                QUALITY_WORKSHOP, Workshop::getDepartmentId).last("FOR UPDATE"));
        check(current != null, STALE);
        return current;
    }

    /** 授权校验 -> 合并主字段与动态过滤 -> 核实来源范围后分页。 */
    private Page<Workshop> search(WorkshopQueryDTO input, boolean all) {
        // 明细查询、汇总、导出共用同一查询。
        require("query");
        var query = Wrappers.lambdaQuery(Workshop.class);
        // 必须在分页前收敛来源，禁止从总数探测越权任务。
        if (input.getProject() != null) permit(view(input.getProject() ? "projectId" : "dispatchId"));
        restrictSources(query, input.getProject(), !all);
        if (StringUtils.isNotBlank(input.getKeyword())) {
            // 编号过滤需要本单号授权。
            permit(view("number"));
            query.like(Workshop::getNumber, input.getKeyword().strip());
        }
        if (StringUtils.isNotBlank(input.getStatus())) {
            // 未授权的状态不得筛选。
            permit(view("status"));
            query.eq(Workshop::getStatus, input.getStatus());
        }
        if (input.getMpsId() != null) {
            // 制单筛选同时校验源号可见。
            permit(view("mpsId") && view("mpsNo"));
            query.eq(Workshop::getMpsId, input.getMpsId());
        }
        if (input.getItemCode() != null || input.getColor() != null) {
            // 下钻使用完整款色键，空色与空尺码保留原分组。
            permit(view("itemCode") && view("color"));
            check(input.getItemCode() != null && input.getColor() != null && input.getMpsId() != null, "请选择制单及完整款色");
            query.eq(Workshop::getItemCode, input.getItemCode()).eq(Workshop::getColor, input.getColor());
        }
        if (StringUtils.isNotBlank(input.getExtensionFilter())) design.restrict(query, RESOURCE, input.getExtensionFilter());
        // 不允许未授权字段通过排序或筛选反推出值。
        if (input.getHeaderSort() != null) permit(view(input.getHeaderSort().getField()));
        if (input.getHeaderFilters() != null) input.getHeaderFilters().forEach(f -> permit(view(f.getField())));
        PageUtil.applyHeaders(input, query, Map.ofEntries(
                Map.entry("number", Workshop::getNumber),
                Map.entry("status", Workshop::getStatus),
                Map.entry("mpsNo", Workshop::getMpsNo),
                Map.entry("dispatchNo", Workshop::getDispatchNo),
                Map.entry("processName", Workshop::getProcessName),
                Map.entry("itemCode", Workshop::getItemCode),
                Map.entry("color", Workshop::getColor),
                Map.entry("sizeName", Workshop::getSizeName),
                Map.entry("inspectionQty", Workshop::getInspectionQty),
                Map.entry("badQty", Workshop::getBadQty),
                Map.entry("acceptedQty", Workshop::getAcceptedQty),
                Map.entry("createTime", Workshop::getCreateTime),
                Map.entry("updateTime", Workshop::getUpdateTime)));
        // 默认按创建倒序，汇总及导出额外读取上限一行，超限直接拒绝。
        query.orderByDesc(Workshop::getCreateTime, Workshop::getId);
        var page = dao.selectPage(new Page<>(all ? 1 : input.getPageNum(), all ? LIMIT + 1 : input.getPageSize()),
                all ? scopes.query(query, QUALITY_WORKSHOP, Workshop::getDepartmentId)
                        : scopes.read(query, QUALITY_WORKSHOP, Workshop::getDepartmentId));
        check(!all || page.getTotal() <= LIMIT && page.getTotal() == page.getRecords().size(), "读取任务超过单次上限，请缩小范围");
        if (!page.getRecords().isEmpty()) design.fill(RESOURCE, page.getRecords());
        return page;
    }

    /** 汇总及列表共用字段投影 -> 仅在用户姓名可见时输出人员关联。 */
    private WorkshopVO project(Workshop doc, Map<Long,String> names) {
        // 主键仅用于记录定位，版本用于条件更新。
        var data = new LinkedHashMap<String,Object>();
        if (doc.id != null) {
            data.put("id", doc.id.toString());
            data.put("version", doc.version);
            data.put("extensions", doc.extensions);
        }
        // 业务字段依照授权目录投影，关联主键保持十进制字符串。
        if (view("number") && doc.number != null) data.put("number", doc.number);
        if (view("status") && doc.status != null) data.put("status", doc.status);
        if (view("dispatchId") && doc.dispatchId != null) data.put("dispatchId", doc.dispatchId.toString());
        if (doc.projectId != null) {
            if (view("projectId")) data.put("projectId", doc.projectId.toString());
            if (view("projectLineId")) data.put("projectLineId", doc.projectLineId.toString());
            if (view("projectNumber")) data.put("projectNumber", doc.projectNumber);
            if (view("materialName")) data.put("materialName", doc.materialName);
        }
        if (view("dispatchNo") && doc.dispatchNo != null) data.put("dispatchNo", doc.dispatchNo);
        if (view("mpsId") && doc.mpsId != null) data.put("mpsId", doc.mpsId.toString());
        if (view("mpsNo") && doc.mpsNo != null) data.put("mpsNo", doc.mpsNo);
        if (view("itemCode") && doc.itemCode != null) data.put("itemCode", doc.itemCode);
        if (view("color") && doc.color != null) data.put("color", doc.color);
        if (view("sizeName") && doc.sizeName != null) data.put("sizeName", doc.sizeName);
        if (view("processName") && doc.processName != null) data.put("processName", doc.processName);
        if (view("inspectionQty") && doc.inspectionQty != null) data.put("inspectionQty", doc.inspectionQty.toPlainString());
        if (view("badQty") && doc.badQty != null) data.put("badQty", doc.badQty.toPlainString());
        if (view("acceptedQty") && doc.acceptedQty != null) data.put("acceptedQty", doc.acceptedQty.toPlainString());
        if (view("defect") && doc.defect != null) data.put("defect", doc.defect);
        if (view("remark") && doc.remark != null) data.put("remark", doc.remark);
        if (view("createTime") && doc.getCreateTime() != null) data.put("createTime", doc.getCreateTime());
        if (view("updateTime") && doc.getUpdateTime() != null) data.put("updateTime", doc.getUpdateTime());
        if (view("repairedQty") && doc.repairedQty != null) data.put("repairedQty", doc.repairedQty.toPlainString());
        if (doc.inspectorId != null && names.containsKey(doc.inspectorId)) {
            // 关联主键仅用于人员选择器回显。
            data.put("inspectorId", doc.inspectorId.toString());
            data.put("inspectorName", names.get(doc.inspectorId));
        }
        return new WorkshopVO(data);
    }

    /** 批量解析人员 -> 按授权投影每条任务。 */
    private List<WorkshopVO> rows(List<Workshop> docs) {
        // 每一页至多查询一次用户。
        var names = inspectors(docs.stream().map(Workshop::getInspectorId).distinct().toList(), false);
        return docs.stream().map(doc -> project(doc, names)).toList();
    }

    /** 查询分页 -> 裁剪业务字段后保留授权总数。 */
    public PageResult<WorkshopVO> page(WorkshopQueryDTO input) {
        // 只记录页码。
        log.info("车间质检 - 分页查询, page: {}", input.getPageNum());
        var page = search(input, false);
        return PageUtil.convert2PageResult(page, rows(page.getRecords()));
    }

    /** 核实派工及任务 -> 合并动态字段 -> 返回详情。 */
    @Transactional(readOnly = true)
    public WorkshopVO detail(Long id) {
        // 详情同样核实来源。
        require("query");
        var doc = find(id, false);
        design.fill(RESOURCE, List.of(doc));
        // 仅详情补充当前有权阶段的图片预览。
        var result = rows(List.of(doc)).getFirst();
        pictures(result, "task", doc.taskImages);
        pictures(result, "confirm", doc.confirmImages);
        pictures(result, "result", doc.resultImages);
        return result;
    }

    /** 解析单阶段文件键 -> 核对数量、范围和重复。 */
    static List<Long> imageIds(String value) {
        if (StringUtils.isBlank(value)) return List.of();
        // 单个主键仅取正整数，保持主键精度和上传顺序。
        var parts = value.split(",", -1);
        // 一张单最多九张图片，避免一次投递过多预览。
        check(parts.length <= 9, "每个阶段的图片最多九张");
        // 保留原顺序并拒绝重复主键。
        var ids = new ArrayList<Long>();
        for (String part : parts) {
            // 先检查范围以免 Java 长整型溢出被当作系统异常。
            check(part.matches("[1-9][0-9]{0,18}") && (part.length() < 19
                    || part.compareTo(Long.toString(Long.MAX_VALUE)) <= 0), "图片编号无效");
            // 文件编号必须为互异的真实文件管理键。
            var id = Long.valueOf(part);
            check(!ids.contains(id), "图片重复");
            ids.add(id);
        }
        return ids;
    }

    /** 核实公共文件目录 -> 仅允许可安全预览的图片扩展名。 */
    private static boolean imageFile(FileVO file) {
        // 与采购附件图片保持一致。
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp");
    }

    /** 复制文件预览字段 -> 丢弃上传人员、存储路径和文件管理元数据。 */
    private static FileVO preview(FileVO file) {
        // 每个引用单独裁剪，不修改文件管理持有的对象。
        var result = new FileVO();
        // 文件身份、类型、原名和短期地址支撑预览及移除。
        result.setId(file.getId());
        result.setFileName(file.getFileName());
        result.setFileType(file.getFileType());
        result.setFileUrl(file.getFileUrl());
        return result;
    }

    /** 按引用差异筛选本次新增文件 -> 查文件管理 -> 校验真实图片类型和归属。 */
    private void verifyImages(String current, String previous) {
        // 历史文件允许保留和移除，新增文件逐个检查。
        var additions = new ArrayList<>(imageIds(current));
        additions.removeAll(imageIds(previous));
        if (additions.isEmpty()) return;
        // 不可通过直接提交文件主键绕过上传和管理权限。
        permit(granted("support:file:upload"));
        // 对应文件必须存在并属于本人，文件管理员可复用他人文件。
        var found = files.getFileListByIds(additions);
        check(found.size() == additions.size() && found.stream().allMatch(file -> imageFile(file)
                && (granted("support:file:query") || Objects.equals(RequestUtil.getRequestUserId(), file.getCreateBy()))),
                "请选择有权使用的 JPG、PNG 或 WebP 图片");
    }

    /** 按阶段权限裁剪 -> 只返回本单明确关联的预览文件。 */
    private void pictures(WorkshopVO result, String stage, String ids) {
        if (!view(stage + "Images") || StringUtils.isBlank(ids)) return;
        // 原关联键用于编辑保留不可用图片。
        result.fields().put(stage + "Images", ids);
        result.fields().put(stage + "Files", files.getFileListByIds(imageIds(ids)).stream()
                .filter(WorkshopService::imageFile).map(WorkshopService::preview).toList());
    }

    /** 只按已出结果记录汇总 -> 一级制单、二级款色、三级尺码。 */
    public List<WorkshopVO> summary(WorkshopQueryDTO input) {
        // 分组和统计依据均需查看权，禁止通过总数反推隐藏字段。
        require("summary");
        permit(view("status") && view("mpsId") && view("mpsNo") && view("inspectionQty")
                && view("badQty") && view("acceptedQty") && view("repairedQty"));
        if (input.getMpsId() != null) permit(view("itemCode") && view("color"));
        if (input.getItemCode() != null) permit(view("sizeName"));
        // 汇总不以当前页代替完整授权数据。
        check(StringUtils.isBlank(input.getStatus()) || WorkshopStatus.RESULT.name().equals(input.getStatus()), "汇总仅支持已出结果任务");
        input.setStatus(WorkshopStatus.RESULT.name());
        input.setProject(false);
        return group(search(input, true).getRecords(), input).stream().map(doc -> project(doc, Map.of())).toList();
    }

    /** 按下钻层级取稳定业务键 -> 合计工序检验人次对应的件数。 */
    static Collection<Workshop> group(List<Workshop> docs, WorkshopQueryDTO input) {
        // 以多列组合作为分组键，款色可包含任意分隔符。
        var result = new LinkedHashMap<List<?>,Workshop>();
        for (var row : docs) {
            // 第一级仅按制单聚合。
            var key = new ArrayList<Object>();
            key.add(row.mpsId);
            if (input.getMpsId() != null) {
                key.add(row.itemCode);
                key.add(row.color);
            }
            if (input.getItemCode() != null) key.add(row.sizeName);
            // 汇总行不含来源单主键、人员、备注。
            var sum = result.computeIfAbsent(key, ignored -> {
                var total = new Workshop();
                total.mpsId = row.mpsId;
                total.mpsNo = row.mpsNo;
                if (input.getMpsId() != null) {
                    total.itemCode = row.itemCode;
                    total.color = row.color;
                }
                if (input.getItemCode() != null) total.sizeName = row.sizeName;
                total.inspectionQty = total.badQty = total.acceptedQty = total.repairedQty = BigDecimal.ZERO;
                return total;
            });
            // 原始不良不因后续修复而消失。
            sum.inspectionQty = sum.inspectionQty.add(row.inspectionQty);
            sum.badQty = sum.badQty.add(row.badQty);
            sum.acceptedQty = sum.acceptedQty.add(row.acceptedQty);
            sum.repairedQty = sum.repairedQty.add(row.repairedQty);
        }
        return result.values();
    }

    /** 导出时重新验证操作、来源、筛选及动态列 -> 返回只含授权列的文本工作簿。 */
    public WorkshopExcelVO workbook(WorkshopQueryDTO input) {
        // 汇总另行要求汇总操作权。
        require("export");
        boolean grouped = Boolean.TRUE.equals(input.getGrouped());
        var data = grouped ? summary(input) : rows(search(input, true).getRecords());
        check(!data.isEmpty(), "没有可导出的车间质检记录");
        // 标签按稳定的业务顺序排列，不允许导出任何关联主键。
        var labels = new LinkedHashMap<String,String>();
        if (view("number")) labels.put("number", "质检单号");
        if (view("status")) labels.put("status", "状态");
        if (view("dispatchNo")) labels.put("dispatchNo", "派工单号");
        if (view("mpsNo")) labels.put("mpsNo", "制单号");
        if (view("itemCode")) labels.put("itemCode", "款号");
        if (view("color")) labels.put("color", "颜色");
        if (view("sizeName")) labels.put("sizeName", "尺码");
        if (view("processName")) labels.put("processName", "工序");
        if (view("projectNumber")) labels.put("projectNumber", "项目单号");
        if (view("materialName")) labels.put("materialName", "报价用料");
        if (view("inspectionQty")) labels.put("inspectionQty", "实检件数");
        if (view("badQty")) labels.put("badQty", "不良件数");
        if (view("acceptedQty")) labels.put("acceptedQty", "合格计件");
        if (view("defect")) labels.put("defect", "缺陷说明");
        if (view("remark")) labels.put("remark", "任务备注");
        if (view("createTime")) labels.put("createTime", "创建时间");
        if (view("updateTime")) labels.put("updateTime", "修改时间");
        if (view("repairedQty")) labels.put("repairedQty", "返修完成数");
        if (view("inspectorId")) labels.put("inspectorName", "委派人员");
        if (grouped) labels.keySet().removeIf(key -> data.stream().noneMatch(v -> v.fields().containsKey(key)));
        // 分组结果不能关联单头扩展值，逐单导出按授权和公司上表设置选列。
        var dynamic = grouped ? List.<PageDesignService.Visible>of() : PageWorkbook.reportColumns(design.schema(RESOURCE));
        dynamic.forEach(v -> labels.put("dynamic:" + v.field().code(), v.field().name()));
        check(!labels.isEmpty(), "没有可导出的授权列");
        var output = new ArrayList<Map<String,String>>();
        for (var dto : data) {
            // 授权快照直接转为单元格文本，不允许外部提供显示值。
            var row = new LinkedHashMap<String,String>();
            labels.keySet().forEach(key -> row.put(key, Objects.toString(dto.fields().get(key), "")));
            if (dto.fields().get("status") instanceof String status) row.put("status", WorkshopStatus.valueOf(status).label);
            if (dto.fields().get("extensions") instanceof Map<?,?> extra) {
                for (var v : dynamic) {
                    if (extra.get(v.field().code()) instanceof List<?> values) {
                        row.put("dynamic:" + v.field().code(), PageWorkbook.reportText(v, values.stream().map(Object::toString).toList()));
                    }
                }
            }
            output.add(row);
        }
        // 公共工具负责工作簿结构和响应头。
        var columns = new ArrayList<DynamicColumn>();
        labels.forEach((key,title) -> columns.add(new DynamicColumn(title, output.stream().<Object>map(row -> row.get(key)).toList())));
        return new WorkshopExcelVO(output, columns);
    }

    /** 按费用申请取已确认的任务 -> 核对单头范围、状态和件数 -> 仅返回必要字段。 */
    @Transactional(rollbackFor = Exception.class)
    public WorkshopVO expenseSource(Long id, boolean lock) {
        RequestUtil.requireOpenRoute("GET /openapi/quality/workshop/{id}");
        require("query");
        permit(view("number") && view("status") && view("inspectionQty"));
        var row = find(id, lock);
        check(WorkshopStatus.CONFIRMED.name().equals(row.status) || WorkshopStatus.RESULT.name().equals(row.status),
                "仅已确认或已出结果的任务可申请费用");
        return expenseView(row);
    }

    /** 费用列表批量回查 -> 先收敛任务及上游权限 -> 仅投影可见的来源。 */
    public Map<Long,WorkshopVO> expenseSources(Collection<Long> ids) {
        if (ids.isEmpty() || !granted("quality:workshop:query") || !view("number") || !view("status") || !view("inspectionQty")) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/quality/workshop/{id}");
        var query = Wrappers.lambdaQuery(Workshop.class)
                .select(Workshop::getId, Workshop::getVersion, Workshop::getNumber, Workshop::getInspectionQty)
                .in(Workshop::getId, ids).in(Workshop::getStatus, WorkshopStatus.CONFIRMED.name(), WorkshopStatus.RESULT.name());
        restrictSources(query, null, false);
        return dao.selectList(scopes.query(query, QUALITY_WORKSHOP, Workshop::getDepartmentId)).stream()
                .collect(Collectors.toMap(Workshop::getId, WorkshopService::expenseView));
    }

    /** 费用引用只包含任务键、版本、单号与实检件数。 */
    private static WorkshopVO expenseView(Workshop row) {
        return new WorkshopVO(Map.of("id", row.id.toString(), "number", row.number, "version", row.version,
                "inspectionQty", row.inspectionQty.toPlainString()));
    }

    /** 由派工反查全部部门的有效任务 -> 禁止撤回派工或从派工重复计件。 */
    public void requireFree(Long dispatchId) {
        // 调用方须已锁定授权派工。仅检查存在性，不暴露关联单据内容。
        check(!dao.exists(Wrappers.lambdaQuery(Workshop.class).eq(Workshop::getDispatchId, dispatchId)
                .ne(Workshop::getStatus, WorkshopStatus.VOID.name())), "派工已有有效质检任务");
    }

    /** 撤回签收时按已锁派工定位有效质检 -> 跨部门检查质检工资占用，不返回被引用的单据。 */
    public void requirePayFree(Long dispatchId) {
        // 有效派工唯一键保证至多一条。不能按经办人可见范围裁剪占用关系。
        var row = dao.selectOne(Wrappers.lambdaQuery(Workshop.class).select(Workshop::getId)
                .eq(Workshop::getDispatchId, dispatchId).ne(Workshop::getStatus, WorkshopStatus.VOID.name()).last("FOR UPDATE"));
        if (row != null) wages.getObject().requireFree("QUALITY", row.id);
    }

    /** 派工交接前核实结果及返修进度 -> 未结束的任务拦截交接。 */
    public void requireTransferable(Long dispatchId) {
        // 已出结果但存在未修复件时仍禁止交接。
        var row = dao.selectOne(Wrappers.lambdaQuery(Workshop.class).select(Workshop::getStatus, Workshop::getBadQty,
                Workshop::getRepairedQty).eq(Workshop::getDispatchId, dispatchId)
                .ne(Workshop::getStatus, WorkshopStatus.VOID.name()));
        check(row == null || ready(row), "质检或返修尚未完成");
    }

    /** 检查出结果状态 -> 确认不良已全部完成返修。 */
    static boolean ready(Workshop row) {
        return WorkshopStatus.RESULT.name().equals(row.status) && row.badQty.compareTo(row.repairedQty) == 0;
    }

    /** 计件复核。执行流程：核实质检单号、状态及数量 -> 核实工序、制单及派工员工。 */
    private boolean pieceFields() {
        // 采用与单笔工资完全一致的数量及来源权限。
        return view("number") && view("status") && view("acceptedQty") && view("repairedQty")
                && view("processName") && view("mpsId") && fields.canView("dispatchJob", "employeeId");
    }

    /**
     * 直接派工计件。执行流程：核实派工权限与签收状态 -> 检查所有部门的有效质检占用 ->
     * 无占用时返回计件来源，其他记录不返回。
     * @param ids 管理端工票工资中直接派工的主键
     * @return 已签收、授权且不存在有效质检的计件来源
     */
    public Map<Long, Piece> directPayPieces(Collection<Long> ids) {
        // 先由派工域核实来源，未获得派工授权时不查占用。
        if (ids.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null)
            return Map.of();
        // 只有当前用户可核实的已签收派工才继续查占用。
        var jobs = dispatch.paySources(ids);
        if (jobs.isEmpty()) return Map.of();
        // 与 requireFree 一致，跨部门检查占用，不向调用方暴露质检单据。
        var occupied = dao.selectList(Wrappers.lambdaQuery(Workshop.class).select(Workshop::getDispatchId)
                .in(Workshop::getDispatchId, jobs.keySet()).ne(Workshop::getStatus, WorkshopStatus.VOID.name()))
                .stream().map(Workshop::getDispatchId).collect(Collectors.toSet());
        // 只对有效可计件派工回传，不返回占用方。
        var result = new HashMap<Long, Piece>();
        jobs.forEach((id, job) -> {
            // 员工按生产人员归属，不能以接收人替代。
            if (!occupied.contains(id)) result.put(id, new Piece(job.getEmployeeId(), job.getProcessName(),
                    job.getNumber(), job.getQuantity(), job.getMpsId()));
        });
        return result;
    }

    /**
     * 核对成本引用的质检结果。执行流程：限制普通质检范围 -> 排除项目验收、未完成返修 ->
     * 复核已签收派工的制单归属 -> 计算可计件件数。
     * @param ids 工资中的质检记录键
     * @return 对应有效计件记录，未完成返修、来源越界或制单不一致时省略
     */
    public Map<Long, Piece> qualityPayPieces(Collection<Long> ids) {
        // 项目验收不能生成派工工资。
        if (ids.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !granted("quality:workshop:query") || !canDispatch() || !pieceFields()) return Map.of();
        // 当前必须仍有明确的派工和制单，不能用工序或质检编号推断。
        var query = Wrappers.lambdaQuery(Workshop.class)
                .select(Workshop::getId, Workshop::getNumber, Workshop::getDispatchId, Workshop::getMpsId,
                        Workshop::getStatus, Workshop::getBadQty, Workshop::getRepairedQty, Workshop::getAcceptedQty)
                .in(Workshop::getId, ids).isNull(Workshop::getProjectId)
                .isNotNull(Workshop::getDispatchId).isNotNull(Workshop::getMpsId);
        // 跨模块引用采用正式范围，不能借用仅关联本人查看权。
        var rows = dao.selectList(scopes.query(query, QUALITY_WORKSHOP, Workshop::getDepartmentId)).stream()
                .filter(row -> row.badQty != null && row.repairedQty != null && row.acceptedQty != null && ready(row)).toList();
        if (rows.isEmpty()) return Map.of();
        // paySources 复核有效工票及其制单普通范围，质检必须指向同一张授权制单。
        var jobs = dispatch.paySources(rows.stream().map(Workshop::getDispatchId).distinct().toList());
        if (jobs.isEmpty()) return Map.of();
        // 允许的制单已经在 payTickets 经 historyLines 按配码及普通范围复核，不用附加查看范围再次放宽。
        var result = new HashMap<Long, Piece>();
        for (var row : rows) {
            // 一个质检任务只能引用自身派工的同一张制单。
            var job = jobs.get(row.dispatchId);
            if (job == null || row.mpsId == null || !row.mpsId.equals(job.getMpsId())) continue;
            // 使用合格量加已修复量，原件数和工价不随结果返回。
            result.put(row.id, new Piece(job.getEmployeeId(), job.getProcessName(), row.number,
                    row.acceptedQty.add(row.repairedQty), row.mpsId));
        }
        return result;
    }

    /** 从已完成质检取工资来源 -> 复核员工派工及已修复量，禁止未返修就发薪。 */
    public Piece piece(Long id, boolean lock) {
        // 工资及质检均须基于同一来源员工，避免将检验员误作生产人员。
        require("query");
        // 数量及派工员工授权与批量复核保持一致。
        permit(pieceFields());
        var row = find(id, lock);
        check(row.dispatchId != null && ready(row), "请选已生成结果并完成返工的派工任务");
        // 仅签收后的派工由工资单引用，不能用普通追溯入口跳过签收。
        var source = dispatch.paySource(row.dispatchId, lock);
        check(source.getEmployeeId() != null && source.getProcessName() != null, "请核对派工人员及工序授权");
        return new Piece(source.getEmployeeId(), source.getProcessName(), row.number, row.acceptedQty.add(row.repairedQty), row.mpsId);
    }

    /** 由派工修复事务回调 -> 复核记录归属和上次进度 -> 同步本轮累计修复件数。 */
    @Transactional(rollbackFor = Exception.class)
    public void repaired(Long dispatchId, Long qualityId, BigDecimal expectedBad, BigDecimal previous, BigDecimal repaired) {
        // 派工完成返修操作权和质检本单权限同时生效。
        RequestUtil.requireOpenRoute("GET /openapi/quality/workshop/{id}");
        require("query");
        permit(granted("dispatch:job:repair") && view("badQty") && view("status") && view("repairedQty"));
        // 锁定原任务并复核当前用户的记录范围。
        var row = find(qualityId, true);
        // 使用锁定任务和原派工进度验证本批，拒绝超量与重复写回。
        applyRepair(row, dispatchId, expectedBad, previous, repaired);
        // 与派工共用事务，版本不符时不能只更新其中一张。
        persist(row, row.status, Action.repair);
    }

    /** 比对来源和前次累计 -> 限定修复上限 -> 仅改变累计修复数。 */
    static void applyRepair(Workshop row, Long dispatchId, BigDecimal expectedBad, BigDecimal previous, BigDecimal repaired) {
        // 派工首次返工未设置已修复件数，质检任务初始进度为零。
        BigDecimal prior = previous == null ? BigDecimal.ZERO : previous;
        // 两端累计量或返工基数不一致时整笔拒绝，不能用本次进度覆盖旧差异。
        check(row.dispatchId != null && row.dispatchId.equals(dispatchId) && WorkshopStatus.RESULT.name().equals(row.status)
                && row.badQty.compareTo(expectedBad) == 0 && row.repairedQty.compareTo(prior) == 0
                && repaired.compareTo(prior) > 0 && repaired.compareTo(row.badQty) <= 0, "请核对质检任务及待返修件数");
        // 修复只补记已修复量，不覆盖首次检验。
        row.repairedQty = repaired;
    }

    /** 构建任务 -> 锁定派工 -> 按制单配码固定来源快照。 */
    private Workshop create(WorkshopDTO input) {
        // 缺少范围或授权时不创建任何占用。
        var dispatchId = input.dispatchId();
        check(dispatchId == null
                ? input.projectId() != null && input.projectLineId() != null && input.projectVersion() != null
                : input.projectId() == null && input.projectLineId() == null && input.projectVersion() == null, "请仅选择派工或中标项目用料");
        var doc = new Workshop();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null, "请先设置建档部门");
        var scope = resolver.resolve(QUALITY_WORKSHOP);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || scope.departmentId().equals(doc.departmentId);
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.repairedQty = BigDecimal.ZERO;
        doc.version = 0;
        doc.deleted = false;
        doc.status = WorkshopStatus.DRAFT.name();
        if (dispatchId == null) {
            // 已归档中标项目按单行验收，不进入工序计件。
            write("projectId", true);
            write("projectLineId", true);
            var line = projects.getObject().inspectionSource(input.projectId(), input.projectVersion(), input.projectLineId());
            check(!dao.exists(Wrappers.lambdaQuery(Workshop.class).eq(Workshop::getProjectLineId, line.id)
                    .ne(Workshop::getStatus, WorkshopStatus.VOID.name())), "项目用料已有有效检验任务");
            doc.projectId = line.documentId;
            doc.projectLineId = line.id;
            doc.projectNumber = line.projectNumber;
            doc.materialName = line.materialName;
            doc.inspectionQty = BigDecimal.valueOf(line.quantity);
            return doc;
        }
        // 同一派工只能占用一次，禁止两个来源重复结薪。
        write("dispatchId", true);
        permit(canDispatch());
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        var source = dispatch.qualitySource(dispatchId, true);
        requireFree(dispatchId);
        wages.getObject().requireFree("DISPATCH", dispatchId);
        // 以派工主键关联已审制单，前端不能自行提供数量、款色、工序。
        var order = mps.get(source.getMpsId(), false);
        var line = mps.execution(order.id, order.productionId, false).stream()
                .filter(v -> v.id.equals(source.getMpsLineId())).findFirst().orElse(null);
        check(line != null && source.getQuantity() != null && source.getQuantity().signum() > 0
                && source.getQuantity().stripTrailingZeros().scale() <= 0 && source.getQuantity().compareTo(line.quantity) <= 0,
                "请核对下线件数与制单配码");
        permit(source.getProcessName() != null && source.getNumber() != null);
        doc.dispatchId = dispatchId;
        doc.dispatchNo = source.getNumber();
        doc.mpsId = order.id;
        doc.mpsNo = order.number;
        doc.itemCode = StringUtils.defaultString(line.itemCode);
        doc.color = StringUtils.defaultString(line.color);
        doc.sizeName = StringUtils.defaultString(line.sizeName);
        doc.processName = source.getProcessName();
        doc.inspectionQty = source.getQuantity();
        return doc;
    }

    /** 提交前复核身份 -> 条件更新状态及版本 -> 事务提交后才记审计。 */
    private void persist(Workshop doc, String previous, Action action) {
        // 版本由乐观锁插件检查和递增。
        RequestUtil.verifyCurrentSession();
        if (previous == null) {
            // 只在首次建档占号。
            doc.number = numbers.generateOrderNo(BizOrderTypeEnum.QUALITY_WORKSHOP);
            check(dao.insert(doc) == 1, STALE);
        } else {
            // 重新填充审计字段，版本或授权变化时拒绝关联副作用。
            doc.setUpdateBy(null);
            doc.setUpdateTime(null);
            var query = Wrappers.lambdaUpdate(Workshop.class).eq(Workshop::getId, doc.id).eq(Workshop::getStatus, previous);
            check(dao.update(doc, scopes.update(query, QUALITY_WORKSHOP, Workshop::getDepartmentId)) == 1, STALE);
        }
        // 系统审计仅记录状态和版本。
        record(doc, action, previous);
        log.info("车间质检 - " + action.title + ", id: {}", doc.id);
    }

    /** 建立或读取草稿 -> 合并本次有权字段 -> 同事务保存任务、动态值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(WorkshopDTO input, boolean add) {
        // 按固定控制器入口选择新增或修改。
        require(add ? "add" : "update");
        check(add ? input.id() == null && input.version() == null : input.id() != null && input.dispatchId() == null
                && input.projectId() == null && input.projectLineId() == null && input.projectVersion() == null, STALE);
        var doc = add ? create(input) : find(input.id(), true);
        check(WorkshopStatus.DRAFT.name().equals(doc.status) && (add || doc.version.equals(input.version())), STALE);
        // 保留未提交字段，只有明确提供空字符串才清除备注。
        var before = new Workshop();
        BeanUtils.copyProperties(doc, before);
        if (add || input.inspectorId() != null) {
            write("inspectorId", add);
            check(input.inspectorId() != null && inspectors(Set.of(input.inspectorId()), true).containsKey(input.inspectorId()), "请选择可用的检验人员");
            doc.inspectorId = input.inspectorId();
        }
        if (input.remark() != null) {
            write("remark", add);
            doc.remark = StringUtils.trimToNull(input.remark());
        }
        if (input.taskImages() != null) {
            // 任务图片与确认、结果独立授权。
            write("taskImages", add);
            verifyImages(input.taskImages(), doc.taskImages);
            doc.taskImages = StringUtils.trimToNull(input.taskImages());
        }
        // 新建先落单取得主键，动态值失败整单回滚。
        design.validateRequired(RESOURCE, doc, add ? null : before);
        if (add) persist(doc, null, Action.add);
        boolean dynamic = design.save(RESOURCE, doc.id, input.extensions(), add);
        if (!add && (dynamic || !Objects.equals(before.inspectorId, doc.inspectorId) || !Objects.equals(before.remark, doc.remark)
                || !Objects.equals(before.taskImages, doc.taskImages))) {
            persist(doc, before.status, Action.update);
        }
        return doc.id.toString();
    }

    /** 校验当前阶段 -> 推导唯一目标阶段，禁止越级或撤销已返修结果。 */
    static WorkshopStatus next(Workshop doc, Action action) {
        // 仅允许当前状态匹配的流转。
        var status = WorkshopStatus.valueOf(doc.status);
        var target = switch (action) {
            case assign -> status == WorkshopStatus.DRAFT ? WorkshopStatus.ASSIGNED : null;
            case confirm -> status == WorkshopStatus.ASSIGNED ? WorkshopStatus.CONFIRMED : null;
            case result -> status == WorkshopStatus.CONFIRMED ? WorkshopStatus.RESULT : null;
            case cancel -> status == WorkshopStatus.DRAFT ? WorkshopStatus.VOID : null;
            case reverse -> switch (status) {
                case RESULT -> doc.repairedQty.signum() == 0 ? WorkshopStatus.CONFIRMED : null;
                case CONFIRMED -> WorkshopStatus.ASSIGNED;
                case ASSIGNED -> WorkshopStatus.DRAFT;
                default -> null;
            };
            default -> null;
        };
        check(target != null, "此阶段不支持该操作，已修复结果不能撤销");
        return target;
    }

    /** 复核件数及不良说明 -> 从来源件数扣减得到合格数。 */
    static void confirm(Workshop doc, WorkshopDTO.Transition input) {
        // 不接受超量或负数，所有数量均为整件。
        check(input.badQty() != null && input.badQty().signum() >= 0 && input.badQty().compareTo(doc.inspectionQty) <= 0,
                "不良件数须在零和实检件数之间");
        doc.badQty = input.badQty();
        doc.acceptedQty = doc.inspectionQty.subtract(doc.badQty);
        doc.defect = StringUtils.trimToNull(input.defect());
        check(doc.badQty.signum() == 0 || doc.defect != null, "发现不良时请填写缺陷说明");
    }

    /** 复核派工、状态及权限 -> 确认或撤回数据 -> 联动返工 -> 条件更新，任一失败全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(WorkshopDTO.Transition input, Action action) {
        // 每个动作单独授权。
        require(action == Action.cancel ? "void" : action.name());
        permit(view("status"));
        var doc = find(input.id(), true);
        check(doc.version.equals(input.version()), STALE);
        var target = next(doc, action);
        var previous = doc.status;
        if (action != Action.confirm) check(input.badQty() == null && input.defect() == null, "仅确认可以填写不良");
        // 图片不跨阶段继承，撤回只清空对应阶段。
        if (input.confirmImages() != null) {
            check(action == Action.confirm, "确认图片仅在确认时填写");
            write("confirmImages", false);
            verifyImages(input.confirmImages(), null);
            doc.confirmImages = StringUtils.trimToNull(input.confirmImages());
        }
        if (input.resultImages() != null) {
            check(action == Action.result, "结果图片仅在生成结果时填写");
            write("resultImages", false);
            verifyImages(input.resultImages(), null);
            doc.resultImages = StringUtils.trimToNull(input.resultImages());
        }
        if (action == Action.assign) {
            // 委派之前再次核实账号仍然有效。
            check(inspectors(Set.of(doc.inspectorId), true).containsKey(doc.inspectorId), "请核对委派人员");
        }
        if (action == Action.confirm) {
            // 只有指定人员可以确认，不接受前端伪造的确认人。
            permit(doc.inspectorId.equals(RequestUtil.getRequestUser().getUserId()) && view("inspectionQty") && view("inspectorId"));
            write("badQty", false);
            if (input.defect() != null) write("defect", false);
            confirm(doc, input);
        } else if (target == WorkshopStatus.ASSIGNED && action == Action.reverse) {
            // 反确认清除本次确认数据，避免后续委派误带入。
            check(!fees.occupied("费用申请", doc.id), "请先处理已关联的费用申请");
            write("badQty", false);
            if (doc.defect != null) write("defect", false);
            if (doc.confirmImages != null) write("confirmImages", false);
            doc.confirmImages = null;
            doc.badQty = doc.acceptedQty = null;
            doc.defect = null;
        } else if (action == Action.result || target == WorkshopStatus.CONFIRMED && action == Action.reverse) {
            // 生成和撤销与派工返工同一事务。已交接、已计薪、已返修都不得回退。
            permit(view("badQty") && view("acceptedQty"));
            boolean reverse = action == Action.reverse;
            if (reverse && doc.resultImages != null) {
                write("resultImages", false);
                doc.resultImages = null;
            }
            if (reverse && doc.dispatchId != null) wages.getObject().requireFree("QUALITY", doc.id);
            if (doc.dispatchId != null && (!reverse || doc.badQty.signum() == 0)) {
                // 复核派工已下线且数量未被调整。
                var source = dispatch.qualitySource(doc.dispatchId, true);
                check(doc.inspectionQty.compareTo(source.getQuantity()) == 0, "派工数量有变，请核对来源");
            }
            if (doc.dispatchId != null && doc.badQty.signum() > 0) {
                // 允许办理人员明确核对本次联动的派工及返工件数。
                permit(view("dispatchId"));
                dispatch.qualityRework(doc.dispatchId, doc.id, doc.badQty, reverse);
            }
        }
        // 乐观锁冲突同样回滚上面的返工操作。
        doc.status = target.name();
        persist(doc, previous, action);
        return doc.id.toString();
    }

    /** 与采购单、生产订单的近期变更窗口一致。 */
    private static final int HISTORY_LIMIT = 100;

    /** 将已校验的业务动作转换为统一日志动作，避免把用户输入当成摘要。 */
    @RequiredArgsConstructor
    public enum Action {
        add("新建", DataChangeLogActionEnum.INSERT),
        update("修改", DataChangeLogActionEnum.UPDATE),
        assign("委派", DataChangeLogActionEnum.UPDATE),
        confirm("确认", DataChangeLogActionEnum.UPDATE),
        result("生成结果", DataChangeLogActionEnum.UPDATE),
        reverse("撤回上一步", DataChangeLogActionEnum.UPDATE),
        repair("登记返修进度", DataChangeLogActionEnum.UPDATE),
        cancel("作废", DataChangeLogActionEnum.UPDATE);

        /** 中文操作标题。 */
        private final String title;
        /** 审计动作类别。 */
        private final DataChangeLogActionEnum action;
    }

    /**
     * 仅在业务层核验查询权、单头范围及状态查看权后使用。
     * 按核验后的单头定位审计记录 -> 取最近摘要 -> 仅投影时间和动作。
     *
     * @param id 已授权的单头主键
     * @return 最近的单据操作，查询失败交由统一异常链处理
     */
    @Transactional(readOnly = true)
    public List<WorkshopVO.History> history(Long id) {
        // 变更记录也需复核当前单头、来源和状态。
        require("history");
        permit(view("status"));
        find(id, false);
        // 固定日志类型与目标，不允许调用方附带其他日志条件。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.QUALITY_WORKSHOP_VALUE);
        query.setTargetDataId(id);
        // 不透传系统审计实体中的操作者身份或请求上下文。
        return logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                .map(row -> new WorkshopVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /**
     * 交易成功后登记日志。解析动作 -> 提取版本及状态 -> 冻结身份 -> 仅在整笔交易提交后入队。
     *
     * @param doc 保存或流转后的单头，主键由服务端生成
     * @param op 已通过业务白名单检查的动作
     * @param previous 锁定时的状态，仅新建时为空
     * @throws IllegalStateException 未启用事务同步时拒绝登记
     */
    private void record(Workshop doc, Action op, String previous) {
        // 单据名称固定取自系统目录，单号、人员、业务内容及扩展字段均不进入事件。
        String operation = op.title + "车间质检任务";
        // 每次流转保留成功落库的状态。
        String after = doc.status;
        // 仅记录两个系统字段，不构造完整单据快照。
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous, after)) {
            // 相同状态的草稿编辑只体现版本变化。
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(previous).after(after).build());
        }
        // 乐观锁成功更新后版本已由 MyBatis-Plus 自增。
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(switch (op.action) {
                    case INSERT -> null;
                    case DELETE -> doc.version.toString();
                    case UPDATE -> Integer.toString(doc.version - 1);
                })
                .after(doc.version.toString()).build());
        // 保留开放平台原始来源，不把应用经办误报为人工操作。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        // 业务事务内冻结上下文和字段，避免回调时读到下一行的可变数据。
        var event = new DataChangeAuditEventCommand(context(), doc.id, DataChangeLogBusinessTypeEnum.QUALITY_WORKSHOP_VALUE,
                op.action.getValue(), source.getValue(), null, operation, null, null, null, null, operation, changes);
        // 共用导入的外层事务，任意单据失败均不会留下成功事件。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 成功提交 -> 向系统异步审计队列投递一次。 */
            @Override
            public void afterCommit() {
                // 由统一发布器处理队列容量、重试和持久化。
                publisher.publish(event);
            }
        });
    }

    /**
     * 优先读取请求链的不可变快照 -> 若调用不经过 HTTP，按当前身份补齐日志归属。
     *
     * @return 事件使用的审计上下文
     */
    private AuditContext context() {
        // 网页与开放平台均由各自认证链绑定快照。
        var context = AuditContextHolder.get();
        if (context != null) return context;
        // 非 HTTP 的业务调用仍使用经过认证的当前用户。
        var user = RequestUtil.getRequestUser();
        // 新建事件关联标识，不保存登录凭据。
        return AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                .userId(user == null ? null : user.getUserId()).userName(user == null ? null : user.getUserName())
                .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue()).build();
    }


    /**
     * 登记车间质检任务的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.qualityWorkshop);
    }

    /**
     * 验证车间质检任务主键所属的可见记录。
     * 执行流程：检查任务及其派工或招投标来源 -> 空请求只校验授权 -> 有键时批查任务与实际来源的可见交集。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 任务既可引用派工，也可引用中标物料，不能以其中一种操作权代替另一种。
        permit(module == PageModule.qualityWorkshop);
        // 与原任务列表相同，查询权独立于确认、报检和处置权。
        require("query");
        if (ids.isEmpty()) return List.of();
        // 仅枚举本批任务，未经授权的来源由原列表规则分别排除。
        var query = Wrappers.lambdaQuery(Workshop.class).select(Workshop::getId).in(Workshop::getId, ids);
        // 复核派工和制单范围，或有效中标项目及其材料范围。
        restrictSources(query, null, true);
        // 与任务详情一致，保留明确授予的本人关联查看，只投影任务主键。
        return dao.selectList(scopes.read(query, QUALITY_WORKSHOP, Workshop::getDepartmentId))
                .stream().map(Workshop::getId).toList();
    }
}
