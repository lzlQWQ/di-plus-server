package com.diluxue.diplus.boot.module.business.material.process.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessCraftDao;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessDao;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessLineDao;
import com.diluxue.diplus.boot.module.business.material.process.dao.MaterialProcessStepDao;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessActionDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessCraftEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessLineEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessStepEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 工序档案、按原料行校验及来源撤权回归，全部使用独立内存对象。
 * @author Codex
 * @since 2026/12/31
 */
class MaterialProcessServiceTest {
    /** 不访问数据库的工序主档。 */
    private final MaterialProcessDao dao = mock(MaterialProcessDao.class);
    /** 模拟每次请求重新取得关联来源。 */
    private final MaterialProcessSources sources = mock(MaterialProcessSources.class);
    /** 模拟局部撤销授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 记录受控明细写入调用。 */
    private final MaterialProcessRows rows = mock(MaterialProcessRows.class);
    /** 引用只使用测试现场的当前可见值。 */
    private final MaterialProcessReferences references = new MaterialProcessReferences(sources, fields, mock(PageDesignService.class));

    /** 每个场景有自己的普通用户授权，不使用超级管理员。 */
    @BeforeEach
    void setup() {
        if (TableInfoHelper.getTableInfo(MaterialProcessEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "materialProcess"),
                    MaterialProcessEntity.class);
        }
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(8L);
        when(user.getDepartmentId()).thenReturn(4L);
        var rights = new UserPermission();
        rights.setPermissionList(List.of("material:process:query", "material:process:update",
                "material:process:transfer", "material:process:approve", "material:item:update"));
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
    }

    /** 不跨测试保存请求身份。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }

    /** 两个工序可以关联同一外发工序，仍各有自己的真实行键。 */
    private static MaterialProcessStepEntity step(long id) {
        var row = new MaterialProcessStepEntity();
        row.setId(id);
        row.setOperationId(77L);
        row.setInputType(1);
        row.setSeq(1);
        return row;
    }

    /** 以精确小数构造原料行，禁止用浮点容差放宽 100% 合计。 */
    private static MaterialProcessLineEntity line(long step, String ratio) {
        var row = new MaterialProcessLineEntity();
        row.setStepId(step);
        row.setMaterialKind("FABRIC");
        row.setMaterialId(555L);
        row.setRatio(new BigDecimal(ratio));
        return row;
    }

    /** 同工序六位小数累加可精确等于百分之一百。 */
    @Test
    void exactRatiosAreAccepted() {
        assertDoesNotThrow(() -> MaterialProcessValidation.validate(List.of(step(1), step(2)),
                List.of(line(1, "33.333333"), line(1, "66.666667")), List.of()));
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(step(1)),
                List.of(line(1, "99.999999")), List.of()));
    }

    /** 单据合计为一百不能掩盖两道工序各自缺失。 */
    @Test
    void ratiosStayInTheirOwnStep() {
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(step(1), step(2)),
                List.of(line(1, "80"), line(2, "20")), List.of()));
    }

    /** 按用量必须填数量，真实原料不能缺失。 */
    @Test
    void quantityAndActualMaterialRequired() {
        var row = step(1);
        row.setInputType(2);
        var material = line(1, "0");
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(row), List.of(material), List.of()));
        material.setQuantity(BigDecimal.ONE);
        assertDoesNotThrow(() -> MaterialProcessValidation.validate(List.of(row), List.of(material), List.of()));
        material.setMaterialId(null);
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(row), List.of(material), List.of()));
    }

    /** 同一工序不能同时添加带空白的同名工艺。 */
    @Test
    void repeatedCraftNamesAreRejected() {
        var left = new MaterialProcessCraftEntity();
        left.setStepId(1L);
        left.setCraft("净洗");
        var right = new MaterialProcessCraftEntity();
        right.setStepId(1L);
        right.setCraft(" 净洗 ");
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(step(1)), List.of(), List.of(left, right)));
        right.setStepId(2L);
        assertDoesNotThrow(() -> MaterialProcessValidation.validate(List.of(step(1), step(2)), List.of(), List.of(left, right)));
    }

    /** 类型字段不能传入其他合法枚举值跨来源取档。 */
    @Test
    void rejectWrongBusinessKind() {
        assertFalse(MaterialProcessSources.accepts("ownerId", MaterialProcessSource.ACCESSORY));
        assertFalse(MaterialProcessSources.accepts("materialId", MaterialProcessSource.STYLE));
        assertFalse(MaterialProcessSources.accepts("recipientId", MaterialProcessSource.DEVELOPMENT));
        assertTrue(MaterialProcessSources.accepts("operationId", MaterialProcessSource.OUTSOURCE));
        assertTrue(MaterialProcessSources.accepts("materialId", MaterialProcessSource.ACCESSORY));
        assertThrows(BusinessException.class, () -> MaterialProcessValidation.validate(List.of(step(1)),
                List.of(line(2, "100")), List.of()));
    }

    /** 明细组允许查看而来源键被撤权，不能返回其主键、名称或调用对应查询。 */
    @Test
    void hiddenReferenceSuppressesKeyAndName() {
        when(fields.canView("materialProcess", "operationId")).thenReturn(false);
        var document = new MaterialProcessVO();
        references.present(document, new MaterialProcessRows.Contents(List.of(step(1)), List.of(), List.of()));
        assertNull(document.getSteps().getFirst().getOperationId());
        assertNull(document.getSteps().getFirst().getOperationLabel());
        verifyNoInteractions(sources);
    }

    /** 原档范围收窄后，来源键不再命中时不能继续显示旧标签。 */
    @Test
    void revokedSourceFailsClosed() {
        when(sources.lookup(MaterialProcessSource.OUTSOURCE, Set.of(77L), null, false)).thenReturn(Map.of());
        var contents = new MaterialProcessRows.Contents(List.of(step(1)), List.of(), List.of());
        assertThrows(BusinessException.class, () -> references.present(new MaterialProcessVO(), contents));
    }

    /** 使用已保存工序键，不允许用其他原档的工序行插入用料。 */
    @Test
    void foreignStepCannotReceiveNewRows() {
        var lines = mock(MaterialProcessLineDao.class);
        var service = new MaterialProcessRows(mock(MaterialProcessStepDao.class), lines, mock(MaterialProcessCraftDao.class),
                fields, mock(PageDesignService.class), mock(MaterialProcessReferences.class));
        var input = new MaterialProcessUpdateDTO();
        var line = new MaterialProcessAddDTO.Line();
        line.setStepId(999L);
        input.setNewMaterials(List.of(line));
        var contents = new MaterialProcessRows.Contents(List.of(step(1)), List.of(), List.of());
        assertThrows(BusinessException.class, () -> service.save(1L, contents, input));
        verifyNoInteractions(lines);
    }

    /** 目标工序已审核时，不能因原版本匹配而允许覆盖。 */
    @Test
    void approvedDestinationRemainsIntact() {
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of(), 4L));
        var service = new MaterialProcessService(dao, sources, rows, mock(MaterialProcessReferences.class),
                mock(PageDesignService.class), mock(UserService.class), fields, new DataScopeOperations(resolver), resolver,
                mock(BizNoUtil.class));
        var source = new MaterialProcessEntity();
        source.setId(1L);
        source.setVersion(1);
        source.setOwnerKind("DEVELOPMENT");
        source.setOwnerId(3L);
        source.setStatus("APPROVED");
        var target = new MaterialProcessEntity();
        target.setId(2L);
        target.setVersion(2);
        target.setOwnerKind("FABRIC");
        target.setOwnerId(4L);
        target.setStatus("APPROVED");
        when(dao.selectOne(any())).thenReturn(source, source, target, target);
        when(rows.verify(1L)).thenReturn(new MaterialProcessRows.Contents(List.of(step(1)), List.of(), List.of()));
        var input = new MaterialProcessActionDTO.Transfer();
        input.setId(1L);
        input.setVersion(1);
        input.setOwnerVersion(0);
        input.setFabricId(4L);
        input.setFabricVersion(0);
        input.setTargetId(2L);
        input.setTargetVersion(2);
        input.setReplace(true);
        assertThrows(BusinessException.class, () -> service.transfer(input));
        verify(sources).target("FABRIC", 4L, 0);
        verify(rows, never()).copy(anyLong(), any(), any());
        verify(dao, never()).update(any(MaterialProcessEntity.class), any());
    }
}
