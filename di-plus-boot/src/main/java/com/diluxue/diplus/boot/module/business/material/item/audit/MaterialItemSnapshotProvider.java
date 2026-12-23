package com.diluxue.diplus.boot.module.business.material.item.audit;

import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;

import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess access;
    @jakarta.annotation.Resource
    private PartnerArchiveService partnerArchives;
    private final ObjectMapper mapper;

    /** 执行流程：仅匹配面辅料主档业务编码。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE;
    }

    /** 执行流程：校验查询权 -> 解析当前用户角色与个人的面辅料范围。 */
    @Override
    public ResolvedDataScope accessoryScope() {
        return StpAdminUtil.getLogic().hasPermission("material:accessory:query")
                ? resolver.resolve(DataScopeTypeEnum.MATERIAL_ACCESSORY) : null;
    }

    @Override
    public ResolvedDataScope readScope() {
        return StpAdminUtil.getLogic().hasPermission("material:item:query")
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
        String resource = MaterialArchive.of(dao.accessory(row.getTargetDataId())).resource;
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
        if (!StpAdminUtil.getLogic().hasPermission("support:dataChangeLog:detail")) {
            row.setChangeDetail(null);
            return;
        }
        var detail = row.getChangeDetail();
        if (detail != null && detail.getFields() != null) {
            var visible = detail.getFields().stream()
                    .filter(change -> !"supplierName".equals(change.getField()) || partnerArchives.canReference(PartnerArchiveEnum.SUPPLIER))
                    .filter(change -> access.definition(resource, permission(change.getField())) != null && access.canView(resource, permission(change.getField())))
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
    private static String supplierLabel(String label) {
        return label != null && label.startsWith("档案 · ") ? label.replaceFirst("#[0-9]+$", "") : label;
    }
}
