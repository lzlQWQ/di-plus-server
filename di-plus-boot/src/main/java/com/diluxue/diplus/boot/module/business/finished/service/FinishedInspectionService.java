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
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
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
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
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
    enum Kind { SIZE, MATERIAL, CRAFT, RESULT }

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
    private final FinishedSampleSource samples;
    private final MpsLineDao mpsLines;
    private final TradeOrderDao production;
    private final MaterialItemDao materials;
    private final ProductItemSizeDao sizes;
    private final QualityPlanService plans;
    private final QualityCriterionService criteria;
    private final PageDesignService design;
    private final FileService files;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final UserDao users;

    /** 只打印预先定义的提示，不记录附件、检验结果或筛选值。 */
    static void check(boolean valid, String message) {
        if (valid) return;
        log.error("成品检验 - 校验失败, reason: {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 所有拒绝授权的路径使用相同提示。 */
    static void permit(boolean valid) {
        if (valid) return;
        log.error("成品检验 - 授权校验失败, resource: {}", RESOURCE);
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查检验单、制单来源及字段授权");
    }

    /** 复用后台与开放应用当前已解析的权限。 */
    static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    /** 两种来源独立授权，查询和每一条记录仍须限定到对应的授权来源。 */
    private boolean productionAllowed() {
        return granted("mps:order:query") && authorized("mpsId") && authorized("mpsLineId");
    }

    /** 样品来源的固定权限。 */
    private boolean sampleAllowed() {
        return authorized("sampleId") && authorized("sampleLineId");
    }

    /** 检验动作与来源授权缺一不可。 */
    private void require(String action) {
        permit(granted(PREFIX + "query") && granted(PREFIX + action) && (productionAllowed() || sampleAllowed()));
    }

    /** 业务字段、上游字段和派生值同时授权，供导出和通知复用。 */
    public boolean authorized(String key) {
        if ("pendingResult".equals(key)) return authorized("passed");
        if (!fields.canView(RESOURCE, key)) return false;
        return switch (key) {
            case "hasPrenatal" -> authorized("prenatalImages");
            case "craftPosition", "craftImages", "bomInspected" -> authorized("lines");
            case "priorBomInspected" -> authorized("bomInspected") && authorized("status");
            case "approvedName" -> true;
            case "criterionId" -> authorized("lines") && granted("quality:criterion:query")
                    && List.of("name", "kind", "parentId", "disabledFlag", "accepted").stream()
                    .allMatch(field -> fields.canView("qualityCriterion", field));
            case "resultStatus", "resultImages" -> authorized("criterionId");
            case "approvedAt" -> authorized("status");
            case "sampleId", "sampleNo", "sampleLineId" -> granted("sample:order:query") && samples.allowed();
            case "mpsId", "mpsNo" -> mps.authorized("number");
            case "mpsLineId" -> mps.authorized("productionLineId");
            case "productionNo", "po" -> productionAllowed() && mps.authorized(key);
            case "itemCode", "itemName", "color", "sizeName", "lineQuantity" ->
                    mps.authorized("lineQuantity".equals(key) ? "quantity" : key)
                            || sampleAllowed() && samples.allows(key);
            case "availableQty" -> authorized("lineQuantity") && authorized("batchQty");
            case "goodQty" -> authorized("inspectionQty") && authorized("badQty");
            case "passed" -> authorized("badQty") && authorized("qualified");
            case "parentNo" -> authorized("parentId") && authorized("number");
            case "planId" -> granted("quality:plan:query") && fields.canView("qualityPlan", "kind");
            case "planName" -> authorized("planId") && fields.canView("qualityPlan", "name");
            case "requirement" -> authorized("planId") && fields.canView("qualityPlan", "requirement");
            case "washStandard", "negativeTolerance" -> authorized("lines") && samples.gradeAllowed();
            case "kind", "label", "standard", "tolerance", "actual", "qualified", "note",
                    "washActual", "minorDefects", "majorDefects" -> authorized("lines");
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
        var keys = productionAllowed() ? mps.visibleOrderIds(read) : List.<Long>of();
        var orders = sampleAllowed() ? samples.visible(read) : List.<Long>of();
        var query = scope(read);
        if (keys.isEmpty() && orders.isEmpty()) return query.eq(FinishedInspection::getId, 0L);
        if (orders.isEmpty()) return query.in(FinishedInspection::getMpsId, keys);
        if (keys.isEmpty()) return query.isNull(FinishedInspection::getMpsId).in(FinishedInspection::getSampleId, orders);
        return query.and(q -> q.in(FinishedInspection::getMpsId, keys).or().isNull(FinishedInspection::getMpsId).in(FinishedInspection::getSampleId, orders));
    }

    /** 使用实际来源的字段权限，避免双来源账户用一方授权查看另一方。 */
    private boolean originField(FinishedInspection doc, String key) {
        if (!authorized(key)) return false;
        if (doc.sampleId != null) return sampleAllowed() && samples.allows(key);
        return productionAllowed() && mps.authorized(switch (key) {
            case "availableQty", "lineQuantity" -> "quantity";
            default -> key;
        });
    }

    /** 来源锁与上游作废、生产执行共用。 */
    private void verifySource(FinishedInspection doc, boolean lock, boolean active, boolean read) {
        if (doc.sampleId != null) {
            permit(sampleAllowed());
            samples.verify(doc, lock, active, read);
            return;
        }
        permit(productionAllowed());
        var source = mps.get(doc.mpsId, lock);
        if (active) {
            var rows = mps.execution(source.id, source.productionId, lock);
            check(rows.stream().anyMatch(row -> row.id.equals(doc.mpsLineId)
                    && row.quantity.compareTo(doc.lineQuantity) == 0), SOURCE);
        }
    }

    /** 来源和行必须同时相同，空制单主键不能令两条样品行被视为相同。 */
    static boolean sameSource(FinishedInspection first, FinishedInspection second) {
        return Objects.equals(first.mpsId, second.mpsId) && Objects.equals(first.mpsLineId, second.mpsLineId)
                && Objects.equals(first.sampleId, second.sampleId) && Objects.equals(first.sampleLineId, second.sampleLineId);
    }

    /** 复检引用和送检余额按同一来源配码核算。 */
    private LambdaQueryWrapper<FinishedInspection> bySource(LambdaQueryWrapper<FinishedInspection> query, FinishedInspection doc) {
        if (doc.sampleId != null) return query.isNull(FinishedInspection::getMpsId).eq(FinishedInspection::getSampleId, doc.sampleId)
                .eq(FinishedInspection::getSampleLineId, doc.sampleLineId);
        return query.eq(FinishedInspection::getMpsId, doc.mpsId).eq(FinishedInspection::getMpsLineId, doc.mpsLineId);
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
        verifySource(initial, true, active, false);
        var doc = find(id, false, true);
        check(sameSource(doc, initial), STALE);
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
        if (Kind.RESULT.name().equals(line.kind)) return authorized("criterionId");
        if (StringUtils.startsWith(line.sourceKey, "GRADE-")) return sampleAllowed() && samples.allows("sizeName") && samples.gradeAllowed();
        if (!productionAllowed()) return false;
        return switch (Kind.valueOf(line.kind)) {
            case RESULT -> authorized("criterionId");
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
                || authorized("actual") && authorized("tolerance")
                        && (row.negativeTolerance == null || authorized("negativeTolerance"))
                        && (row.washStandard == null || authorized("washStandard"))
                        && (row.washActual == null || authorized("washActual")))));
    }

    /** 统一精度，时间使用业务界面格式。 */
    private void show(Map<String, Object> target, String key, Object value) {
        if (value == null || !authorized(key)) return;
        target.put(key, value instanceof BigDecimal decimal ? decimal.stripTrailingZeros().toPlainString()
                : value instanceof Long ? value.toString()
                : value instanceof java.time.LocalDateTime time ? time.toString().replace('T', ' ') : value);
    }

    /** 仅以本制单、本配码、稳定用料键追溯上次可见的已审判断，反审即回退。 */
    private Map<Long, Boolean> priorBom(FinishedInspection doc, boolean reading) {
        if (doc.mpsId == null || !authorized("priorBomInspected")) return Map.of();
        var keys = doc.lines.stream().map(line -> line.bomId).filter(Objects::nonNull).distinct().toList();
        if (keys.isEmpty()) return Map.of();
        var previous = inspections.selectList(bySource(scope(reading), doc).select(FinishedInspection::getId)
                .ne(doc.id != null, FinishedInspection::getId, doc.id)
                .eq(FinishedInspection::getStatus, Status.APPROVED.name())
                .orderByDesc(FinishedInspection::getApprovedAt, FinishedInspection::getId));
        if (previous.isEmpty()) return Map.of();
        var order = new HashMap<Long, Integer>();
        previous.forEach(row -> order.put(row.id, order.size()));
        var history = lines.selectList(Wrappers.lambdaQuery(FinishedInspectionLine.class)
                .select(FinishedInspectionLine::getInspectionId, FinishedInspectionLine::getBomId,
                        FinishedInspectionLine::getMaterialId, FinishedInspectionLine::getBomInspected)
                .in(FinishedInspectionLine::getInspectionId, order.keySet())
                .in(FinishedInspectionLine::getBomId, keys).isNotNull(FinishedInspectionLine::getBomInspected));
        var materials = new HashMap<Long, Long>();
        doc.lines.stream().filter(line -> line.bomId != null).forEach(line -> materials.put(line.bomId, line.materialId));
        var result = new HashMap<Long, Boolean>();
        history.stream().filter(row -> Objects.equals(materials.get(row.bomId), row.materialId))
                .sorted(Comparator.comparing(row -> order.get(row.inspectionId)))
                .forEach(row -> result.putIfAbsent(row.bomId, row.bomInspected));
        return result;
    }

    /** 仅投影已授权技术项目，不把物料主键传给前端。 */
    private List<Map<String, Object>> projectLines(FinishedInspection doc, boolean reading, boolean images) {
        var rows = doc.lines;
        var previous = images || doc.id == null ? priorBom(doc, reading) : Map.<Long, Boolean>of();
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
            show(data, "washStandard", line.washStandard);
            show(data, "washActual", line.washActual);
            show(data, "negativeTolerance", line.negativeTolerance);
            show(data, "minorDefects", line.minorDefects);
            show(data, "majorDefects", line.majorDefects);
            if (Kind.RESULT.name().equals(line.kind)) {
                show(data, "criterionId", line.criterionId);
                if (authorized("criterionId")) data.put("criterionVersion", line.criterionVersion);
                show(data, "resultStatus", line.resultStatus);
                if (images) pictures(data, "resultImages", "resultFiles", line.resultImages);
            } else show(data, "qualified", line.qualified);
            show(data, "note", line.note);
            show(data, "craftPosition", line.craftPosition);
            show(data, "bomInspected", line.bomInspected);
            if (line.bomId != null) show(data, "priorBomInspected", previous.get(line.bomId));
            if (images) pictures(data, "craftImages", "craftFiles", line.craftImages);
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

    /** 文件编号和临时访问地址仅在已授权的详情里出现。 */
    private void pictures(Map<String, Object> data, String key, String name, String ids) {
        if (!authorized(key) || StringUtils.isBlank(ids)) return;
        show(data, key, ids);
        data.put(name, files.getFileListByIds(imageIds(ids)).stream()
                .filter(FinishedInspectionService::imageFile).map(FinishedInspectionService::preview).toList());
    }

    /** 审核姓名是成品检验审计字段。只按本批已授权业务记录的审核人取有效姓名，不向列表返回人员主键。 */
    void fillApprovers(List<FinishedInspection> rows) {
        rows.forEach(row -> row.approvedByName = null);
        if (!authorized("approvedName")) return;
        var keys = rows.stream().map(row -> row.approvedBy).filter(Objects::nonNull).filter(id -> id > 0).distinct().toList();
        if (keys.isEmpty()) return;
        var names = new HashMap<Long, String>();
        for (var user : users.selectList(Wrappers.lambdaQuery(UserEntity.class)
                .select(UserEntity::getId, UserEntity::getRealName)
                .in(UserEntity::getId, keys).eq(UserEntity::getDeleted, 0))) {
            if (StringUtils.isNotBlank(user.getRealName())) names.put(user.getId(), user.getRealName());
        }
        rows.forEach(row -> row.approvedByName = names.get(row.approvedBy));
    }

    /** 关联记录必须在同一来源配码且本身可见，单据投影中不包含无权引用。 */
    private Map<String, Object> project(FinishedInspection doc, boolean details, boolean reading, boolean images) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (doc.id != null) data.put("id", doc.id.toString());
        if (doc.version != null) data.put("version", doc.version);
        if (doc.id == null && doc.mpsVersion != null) data.put("mpsVersion", doc.mpsVersion);
        show(data, "number", doc.number);
        show(data, "status", doc.status);
        if (doc.id != null) show(data, "hasPrenatal", StringUtils.isNotBlank(doc.prenatalImages));
        show(data, "approvedName", doc.approvedByName);
        show(data, "approvedAt", doc.approvedAt);
        show(data, "date", doc.date);
        if (doc.id == null && doc.sampleVersion != null) data.put("sampleVersion", doc.sampleVersion);
        if (doc.id == null && doc.gradeVersion != null) data.put("gradeVersion", doc.gradeVersion);
        show(data, "sampleId", doc.sampleId);
        show(data, "sampleLineId", doc.sampleLineId);
        show(data, "sampleNo", doc.sampleNo);
        show(data, "inspectionStage", doc.inspectionStage);
        show(data, "minorQty", doc.minorQty);
        show(data, "majorQty", doc.majorQty);
        show(data, "mpsId", doc.mpsId);
        show(data, "mpsLineId", doc.mpsLineId);
        show(data, "mpsNo", doc.mpsNo);
        show(data, "productionNo", doc.productionNo);
        if (originField(doc, "itemCode")) show(data, "itemCode", doc.itemCode);
        if (originField(doc, "itemName")) show(data, "itemName", doc.itemName);
        show(data, "po", doc.po);
        if (originField(doc, "color")) show(data, "color", doc.color);
        if (originField(doc, "sizeName")) show(data, "sizeName", doc.sizeName);
        if (originField(doc, "lineQuantity")) show(data, "lineQuantity", doc.lineQuantity);
        show(data, "batchQty", doc.batchQty);
        show(data, "inspectionQty", doc.inspectionQty);
        boolean available = details && originField(doc, "availableQty") && authorized("status")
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
        show(data, "pendingResult", doc.pendingResult);
        show(data, "defect", doc.defect);
        show(data, "remark", doc.remark);
        show(data, "createTime", doc.getCreateTime());
        show(data, "updateTime", doc.getUpdateTime());
        if (doc.extensions != null) data.put("extensions", doc.extensions);
        if (doc.parentId != null && authorized("parentId")) {
            var parent = inspections.selectOne(bySource(scope(reading), doc).eq(FinishedInspection::getId, doc.parentId));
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
            data.put("lines", projectLines(doc, reading, images));
        }
        if (images) {
            pictures(data, "defectImages", "defectFiles", doc.defectImages);
            pictures(data, "prenatalImages", "prenatalFiles", doc.prenatalImages);
        }
        return data;
    }

    /** 授权过滤先于分页，最多导出一千张检验单。 */
    private Page<FinishedInspection> search(FinishedInspectionQueryDTO input, boolean export) {
        require(export ? "export" : "query");
        if (!export) check(input.getPageNum() > 0 && input.getPageNum() <= 1000000 && input.getPageSize() > 0, "请核对分页条件");
        var query = visible(!export);
        if (Boolean.TRUE.equals(input.getGroupByMps())) {
            permit(export && productionAllowed() && authorized("mpsNo") && authorized("parentId") && authorized("status"));
            check(input.getSampleId() == null && input.getParentId() == null, "制单汇总只统计有效制单初检");
            query.isNotNull(FinishedInspection::getMpsId).isNull(FinishedInspection::getParentId)
                    .ne(FinishedInspection::getStatus, Status.VOID.name());
        }
        if (input.getHasPrenatal() != null) {
            permit(authorized("hasPrenatal"));
            if (input.getHasPrenatal()) query.isNotNull(FinishedInspection::getPrenatalImages).ne(FinishedInspection::getPrenatalImages, "");
            else query.and(q -> q.isNull(FinishedInspection::getPrenatalImages).or().eq(FinishedInspection::getPrenatalImages, ""));
        }
        if (StringUtils.isNotBlank(input.getKeyword())) {
            permit(authorized("number"));
            query.like(FinishedInspection::getNumber, input.getKeyword().strip());
        }
        if (StringUtils.isNotBlank(input.getStatus())) {
            permit(authorized("status"));
            query.eq(FinishedInspection::getStatus, input.getStatus());
        }
        if (input.getMpsId() != null) {
            permit(productionAllowed());
            query.eq(FinishedInspection::getMpsId, input.getMpsId());
        }
        if (input.getSampleId() != null) {
            permit(sampleAllowed());
            query.isNull(FinishedInspection::getMpsId).eq(FinishedInspection::getSampleId, input.getSampleId());
        }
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
                if ("inspectionStage".equals(filter.getField())) {
                    filter.setValue(switch (filter.getValue()) {
                        case "初期" -> "EARLY";
                        case "中期" -> "MIDDLE";
                        case "尾期" -> "FINAL";
                        default -> filter.getValue();
                    });
                }
                if ("passed".equals(filter.getField())) {
                    if ("待确认".equals(filter.getValue())) {
                        query.eq(FinishedInspection::getPendingResult, true);
                        filter.setValue("0");
                    } else if ("不合格".equals(filter.getValue())) {
                        query.eq(FinishedInspection::getPendingResult, false);
                    }
                    filter.setValue(switch (filter.getValue()) {
                        case "合格", "是", "true" -> "1";
                        case "不合格", "否", "false" -> "0";
                        default -> filter.getValue();
                    });
                }
            }
        }
        PageUtil.applyHeaders(input, query, Map.ofEntries(
                Map.entry("number", FinishedInspection::getNumber),
                Map.entry("status", FinishedInspection::getStatus),
                Map.entry("date", FinishedInspection::getDate),
                Map.entry("inspectionStage", FinishedInspection::getInspectionStage),
                Map.entry("batchQty", FinishedInspection::getBatchQty),
                Map.entry("inspectionQty", FinishedInspection::getInspectionQty),
                Map.entry("minorQty", FinishedInspection::getMinorQty),
                Map.entry("majorQty", FinishedInspection::getMajorQty),
                Map.entry("badQty", FinishedInspection::getBadQty),
                Map.entry("goodQty", FinishedInspection::getGoodQty),
                Map.entry("passed", FinishedInspection::getPassed),
                Map.entry("createTime", FinishedInspection::getCreateTime),
                Map.entry("updateTime", FinishedInspection::getUpdateTime)));
        var page = inspections.selectPage(new Page<>(export ? 1 : input.getPageNum(), export ? 1001 : input.getPageSize()),
                query.orderByDesc(FinishedInspection::getCreateTime, FinishedInspection::getId));
        if (export) check(page.getTotal() <= 1000, "最多导出一千张成品检验单，请缩小筛选范围");
        if (!page.getRecords().isEmpty()) {
            fillApprovers(page.getRecords());
            design.fill(RESOURCE, page.getRecords());
        }
        return page;
    }

    /**
     * 批量为真实生产检验补充上游档案键。执行流程：原权限生成检验投影 -> 其他端或无来源权限直接返回 ->
     * 按制单范围和真实配码行批查归属 -> 样品、已失效配码或来源不匹配时跳过 -> 分字段附带可见键。
     * @param docs 当前范围内的检验单
     * @param detail 仅详情查询检验项目与图片
     * @return 原有投影及其可选管理端引用，不包含开放应用额外字段
     */
    private List<Map<String, Object>> inspectionRows(List<FinishedInspection> docs, boolean detail) {
        // 每一行先遵循原始检验单的字段及样品隔离，再决定是否追加定位键。
        var rows = docs.stream().map(doc -> project(doc, detail, true, detail)).toList();
        if (docs.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !productionAllowed() || !mps.authorized("status") || !mps.authorized("productionId")
                || !mps.authorized("lines")) return rows;
        // 只认检验单上真实提交的制单及配码关系，不将样品映射到同名生产单。
        var references = docs.stream().filter(doc -> doc.sampleId == null && doc.mpsId != null && doc.mpsLineId != null)
                .toList();
        if (references.isEmpty()) return rows;
        // 生产制单服务再次复核制单、生产订单及款号的正式范围。
        var sources = mps.historySources(references.stream().map(doc -> doc.mpsId).collect(Collectors.toSet()));
        if (sources.isEmpty()) return rows;
        // 仅当检验款号与制单款号标识均可见时读取款号键。
        boolean item = authorized("itemCode") && mps.authorized("itemCode") && mps.authorized("itemId");
        // 按行和制单双重约束查询，排除已删除、改挂或越界的配码。
        var query = Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getId, MpsLine::getOrderId)
                .in(MpsLine::getOrderId, sources.keySet())
                .in(MpsLine::getId, references.stream().map(doc -> doc.mpsLineId).distinct().toList());
        if (item) query.select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getItemId);
        // 以主键而非颜色、款号或尺码寻找实际配码。
        var current = mpsLines.selectList(query).stream().collect(Collectors.toMap(MpsLine::getId, line -> line));
        for (int i = 0; i < docs.size(); i++) {
            // 页面顺序用于定位本行投影，关联必须通过原始制单和配码键双重校验。
            var doc = docs.get(i);
            if (doc.sampleId != null || doc.mpsId == null || doc.mpsLineId == null) continue;
            // 旧检验单已无法关联时，只显示原先被允许查看的历史文本。
            var source = sources.get(doc.mpsId);
            var line = current.get(doc.mpsLineId);
            if (source == null || line == null || !doc.mpsId.equals(line.orderId)) continue;
            // 生产订单和款号均须有本行对应的业务展示权。
            var row = rows.get(i);
            if (row.containsKey("productionNo") && source.productionId() != null) {
                // 使用真正的上游单头，不从生产单号反查。
                row.put("productionId", source.productionId().toString());
            }
            if (item && row.containsKey("itemCode") && line.itemId != null) {
                // 套装行引用实际生产子款，不使用父套装编码。
                row.put("itemId", line.itemId.toString());
            }
        }
        return rows;
    }

    /** 查询单头，不为列表生成附件下载链接。 */
    public PageResult<FinishedInspectionVO> page(FinishedInspectionQueryDTO input) {
        var page = search(input, false);
        // 只在当前可见页对制单和配码去重，检验快照及样品行不按编码猜测所属档案。
        return PageUtil.convert2PageResult(page, inspectionRows(page.getRecords(), false).stream()
                .map(FinishedInspectionVO::new).toList());
    }

    /** 页面按权限读取完整快照。 */
    public Map<String, Object> detail(Long id) {
        require("query");
        var doc = find(id, true, false);
        verifySource(doc, false, false, true);
        fillApprovers(List.of(doc));
        design.fill(RESOURCE, List.of(doc));
        // 复用列表的只读关联规则，其他导出、打印及通知路径仍使用原始投影。
        return inspectionRows(List.of(doc), true).getFirst();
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
            permit(!Set.of("resultImages", "criterionId", "criterionVersion", "craftImages", "prenatalImages", "defectImages", "priorBomInspected").contains(field));
            if (Set.of("itemCode", "itemName", "color", "sizeName", "lineQuantity", "availableQty").contains(field)) {
                permit(originField(doc, field));
            } else permit(authorized(field));
        }
        fillApprovers(List.of(doc));
        design.fill(RESOURCE, List.of(doc));
        // 不生成图片临时访问地址。
        return project(doc, detail, false, false);
    }

    /** 导出数据保留当前授权的技术项目，并排除附件和数据库主键。 */
    public FinishedInspectionExcelVO workbook(FinishedInspectionQueryDTO input) {
        boolean grouped = Boolean.TRUE.equals(input.getGroupByMps());
        var docs = search(input, true).getRecords().stream().map(doc -> project(doc, !grouped, false, false)).toList();
        if (grouped) return FinishedInspectionExcelVO.grouped(docs, this::authorized);
        return FinishedInspectionExcelVO.assemble(docs, design.schema(RESOURCE).fields(), this::authorized);
    }

    /** 打印采用原始范围重新查单，复用授权后的动态列和业务字段，无文件主键和临时链接。 */
    @Transactional(readOnly = true)
    public List<com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn> paper(Long id) {
        require("print");
        var doc = inspections.selectOne(visible(false).eq(FinishedInspection::getId, id));
        permit(doc != null);
        fillApprovers(List.of(doc));
        design.fill(RESOURCE, List.of(doc));
        return FinishedInspectionExcelVO.assemble(List.of(project(doc, true, false, false)),
                design.schema(RESOURCE).fields(), this::authorized).columns();
    }

    /** 操作历史只给出已授权检验单的有限摘要。 */
    public List<FinishedInspectionVO.History> history(Long id) {
        require("history");
        permit(authorized("status"));
        var doc = find(id, true, false);
        verifySource(doc, false, false, true);
        return audit.history(doc.id);
    }

    /** 生成固定来源行键和次序，客户端不能新增、删除、替换检验项目。 */
    static FinishedInspectionLine item(List<FinishedInspectionLine> rows, Kind kind, String label, String standard) {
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
            item.bomId = material.bomId();
            item.accessoryFlag = Boolean.TRUE.equals(material.accessoryFlag());
        }
        for (var craft : rows(data.crafts())) {
            item(result, Kind.CRAFT, StringUtils.defaultIfBlank(craft.position(), "工艺"), craft.instruction());
        }
        check(result.size() <= 2000, "检验项目过多，请核对制单技术资料");
        return result;
    }

    /** 尺码名称和编码以已授权款号下的对照表转换，不从其他款号匹配。 */
    private Set<String> sizeKeys(Long itemId, String sizeName) {
        var keys = new HashSet<String>();
        if (StringUtils.isBlank(sizeName)) return keys;
        keys.add(sizeName);
        var query = Wrappers.lambdaQuery(ProductItemSizeEntity.class).eq(ProductItemSizeEntity::getItemId, itemId);
        for (var size : sizes.selectList(query)) {
            if (sizeName.equals(size.getName()) || sizeName.equals(size.getCode())) {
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
            line.negativeTolerance = row.negativeTolerance;
            line.washStandard = row.washStandard;
            line.materialId = row.materialId;
            line.criterionId = row.criterionId;
            line.criterionVersion = row.criterionVersion;
            line.bomId = row.bomId;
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
    private FinishedInspection prepare(Long mpsId, Long lineId, Long sampleId, Long sampleLineId, Long parentId, Integer parentVersion,
                                       LocalDate date, boolean lock) {
        check(date != null, "请填写送检日期");
        permit(authorized("status") && authorized("lineQuantity") && authorized("date"));
        var doc = new FinishedInspection();
        if (parentId != null) {
            permit(authorized("parentId") && authorized("passed") && authorized("inspectionQty"));
            check(mpsId == null && lineId == null && sampleId == null && sampleLineId == null, "复检不能指定其他来源");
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
            sampleId = parent.sampleId;
            sampleLineId = parent.sampleLineId;
            doc.lines = repeat(children(parentId));
        }
        doc.date = date;
        if (sampleId != null || sampleLineId != null) {
            check(mpsId == null && lineId == null && sampleId != null && sampleLineId != null, "请选择唯一来源及其配码");
            permit(sampleAllowed());
            doc.sampleId = sampleId;
            doc.sampleLineId = sampleLineId;
            var sample = samples.verify(doc, lock, true, false);
            if (doc.lines == null) samples.captureGrade(doc, sample.styleId, sizeKeys(sample.styleId, doc.sizeName), lock);
            requireAll(doc.lines);
            var plan = plans.matchFinished(sample.customerId, null, sample.styleId, date);
            if (plan != null) doc.planId = plan.getId();
            return doc;
        }
        permit(productionAllowed() && mps.authorized("quantity"));
        check(mpsId != null && lineId != null, SOURCE);
        var source = mps.get(mpsId, lock);
        var accepted = mps.execution(mpsId, source.productionId, lock);
        var line = mpsLines.selectOne(Wrappers.lambdaQuery(MpsLine.class)
                .eq(MpsLine::getOrderId, mpsId).eq(MpsLine::getId, lineId));
        check(line != null && accepted.stream().anyMatch(row -> row.id.equals(line.id)), SOURCE);
        var owner = production.selectOne(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getPartyId, TradeOrderEntity::getBrandId, TradeOrderEntity::getOrderNo).eq(TradeOrderEntity::getId, source.productionId));
        check(owner != null, SOURCE);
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
        if (doc.lines == null) {
            var keys = sizeKeys(line.itemId, line.sizeName);
            doc.lines = capture(source.productionData, line, keys);
            if (line.setItemId == null && doc.lines.stream().anyMatch(row -> "SIZE".equals(row.kind))) {
                samples.captureGrade(doc, line.itemId, keys, lock);
            }
        }
        requireAll(doc.lines);
        // 只接受生产订单的客户，按当次送检日锁定已发布方案主键。
        permit(fields.canView("productionOrder", "partyId"));
        var plan = plans.matchFinished(owner.getPartyId(), owner.getBrandId(), line.itemId, date);
        if (plan != null) doc.planId = plan.getId();
        return doc;
    }

    /** 预览只读。保存时重新锁定相同来源并复核所有条件。 */
    public Map<String, Object> preview(Long mpsId, Long lineId, Long sampleId, Long sampleLineId, Long parentId, LocalDate date) {
        require(parentId == null ? "add" : "recheck");
        return project(prepare(mpsId, lineId, sampleId, sampleLineId, parentId, null, date, false), true, false, false);
    }

    /** 按正公差的绝对偏差判定部位尺寸，边界计合格。 */
    static boolean measured(FinishedInspectionLine row) {
        check(row.actual != null && row.actual.signum() >= 0, "请填写各部位的有效实测尺寸");
        check(row.washActual == null || row.washActual.signum() >= 0, "洗后实测尺寸不能为负");
        return within(row, row.actual, new BigDecimal(row.standard))
                && (row.washActual == null || row.washStandard == null || within(row, row.washActual, row.washStandard));
    }

    /** 正负公差分别判断，制单没有单独负公差时采用对称公差。 */
    private static boolean within(FinishedInspectionLine row, BigDecimal value, BigDecimal standard) {
        var delta = value.subtract(standard);
        var allowed = delta.signum() < 0 && row.negativeTolerance != null ? row.negativeTolerance : row.tolerance;
        return delta.abs().compareTo(allowed) <= 0;
    }

    /** 固定技术项不能删改。只有补选的项目允许显式移除，删除仍受行字段和原图授权约束。 */
    private void resultRows(FinishedInspection doc, FinishedInspectionDTO input, boolean add) {
        var working = new ArrayList<>(doc.lines);
        var removed = new HashSet<>(rows(input.removedResultIds()));
        if (!removed.isEmpty()) {
            check(doc.parentId == null, "复检必须保留原检验项目");
            check(!add && removed.size() == input.removedResultIds().size(), "请核对要移除的检验项目");
            writable("lines", false);
            writable("criterionId", false);
            writable("resultStatus", false);
            for (var row : doc.lines) {
                if (!removed.remove(row.id)) continue;
                check(Kind.RESULT.name().equals(row.kind), "只能移除补选的检验项目");
                if (StringUtils.isNotBlank(row.resultImages)) writable("resultImages", false);
                if (StringUtils.isNotBlank(row.note)) writable("note", false);
                if (row.majorDefects != null) writable("majorDefects", false);
                if (row.minorDefects != null) writable("minorDefects", false);
                working.remove(row);
            }
            check(removed.isEmpty(), "移除的项目不属于当前检验单");
        }
        var known = new HashSet<String>();
        working.forEach(row -> known.add(row.sourceKey));
        int seq = working.stream().mapToInt(row -> row.seq).max().orElse(0);
        for (var entry : rows(input.lines())) {
            if (entry.criterionId() == null) continue;
            check(doc.parentId == null, "复检不能另加项目");
            writable("lines", add);
            writable("criterionId", add);
            check(entry.id() == null && entry.criterionVersion() != null
                    && entry.sourceKey().equals("RESULT-" + entry.criterionId()) && known.add(entry.sourceKey()),
                    "检验项目重复、缺少版本或来源不符");
            var row = item(working, Kind.RESULT, null, null);
            row.sourceKey = entry.sourceKey();
            row.seq = ++seq;
            row.criterionId = entry.criterionId();
            row.criterionVersion = entry.criterionVersion();
        }
        check(working.size() <= 2000, "检验项目不能超过两千条");
        doc.lines = working;
        verifyResults(working);
    }

    /** 按主键顺序锁定来源项目。仅首次新增带入名称，核验版本后不以当前值刷新历史记录。 */
    void verifyResults(List<FinishedInspectionLine> rows) {
        var results = rows.stream().filter(row -> Kind.RESULT.name().equals(row.kind)).toList();
        if (results.isEmpty()) return;
        permit(authorized("criterionId") && authorized("label") && authorized("resultStatus") && authorized("qualified"));
        var versions = new TreeMap<Long, Integer>();
        for (var row : results) {
            check(row.criterionId != null && row.criterionVersion != null
                    && versions.putIfAbsent(row.criterionId, row.criterionVersion) == null, "检验项目重复或缺少版本，请重新选择");
        }
        // 只需名称。锁内一次核对所有项目及版本，避免逐行读取值域、人员和扩展字段。
        var names = criteria.verifyItems(versions);
        for (var row : results) {
            var name = names.get(row.criterionId);
            check(StringUtils.isNotBlank(name) && (row.label == null || name.equals(row.label)), "检验项目已变化，请重新选择");
            if (row.label == null) row.label = name;
        }
    }

    /** 暂缓判定只能保存草稿。不适用不作为技术不合格。 */
    static boolean resultQualified(String status) {
        check(status != null && Set.of("PASS", "FAIL", "PENDING", "NA").contains(status), "请选择有效的项目判定");
        return "PASS".equals(status) || "NA".equals(status);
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
            if (Kind.RESULT.name().equals(row.kind)) {
                check(incoming.actual() == null && incoming.washActual() == null && incoming.qualified() == null
                        && (incoming.criterionVersion() == null || Objects.equals(row.criterionVersion, incoming.criterionVersion())),
                        "检验项目不接受实测尺寸或直接填写合格值");
                if (incoming.resultStatus() != null) {
                    writable("resultStatus", add);
                    row.resultStatus = incoming.resultStatus();
                }
                if (incoming.resultImages() != null) {
                    writable("resultImages", add);
                    verifyImages(incoming.resultImages(), row.resultImages);
                    row.resultImages = incoming.resultImages();
                }
                row.qualified = resultQualified(row.resultStatus);
            } else {
                check(incoming.criterionId() == null && incoming.criterionVersion() == null && incoming.resultStatus() == null
                        && incoming.resultImages() == null, "固定技术项不接受补选项目数据");
            }
            if (Kind.SIZE.name().equals(row.kind)) {
                check(incoming.qualified() == null, "尺寸结果由系统计算");
                if (incoming.actual() != null) {
                    writable("actual", add);
                    row.actual = incoming.actual();
                }
                if (incoming.washActual() != null) {
                    writable("washActual", add);
                    row.washActual = incoming.washActual();
                }
                row.qualified = measured(row);
            } else if (!Kind.RESULT.name().equals(row.kind)) {
                check(incoming.actual() == null && incoming.washActual() == null, "仅尺寸项目可录入实测值");
                if (incoming.qualified() != null) {
                    writable("qualified", add);
                    row.qualified = incoming.qualified();
                }
                check(row.qualified != null, "请判定用料和工艺检查结果");
            }
            if (incoming.craftPosition() != null || incoming.craftImages() != null) {
                check(Kind.CRAFT.name().equals(row.kind), "仅工艺项目可填写部位及工艺图");
                if (incoming.craftPosition() != null) {
                    writable("craftPosition", add);
                    row.craftPosition = incoming.craftPosition().strip();
                }
                if (incoming.craftImages() != null) {
                    writable("craftImages", add);
                    verifyImages(incoming.craftImages(), row.craftImages);
                    row.craftImages = incoming.craftImages();
                }
            }
            if (incoming.bomInspected() != null) {
                check(Kind.MATERIAL.name().equals(row.kind), "仅用料项目可登记用料检查状态");
                writable("bomInspected", add);
                row.bomInspected = incoming.bomInspected();
            }
            if (incoming.minorDefects() != null) {
                writable("minorDefects", add);
                row.minorDefects = incoming.minorDefects().intValueExact();
            }
            if (incoming.majorDefects() != null) {
                writable("majorDefects", add);
                row.majorDefects = incoming.majorDefects().intValueExact();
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
        // 同一件可有多个缺陷。登记单头总数时，不能少于项目中已逐项登记的数量。
        long minor = doc.lines.stream().mapToLong(row -> Objects.requireNonNullElse(row.minorDefects, 0)).sum();
        long major = doc.lines.stream().mapToLong(row -> Objects.requireNonNullElse(row.majorDefects, 0)).sum();
        check(doc.minorQty == null || doc.minorQty >= minor, "轻微缺陷总数不能小于明细合计");
        check(doc.majorQty == null || doc.majorQty >= major, "严重缺陷总数不能小于明细合计");
        doc.goodQty = doc.inspectionQty - doc.badQty;
        doc.pendingResult = doc.lines.stream().anyMatch(row -> "PENDING".equals(row.resultStatus));
        boolean failed = doc.badQty > 0 || doc.lines.stream()
                .anyMatch(row -> !"PENDING".equals(row.resultStatus) && !Boolean.TRUE.equals(row.qualified));
        doc.passed = !failed && !doc.pendingResult;
        check(!failed || StringUtils.isNotBlank(doc.defect), "不合格时请填写缺陷说明");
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
        if (input.inspectionStage() != null) {
            writable("inspectionStage", add);
            doc.inspectionStage = input.inspectionStage();
        }
        if (input.minorQty() != null) {
            writable("minorQty", add);
            doc.minorQty = input.minorQty().intValueExact();
        }
        if (input.majorQty() != null) {
            writable("majorQty", add);
            doc.majorQty = input.majorQty().intValueExact();
        }
        if (input.remark() != null) {
            writable("remark", add);
            doc.remark = input.remark().strip();
        }
        if (input.defect() != null) {
            writable("defect", add);
            doc.defect = input.defect().strip();
        }
        if (input.prenatalImages() != null) {
            writable("prenatalImages", add);
            verifyImages(input.prenatalImages(), doc.prenatalImages);
            doc.prenatalImages = input.prenatalImages();
        }
        if (input.defectImages() != null) {
            writable("defectImages", add);
            verifyImages(input.defectImages(), doc.defectImages);
            doc.defectImages = input.defectImages();
        }
        resultRows(doc, input, add);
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
        var query = bySource(Wrappers.lambdaQuery(FinishedInspection.class).select(FinishedInspection::getBatchQty), doc)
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
        check(sameSource(parent, doc), "原检验单来源与复检不符");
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
                || !Objects.equals(before.inspectionStage, after.inspectionStage)
                || !Objects.equals(before.minorQty, after.minorQty)
                || !Objects.equals(before.majorQty, after.majorQty)
                || !StringUtils.equals(StringUtils.trimToEmpty(before.remark), StringUtils.trimToEmpty(after.remark))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.defect), StringUtils.trimToEmpty(after.defect))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.prenatalImages), StringUtils.trimToEmpty(after.prenatalImages))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.defectImages), StringUtils.trimToEmpty(after.defectImages));
    }

    /** 比较实测时忽略小数位补零，防止无变化时刷新行版本。 */
    static boolean lineChanged(FinishedInspectionLine before, FinishedInspectionLine after) {
        return !Objects.equals(before.qualified, after.qualified)
                || !Objects.equals(before.resultStatus, after.resultStatus)
                || !StringUtils.equals(StringUtils.trimToEmpty(before.resultImages), StringUtils.trimToEmpty(after.resultImages))
                || !Objects.equals(before.bomInspected, after.bomInspected)
                || !StringUtils.equals(StringUtils.trimToEmpty(before.craftPosition), StringUtils.trimToEmpty(after.craftPosition))
                || !StringUtils.equals(StringUtils.trimToEmpty(before.craftImages), StringUtils.trimToEmpty(after.craftImages))
                || !Objects.equals(before.minorDefects, after.minorDefects)
                || !Objects.equals(before.majorDefects, after.majorDefects)
                || Objects.compare(before.washActual, after.washActual, Comparator.nullsFirst(BigDecimal::compareTo)) != 0
                || !StringUtils.equals(StringUtils.trimToEmpty(before.note), StringUtils.trimToEmpty(after.note))
                || Objects.compare(before.actual, after.actual, Comparator.nullsFirst(BigDecimal::compareTo)) != 0;
    }

    /** 检验项目由单头锁保护，明细扩展值只绑定后端行键。 */
    private boolean saveRows(FinishedInspection doc, List<FinishedInspectionLine> original, boolean add) {
        var before = doc.lines.stream().map(FinishedInspectionLine::getId).toList();
        var existing = rows(original).stream().collect(Collectors.toMap(FinishedInspectionLine::getId, row -> row));
        var removed = new HashSet<>(existing.keySet());
        before.forEach(removed::remove);
        for (Long id : removed) {
            var previous = existing.get(id);
            check(Kind.RESULT.name().equals(previous.kind), "不可移除固定技术项目");
            // 删除后释放活动来源键，原项目主键和判定仍保留作审计。
            check(lines.update(null, Wrappers.lambdaUpdate(FinishedInspectionLine.class)
                    .eq(FinishedInspectionLine::getId, id).eq(FinishedInspectionLine::getInspectionId, doc.id)
                    .eq(FinishedInspectionLine::getVersion, previous.version)
                    .set(FinishedInspectionLine::getSourceKey, "REMOVED-" + id)
                    .set(FinishedInspectionLine::getDeleted, true)
                    .set(FinishedInspectionLine::getUpdateBy, RequestUtil.getRequestUserId())
                    .set(FinishedInspectionLine::getUpdateTime, DateUtil.now())
                    .set(FinishedInspectionLine::getVersion, previous.version + 1)) == 1, STALE);
        }
        boolean changed = !removed.isEmpty();
        for (var row : doc.lines) {
            if (row.id == null) {
                changed = true;
                row.id = ids.nextLongId();
                row.inspectionId = doc.id;
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row) == 1, STALE);
            } else if (lineChanged(existing.get(row.id), row)) {
                changed = true;
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(lines.update(row, Wrappers.lambdaUpdate(FinishedInspectionLine.class)
                        .eq(FinishedInspectionLine::getId, row.id)
                        .eq(FinishedInspectionLine::getInspectionId, doc.id)) == 1, STALE);
            }
        }
        var after = doc.lines.stream().map(FinishedInspectionLine::getId).toList();
        boolean dynamic = add ? design.saveRows(RESOURCE, doc.id, "lines", doc.lines, before, after, true)
                : design.saveRowChanges(RESOURCE, doc.id, "lines", doc.lines, before, after, removed);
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
                writable(input.sampleId() == null ? "mpsId" : "sampleId", true);
                writable(input.sampleId() == null ? "mpsLineId" : "sampleLineId", true);
            }
            doc = prepare(input.mpsId(), input.mpsLineId(), input.sampleId(), input.sampleLineId(),
                    input.parentId(), input.parentVersion(), input.date(), true);
            // 预览中的版本只用于并发校验，保存的方案始终来自服务端匹配。
            check(input.mpsVersion() == null || input.mpsVersion().equals(doc.mpsVersion), "制单已变化，请重新预览");
            check(Objects.equals(input.sampleVersion(), doc.sampleVersion), "样品单已变化，请重新预览");
            check(Objects.equals(input.gradeVersion(), doc.gradeVersion), "分码尺寸已变化，请重新预览");
            if (input.expectedPlanId() != null) {
                permit(authorized("planId"));
                check((input.mpsVersion() != null || input.sampleVersion() != null) && input.expectedPlanId().equals(doc.planId == null ? 0L : doc.planId),
                        "方案已变化，请重新预览");
            }
            initialize(doc);
        } else {
            check(input.mpsId() == null && input.mpsLineId() == null && input.date() == null
                    && input.sampleId() == null && input.sampleLineId() == null && input.sampleVersion() == null
                    && input.gradeVersion() == null && input.mpsVersion() == null && input.expectedPlanId() == null,
                    "来源、配码、方案和送检日不可修改");
            doc = locked(input.id(), true);
            permit(originField(doc, "lineQuantity"));
            check(Status.DRAFT.name().equals(doc.status) && doc.version.equals(input.version()), STALE);
            BeanUtils.copyProperties(doc, before);
            before.lines = children(doc.id);
            doc.lines = before.lines.stream().map(original -> {
                // 拷贝固定项目，避免动态值和实测修改同时污染原值。
                var copy = new FinishedInspectionLine();
                BeanUtils.copyProperties(original, copy);
                return copy;
            }).toList();
            if (input.lines() != null || input.removedResultIds() != null || input.minorQty() != null || input.majorQty() != null) requireAll(doc.lines);
            // 修改总数时要能核对对应明细，反向修改也不能通过反复试填猜测隐藏总数。
            if (!doc.lines.isEmpty()) {
                if (input.minorQty() != null) permit(authorized("minorDefects"));
                if (input.majorQty() != null) permit(authorized("majorDefects"));
                if (input.lines() != null && doc.minorQty != null
                        && input.lines().stream().anyMatch(row -> row.minorDefects() != null)) permit(authorized("minorQty"));
                if (input.lines() != null && doc.majorQty != null
                        && input.lines().stream().anyMatch(row -> row.majorDefects() != null)) permit(authorized("majorQty"));
            }
        }
        patch(doc, input, add);
        verifyParent(doc);
        if (add) doc.number = numbers.generateOrderNo(BizOrderTypeEnum.FINISHED_INSPECTION);
        design.validateRequired(RESOURCE, doc, add ? null : before);
        RequestUtil.verifyCurrentSession();
        if (add) persist(doc, null);
        boolean changedRows = (add || input.lines() != null || input.removedResultIds() != null) && saveRows(doc, before.lines, add);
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
            permit(authorized("passed") && authorized("inspectionQty") && originField(doc, "lineQuantity") && authorized("batchQty"));
            verifyParent(doc);
            doc.lines = children(doc.id);
            requireAll(doc.lines);
            verifyResults(doc.lines);
            check(doc.lines.stream().noneMatch(row -> "PENDING".equals(row.resultStatus)), "请先完成待确认项目的判定");
            // 不能在审核时默默改写已保存的实测结论。
            for (var line : doc.lines) {
                if (Kind.SIZE.name().equals(line.kind)) check(Objects.equals(line.qualified, measured(line)), STALE);
                if (Kind.RESULT.name().equals(line.kind)) check(Objects.equals(line.qualified, resultQualified(line.resultStatus)), STALE);
            }
            var passed = doc.passed;
            var goodQty = doc.goodQty;
            calculate(doc);
            check(Objects.equals(passed, doc.passed) && Objects.equals(goodQty, doc.goodQty), STALE);
        } else {
            noSuccessor(doc.id);
        }
        if (approve) {
            doc.approvedBy = RequestUtil.getRequestUserId();
            check(doc.approvedBy != null && doc.approvedBy > 0, "请核对审核人身份");
            doc.approvedName = null;
            doc.approvedAt = DateUtil.now();
        } else {
            doc.approvedName = null;
            doc.approvedBy = null;
            doc.approvedAt = null;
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
            verifySource(doc, false, true, false);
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
                    .select(FinishedInspectionLine::getInspectionId, FinishedInspectionLine::getKind, FinishedInspectionLine::getSourceKey,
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
        return granted(PREFIX + "query") && granted(PREFIX + "update") && authorized("status")
                && (productionAllowed() || sampleAllowed());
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
