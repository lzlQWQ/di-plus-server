package com.diluxue.diplus.boot.module.business.finished.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.finished.dao.FinishedInspectionDao;
import com.diluxue.diplus.boot.module.business.finished.dao.FinishedInspectionLineDao;
import com.diluxue.diplus.boot.module.business.finished.domain.dto.FinishedInspectionDTO;
import com.diluxue.diplus.boot.module.business.finished.domain.dto.FinishedInspectionQueryDTO;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspectionLine;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionExcelVO;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.FINISHED_INSPECTION;

/**
 * 成品初检和复检。按生产订单、制单、检验单的顺序锁定，独立保留每一轮实测值。
 * 检验结论仅用于跟踪质量，不写入收货及库存额度。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinishedInspectionService {
    /** 受控的项目类别。 */
    enum Kind { SIZE, MATERIAL, CRAFT }

    /** 检验流程独立于仓储状态。 */
    enum Status { DRAFT, APPROVED, VOID }

    private static final String RESOURCE = "finishedInspection";
    private static final String PREFIX = "quality:finished:";
    private static final String STALE = "检验单已变化，请刷新重试";
    private static final String SOURCE = "请选择已审核的制单及其配码";
    private final FinishedInspectionDao inspections;
    private final FinishedInspectionLineDao lines;
    private final FinishedInspectionAudit audit;
    private final MpsService mps;
    private final MpsLineDao mpsLines;
    private final TradeOrderDao production;
    private final MaterialItemDao materials;
    private final ProductItemSizeDao sizes;
    private final QualityPlanService plans;
    private final PageDesignService design;
    private final FileService files;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;

    /** 只打印预先定义的提示，不记录附件、检验结果或筛选值。 */
    static void check(boolean valid, String message) {
        if (valid) return;
        log.error("成品检验 - 校验失败, reason: {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 所有拒绝授权的路径使用相同提示。 */
    private static void permit(boolean valid) {
        if (valid) return;
        log.error("成品检验 - 授权校验失败, resource: {}", RESOURCE);
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查检验单、制单来源及字段授权");
    }

    /** 复用后台与开放应用当前已解析的权限。 */
    private boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    /** 查询、导出和变更共用同一制单引用门槛。 */
    private void require(String action) {
        permit(granted(PREFIX + "query") && granted(PREFIX + action) && granted("mps:order:query")
                && authorized("mpsId") && authorized("mpsLineId"));
    }

    /** 业务字段、上游字段和派生值同时授权，供导出和通知复用。 */
    public boolean authorized(String key) {
        if (!fields.canView(RESOURCE, key)) return false;
        return switch (key) {
            case "mpsId", "mpsNo" -> mps.authorized("number");
            case "mpsLineId" -> mps.authorized("productionLineId");
            case "productionNo", "itemCode", "itemName", "po", "color", "sizeName" -> mps.authorized(key);
            case "lineQuantity" -> mps.authorized("quantity");
            case "availableQty" -> authorized("lineQuantity") && authorized("batchQty");
            case "goodQty" -> authorized("inspectionQty") && authorized("badQty");
            case "passed" -> authorized("badQty") && authorized("qualified");
            case "parentNo" -> authorized("parentId") && authorized("number");
            case "planId" -> granted("quality:plan:query") && fields.canView("qualityPlan", "kind");
            case "planName" -> authorized("planId") && fields.canView("qualityPlan", "name");
            case "requirement" -> authorized("planId") && fields.canView("qualityPlan", "requirement");
            case "kind", "label", "standard", "tolerance", "actual", "qualified", "note" -> authorized("lines");
            default -> true;
        };
    }

    /** 新增、复检共用新增表单，更新只接受修改权范围内的字段。 */
    private void writable(String key, boolean create) {
        permit(authorized(key) && fields.canEdit(create ? RESOURCE + "Create" : RESOURCE, key));
    }

    /** 普通查看允许关联范围，写入和工作簿使用原始范围。 */
    private LambdaQueryWrapper<FinishedInspection> scope(boolean read) {
        var query = Wrappers.lambdaQuery(FinishedInspection.class);
        return read ? scopes.read(query, FINISHED_INSPECTION, FinishedInspection::getDepartmentId, FinishedInspection::getCreateBy)
                : scopes.query(query, FINISHED_INSPECTION, FinishedInspection::getDepartmentId, FinishedInspection::getCreateBy);
    }

    /** 制单、生产订单和款号范围在计数、分页、导出之前收敛。 */
    private LambdaQueryWrapper<FinishedInspection> visible(boolean read) {
        var keys = mps.visibleOrderIds(read);
        var query = scope(read);
        return keys.isEmpty() ? query.eq(FinishedInspection::getId, 0L) : query.in(FinishedInspection::getMpsId, keys);
    }

    /** 仅取已授予检验单范围的记录。调用方须复核所关联的制单。 */
    private FinishedInspection find(Long id, boolean read, boolean lock) {
        check(id != null, "请选择检验单");
        var query = scope(read).eq(FinishedInspection::getId, id);
        if (lock) query.last("FOR UPDATE");
        var doc = inspections.selectOne(query);
        check(doc != null, "检验单不存在或不可见");
        return doc;
    }

    /** 锁定上游后按原始范围重读单据，不能用关联查看权修改记录。 */
    private FinishedInspection locked(Long id, boolean active) {
        var initial = find(id, false, false);
        var source = mps.get(initial.mpsId, true);
        if (active) {
            // 生产订单待调整时不能新增、审核或修改检验，允许撤回。
            var rows = mps.execution(source.id, source.productionId, true);
            check(rows.stream().anyMatch(row -> row.id.equals(initial.mpsLineId)
                    && row.quantity.compareTo(initial.lineQuantity) == 0), SOURCE);
        }
        var doc = find(id, false, true);
        check(doc.mpsId.equals(initial.mpsId) && doc.mpsLineId.equals(initial.mpsLineId), STALE);
        return doc;
    }

    /** 明细组只从已授权的单据进入。 */
    private List<FinishedInspectionLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(FinishedInspectionLine.class)
                .eq(FinishedInspectionLine::getInspectionId, id).orderByAsc(FinishedInspectionLine::getSeq));
    }

    /** 按档案类型分别复核面料、辅料数据范围，禁止经技术快照读取受限物料。 */
    private Set<Long> visibleMaterials(List<FinishedInspectionLine> rows) {
        var visible = new HashSet<Long>();
        for (var type : MaterialArchive.values()) {
            // 名称和编码合并在同一个检验项目中，必须同时可见。
            if (!granted(type.permission + "query") || !fields.canView(type.resource, "name")
                    || !fields.canView(type.resource, "code")) continue;
            var keys = rows.stream().filter(row -> row.materialId != null && Objects.equals(row.accessoryFlag, type.accessory()))
                    .map(row -> row.materialId).distinct().toList();
            if (keys.isEmpty()) continue;
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                    .in(MaterialItemEntity::getId, keys).eq(MaterialItemEntity::getAccessoryFlag, type.accessory());
            materials.selectList(scopes.query(query, type.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(row -> visible.add(row.getId()));
        }
        return visible;
    }

    /** 标准和标签由多个上游字段组合，校验全部依赖后才回显项目。 */
    private boolean technical(FinishedInspectionLine line, Set<Long> allowed) {
        return switch (Kind.valueOf(line.kind)) {
            case SIZE -> mps.authorized("measurements") && mps.authorized("method") && mps.authorized("sizeCode")
                    && mps.authorized("value") && mps.authorized("tolerance") && mps.authorized("position")
                    && fields.canView("productionOrderMeasurement", "position");
            case CRAFT -> mps.authorized("crafts") && mps.authorized("instruction") && mps.authorized("position");
            case MATERIAL -> allowed.contains(line.materialId) && mps.authorized("materialCode")
                    && mps.authorized("materialName") && mps.authorized("usageName") && mps.authorized("singleQty");
        };
    }

    /** 核验所有项目，避免从不完整的技术资料得出整单合格。 */
    private void requireAll(List<FinishedInspectionLine> rows) {
        if (rows.isEmpty()) return;
        var allowed = visibleMaterials(rows);
        permit(authorized("kind") && authorized("label") && authorized("standard") && authorized("qualified")
                && rows.stream().allMatch(row -> technical(row, allowed) && (!Kind.SIZE.name().equals(row.kind)
                || authorized("actual") && authorized("tolerance"))));
    }

    /** 统一精度，时间使用业务界面格式。 */
    private void show(Map<String, Object> target, String key, Object value) {
        if (value == null || !authorized(key)) return;
        target.put(key, value instanceof BigDecimal decimal ? decimal.stripTrailingZeros().toPlainString()
                : value instanceof Long ? value.toString()
                : value instanceof java.time.LocalDateTime time ? time.toString().replace('T', ' ') : value);
    }

    /** 仅投影已授权技术项目，不把物料主键传给前端。 */
    private List<Map<String, Object>> projectLines(List<FinishedInspectionLine> rows) {
        var allowed = visibleMaterials(rows);
        // 仅完整可见时提供可编辑的来源键，避免序号或类别暴露不可见项目。
        boolean complete = authorized("kind") && rows.stream().allMatch(row -> technical(row, allowed));
        return rows.stream().filter(line -> technical(line, allowed)).map(line -> {
            Map<String, Object> data = new LinkedHashMap<>();
            if (line.id != null) data.put("id", line.id.toString());
            if (complete) data.put("sourceKey", line.sourceKey);
            show(data, "kind", line.kind);
            show(data, "label", line.label);
            show(data, "standard", line.standard);
            show(data, "tolerance", line.tolerance);
            show(data, "actual", line.actual);
            show(data, "qualified", line.qualified);
            show(data, "note", line.note);
            if (line.rowExtensions != null) data.put("rowExtensions", line.rowExtensions);
            return data;
        }).toList();
    }

    /** 将有序文件主键解析为数值 -> 拒绝空片段、超长、重复及非法主键。 */
    static List<Long> imageIds(String value) {
        if (StringUtils.isBlank(value)) return List.of();
        // 单个主键仅取正整数，保持主键精度和上传顺序。
        var parts = value.split(",", -1);
        // 一张单最多九张图片，避免一次投递过多预览。
        check(parts.length <= 9, "缺陷图片最多九张");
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

    /** 关联记录必须在同一来源配码且本身可见，单据投影中不包含无权引用。 */
    private Map<String, Object> project(FinishedInspection doc, boolean details, boolean reading, boolean images) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (doc.id != null) data.put("id", doc.id.toString());
        if (doc.version != null) data.put("version", doc.version);
        if (doc.id == null && doc.mpsVersion != null) data.put("mpsVersion", doc.mpsVersion);
        show(data, "number", doc.number);
        show(data, "status", doc.status);
        show(data, "date", doc.date);
        show(data, "mpsId", doc.mpsId);
        show(data, "mpsLineId", doc.mpsLineId);
        show(data, "mpsNo", doc.mpsNo);
        show(data, "productionNo", doc.productionNo);
        show(data, "itemCode", doc.itemCode);
        show(data, "itemName", doc.itemName);
        show(data, "po", doc.po);
        show(data, "color", doc.color);
        show(data, "sizeName", doc.sizeName);
        show(data, "lineQuantity", doc.lineQuantity);
        show(data, "batchQty", doc.batchQty);
        show(data, "inspectionQty", doc.inspectionQty);
        boolean available = details && authorized("availableQty") && authorized("status")
                && (doc.id == null || Status.DRAFT.name().equals(doc.status));
        if (available && doc.parentId == null) {
            // 制单容量可能超过检验单的九位上限，预填本次可登记的最大整件数。
            int balance = remaining(doc).min(BigDecimal.valueOf(999_999_999L)).intValue();
            show(data, "availableQty", balance);
            if (doc.id == null) show(data, "batchQty", balance);
        }
        show(data, "badQty", doc.badQty);
        show(data, "goodQty", doc.goodQty);
        show(data, "passed", doc.passed);
        show(data, "defect", doc.defect);
        show(data, "remark", doc.remark);
        show(data, "createTime", doc.getCreateTime());
        show(data, "updateTime", doc.getUpdateTime());
        if (doc.extensions != null) data.put("extensions", doc.extensions);
        if (doc.parentId != null && authorized("parentId")) {
            var parent = inspections.selectOne(scope(reading).eq(FinishedInspection::getId, doc.parentId)
                    .eq(FinishedInspection::getMpsId, doc.mpsId).eq(FinishedInspection::getMpsLineId, doc.mpsLineId));
            if (parent != null) {
                show(data, "parentId", parent.id);
                show(data, "parentNo", parent.number);
                if (available && authorized("inspectionQty") && authorized("badQty") && authorized("passed")) {
                    int max = parent.badQty > 0 ? parent.badQty : parent.inspectionQty;
                    show(data, "availableQty", max);
                    if (doc.id == null) show(data, "batchQty", max);
                }
            }
        }
        if (doc.planId != null && authorized("planId")) {
            // 按历史键查询已发布版本，不能用最新方案替代。
            var plan = plans.history(doc.planId);
            if (plan != null) {
                show(data, "planId", plan.getId());
                show(data, "planName", plan.getName());
                show(data, "requirement", plan.getRequirement());
            }
        }
        if (details && authorized("lines")) {
            if (doc.lines == null) doc.lines = children(doc.id);
            if (doc.id != null) design.fillRows(RESOURCE, doc.id, "lines", doc.lines, FinishedInspectionLine::getId);
            data.put("lines", projectLines(doc.lines));
        }
        if (images && authorized("defectImages") && StringUtils.isNotBlank(doc.defectImages)) {
            show(data, "defectImages", doc.defectImages);
            data.put("defectFiles", files.getFileListByIds(imageIds(doc.defectImages)).stream()
                    .filter(FinishedInspectionService::imageFile).map(FinishedInspectionService::preview).toList());
        }
        return data;
    }

    /** 授权过滤先于分页，最多导出一千张检验单。 */
    private Page<FinishedInspection> search(FinishedInspectionQueryDTO input, boolean export) {
        require(export ? "export" : "query");
        if (!export) check(input.getPageNum() > 0 && input.getPageNum() <= 1000000 && input.getPageSize() > 0, "请核对分页条件");
        var query = visible(!export);
        if (StringUtils.isNotBlank(input.getKeyword())) {
            permit(authorized("number"));
            query.like(FinishedInspection::getNumber, input.getKeyword().strip());
        }
        if (StringUtils.isNotBlank(input.getStatus())) {
            permit(authorized("status"));
            query.eq(FinishedInspection::getStatus, input.getStatus());
        }
        if (input.getMpsId() != null) query.eq(FinishedInspection::getMpsId, input.getMpsId());
        if (input.getParentId() != null) {
            permit(authorized("parentId"));
            var parent = inspections.selectOne(visible(!export).eq(FinishedInspection::getId, input.getParentId()));
            check(parent != null, "原检验单不可见");
            query.eq(FinishedInspection::getParentId, parent.id);
        }
        if (input.getStartDate() != null || input.getEndDate() != null) {
            permit(authorized("date"));
            query.ge(input.getStartDate() != null, FinishedInspection::getDate, input.getStartDate())
                    .le(input.getEndDate() != null, FinishedInspection::getDate, input.getEndDate());
        }
        if (StringUtils.isNotBlank(input.getExtensionFilter())) {
            String raw = input.getExtensionFilter();
            design.restrict(query, RESOURCE, raw);
            // 明细关联查询先排除无法完整查看的单据，避免通过总数探测隐藏行。
            var columns = design.schema(RESOURCE).fields().stream().filter(v -> v.field().detail())
                    .map(v -> v.field().code()).collect(Collectors.toSet());
            if (design.filters(RESOURCE, raw).stream().anyMatch(filter -> columns.contains(filter.code()))) {
                var candidates = inspections.selectList(query.clone().select(FinishedInspection::getId))
                        .stream().map(FinishedInspection::getId).toList();
                var permitted = completeDocuments(candidates);
                if (permitted.isEmpty()) query.eq(FinishedInspection::getId, 0L);
                else query.in(FinishedInspection::getId, permitted);
            }
        }
        // 派生条件还需要底层字段权限，防止通过行数或排序推断不可见结论。
        if (input.getHeaderSort() != null) permit(authorized(input.getHeaderSort().getField()));
        if (input.getHeaderFilters() != null) {
            for (var filter : input.getHeaderFilters()) {
                permit(authorized(filter.getField()));
                if ("passed".equals(filter.getField())) {
                    filter.setValue(switch (filter.getValue()) {
                        case "合格", "是", "true" -> "1";
                        case "不合格", "否", "false" -> "0";
                        default -> filter.getValue();
                    });
                }
            }
        }
        PageUtil.applyHeaders(input, query, Map.of(
                "number", FinishedInspection::getNumber, "status", FinishedInspection::getStatus,
                "date", FinishedInspection::getDate, "batchQty", FinishedInspection::getBatchQty,
                "inspectionQty", FinishedInspection::getInspectionQty,
                "badQty", FinishedInspection::getBadQty, "goodQty", FinishedInspection::getGoodQty,
                "passed", FinishedInspection::getPassed, "createTime", FinishedInspection::getCreateTime,
                "updateTime", FinishedInspection::getUpdateTime));
        var page = inspections.selectPage(new Page<>(export ? 1 : input.getPageNum(), export ? 1001 : input.getPageSize()),
                query.orderByDesc(FinishedInspection::getCreateTime, FinishedInspection::getId));
        if (export) check(page.getTotal() <= 1000, "最多导出一千张成品检验单，请缩小筛选范围");
        if (!page.getRecords().isEmpty()) design.fill(RESOURCE, page.getRecords());
        return page;
    }

    /** 查询单头，不为列表生成附件下载链接。 */
    public PageResult<FinishedInspectionVO> page(FinishedInspectionQueryDTO input) {
        var page = search(input, false);
        return PageUtil.convert2PageResult(page, page.getRecords().stream()
                .map(doc -> new FinishedInspectionVO(project(doc, false, true, false))).toList());
    }

    /** 页面按权限读取完整快照。 */
    public Map<String, Object> detail(Long id) {
        require("query");
        var doc = find(id, true, false);
        mps.get(doc.mpsId, false);
        design.fill(RESOURCE, List.of(doc));
        return project(doc, true, true, true);
    }

    /** 外发只使用原始范围，映射明细时不允许遗漏不可见的技术标准或来源行。 */
    @Transactional(readOnly = true)
    public Map<String, Object> webhook(Long id, Set<String> paths) {
        require("query");
        var doc = inspections.selectOne(visible(false).eq(FinishedInspection::getId, id));
        permit(doc != null);
        boolean detail = paths.stream().anyMatch(path -> path.equals("lines") || path.startsWith("lines."));
        if (detail) {
            permit(authorized("lines"));
            doc.lines = children(id);
            var allowed = visibleMaterials(doc.lines);
            permit(doc.lines.stream().allMatch(row -> technical(row, allowed)));
        }
        // 每个映射字段复核来源权限，动态字段交给页面设计模块校验。
        for (var path : paths) {
            if (path.startsWith("extensions.") || path.startsWith("lines.rowExtensions.")
                    || Set.of("id", "version", "lines.id").contains(path)) continue;
            String field = path.startsWith("lines.") ? path.substring("lines.".length()) : path;
            permit(authorized(field));
        }
        design.fill(RESOURCE, List.of(doc));
        // 不生成图片临时访问地址。
        return project(doc, detail, false, false);
    }

    /** 导出数据保留当前授权的技术项目，并排除附件和数据库主键。 */
    public FinishedInspectionExcelVO workbook(FinishedInspectionQueryDTO input) {
        var docs = search(input, true).getRecords().stream().map(doc -> project(doc, true, false, false)).toList();
        return FinishedInspectionExcelVO.assemble(docs, design.schema(RESOURCE).fields(), this::authorized);
    }

    /** 操作历史只给出已授权检验单的有限摘要。 */
    public List<FinishedInspectionVO.History> history(Long id) {
        require("history");
        permit(authorized("status"));
        var doc = find(id, true, false);
        mps.get(doc.mpsId, false);
        return audit.history(doc.id);
    }

    /** 生成固定来源行键和次序，客户端不能新增、删除、替换检验项目。 */
    private static FinishedInspectionLine item(List<FinishedInspectionLine> rows, Kind kind, String label, String standard) {
        var line = new FinishedInspectionLine();
        line.seq = rows.size() + 1;
        line.sourceKey = kind.name() + "-" + line.seq;
        line.kind = kind.name();
        line.label = label;
        line.standard = standard;
        rows.add(line);
        return line;
    }

    /** 缺省项目组按空表处理。 */
    private static <T> List<T> rows(List<T> values) {
        return values == null ? List.of() : values;
    }

    /** 按订单行适配配色分码用料，尺寸按尺码筛选，工艺按款号带入。 */
    static List<FinishedInspectionLine> capture(MpsData data, MpsLine row, Set<String> sizes) {
        var result = new ArrayList<FinishedInspectionLine>();
        if (data == null) return result;
        for (var size : rows(data.measurements())) {
            // 套装 M 可映射子件 L。按制单冻结的生产行筛选，禁止错用母款 L 的尺寸标准。
            if (row.setItemId != null && size.productionLines() != null) {
                if (!size.productionLines().contains(row.productionLineId)) continue;
            } else if (StringUtils.isNotBlank(size.sizeCode()) && !sizes.contains(size.sizeCode())) continue;
            if (size.value() == null) continue;
            var label = StringUtils.joinWith(" · ", size.position(), size.method(), size.sizeCode());
            var item = item(result, Kind.SIZE, label, size.value().stripTrailingZeros().toPlainString());
            item.tolerance = size.tolerance() == null ? BigDecimal.ZERO : size.tolerance().abs();
        }
        for (var material : rows(data.materials())) {
            if (MpsService.allocate(material, List.of(row)).isEmpty()) continue;
            var label = StringUtils.joinWith(" · ", material.materialCode(), material.materialName());
            var standard = StringUtils.defaultString(material.usageName()) + " 单耗 " + material.singleQty().stripTrailingZeros().toPlainString();
            var item = item(result, Kind.MATERIAL, label, standard);
            item.materialId = material.materialId();
            item.accessoryFlag = Boolean.TRUE.equals(material.accessoryFlag());
        }
        for (var craft : rows(data.crafts())) {
            item(result, Kind.CRAFT, StringUtils.defaultIfBlank(craft.position(), "工艺"), craft.instruction());
        }
        check(result.size() <= 2000, "检验项目过多，请核对制单技术资料");
        return result;
    }

    /** 尺码名称和编码以已授权款号下的对照表转换，不从其他款号匹配。 */
    private Set<String> sizeKeys(MpsLine line) {
        var keys = new HashSet<String>();
        if (StringUtils.isBlank(line.sizeName)) return keys;
        keys.add(line.sizeName);
        var query = Wrappers.lambdaQuery(ProductItemSizeEntity.class).eq(ProductItemSizeEntity::getItemId, line.itemId);
        for (var size : sizes.selectList(query)) {
            if (line.sizeName.equals(size.getName()) || line.sizeName.equals(size.getCode())) {
                keys.add(size.getName());
                keys.add(size.getCode());
            }
        }
        return keys;
    }

    /** 各轮复检保留上次标准，清空实测、结果、说明和动态字段。 */
    static List<FinishedInspectionLine> repeat(List<FinishedInspectionLine> previous) {
        return previous.stream().map(row -> {
            var line = new FinishedInspectionLine();
            line.seq = row.seq;
            line.sourceKey = row.sourceKey;
            line.kind = row.kind;
            line.label = row.label;
            line.standard = row.standard;
            line.tolerance = row.tolerance;
            line.materialId = row.materialId;
            line.accessoryFlag = row.accessoryFlag;
            return line;
        }).toList();
    }

    /** 同一检验单只允许一个有效直接后继。持有制单锁时在全部部门检查。 */
    private void noSuccessor(Long parentId) {
        check(!inspections.exists(Wrappers.lambdaQuery(FinishedInspection.class)
                .eq(FinishedInspection::getParentId, parentId).ne(FinishedInspection::getStatus, Status.VOID.name())),
                "已有关联复检，请先处理后续检验单");
    }

    /** 复检必须取已审不合格记录，不允许提前复检或换制单。 */
    static int limit(FinishedInspection parent, LocalDate date) {
        check(Status.APPROVED.name().equals(parent.status) && Boolean.FALSE.equals(parent.passed), "仅已审核的不合格单可复检");
        check(!date.isBefore(parent.date), "复检日期不能早于上次检验");
        return parent.badQty > 0 ? parent.badQty : parent.inspectionQty;
    }

    /** 从已审制单带入配码和生产单客户，复检时使用上一次保存的标准。 */
    private FinishedInspection prepare(Long mpsId, Long lineId, Long parentId, Integer parentVersion,
                                       LocalDate date, boolean lock) {
        check(date != null, "请填写送检日期");
        permit(authorized("status") && authorized("lineQuantity") && authorized("date"));
        var doc = new FinishedInspection();
        if (parentId != null) {
            permit(authorized("parentId") && authorized("passed") && authorized("inspectionQty"));
            check(mpsId == null && lineId == null, "复检不能指定其他来源");
            // 预览也须先复核原始范围与上游可见性，禁止泄露不可见原检验单状态。
            var parent = lock ? locked(parentId, true)
                    : inspections.selectOne(visible(false).eq(FinishedInspection::getId, parentId));
            check(parent != null, "原检验单不存在或不可见");
            if (lock) check(Objects.equals(parent.version, parentVersion), STALE);
            limit(parent, date);
            noSuccessor(parentId);
            doc.parentId = parentId;
            mpsId = parent.mpsId;
            lineId = parent.mpsLineId;
            doc.lines = repeat(children(parentId));
        }
        check(mpsId != null && lineId != null, SOURCE);
        var source = mps.get(mpsId, lock);
        var accepted = mps.execution(mpsId, source.productionId, lock);
        var line = mpsLines.selectOne(Wrappers.lambdaQuery(MpsLine.class)
                .eq(MpsLine::getOrderId, mpsId).eq(MpsLine::getId, lineId));
        check(line != null && accepted.stream().anyMatch(row -> row.id.equals(line.id)), SOURCE);
        var owner = production.selectOne(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getPartyId, TradeOrderEntity::getOrderNo).eq(TradeOrderEntity::getId, source.productionId));
        check(owner != null, SOURCE);
        doc.date = date;
        doc.mpsVersion = source.version;
        doc.mpsId = mpsId;
        doc.mpsLineId = line.id;
        doc.mpsNo = source.number;
        doc.productionNo = owner.getOrderNo();
        doc.itemCode = line.itemCode;
        doc.itemName = line.itemName;
        doc.po = line.po;
        doc.color = line.color;
        doc.sizeName = line.sizeName;
        doc.lineQuantity = line.quantity;
        if (doc.lines == null) doc.lines = capture(source.productionData, line, sizeKeys(line));
        requireAll(doc.lines);
        // 只接受生产订单的客户，按当次送检日锁定已发布方案主键。
        permit(fields.canView("productionOrder", "partyId"));
        var plan = plans.match("FINISHED", owner.getPartyId(), date);
        if (plan != null) doc.planId = plan.getId();
        return doc;
    }

    /** 预览只读。保存时重新锁定相同来源并复核所有条件。 */
    public Map<String, Object> preview(Long mpsId, Long lineId, Long parentId, LocalDate date) {
        require(parentId == null ? "add" : "recheck");
        return project(prepare(mpsId, lineId, parentId, null, date, false), true, false, false);
    }

    /** 按正公差的绝对偏差判定部位尺寸，边界计合格。 */
    static boolean measured(FinishedInspectionLine row) {
        check(row.actual != null && row.actual.signum() >= 0, "请填写各部位的有效实测尺寸");
        return row.actual.subtract(new BigDecimal(row.standard)).abs().compareTo(row.tolerance) <= 0;
    }

    /** 原行键定位检查项目，未传可选数据保留，禁止替换来源或写入派生结果。 */
    private void merge(List<FinishedInspectionLine> rows, List<FinishedInspectionDTO.Line> input, boolean add) {
        if (input == null) {
            check(!add || rows.isEmpty(), "请填写检验项目");
            return;
        }
        if (!input.isEmpty()) writable("lines", add);
        var patch = new HashMap<String, FinishedInspectionDTO.Line>();
        for (var entry : input) check(patch.put(entry.sourceKey(), entry) == null, "检验项目重复");
        for (var row : rows) {
            var incoming = patch.remove(row.sourceKey);
            check(incoming != null || !add, "请填写全部检验项目");
            if (incoming == null) continue;
            check(incoming.id() == null || incoming.id().equals(row.id), "检验项目与当前单据不符");
            if (Kind.SIZE.name().equals(row.kind)) {
                check(incoming.qualified() == null, "尺寸结果由系统计算");
                if (incoming.actual() != null) {
                    writable("actual", add);
                    row.actual = incoming.actual();
                }
                row.qualified = measured(row);
            } else {
                check(incoming.actual() == null, "仅尺寸项目可录入实测值");
                if (incoming.qualified() != null) {
                    writable("qualified", add);
                    row.qualified = incoming.qualified();
                }
                check(row.qualified != null, "请判定用料和工艺检查结果");
            }
            if (incoming.note() != null) {
                writable("note", add);
                row.note = incoming.note().strip();
            }
            row.rowExtensions = incoming.rowExtensions();
        }
        check(patch.isEmpty(), "存在不属于当前制单的检验项目");
    }

    /** 合格件数只计算本轮实检件数，尺寸、用料、工艺任一未通过也必须登记缺陷。 */
    static void calculate(FinishedInspection doc) {
        check(doc.batchQty != null && doc.batchQty > 0 && BigDecimal.valueOf(doc.batchQty).compareTo(doc.lineQuantity) <= 0,
                "送检件数必须为正且不超过配码件数");
        check(doc.inspectionQty != null && doc.inspectionQty > 0 && doc.inspectionQty <= doc.batchQty,
                "实检件数必须为正且不超过送检件数");
        check(doc.badQty != null && doc.badQty >= 0 && doc.badQty <= doc.inspectionQty, "不良件数应在零和实检件数之间");
        doc.goodQty = doc.inspectionQty - doc.badQty;
        doc.passed = doc.badQty == 0 && doc.lines.stream().allMatch(row -> Boolean.TRUE.equals(row.qualified));
        check(doc.passed || StringUtils.isNotBlank(doc.defect), "不合格时请填写缺陷说明");
    }

    /** 原单只能采用建档人本部门。 */
    private void initialize(FinishedInspection doc) {
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null, "请先设置建档部门");
        var scope = resolver.resolve(FINISHED_INSPECTION);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || doc.departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.id = ids.nextLongId();
        doc.status = Status.DRAFT.name();
        doc.version = 0;
        doc.deleted = false;
        doc.inspectionQty = null;
    }

    /** 根据提交字段逐项鉴权，不覆盖未提交的受限属性。 */
    private void patch(FinishedInspection doc, FinishedInspectionDTO input, boolean add) {
        if (add || input.batchQty() != null) {
            writable("batchQty", add);
            check(input.batchQty() != null, "请填写送检件数");
            doc.batchQty = input.batchQty().intValueExact();
        }
        if (input.inspectionQty() != null) {
            writable("inspectionQty", add);
            doc.inspectionQty = input.inspectionQty().intValueExact();
        }
        if (input.badQty() != null) {
            writable("badQty", add);
            doc.badQty = input.badQty().intValueExact();
        }
        if (input.remark() != null) {
            writable("remark", add);
            doc.remark = input.remark().strip();
        }
        if (input.defect() != null) {
            writable("defect", add);
            doc.defect = input.defect().strip();
        }
        if (input.defectImages() != null) {
            writable("defectImages", add);
            verifyImages(input.defectImages(), doc.defectImages);
            doc.defectImages = input.defectImages();
        }
        merge(doc.lines, input.lines(), add);
        calculate(doc);
    }

    /** 首检仅扣减本配码行的其他有效初检批次，重检和作废历史永不影响余额。 */
    static BigDecimal balance(BigDecimal quantity, List<FinishedInspection> occupied) {
        return occupied.stream().map(row -> BigDecimal.valueOf(row.batchQty))
                .reduce(quantity, BigDecimal::subtract).max(BigDecimal.ZERO);
    }

    /** 写入时已持有同一制单锁。全范围核算，不返回其他部门的明细。 */
    private BigDecimal remaining(FinishedInspection doc) {
        var query = Wrappers.lambdaQuery(FinishedInspection.class).select(FinishedInspection::getBatchQty)
                .eq(FinishedInspection::getMpsId, doc.mpsId).eq(FinishedInspection::getMpsLineId, doc.mpsLineId)
                .isNull(FinishedInspection::getParentId).ne(FinishedInspection::getStatus, Status.VOID.name())
                .ne(doc.id != null, FinishedInspection::getId, doc.id);
        return balance(doc.lineQuantity, inspections.selectList(query));
    }

    /** 初检在同一配码上累计送检，复检只受上一轮不良件数约束。 */
    private void verifyParent(FinishedInspection doc) {
        if (doc.parentId == null) {
            check(BigDecimal.valueOf(doc.batchQty).compareTo(remaining(doc)) <= 0, "本次送检超过该配码的剩余可送检件数");
            return;
        }
        permit(authorized("parentId") && authorized("inspectionQty") && authorized("passed"));
        var parent = find(doc.parentId, false, true);
        check(parent.mpsId.equals(doc.mpsId) && parent.mpsLineId.equals(doc.mpsLineId), SOURCE);
        check(doc.batchQty <= limit(parent, doc.date), "送检件数超过本次可复检件数");
    }

    /** 创建或带状态、范围及乐观锁更新检验单。 */
    private void persist(FinishedInspection doc, String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous == null) {
            check(inspections.insert(doc) == 1, "新增成品检验单失败");
            return;
        }
        // 清空旧审计值，交由公共填充器记录当前修改人和时间。
        doc.setUpdateBy(null);
        doc.setUpdateTime(null);
        var query = Wrappers.lambdaUpdate(FinishedInspection.class)
                .eq(FinishedInspection::getId, doc.id).eq(FinishedInspection::getStatus, previous);
        check(inspections.update(doc, scopes.update(query, FINISHED_INSPECTION,
                FinishedInspection::getDepartmentId, FinishedInspection::getCreateBy)) == 1, STALE);
    }

    /** 空串与未填写等价，显式清除已有值仍属于有效修改。 */
    static boolean headerChanged(FinishedInspection before, FinishedInspection after) {
        return !Objects.equals(before.batchQty, after.batchQty) || !Objects.equals(before.inspectionQty, after.inspectionQty)
                || !Objects.equals(before.badQty, after.badQty)
                || !StringUtils.equals(StringUtils.trimToEmpty(before.remark), StringUtils.trimToEmpty(after.remark))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.defect), StringUtils.trimToEmpty(after.defect))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.defectImages), StringUtils.trimToEmpty(after.defectImages));
    }

    /** 比较实测时忽略小数位补零，防止无变化时刷新行版本。 */
    static boolean lineChanged(FinishedInspectionLine before, FinishedInspectionLine after) {
        return !Objects.equals(before.qualified, after.qualified)
                || !StringUtils.equals(StringUtils.trimToEmpty(before.note), StringUtils.trimToEmpty(after.note))
                || Objects.compare(before.actual, after.actual, Comparator.nullsFirst(BigDecimal::compareTo)) != 0;
    }

    /** 检验项目由单头锁保护，明细扩展值只绑定后端行键。 */
    private boolean saveRows(FinishedInspection doc, List<FinishedInspectionLine> original, boolean add) {
        var before = doc.lines.stream().map(FinishedInspectionLine::getId).toList();
        boolean changed = false;
        for (int index = 0; index < doc.lines.size(); index++) {
            var row = doc.lines.get(index);
            if (add) {
                row.id = ids.nextLongId();
                row.inspectionId = doc.id;
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row) == 1, STALE);
            } else if (lineChanged(original.get(index), row)) {
                changed = true;
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(lines.update(row, Wrappers.lambdaUpdate(FinishedInspectionLine.class)
                        .eq(FinishedInspectionLine::getId, row.id)
                        .eq(FinishedInspectionLine::getInspectionId, doc.id)) == 1, STALE);
            }
        }
        boolean dynamic = design.saveRows(RESOURCE, doc.id, "lines", doc.lines, before,
                doc.lines.stream().map(FinishedInspectionLine::getId).toList(), add);
        return add || changed || dynamic;
    }

    /**
     * 复核动作及来源 -> 锁定当前制单 -> 生成或恢复检验项目 -> 保存主从、动态字段和审计。
     * @param input 受控提交字段
     * @param action 固定动作 add、recheck 或 update
     * @return 新建或变更的检验单主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(FinishedInspectionDTO input, String action) {
        check(Set.of("add", "recheck", "update").contains(action), "不支持的保存操作");
        require(action);
        permit(authorized("status") && authorized("lineQuantity"));
        boolean add = !"update".equals(action);
        boolean recheck = "recheck".equals(action);
        check(recheck ? input.parentId() != null && input.parentVersion() != null
                : input.parentId() == null && input.parentVersion() == null, "请核对复检来源和版本");
        var before = new FinishedInspection();
        FinishedInspection doc;
        if (add) {
            check(input.id() == null && input.version() == null, "新单不能提交已有检验单主键或版本");
            writable("date", true);
            if (!recheck) {
                writable("mpsId", true);
                writable("mpsLineId", true);
            }
            doc = prepare(input.mpsId(), input.mpsLineId(), input.parentId(), input.parentVersion(),
                    input.date(), true);
            // 预览中的版本只用于并发校验，保存的方案始终来自服务端匹配。
            check(input.mpsVersion() == null || input.mpsVersion().equals(doc.mpsVersion), "制单已变化，请重新预览");
            if (input.expectedPlanId() != null) {
                permit(authorized("planId"));
                check(input.mpsVersion() != null && input.expectedPlanId().equals(doc.planId == null ? 0L : doc.planId),
                        "方案已变化，请重新预览");
            }
            initialize(doc);
        } else {
            check(input.mpsId() == null && input.mpsLineId() == null && input.date() == null
                    && input.mpsVersion() == null && input.expectedPlanId() == null, "制单、配码、方案和送检日不可修改");
            doc = locked(input.id(), true);
            check(Status.DRAFT.name().equals(doc.status) && doc.version.equals(input.version()), STALE);
            BeanUtils.copyProperties(doc, before);
            before.lines = children(doc.id);
            doc.lines = before.lines.stream().map(original -> {
                // 拷贝固定项目，避免动态值和实测修改同时污染原值。
                var copy = new FinishedInspectionLine();
                BeanUtils.copyProperties(original, copy);
                return copy;
            }).toList();
            if (input.lines() != null) requireAll(doc.lines);
        }
        patch(doc, input, add);
        verifyParent(doc);
        if (add) doc.number = numbers.generateOrderNo(BizOrderTypeEnum.FINISHED_INSPECTION);
        design.validateRequired(RESOURCE, doc, add ? null : before);
        RequestUtil.verifyCurrentSession();
        if (add) persist(doc, null);
        boolean changedRows = (add || input.lines() != null) && saveRows(doc, before.lines, add);
        boolean dynamic = design.save(RESOURCE, doc.id, input.extensions(), add);
        if (!add) {
            check(changedRows || dynamic || headerChanged(before, doc), "检验单没有可保存的修改");
            persist(doc, before.status);
        }
        audit.record(doc, action, add ? null : before.status);
        log.info("成品检验 - 保存成功, id: {}", doc.id);
        return doc.id.toString();
    }

    /** 操作与状态一一对应，作废保留原单和全部明细。 */
    static String next(String previous, String action) {
        var target = switch (action) {
            case "approve" -> Status.DRAFT.name().equals(previous) ? Status.APPROVED : null;
            case "unapprove" -> Status.APPROVED.name().equals(previous) ? Status.DRAFT : null;
            case "void" -> Status.DRAFT.name().equals(previous) ? Status.VOID : null;
            default -> null;
        };
        check(target != null, "当前状态不能执行该操作");
        return target.name();
    }

    /**
     * 提交审核时重新校验实测和来源，反审时阻止已有下游复检的原单修改。
     * @param input 检验单键及版本
     * @param action 由控制器固定的目标动作
     * @return 检验单主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(FinishedInspectionDTO.Transition input, String action) {
        require(action);
        permit(authorized("status"));
        boolean approve = "approve".equals(action);
        var doc = locked(input.id(), approve);
        check(doc.version.equals(input.version()), STALE);
        String previous = doc.status;
        doc.status = next(previous, action);
        if (approve) {
            permit(authorized("passed") && authorized("inspectionQty") && authorized("lineQuantity") && authorized("batchQty"));
            verifyParent(doc);
            doc.lines = children(doc.id);
            requireAll(doc.lines);
            // 不能在审核时默默改写已保存的实测结论。
            for (var line : doc.lines) {
                if (Kind.SIZE.name().equals(line.kind)) check(Objects.equals(line.qualified, measured(line)), STALE);
            }
            var passed = doc.passed;
            var goodQty = doc.goodQty;
            calculate(doc);
            check(Objects.equals(passed, doc.passed) && Objects.equals(goodQty, doc.goodQty), STALE);
        } else {
            noSuccessor(doc.id);
        }
        persist(doc, previous);
        audit.record(doc, action, previous);
        log.info("成品检验 - 流转成功, id: {}", doc.id);
        return doc.id.toString();
    }

    /** 按原始范围导入导出行字段，不允许从已审核记录导入。 */
    public FinishedInspection rowWorkbook(Long id, boolean writing) {
        require(writing ? "import" : "export");
        permit(authorized("lines"));
        var doc = inspections.selectOne(visible(false).eq(FinishedInspection::getId, id));
        check(doc != null, "检验单不存在或不可见");
        if (writing) {
            require("update");
            writable("lines", false);
            permit(authorized("status"));
            check(Status.DRAFT.name().equals(doc.status), "仅草稿可导入检验项目字段");
            var source = mps.get(doc.mpsId, false);
            mps.execution(source.id, source.productionId, false);
        }
        doc.lines = children(doc.id);
        requireAll(doc.lines);
        design.fillRows(RESOURCE, id, "lines", doc.lines, FinishedInspectionLine::getId);
        return doc;
    }

    /** 对候选单据分组取检验项目，只返回全部来源行可见的单据。 */
    private List<Long> completeDocuments(List<Long> candidates) {
        permit(authorized("lines"));
        var accepted = new ArrayList<Long>();
        for (int index = 0; index < candidates.size(); index += 100) {
            var group = candidates.subList(index, Math.min(index + 100, candidates.size()));
            var rows = lines.selectList(Wrappers.lambdaQuery(FinishedInspectionLine.class)
                    .select(FinishedInspectionLine::getInspectionId, FinishedInspectionLine::getKind,
                            FinishedInspectionLine::getAccessoryFlag, FinishedInspectionLine::getMaterialId)
                    .in(FinishedInspectionLine::getInspectionId, group));
            var allowed = visibleMaterials(rows);
            var hidden = rows.stream().filter(row -> !technical(row, allowed))
                    .map(FinishedInspectionLine::getInspectionId).collect(Collectors.toSet());
            group.stream().filter(id -> !hidden.contains(id)).forEach(accepted::add);
        }
        return accepted;
    }

    /** 工作簿只包含单据及制单原始授权范围。 */
    public List<Long> extensionIds(List<Long> subset) {
        return extensionIds(subset, false);
    }

    /** 明细动态条件和业务分页必须使用相同的行级可见性。 */
    public List<Long> extensionIds(List<Long> subset, boolean withLines) {
        require("query");
        if (subset != null && subset.isEmpty()) return List.of();
        var query = visible(false).select(FinishedInspection::getId);
        if (subset != null) query.in(FinishedInspection::getId, subset);
        var keys = inspections.selectList(query).stream().map(FinishedInspection::getId).toList();
        return withLines ? completeDocuments(keys) : keys;
    }

    /** 批改动态字段的权限预检。 */
    public boolean extensionWritable() {
        return granted(PREFIX + "query") && granted(PREFIX + "update") && granted("mps:order:query")
                && authorized("status") && authorized("mpsId") && authorized("mpsLineId");
    }

    /** 与单据修改使用相同的锁和来源复核，不允许更新历史结论。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void verifyExtensionUpdate(Long id) {
        require("update");
        permit(authorized("status"));
        var doc = locked(id, true);
        check(Status.DRAFT.name().equals(doc.status), "仅草稿可修改动态字段");
        verifyParent(doc);
    }

    /** 与同一事务内的工作簿操作一起提交审计。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordExtensionChange(Long id, int version) {
        require("update");
        var doc = locked(id, true);
        check(Status.DRAFT.name().equals(doc.status) && Objects.equals(doc.version, version), STALE);
        audit.record(doc, "update", doc.status);
    }
}
