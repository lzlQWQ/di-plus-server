package com.diluxue.diplus.boot.module.business.finished.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 分码资料只从当前款号的已审核版本带入。 */
@ExtendWith(MockitoExtension.class)
class FinishedSampleSourceTest {
    @Mock ProductItemTechService tech;
    @Mock ProductItemTechVersionDao versions;
    @Mock FieldAccess fields;
    @InjectMocks FinishedSampleSource source;

    @BeforeAll
    static void metadata() {
        var type = ProductItemTechVersionEntity.class;
        if (TableInfoHelper.getTableInfo(type) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
    }

    @Test
    void approvedGradeCannotBeIgnoredByRevokingWashPermission() {
        var doc = new FinishedInspection();
        doc.sampleId = 1L;
        var version = new ProductItemTechVersionEntity();
        version.setApprovedFlag(true);
        version.setVersion(7);
        when(versions.selectOne(any())).thenReturn(version);
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("product:item:query", "product:item:techQuery"));
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productItemTechGrade", "washValue")).thenReturn(false);
            assertThrows(BusinessException.class, () -> source.captureGrade(doc, 10L, Set.of("M"), false));
            verifyNoInteractions(tech);
            when(fields.canView("productItemTechGrade", "washValue")).thenReturn(true);
            var grade = new ProductItemTechVO();
            grade.setApprovedFlag(true);
            grade.setVersion(7);
            var row = new ProductItemTechVO.Row();
            row.setName("胸围");
            row.setStyleSize("M");
            row.setMeasureUnit("cm");
            row.setMeasureValue(new BigDecimal("42.0000"));
            row.setWashValue(new BigDecimal("41"));
            row.setPositiveError(BigDecimal.ONE);
            row.setNegativeError(new BigDecimal("-0.5"));
            var other = new ProductItemTechVO.Row();
            other.setStyleSize("S");
            other.setMeasureValue(BigDecimal.TEN);
            grade.setRows(List.of(row, other));
            when(tech.queryDetail(10L, "grade")).thenReturn(grade);
            source.captureGrade(doc, 10L, Set.of("M"), false);
            assertEquals(7, doc.gradeVersion);
            assertEquals(1, doc.lines.size());
            var line = doc.lines.getFirst();
            assertEquals("42", line.standard);
            assertEquals(new BigDecimal("41"), line.washStandard);
            assertEquals(new BigDecimal("0.5"), line.negativeTolerance);
            grade.setVersion(8);
            assertThrows(BusinessException.class, () -> source.captureGrade(doc, 10L, Set.of("M"), false));
        }
    }
}
