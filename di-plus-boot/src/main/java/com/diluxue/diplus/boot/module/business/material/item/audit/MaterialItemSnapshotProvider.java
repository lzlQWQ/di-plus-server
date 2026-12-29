package com.diluxue.diplus.boot.module.business.material.item.audit;

import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.aop.MaterialItemAuditAccess;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

/** 面辅料变更快照及日志读取边界。字段权限以各次请求的有效授权为准。 */
@Component
@RequiredArgsConstructor
public class MaterialItemSnapshotProvider implements DataChangeLogSnapshotProvider, MaterialItemAuditAccess {
    private static final String ITEM = "materialItem";
    private final MaterialItemDetails details;
    private static final Map<String, String> PERMISSIONS = Map.of(
            "specs", "specifications", "elements", "composition", "imageNotes", "imageIds", "attachmentNotes", "attachmentIds");
    private static final Map<String, String> LABELS = Map.of(
            "specs", "规格明细", "elements", "成分明细", "imageNotes", "图片说明", "attachmentNotes", "附件说明");
    private final MaterialItemDao dao;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.material.item.dao.MaterialBarcodeDao barcodes;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemLinks links;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess access;
    @jakarta.annotation.Resource
    private PartnerArchiveService partnerArchives;
    private final ObjectMapper mapper;
    @jakarta.annotation.Resource
    private BasicLocationDao locations;

    /** 执行流程：仅匹配面辅料主档业务编码。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE;
    }

    /** 执行流程：校验查询权 -> 解析当前用户角色与个人的面辅料范围。 */
    @Override
    public ResolvedDataScope accessoryScope() {
        return StpAdminUtil.hasPermission("material:accessory:query")
                ? resolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY) : null;
    }

    @Override
    public ResolvedDataScope readScope() {
        return StpAdminUtil.hasPermission("material:item:query")
                ? resolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM) : null;
    }

    /** 执行流程：按行范围查询 -> 限定登记的业务属性 -> 明细逐行比较，文件只记录关联 ID 与业务说明。 */
    @Override
    public Object snapshot(Long id) {
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getId, id);
        MaterialItemEntity row = dao.selectOne(scopes.query(query.eq(MaterialItemEntity::getAccessoryFlag, MaterialArchive.current().accessory()), MaterialArchive.current().scope, MaterialItemEntity::getDepartmentId));
        if (row == null) {
            return null;
        }
        Map<String, String> result = new LinkedHashMap<>();
        BeanWrapperImpl bean = new BeanWrapperImpl(row);
        for (FieldAccess.Definition field : access.catalog()) {
            String key = field.fieldCode();
            if (!ITEM.equals(field.resourceCode()) || !bean.isReadableProperty(key)
                    || (!field.editable() && !"code".equals(key))) continue;
            Object value = bean.getPropertyValue(key);
            if (value instanceof Boolean flag) result.put(key, flag ? "是" : "否");
            else if (value != null) result.put(key, value.toString());
        }
        // 历史记录只记发码数量与合并动作，不泄露条码、合并目标主键或跨范围数据。
        if (row.getChangeState() != null) result.put("changeState", row.getChangeState());
        if (row.getMergedIntoId() != null) result.put("mergedIntoId", "已合并");
        if (barcodes != null) {
            var count = barcodes.selectCount(Wrappers.lambdaQuery(
                    com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialBarcodeEntity.class)
                    .eq(com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialBarcodeEntity::getMaterialId, id));
            if (count > 0) result.put("barcodes", count + " 个");
        }
        var customers = links.customerIds(id);
        if (!customers.isEmpty()) result.put("customerIds", String.join(",", customers));
        if (row.getSupplierId() != null) result.put("supplierName", "档案 · " + row.getSupplierName() + "#" + row.getSupplierId());
        var data = details.read(row);
        lines(result, "specs", data.getSpecs().stream().map(e -> join(e.getCode(), e.getName(), e.getRemark())).toList());
        lines(result, "units", data.getUnits().stream().map(e -> join(e.getUnitId(), e.getPurchaseQty(), e.getUnitQty(), e.getRemark())).toList());
        lines(result, "seasons", data.getSeasons().stream().map(e -> join(e.getYearId(), e.getSeasonId())).toList());
        lines(result, "elements", data.getElements().stream().map(e -> join(e.getLevelName(), e.getName(),
                e.getNameEn(), e.getRatio() + "%", e.getRemark())).toList());
        lines(result, "attributes", data.getAttributes().stream().map(e -> join(e.getName(), e.getValueText())).toList());
        lines(result, "risks", data.getRisks().stream().map(e -> join(e.getRiskType(), e.getContent(),
                e.getAdvice(), e.getRemark())).toList());
        lines(result, "imageNotes", data.getImageNotes().stream().map(e -> join(e.getFileId(), e.getName(),
                e.getRemark(), e.getNote(), e.getPortrait() ? "竖版" : "横版")).toList());
        lines(result, "attachmentNotes", data.getAttachmentNotes().stream().map(e -> join(e.getFileId(),
                e.getName(), e.getRemark(), e.getNote(), e.getPortrait() ? "竖版" : "横版")).toList());
        // 以关系行主键匹配前后值，库位移动后的可见性在读取历史时重算。
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, RequestUtil.getRequestUserId(), List.of());
        for (var entry : dao.selectLocations(List.of(id), all)) {
            result.put("locations_" + entry.getId(), mapper.createObjectNode()
                    .put("locationId", entry.getLocationId()).put("name", entry.getLocationName())
                    .put("spec", entry.getSpecName()).put("color", entry.getColorCode()).toString());
        }
        return result;
    }

    /** 固定每列的位置，避免仅切换了备注与方案时丢失差异。 */
    private static String join(Object... values) {
        return java.util.Arrays.stream(values).map(value -> value == null ? "—" : value.toString())
                .collect(java.util.stream.Collectors.joining(" ｜ "));
    }

    private static void lines(Map<String, String> result, String group, List<String> rows) {
        for (int index = 0; index < rows.size(); index++) result.put(group + "_" + (index + 1), rows.get(index));
    }

    private static String permission(String field) {
        String group = field.split("_", 2)[0];
        return PERMISSIONS.getOrDefault(group, group);
    }

    /** 执行流程：隐藏原始快照 -> 按读者当前查看权过滤 -> 补齐中文名称。 */
    @Override
    public void filter(DataChangeLogVO row) {
        var archive = MaterialArchive.of(dao.accessory(row.getTargetDataId()));
        String resource = archive.resource;
        row.setChangeSummary(row.getOperation());
        row.setTargetDataName(null);
        String snapshot = row.getAfterData() == null ? row.getBeforeData() : row.getAfterData();
        if (snapshot != null && access.canView(resource, "code")) {
            try {
                row.setTargetDataName(mapper.readTree(snapshot).path("code").asText(null));
            } catch (java.io.IOException ignored) {
                // 旧快照截断时仍可按 ID 定位，禁止将解析错误或原始 JSON 返回给查询者。
                row.setTargetDataName(null);
            }
        }
        row.setBeforeData(null);
        row.setAfterData(null);
        row.setExtensionData(null);
        if (!StpAdminUtil.hasPermission("support:dataChangeLog:detail")) {
            row.setChangeDetail(null);
            return;
        }
        var detail = row.getChangeDetail();
        if (detail != null && detail.getFields() != null) {
            var visible = detail.getFields().stream()
                    .filter(change -> {
                        if (!change.getField().startsWith("locations_")) return true;
                        if (!MaterialItemDetails.canListLocations(access, archive)) return false;
                        change.setBefore(locationLabel(change.getBefore(), resource));
                        change.setAfter(locationLabel(change.getAfter(), resource));
                        change.setField("locations");
                        return !java.util.Objects.equals(change.getBefore(), change.getAfter());
                    })
                    .filter(change -> !"changeName".equals(change.getField()) || access.canView(resource, "name"))
                    .filter(change -> !"changeCategoryId".equals(change.getField()) || access.canView(resource, "categoryId")
                            && StpAdminUtil.hasPermission("material:category:query") && access.canView("materialCategory", "name"))
                    .filter(change -> !"barcodes".equals(change.getField()) || access.canView(resource, "colors")
                            && access.canView(resource, "specifications"))
                    .filter(change -> !"supplierName".equals(change.getField()) || partnerArchives.canReference(PartnerArchiveEnum.SUPPLIER))
                    .filter(change -> access.definition(resource, permission(change.getField())) != null && access.canView(resource, permission(change.getField())))
                    .filter(change -> {
                        var key = change.getField();
                        if (!com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemLinks.KEYS.contains(key)) return true;
                        String before = links.history(key, change.getBefore());
                        String after = links.history(key, change.getAfter());
                        if (change.getBefore() != null && before == null || change.getAfter() != null && after == null) return false;
                        change.setBefore(before);
                        change.setAfter(after);
                        return true;
                    })
                    .toList();
            for (var change : visible) {
                if ("supplierName".equals(change.getField())) {
                    change.setBefore(supplierLabel(change.getBefore()));
                    change.setAfter(supplierLabel(change.getAfter()));
                }
                String[] parts = change.getField().split("_", 2);
                String label = access.definition(resource, permission(change.getField())).fieldName();
                change.setLabel(LABELS.getOrDefault(parts[0], label) + (parts.length == 2 ? " 第" + parts[1] + "行" : ""));
            }
            detail.setFields(visible);
        }
    }

    /** 关联键只用于识别同名供应商的切换，界面展示档案名称。 */
    /** 各侧按库位当前仓库（已删时为最后所属仓库）和物料列权限重新裁剪。 */
    private String locationLabel(String raw, String resource) {
        if (raw == null) return null;
        try {
            var entry = mapper.readTree(raw);
            var warehouse = locations.auditWarehouseId(entry.path("locationId").asLong());
            var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
            if (warehouse == null || (scope.kind() != ResolvedDataScope.Kind.ALL && !scope.warehouseIds().contains(warehouse))) {
                return null;
            }
            var values = new java.util.ArrayList<String>();
            if (access.canView(resource, "locationSpecName") && access.canView(resource, "specifications")
                    && !entry.path("spec").asText().isEmpty()) values.add("规格：" + entry.path("spec").asText());
            if (access.canView(resource, "locationColorCode") && access.canView(resource, "colors")
                    && !entry.path("color").asText().isEmpty()) values.add("色号：" + entry.path("color").asText());
            values.add("库位：" + entry.path("name").asText());
            return String.join(" ｜ ", values);
        } catch (java.io.IOException unreadable) {
            // 截断的历史快照无法确认授权范围，禁止回显。
            return null;
        }
    }

    private static String supplierLabel(String label) {
        return label != null && label.startsWith("档案 · ") ? label.replaceFirst("#[0-9]+$", "") : label;
    }
}
