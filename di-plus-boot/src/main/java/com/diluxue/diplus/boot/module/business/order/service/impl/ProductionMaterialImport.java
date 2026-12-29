package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemImportDTO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemImporter;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 在同一个事务中委托真实面辅料导入器建档，再委托原生产单更新并审计。 */
@Service
@RequiredArgsConstructor
public class ProductionMaterialImport {
    private final OrderReferences refs;
    private final TradeOrderService orders;
    private final MaterialItemImporter materials;
    private final AutomationService automation;
    private final FieldAccess fields;

    /** 指定编码按类别和编码归并，明确要求自动发号时按类别、分类和名称归并。 */
    public record Key(boolean accessory, String code, String category, String name) {}
    /** 链接位置包含已保留的原单行。 */
    public record Batch(TradeOrderUpdateDTO input, Map<Key, Missing> missing, Map<Integer, Key> links) {}

    /** 不向物料档案额外带入任何价格、状态或所属部门。 */
    public record Missing(int row, boolean accessory, MaterialItemImporter.LinkedRow data) {
        public static Missing from(ProductionBomImportDTO input, boolean accessory, int row) {
            var value = new MaterialItemImporter.LinkedRow();
            var code = StringUtils.stripToNull(input.getMaterialCode());
            value.setCode("[自动编码]".equals(code) ? null : code);
            value.setName(StringUtils.stripToNull(input.getNewMaterialName()));
            value.setParentCode(StringUtils.stripToNull(input.getNewCategoryCode()));
            value.setUnit(StringUtils.stripToNull(input.getNewPurchaseUnit()));
            value.setProcessUnit(StringUtils.stripToNull(input.getNewProcessUnit()));
            return new Missing(row, accessory, value);
        }

        public Key key() {
            return data.getCode() == null ? new Key(accessory, null, data.getParentCode(), data.getName())
                    : new Key(accessory, data.getCode(), null, null);
        }

        public boolean complete() {
            return StringUtils.isNoneBlank(data.getName(), data.getParentCode(), data.getUnit(), data.getProcessUnit());
        }

        ExcelImportRowDTO<MaterialItemImportDTO> source() {
            var result = new ExcelImportRowDTO<MaterialItemImportDTO>();
            result.setRowNumber(row);
            result.setData(data);
            return result;
        }
    }

    /** 面辅分类独立授权，档案的必填列及编码必须可见且可新增。 */
    public boolean canCreate(boolean accessory) {
        var kind = MaterialArchive.of(accessory);
        return DemandLedger.allowed("material:category:query") && fields.canView("materialCategory", "code")
                && List.of("add", "import", "query").stream().allMatch(a -> DemandLedger.allowed(kind.permission + a))
                && List.of("name", "code", "categoryId", "purchaseUnitId", "processUnitId").stream()
                    .allMatch(k -> fields.canView(kind.resource, k) && fields.canEdit(kind.resource, k));
    }

    /** 已验证的新增请求才能触发建档。分类、单位、重复编码、权限、动态必填和单据版本失败均回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void commit(Batch batch) {
        check(OrderKind.current() == OrderKind.PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:import")
                && DemandLedger.allowed("order:productionorder:update") && DemandLedger.allowed("order:productionorder:query")
                && Boolean.TRUE.equals(automation.get(ProductionReviewPolicies.CREATE)), "请检查订单导入权限和公司补建缺料开关");
        for (var archive : MaterialArchive.values()) {
            boolean accessory = archive.accessory();
            var requested = batch.missing().values().stream().filter(r -> r.accessory() == accessory).toList();
            if (requested.isEmpty()) continue;
            check(canCreate(accessory) && requested.stream().allMatch(Missing::complete), "请核对新料信息和建档权限");
            var input = new ExcelImportRequestDTO<MaterialItemImportDTO>();
            input.setRows(requested.stream().map(Missing::source).toList());
            var result = archive.withImportTarget(() -> materials.importRows(input));
            check(result.getSavedCount() == requested.size(), "补建物料失败，请核对分类、单位、编码与必填字段，未写入本批数据");
            var created = requested.stream().map(r -> r.data().archiveId()).collect(Collectors.toSet());
            check(!created.contains(null) && created.size() == requested.size(), "建档回执异常，已取消本次导入");
            var kind = accessory ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            var ids = refs.items(created, true, kind);
            batch.links().forEach((index, key) -> {
                var item = batch.missing().get(key);
                if (item.accessory() != accessory) return;
                var id = item.data().archiveId();
                check(ids.containsKey(id), "新料不在授权范围内，已取消本次导入");
                batch.input().getProductionBom().get(index).setMaterialId(id);
            });
        }
        orders.update(batch.input());
    }
}
