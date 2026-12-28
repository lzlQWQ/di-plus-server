package com.diluxue.diplus.boot.module.business.basic;

import cn.dev33.satoken.stp.StpLogic;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.basic.company.dao.BasicCompanyDao;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query.BasicLocationQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseSnapshotProvider;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证仓库引用、所属范围、历史关联字段及分页与导出的一致性。
 *
 * @author lzl
 * @since 2026/12/24
 */
class WarehouseReferenceTest {

    /** 仅查询目标仓 B，不可查看原仓 A。 */
    private static final ResolvedDataScope ONLY_B = new ResolvedDataScope(Kind.WAREHOUSES, 1L, List.of(), null, List.of(20L));
    /** 不连接业务库，加载真实 Mapper 表达式。 */
    private final Configuration config = new Configuration();

    /** 执行流程：逐个解析仓库与引用来源映射 -> 供各用例绑定业务查询条件。 */
    @BeforeEach
    void loadSql() throws IOException {
        // 仓储模块与被引用档案的 Mapper 共享同一测试配置。
        for (String mapper : List.of("business/basic/BasicWarehouseDao", "business/basic/BasicLocationDao",
                "business/material/MaterialItemDao", "business/product/item/ProductItemDao", "business/stock/StockDocumentDao",
                "business/basic/BasicCompanyDao", "system/department/DepartmentDao", "support/DataChangeLogDao")) {
            // 每个资源只注册一次。
            String path = "mapper/" + mapper + ".xml";
            try (var stream = Resources.getResourceAsStream(path)) {
                // 解析真实映射，错误直接使测试失败。
                com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(config);
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
    }

    /** 执行流程：按接口与方法定位实际 SQL -> 绑定参数并统一空白，保留全部条件。 */
    private String sql(Class<?> type, String method, Map<String, ?> params) {
        // 生成与运行时相同的 SQL 及占位符。
        return config.getMappedStatement(type.getName() + "." + method).getBoundSql(params)
                .getSql().replaceAll("\\s+", " ").trim();
    }

    /** 执行流程：核对固定根和多行锁顺序 -> 核对所有反向引用的当前读。 */
    @Test
    void referenceChecksUseCurrentRows() {
        // 根由结构定位，停用行仍保留引用。
        assertTrue(sql(BasicWarehouseDao.class, "lockRoot", Map.of()).contains("parent_id IS NULL AND deleted = 0 FOR UPDATE"));
        for (var type : List.of(BasicWarehouseDao.class, BasicLocationDao.class)) {
            // 集合为空时不能退化为锁全表。
            assertTrue(sql(type, "lockByIds", Map.of("ids", List.of())).contains("1 = 0"));
            assertTrue(sql(type, "lockByIds", Map.of("ids", List.of(2L, 1L))).endsWith("ORDER BY id FOR UPDATE"));
            assertTrue(sql(type, "shareByIds", Map.of("ids", List.of())).contains("1 = 0"));
            assertTrue(sql(type, "shareByIds", Map.of("ids", List.of(2L, 1L))).endsWith("ORDER BY id FOR SHARE"));
        }
        // 客户、下级仓库、调入仓库、直属库位及供货单据、外协单据和库存出入两仓和默认仓规则九种引用均须使用锁定读。
        String warehouse = sql(BasicWarehouseDao.class, "referenced", Map.of("id", 1L));
        assertTrue(warehouse.contains("cooperation_document WHERE warehouse_id = ? AND deleted = 0 FOR SHARE"));
        assertTrue(warehouse.contains("stock_document WHERE warehouse_id = ? AND deleted = 0 FOR SHARE"));
        assertTrue(warehouse.contains("stock_document WHERE target_warehouse_id = ? AND deleted = 0 FOR SHARE"));
        assertTrue(warehouse.contains("basic_warehouse_rule WHERE warehouse_id = ? AND deleted = 0 FOR SHARE"));
        assertEquals(9, warehouse.split("FOR SHARE", -1).length - 1);
        assertTrue(warehouse.contains("customer_archive") && warehouse.contains("warehouse_in_id") && warehouse.contains("basic_location"));
        assertTrue(warehouse.contains("basic_warehouse WHERE parent_id = ? AND deleted = 0 FOR SHARE"));
        // 冲销与作废只影响数量，保留历史仓库及库位引用。
        assertTrue(warehouse.contains("supply_record WHERE warehouse_id = ? AND deleted = 0 FOR SHARE"));
        // 移仓和删除共用整批库位检查，两个主键都须绑定到有效单据的锁定查询。
        String supply = sql(BasicLocationDao.class, "usedBySupply", Map.of("ids", List.of(2L, 3L)));
        assertTrue(supply.contains("supply_record WHERE deleted = 0 AND bin_id IN"));
        assertFalse(supply.contains("status"));
        assertTrue(supply.replace(" ", "").contains("bin_idIN(?,?)FORSHARE"));
        // 调入库位、物料货位和两个来源档案均在事务内保护。
        String location = sql(BasicLocationDao.class, "referenced", Map.of("id", 2L));
        assertTrue(location.contains("location_in_id") && location.contains("material_item_location"));
        assertEquals(2, location.split("FOR SHARE", -1).length - 1);
        assertTrue(sql(BasicCompanyDao.class, "referenced", Map.of("id", 3L)).contains("company_id = ? AND deleted = 0 FOR SHARE"));
        assertTrue(sql(DepartmentDao.class, "referencedByWarehouse", Map.of("id", 4L)).contains("department_id = ? AND deleted = 0 FOR SHARE"));
    }

    /** 执行流程：按商品类型绑定同一主键 -> 验证安全库存只检查本仓同类商品 -> 缺少类型时拒绝匹配。 */
    @Test
    void safetyUsesGoodsIndexWithoutMixingMaterialAndStyle() {
        // 商品索引首项使用相同表达式，后续按实际物料或款号列复核。
        for (String type : List.of("material", "style")) {
            // 传入同样的商品主键，验证类型分流。
            String check = sql(StockDocumentDao.class, "hasSafety", Map.of("doc", 3L, "warehouse", 5L, type, 7L));
            // 同仓且已生效的安全库存设置才占用额度。
            assertTrue(check.contains("d.status = 'APPROVED' AND d.id != ? AND d.warehouse_id = ?"));
            // 分支仅允许匹配对应商品类型。
            assertTrue(check.endsWith("AND COALESCE(l.style_id, l.material_id) = ? AND l." + type + "_id = ? FOR SHARE )"));
        }
        // 空条件不能命中该仓其他安全库存设置。
        assertTrue(sql(StockDocumentDao.class, "hasSafety", Map.of("doc", 3L, "warehouse", 5L)).contains("AND 1 = 0"));
    }

    /** 执行流程：绑定款号与物料删除检查 -> 核对主单、明细双重有效，保留作废单及跨部门引用。 */
    @Test
    void stockReferencesProtectStylesAndMaterials() {
        // 两类档案的主键值可能相同，须按来源字段分别判断。
        Map.of(ProductItemDao.class, "style_id", MaterialItemDao.class, "material_id").forEach((type, column) -> {
            // 绑定同一关联键，分别检查共用索引条件和类型专属列。
            var check = sql(type, "usedByOrder", Map.of("id", 4L));
            // 共享索引不能替代商品类型与删除状态的复核。
            assertTrue(check.contains("EXISTS(SELECT 1 FROM stock_line l JOIN stock_document h ON h.id = l.document_id "
                    + "WHERE COALESCE(l.style_id, l.material_id) = ? AND l." + column + " = ? AND l.deleted = 0 AND h.deleted = 0 FOR SHARE)"));
        });
    }

    /** 执行流程：绑定移仓和删除的同批库位 -> 验证调出及调入两端的未删除明细与建档部门。 */
    @Test
    void stockReferencesIncludeTargetBinsAndVoidedHistory() {
        // 独立的原仓和目标仓条件必须各自绑定两个主键，不能按状态或操作者过滤。
        var sql = sql(BasicLocationDao.class, "usedByStock", Map.of("warehouseId", 1L, "ids", List.of(2L, 3L)))
                .replace(" ", "");
        // 每端校验同一单据下的有效行，不能由别的单据替代。
        for (var prefix : List.of("", "target_")) {
            assertTrue(sql.contains("stock_documenthJOINstock_linelONl.document_id=h.idWHEREh." + prefix
                    + "warehouse_id=?ANDh.deleted=0ANDl.deleted=0ANDl." + prefix + "bin_idIN(?,?)FORSHARE"));
        }
        // 委外收料、收货后的库位同样不允许移动。
        assertTrue(sql.contains("cooperation_documenthJOINcooperation_linelONl.document_id=h.idWHEREh."
                + "warehouse_id=?ANDh.deleted=0ANDl.deleted=0ANDl.bin_idIN(?,?)FORSHARE"));
        // 操作失败的提示无需查单号，作废单仍属历史。
        assertFalse(sql.contains("number") || sql.contains("status") || sql.contains("create_by"));
        // 建档部门与库位所属仓库是不同的维度。
        assertTrue(sql(DepartmentDao.class, "referencedByStock", Map.of("id", 1L))
                .contains("stock_document WHERE department_id = ? AND deleted = 0 FOR SHARE"));
    }

    /** 执行流程：分别验证导出和分页 -> 只允许导出省略页码 -> 复查非法排序和缺仓条件。 */
    @Test
    void exportOnlyDropsPaginationRequirements() {
        // 使用实际 Jakarta Validation 元数据，检查分页继承约束与导出组。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 只传已授权的目标仓库。
            var validator = factory.getValidator();
            var query = new BasicLocationQueryDTO();
            query.setWarehouseId(20L);
            assertTrue(validator.validate(query, BasicLocationQueryDTO.Export.class).isEmpty());
            assertEquals(2, validator.validate(query).size());
            // 导出拒绝任意排序字段和缺失归属。
            query.setOrder("name");
            query.setWarehouseId(null);
            assertEquals(2, validator.validate(query, BasicLocationQueryDTO.Export.class).size());
            // 分页不能使用旧排序协议替换固定排序。
            query.setOrder("code");
            query.setWarehouseId(20L);
            query.setPageNum(1L);
            query.setPageSize(20L);
            query.setSortItemList(List.of(new BasicLocationQueryDTO.SortItem()));
            assertFalse(validator.validate(query, BasicLocationQueryDTO.Export.class).isEmpty());
            assertFalse(validator.validate(query).isEmpty());
        }
    }

    /** 执行流程：拒绝缺失或部门范围 -> 用指定仓范围查直属库位 -> 验证排序、停用和名称条件。 */
    @Test
    void locationFilterCorrelatesToBusinessRowAndBindsValues() {
        var query = new BasicLocationQueryDTO();
        query.setWarehouseId(20L);
        var design = org.mockito.Mockito.mock(PageDesignService.class);
        org.mockito.Mockito.when(design.filters("basicLocation", "raw")).thenReturn(List.of(
                new PageDesignService.Filter("ext_12", List.of("A%_"), true),
                new PageDesignService.Filter("ext_34", List.of("11", "12"), false)));
        query.prepareFilters(design, "basicLocation", "raw");
        String page = sql(BasicLocationDao.class, "selectRows", Map.of("query", query, "scope", ONLY_B));
        assertTrue(page.contains("ev.record_id=basic_location.id"));
        assertTrue(page.contains("LOCATE(?, ev.stored_value)") && !page.contains("A%_"));
        assertTrue(page.contains("ev.stored_value IN") && page.contains("warehouse_id IN"));
    }

    @Test
    void listUsesOnlyAuthorizedWarehouseAndStableOrder() {
        // 非仓库范围不允许返回记录。
        assertTrue(sql(BasicWarehouseDao.class, "selectTree", Map.of()).contains("1 = 0"));
        assertTrue(sql(BasicWarehouseDao.class, "selectTree", Map.of("scope", new ResolvedDataScope(Kind.SELF, 1L, List.of()))).contains("1 = 0"));
        assertTrue(sql(BasicWarehouseDao.class, "selectTree", Map.of("scope", ONLY_B)).contains("id IN"));
        // 非空 false 筛选不能被忽略。
        var query = new BasicLocationQueryDTO();
        query.setWarehouseId(20L);
        query.setEnabled(false);
        query.setName("A");
        query.setOrder("natural");
        // 业务排序在分页前执行。
        String page = sql(BasicLocationDao.class, "selectRows", Map.of("query", query, "scope", ONLY_B));
        assertTrue(page.contains("warehouse_id = ? AND warehouse_id IN"));
        assertTrue(page.contains("INSTR(name, ?)") && page.contains("enabled = ?"));
        assertTrue(page.endsWith("ORDER BY natural_code_key, code, id"));
        query.setOrder("id");
        assertTrue(sql(BasicLocationDao.class, "selectRows", Map.of("query", query, "scope", ONLY_B)).endsWith("ORDER BY id"));
    }

    /** 执行流程：核验列表、导出、详情共用范围 -> 验证删除后最后归属和查询权限 -> 排除摘要接口旁路。 */
    @Test
    void logVisibilityFollowsLastWarehouse() {
        // 已授权 B 的读者可看 B 当前和已删除的库位，不能从旧 A 归属扩权。
        var query = new DataChangeLogQueryDTO();
        Map<String, ?> args = Map.of("query", query, "scopes", Map.of(DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_VALUE, ONLY_B),
                "canQueryLocation", true);
        // 分页、总数、导出以同一过滤子句为基础。
        String page = sql(DataChangeLogDao.class, "queryPage", args);
        assertEquals(page + " LIMIT 10001", sql(DataChangeLogDao.class, "queryExport", args));
        assertTrue(page.contains("target_data_id IN") && page.contains("l.warehouse_id IN"), page);
        assertFalse(page.contains("l.deleted"));
        // 手输日志编号不能绕开归属，缺库位查询权时即使全部范围也不能读取库位。
        assertTrue(sql(DataChangeLogDao.class, "canReadWarehouseLog", Map.of("warehouseScope", ONLY_B,
                "canQueryLocation", true)).contains("l.warehouse_id IN"));
        assertFalse(sql(DataChangeLogDao.class, "canReadWarehouseLog", Map.of("warehouseScope",
                new ResolvedDataScope(Kind.ALL, 1L, List.of()), "canQueryLocation", false)).contains("basic_location"));
        assertTrue(sql(DataChangeLogDao.class, "canReadWarehouseLog", Map.of()).contains("1 = 0"));
        assertTrue(sql(DataChangeLogDao.class, "queryByTarget", Map.of("query", query)).contains("business_type NOT IN (?, ?)"));
    }

    /** 执行流程：保存当时的关联标签 -> 模拟跨仓 -> 只返回新仓历史名，不暴露旧值、原始快照或无权字段。 */
    @Test
    void historyKeepsOriginalLabelAndHidesUnrelatedValues() {
        // 数据来源和权限由协作对象提供，测试实际快照与裁剪流程。
        var warehouses = mock(BasicWarehouseDao.class);
        var locations = mock(BasicLocationDao.class);
        var access = mock(FieldAccess.class);
        var resolver = mock(DataScopeResolver.class);
        var provider = new WarehouseSnapshotProvider(warehouses, locations, null, null, resolver, access);
        // 准备带有冒号的客户名称和库位所在仓。
        var location = new BasicLocationEntity();
        location.setWarehouseId(20L);
        var warehouse = new BasicWarehouseEntity();
        warehouse.setId(20L);
        warehouse.setName("B:旧称");
        when(warehouses.selectById(20L)).thenReturn(warehouse);
        when(locations.selectById(3L)).thenReturn(location);
        when(locations.auditLabels(3L)).thenReturn(List.of("customerIds:7:name:甲:乙"));
        // 关系键应独立，显示值不因分隔符而丢失。
        assertEquals(Map.of("warehouseLabel", "20:B:旧称", "customerIds:7:name", "甲:乙"), provider.snapshot(3L));
        // 读者只能看 B 仓及库位归属。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(ONLY_B);
        when(access.canView("basicWarehouse", "name")).thenReturn(true);
        when(access.canView("basicLocation", "warehouseId")).thenReturn(true);
        when(access.definition("basicLocation", "warehouseId")).thenReturn(
                new FieldAccess.Definition("basicLocation", "库位", "warehouseId", "所属仓库", true));
        // 读取历史时改名不影响原标签。
        warehouse.setName("B:新称");
        var row = new DataChangeLogVO();
        row.setBusinessType(DataChangeLogBusinessTypeEnum.BASIC_LOCATION_VALUE);
        row.setBeforeData("隐藏快照");
        row.setAfterData("隐藏快照");
        row.setChangeDetail(new DataChangeLogDetail(List.of(
                DataChangeLogFieldChange.builder().field("warehouseLabel").before("10:A").after("20:B:旧称").build(),
                DataChangeLogFieldChange.builder().field("name").before("隐藏名称").build()), false));
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            // 授予日志详情和仓库查询权限。
            var logic = mock(StpLogic.class);
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            when(logic.hasPermission("support:dataChangeLog:detail")).thenReturn(true);
            when(logic.hasPermission("basic:warehouse:query")).thenReturn(true);
            // 旧仓无权、新仓可查，不能返回主键或当前新名称。
            provider.filter(row);
            assertNull(row.getBeforeData());
            assertNull(row.getAfterData());
            assertEquals(1, row.getChangeDetail().getFields().size());
            assertNull(row.getChangeDetail().getFields().getFirst().getBefore());
            assertEquals("B:旧称", row.getChangeDetail().getFields().getFirst().getAfter());
        }
    }
}
