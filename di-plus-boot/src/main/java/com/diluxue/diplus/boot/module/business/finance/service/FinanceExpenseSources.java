package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.*;

/**
 * 异常费用原始凭据。来源只做追溯，不能由此改变采购、外协、库存或会计余额。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class FinanceExpenseSources {
    /** 供应商关联采购，工厂关联外协。不能凭相同数字主键跨单据类别引用。 */
    private static final List<String> LINKS = List.of("fabricPurchaseId", "accessoryPurchaseId", "processId", "processInId");
    /** 两个独立的凭据图片位，使用文件管理的财务专用目录。 */
    static final List<String> IMAGES = List.of("imageFileId1", "imageFileId2");
    /** 前端和后端均要求文件小于 10 MiB。 */
    static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    /** 查询候选单号上限。 */
    private static final int LIMIT = 100;
    /** 仅在保存和生效事务内申请来源共享锁。 */
    private static final String SHARE = "FOR SHARE";
    private final FieldAccess fields;
    private final TradeOrderDao orders;
    private final CooperationDocumentDao cooperation;
    private final CooperationReferences references;
    private final DataScopeOperations scopes;
    private final FileService files;

    /** 标记独有字段，不参与通用必填校验。 */
    public static boolean extra(String key) {
        return LINKS.contains(key) || IMAGES.contains(key);
    }

    /** 仅允许当前档案身份对应的真实来源。 */
    static boolean applicable(String key, String type) {
        return switch (key) {
            case "fabricPurchaseId", "accessoryPurchaseId" -> "SUPPLIER".equals(type);
            case "processId", "processInId" -> "FACTORY".equals(type);
            default -> false;
        };
    }

    /** 核对业务查询权、单号、状态、往来身份和必要的上游关联字段。 */
    boolean visible(String key) {
        if (IMAGES.contains(key)) return true;
        if (!LINKS.contains(key)) return false;
        if (key.endsWith("PurchaseId")) {
            var kind = purchase(key);
            return granted("order:" + kind.resource.toLowerCase(Locale.ROOT) + ":query")
                    && see(kind.resource, "orderNo", "status", "partyId");
        }
        var process = CooperationKind.process;
        var receipt = CooperationKind.processin;
        return granted(process.permission + "query") && see(process.resource, "number", "status", "factoryId")
                && ("processId".equals(key) || granted(receipt.permission + "query")
                    && see(receipt.resource, "number", "status", "sourceId", "warehouseId")
                    && granted("basic:warehouse:query") && see("basicWarehouse", "code", "name"));
    }

    /** 待显示的列需全部授权，避免用候选或关联状态反推数据。 */
    private boolean see(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 采购模块为两个独立的授权入口。 */
    private static OrderKind purchase(String key) {
        return "fabricPurchaseId".equals(key) ? OrderKind.FABRIC_PURCHASE : OrderKind.ACCESSORY_PURCHASE;
    }

    /** 统一在服务端核验真实往来对象，外协入库必须能回溯同一外协加工单。 */
    private record Source(Long id, String number, Long partnerId, Long processId) {}

    /** 查询参数限于服务端白名单。指定主键批量回显，未指定时按可见单号检索候选。 */
    private record Search(String key, Set<Long> ids, Long partner, Long process, String keyword, boolean lock,
                          boolean historical, boolean retained) {
        /** 默认搜索不允许已结案采购单成为新的费用来源。 */
        private Search(String key, Set<Long> ids, Long partner, Long process, String keyword, boolean lock, boolean historical) {
            this(key, ids, partner, process, keyword, lock, historical, false);
        }
    }

    /** 同类型、授权范围内的采购原单，新引用仅接受已审核及已财审单。 */
    private List<Source> purchases(Search search) {
        var kind = purchase(search.key);
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getPartyId, TradeOrderEntity::getOrderNo)
                .eq(TradeOrderEntity::getKind, kind.name())
                .in(search.ids != null, TradeOrderEntity::getId, search.ids)
                .eq(search.partner != null, TradeOrderEntity::getPartyId, search.partner)
                .in(!search.historical, TradeOrderEntity::getStatus, search.retained
                        ? List.of("APPROVED", "FINANCED", "CLOSED") : List.of("APPROVED", "FINANCED"))
                .like(search.keyword != null, TradeOrderEntity::getOrderNo, search.keyword)
                .orderByDesc(TradeOrderEntity::getId);
        scopes.query(q, kind.scope, TradeOrderEntity::getDepartmentId);
        q.last(search.lock, SHARE);
        var docs = search.ids != null ? orders.selectList(q) : orders.selectPage(new Page<>(1, LIMIT, false), q).getRecords();
        return docs.stream().map(d -> new Source(d.getId(), d.getOrderNo(), d.getPartyId(), null)).toList();
    }

    /** 按外协加工单本身的权限查询，不接受由页面回传的工厂名称作为匹配依据。 */
    private List<Source> processes(Search search) {
        var kind = CooperationKind.process;
        var q = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getFactoryId)
                .eq(CooperationDocument::getKind, kind.name())
                .in(search.ids != null, CooperationDocument::getId, search.ids)
                .eq(search.partner != null, CooperationDocument::getFactoryId, search.partner)
                .eq(!search.historical, CooperationDocument::getStatus, "APPROVED")
                .like(search.keyword != null, CooperationDocument::getNumber, search.keyword)
                .orderByDesc(CooperationDocument::getId);
        scopes.query(q, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy);
        q.last(search.lock, SHARE);
        var docs = search.ids != null ? cooperation.selectList(q) : cooperation.selectPage(new Page<>(1, LIMIT, false), q).getRecords();
        return docs.stream().map(d -> new Source(d.id, d.number, d.factoryId, d.id)).toList();
    }

    /** 入库单与原加工单双重范围校验，按可见仓库过滤。游标扫描防止前百条不匹配阻塞后续候选。 */
    private List<Source> receipts(Search search) {
        var kind = CooperationKind.processin;
        var result = new ArrayList<Source>();
        Long cursor = null;
        do {
            var q = Wrappers.lambdaQuery(CooperationDocument.class)
                    .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getSourceId,
                            CooperationDocument::getWarehouseId)
                    .eq(CooperationDocument::getKind, kind.name())
                    .in(search.ids != null, CooperationDocument::getId, search.ids)
                    .eq(search.process != null, CooperationDocument::getSourceId, search.process)
                    .eq(!search.historical, CooperationDocument::getStatus, "POSTED")
                    .like(search.keyword != null, CooperationDocument::getNumber, search.keyword)
                    .lt(cursor != null, CooperationDocument::getId, cursor).orderByDesc(CooperationDocument::getId);
            scopes.query(q, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy);
            q.last(search.lock, SHARE);
            var docs = search.ids != null ? cooperation.selectList(q) : cooperation.selectPage(new Page<>(1, LIMIT, false), q).getRecords();
            if (docs.isEmpty()) break;
            var ids = docs.stream().map(d -> d.sourceId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!ids.isEmpty()) {
                var parents = processes(new Search("processId", ids, search.partner, null, null, search.lock, search.historical))
                        .stream().collect(Collectors.toMap(Source::id, d -> d));
                for (var doc : docs) {
                    var parent = parents.get(doc.sourceId);
                    if (parent == null || !references.canSeeWarehouse(doc.warehouseId)) continue;
                    result.add(new Source(doc.id, doc.number, parent.partnerId, parent.id));
                    if (search.ids == null && result.size() == LIMIT) return result;
                }
            }
            if (search.ids != null || docs.size() < LIMIT) break;
            cursor = docs.getLast().id;
        } while (true);
        return result;
    }

    /** 属于其他模块或失去来源查询权限时，候选和导出均不提供业务标识。 */
    private List<Source> lookup(Search search) {
        if (search.ids != null && search.ids.isEmpty() || !LINKS.contains(search.key) || !visible(search.key)) return List.of();
        return switch (search.key) {
            case "processInId" -> receipts(search);
            case "processId" -> processes(search);
            default -> purchases(search);
        };
    }

    /** 交互式选择和导入使用同一组约束，当前选中项不能绕过授权。 */
    List<SelectOptionVO> options(String key, String type, Long partner, Long process, String keyword, Long selected) {
        permit(partner != null && applicable(key, type) && visible(key));
        var result = new ArrayList<>(lookup(new Search(key, null, partner, process, StringUtils.trimToNull(keyword), false, false)));
        if (selected != null && result.stream().noneMatch(row -> row.id.equals(selected))) {
            result.addAll(lookup(new Search(key, Set.of(selected), partner, process, null, false, false)));
        }
        return result.stream().map(row -> new SelectOptionVO(row.id, row.number)).toList();
    }

    /** 可选单头引用完整性。旧单无来源时仍按原业务保存。 */
    static void validateIdentity(FinanceDocument doc) {
        check(doc.fabricPurchaseId == null || doc.accessoryPurchaseId == null, "面料采购与辅料采购只能关联一张");
        for (var key : LINKS) {
            if (new BeanWrapperImpl(doc).getPropertyValue(key) != null) {
                check(applicable(key, doc.partnerType), "来源单据与当前往来类型不符，请先清空原来源");
            }
        }
    }

    /** 校验原单身份、授权、已审核状态及入库上游；有效来源锁持续到原单事务结束。 */
    void verify(FinanceDocument doc, boolean active, FinanceDocument old) {
        validateIdentity(doc);
        var bean = new BeanWrapperImpl(doc);
        for (var key : LINKS) {
            Long id = (Long) bean.getPropertyValue(key);
            if (id == null) continue;
            permit(fields.canView(FinanceKind.payableexpense.resource, key));
            // 已挂接的采购单结案后允许原引用继续过账；不能借编辑草稿换成另一张已结案单。
            boolean retained = old != null && id.equals(new BeanWrapperImpl(old).getPropertyValue(key));
            var result = lookup(new Search(key, Set.of(id), doc.partnerId, doc.processId, null, active, !active, retained));
            check(result.size() == 1, "来源单据不可用，请核对往来单位、单据状态、加工单和授权范围");
        }
    }

    /** 每个图片位和草稿归属都由后端生成路径，禁止用其他模块的受保护文件替代。 */
    static String slot(String key, Long documentId) {
        permit(IMAGES.contains(key));
        return key + "-" + (documentId == null ? "new" : documentId);
    }

    /** 目录、图片位、文件类型及大小均须正确，已绑定的图片只跟随原单访问。 */
    static boolean image(FileVO file, String key, Long documentId) {
        String path = file.getFileKey();
        if (!FileFolderTypeEnum.FINANCE_EXPENSE.equalsValue(file.getFolderType()) || !FileFolderTypeEnum.isFinanceExpenseKey(path)
                || file.getFileSize() == null || file.getFileSize() <= 0 || file.getFileSize() >= MAX_IMAGE_BYTES
                || !StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp")) return false;
        String folder = FileFolderTypeEnum.FINANCE_EXPENSE.getFolder();
        return path.startsWith(folder + slot(key, documentId) + "/")
                || file.getBusinessId() != null && file.getBusinessId().equals(documentId)
                && path.startsWith(folder + slot(key, null) + "/");
    }

    /** 输出图片展示必需的元数据，不暴露文件路径、直链、所属业务主键和人员信息。 */
    public static FileVO metadata(FileVO file) {
        var safe = new FileVO();
        safe.setId(file.getId());
        safe.setFileName(file.getFileName());
        safe.setFileType(file.getFileType());
        safe.setFileSize(file.getFileSize());
        return safe;
    }

    /** 新增、替换仅接受当前用户从本单同一图片位上传的未绑定凭据，查询文件管理不能代替。 */
    void verifyUploads(FinanceDocument doc, FinanceDocument old) {
        var current = new BeanWrapperImpl(doc);
        for (var key : IMAGES) {
            var id = (Long) current.getPropertyValue(key);
            if (id == null || old != null && id.equals(new BeanWrapperImpl(old).getPropertyValue(key))) continue;
            permit(granted("support:file:upload"));
            var data = files.getFileListByIds(List.of(id));
            permit(data.size() == 1 && image(data.getFirst(), key, old == null ? null : old.id)
                    && data.getFirst().getBusinessId() == null
                    && RequestUtil.getRequestUserId() != null && RequestUtil.getRequestUserId().equals(data.getFirst().getCreateBy()));
        }
    }

    /** 单据保存事务内一次性认领文件，替换后的旧文件也不能被其他单据重新绑定。 */
    void bindUploads(FinanceDocument doc, FinanceDocument old) {
        for (var key : IMAGES) {
            var id = (Long) new BeanWrapperImpl(doc).getPropertyValue(key);
            if (id == null || old != null && id.equals(new BeanWrapperImpl(old).getPropertyValue(key))) continue;
            permit(files.lambdaUpdate().eq(FileEntity::getId, id)
                    .eq(FileEntity::getFolderType, FileFolderTypeEnum.FINANCE_EXPENSE.getValue())
                    .eq(FileEntity::getCreateBy, RequestUtil.getRequestUserId())
                    .isNull(FileEntity::getBusinessId).set(FileEntity::getBusinessId, doc.id).update());
        }
    }

    /** 导入按当前可绑定的唯一文件名或准确单号匹配，绝不将 Excel 文本作为任意系统主键。 */
    String resolve(String key, String text, Map<String,String> values) {
        if (IMAGES.contains(key)) {
            if (!granted("support:file:upload") || RequestUtil.getRequestUserId() == null) return null;
            var candidates = files.lambdaQuery().select(FileEntity::getId)
                    .eq(FileEntity::getFolderType, FileFolderTypeEnum.FINANCE_EXPENSE.getValue())
                    .likeRight(FileEntity::getFileKey, FileFolderTypeEnum.FINANCE_EXPENSE.getFolder() + slot(key, null) + "/")
                    .isNull(FileEntity::getBusinessId)
                    .gt(FileEntity::getFileSize, 0).lt(FileEntity::getFileSize, MAX_IMAGE_BYTES)
                    .eq(FileEntity::getFileName, text)
                    .eq(FileEntity::getCreateBy, RequestUtil.getRequestUserId())
                    .in(FileEntity::getFileType, "jpg", "jpeg", "png", "webp", "JPG", "JPEG", "PNG", "WEBP")
                    .page(new Page<>(1, 2, false)).getRecords();
            return candidates.size() == 1 ? candidates.getFirst().getId().toString() : null;
        }
        if (values.get("partnerId") == null || !applicable(key, values.get("partnerType")) || !visible(key)) return null;
        Long process = values.get("processId") == null ? null : Long.valueOf(values.get("processId"));
        var rows = lookup(new Search(key, null, Long.valueOf(values.get("partnerId")), process, text, false, false))
                .stream().filter(d -> text.equals(d.number)).toList();
        return rows.size() == 1 ? rows.getFirst().id.toString() : null;
    }

    /** 批量回显授权单号、图片。来源不可见时同时去掉主键和标签，通知严格拒绝缺失映射。 */
    void project(List<FinanceDocument> docs, Map<Long,Map<String,Object>> output, boolean strict, boolean detail) {
        String resource = FinanceKind.valueOf(docs.getFirst().kind).resource;
        for (String key : LINKS) {
            if (!FinanceKind.payableexpense.resource.equals(resource) || !fields.canView(resource, key)) continue;
            var ids = ids(docs, key);
            if (ids.isEmpty()) continue;
            var byId = lookup(new Search(key, ids, null, null, null, false, true)).stream()
                    .collect(Collectors.toMap(Source::id, row -> row));
            for (var doc : docs) {
                var id = (Long) new BeanWrapperImpl(doc).getPropertyValue(key);
                if (id == null) continue;
                var row = byId.get(id);
                var out = output.get(doc.id);
                boolean valid = row != null && applicable(key, doc.partnerType) && doc.partnerId.equals(row.partnerId)
                        && out.containsKey("partnerId") && (!"processInId".equals(key) || doc.processId == null || doc.processId.equals(row.processId));
                if (strict) permit(valid);
                if (!valid) continue;
                out.put(key, id.toString());
                out.put(key.substring(0, key.length() - 2) + "Name", row.number);
            }
        }
        // 受控图片不属于对外通知可用字段，文件标识和名称一并排除。
        if (strict) return;
        for (var key : IMAGES) {
            if (!fields.canView(resource, key)) continue;
            var ids = ids(docs, key);
            if (ids.isEmpty()) continue;
            var byId = files.getFileListByIds(List.copyOf(ids)).stream()
                    .collect(Collectors.toMap(FileVO::getId, file -> file));
            for (var doc : docs) {
                var id = (Long) new BeanWrapperImpl(doc).getPropertyValue(key);
                if (id == null) continue;
                var file = byId.get(id);
                boolean valid = file != null && doc.id.equals(file.getBusinessId()) && image(file, key, doc.id);
                if (!valid) continue;
                var out = output.get(doc.id);
                out.put(key, id.toString());
                out.put("imageFileName" + key.charAt(key.length() - 1), file.getFileName());
                if (detail) {
                    // 仅暴露预览必须的文件元数据。
                    out.put("imageFile" + key.charAt(key.length() - 1), metadata(file));
                }
            }
        }
    }

    /** 仅查询非空的实际来源主键，避免未选择时意外查全表。 */
    private Set<Long> ids(List<FinanceDocument> docs, String key) {
        return docs.stream().map(doc -> (Long) new BeanWrapperImpl(doc).getPropertyValue(key))
                .filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
