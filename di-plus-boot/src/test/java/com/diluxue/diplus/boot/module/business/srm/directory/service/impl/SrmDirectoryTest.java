package com.diluxue.diplus.boot.module.business.srm.directory.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.query.SrmDirectoryQueryDTO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryAddDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import jakarta.validation.Validation;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 规范目录 T01、旧节点映射、权限与家数的独立契约验证，无需连接数据库。
 * @author Codex
 * @since 2026/12/29
 */
class SrmDirectoryTest {
    /** 传入非法及合法原码 -> 确认首尾各类空白均拒绝，前导零和内部空格保留。 */
    @Test
    void rejectsUntrimmedCodesBeforeMatching() {
        // 覆盖首尾普通空格、全角与不换行空格和全部禁用字符。
        for (var code : List.of(" a", "a ", "a\t", "\u3000a", "a\u00a0", "\ufeffa", "0/1", "0*1", "0?1", "0~1")) {
            assertThrows(BusinessException.class, () -> SrmDirectoryServiceImpl.validateCode(code));
        }
        assertDoesNotThrow(() -> SrmDirectoryServiceImpl.validateCode("00 A-１"));
        assertDoesNotThrow(() -> SrmDirectoryServiceImpl.validateCode(null));
    }

    /** 构造 60 位与 61 位原码 -> 检查新增、修改及重要性边界。 */
    @Test
    void validatesIndependentCodeLimitAndImportance() {
        // 旧物料节点的 32 位上限不得用在规范二级上。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var input = new SrmDirectoryAddDTO();
            input.setCode("0".repeat(60));
            input.setMainName("面料");
            input.setFirstName("针织");
            input.setName("网纱");
            input.setImportance(3);
            assertTrue(validator.validate(input).isEmpty());
            input.setCode("0".repeat(61));
            assertEquals(1, validator.validate(input).size());
            assertFalse(validator.validateValue(SrmDirectoryUpdateDTO.class, "code", input.getCode(),
                    FieldAccess.Update.class).isEmpty());
            input.setCode(null);
            input.setImportance(0);
            assertFalse(validator.validate(input).isEmpty());
            input.setImportance(4);
            assertFalse(validator.validate(input).isEmpty());
        }
    }

    /** 先保存同名异父路径 -> 检查同路径、编码与映射冲突，不污染合法候选。 */
    @Test
    void distinguishesParentPathAndRejectsConflictingMappings() {
        // 独立标识域保证编码和别名重名不自动匹配。
        var seen = new HashSet<Object>();
        var row = new SrmDirectoryEntity();
        row.setMainName("面料");
        row.setName("网纱");
        row.setFirstName("针织");
        row.setAliases(List.of("旧针织"));
        row.setMaterialCategoryIds(List.of(99L, 100L));
        row.setCraftIds(List.of());
        row.setCode("0001");
        SrmDirectoryServiceImpl.checkBatch(row, seen);
        // 保持同路径，其余全部更换，仍须拒绝。
        row.setAliases(List.of());
        row.setMaterialCategoryIds(List.of());
        row.setCode("0002");
        assertThrows(BusinessException.class, () -> SrmDirectoryServiceImpl.checkBatch(row, seen));
        row.setFirstName("梭织");
        assertDoesNotThrow(() -> SrmDirectoryServiceImpl.checkBatch(row, seen));
        // 分别仅命中别名、原节点及手工编码时也要逐一拦截。
        row.setFirstName("其他");
        row.setCode(null);
        row.setAliases(List.of("旧针织"));
        assertThrows(BusinessException.class, () -> SrmDirectoryServiceImpl.checkBatch(row, seen));
        row.setAliases(List.of());
        row.setMaterialCategoryIds(List.of(100L));
        assertThrows(BusinessException.class, () -> SrmDirectoryServiceImpl.checkBatch(row, seen));
        row.setMaterialCategoryIds(List.of());
        row.setCode("0001");
        assertThrows(BusinessException.class, () -> SrmDirectoryServiceImpl.checkBatch(row, seen));
    }

    /** 输入交错的多来源行 -> 还原独立数组 -> 核实旧编码及首选顺序未受影响。 */
    @Test
    void keepsLongLegacyAliasesAndOrderedSources() {
        // 旧系统长码只作别名存储，避免截短后与规范二级冲突。
        var target = new SrmDirectoryEntity();
        var first = new SrmDirectoryNodeEntity();
        first.setMaterialCategoryId(90L);
        var second = new SrmDirectoryNodeEntity();
        second.setMaterialCategoryId(3L);
        var alias = new SrmDirectoryNodeEntity();
        alias.setAliasName("A".repeat(64));
        SrmDirectorySnapshotProvider.hydrate(target, List.of(first, alias, second));
        assertEquals(List.of(90L, 3L), target.getMaterialCategoryIds());
        assertEquals(List.of("A".repeat(64)), target.getAliases());
        assertTrue(target.getCraftIds().isEmpty());
        assertEquals(SrmMainEnum.FABRIC, SrmMainEnum.forKind("纱线"));
        assertEquals(SrmMainEnum.ACCESSORY, SrmMainEnum.forKind("车缝辅料"));
    }

    /** 注册真实目录字段 -> 校验读写分离和无字段权时不可下钻。 */
    @Test
    void registersCreateAndUpdateSeparatelyAndDeniesHiddenStatistics() {
        // 如有漏登记、可写映射指向只读字段，构造期会抛出异常。
        var access = new FieldAccess(SrmDirectoryVO.class, SrmDirectoryVO.CreateFields.class,
                SrmDirectoryAddDTO.class, SrmDirectoryUpdateDTO.class);
        assertTrue(access.definition("srmDirectoryCreate", "name").editable());
        assertTrue(access.definition("srmDirectory", "name").editable());
        assertFalse(access.definition("srmDirectory", "partnerCount").editable());
        assertNull(access.definition("srmDirectoryCreate", "enabled"));
        // 未授权请求必须在读取主档及关联名单前被拒绝。
        var service = new SrmDirectoryServiceImpl(access, null, null, null, null, null, null);
        assertThrows(BusinessException.class, () -> service.queryPartners(1L));
    }

    /** 解析实际 Mapper -> 展开动态条件 -> 确认状态口径、来源身份与逻辑删除完全一致。 */
    @Test
    void expandsSharedCountAndDrillDownConditions() throws IOException {
        // 用 MyBatis 的 SQL 展开能力，不向外部数据源发起请求。
        String resource = "mapper/business/srm/SrmDirectoryDao.xml";
        var config = new Configuration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        String prefix = SrmDirectoryDao.class.getName() + ".";
        var counts = config.getMappedStatement(prefix + "countPartners").getBoundSql(Map.of("ids", List.of(1L, 2L)));
        String detail = config.getMappedStatement(prefix + "queryPartners").getBoundSql(Map.of("id", 2L)).getSql();
        assertEquals(2, counts.getParameterMappings().size());
        assertTrue(counts.getSql().contains("COUNT(DISTINCT a.id)"));
        // 修改编码的当前读不能忽略历史组合，也不能遗漏询价引用。
        var referenced = config.getMappedStatement(prefix + "referenced").getBoundSql(Map.of("id", 2L));
        assertTrue(referenced.getSql().contains("partner_srm_relation"));
        assertTrue(referenced.getSql().contains("partner_srm_bid_line"));
        assertTrue(referenced.getSql().contains("FOR SHARE"));
        for (var predicate : List.of("a.deleted = 0", "s.deleted = 0", "f.deleted = 0", "r.enabled = 1",
                "c.enabled = 1 AND a.status = 1", "COALESCE(p.exited, 0) = 0", "p.supply_type = 'TRIM'",
                "'OBSERVING','SAMPLING','TRIAL','FORMAL','LIMITED'")) {
            assertTrue(counts.getSql().contains(predicate));
            assertTrue(detail.contains(predicate));
        }
    }

    /** 非分页筛选缺省页码能查询 -> 关键词超限仍阻断 -> 分页接口继续要求页码。 */
    @Test
    void acceptsTreeFiltersWithoutPagination() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 同一筛选 DTO 支持树和分页两种校验组。
            var query = new SrmDirectoryQueryDTO();
            var validator = factory.getValidator();
            assertTrue(validator.validate(query, PageParam.Filter.class).isEmpty());
            assertFalse(validator.validate(query).isEmpty());
            query.setKeyword("a".repeat(201));
            assertFalse(validator.validate(query, PageParam.Filter.class).isEmpty());
        }
    }

    /** 模拟旧节点逐级查询 -> 验证可用、停用、跨类型、循环及断链均按既定规则处理。 */
    @Test
    @SuppressWarnings("unchecked")
    void validatesEveryAncestorAndDetectsCycles() {
        // 使用真实目录服务，仅替换原资料及物料字典的查询。
        var categories = Mockito.mock(MaterialCategoryService.class);
        LambdaQueryChainWrapper<MaterialCategoryEntity> query = Mockito.mock(LambdaQueryChainWrapper.class, Mockito.RETURNS_SELF);
        Mockito.when(categories.lambdaQuery()).thenReturn(query);
        // 泛型擦除后的条件方法返回 Object，需要明确保持同一链式查询。
        Mockito.when(query.eq(Mockito.any(), Mockito.any())).thenReturn(query);
        Mockito.when(query.last(Mockito.anyBoolean(), Mockito.anyString())).thenReturn(query);
        var dao = Mockito.mock(SrmDirectoryDao.class);
        Mockito.when(dao.kindValue(1L, true)).thenReturn("面料");
        var service = new SrmDirectoryServiceImpl(null, null, null, categories, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 先检查有效两级，接着单独破坏父级的状态、类型及指向。
        var leaf = new MaterialCategoryEntity();
        leaf.setKindId(1L);
        leaf.setDisabledFlag(false);
        leaf.setParentId(12L);
        var parent = new MaterialCategoryEntity();
        parent.setKindId(1L);
        parent.setDisabledFlag(false);
        Mockito.when(query.one()).thenReturn(leaf, parent, leaf, parent, leaf, parent, leaf, parent, leaf, null, leaf);
        Runnable check = () -> ReflectionTestUtils.invokeMethod(service, "validateChain", 10L, "面料", true);
        assertDoesNotThrow(check::run);
        parent.setDisabledFlag(true);
        assertThrows(BusinessException.class, check::run);
        parent.setDisabledFlag(false);
        parent.setKindId(2L);
        assertThrows(BusinessException.class, check::run);
        parent.setKindId(1L);
        parent.setParentId(10L);
        assertThrows(BusinessException.class, check::run);
        assertThrows(BusinessException.class, check::run);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "validateChain", 10L, "辅料", true));
    }
}
