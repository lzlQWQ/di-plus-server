package com.diluxue.diplus.boot.module.business.material.development.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentAddDTO;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 面料开发单写入状态和旧请求防重。
 * @author Codex
 * @since 2026/12/29
 */
class DevelopmentServiceTest {
    /** 注册实际 DTO、展示与导出模型，验证独立新增及编辑项。 */
    @Test
    void registerBusinessFields() {
        // 独立构造字段目录，重复、只读写入或未映射属性都会直接失败。
        var fields = new FieldAccess(DevelopmentVO.class, DevelopmentVO.Create.class,
                DevelopmentAddDTO.class, DevelopmentUpdateDTO.class, DevelopmentExcelVO.class);
        for (var key : List.of("name", "fillDate", "materialId", "composition", "spec", "yarnCount",
                "density", "weight", "technique", "demand", "remark")) {
            // 同一业务值的新建与修改能力分别登记。
            assertTrue(fields.definition("materialDevelopment", key).editable());
            assertTrue(fields.definition("materialDevelopmentCreate", key).editable());
        }
        for (var key : List.of("number", "status", "createBy", "createTime", "updateBy", "updateTime")) {
            // 业务单号、状态与审计信息不得经表单修改。
            assertFalse(fields.definition("materialDevelopment", key).editable());
        }
        // 技术主键和版本不可授权。
        assertFalse(fields.catalog().stream().anyMatch(field -> List.of("id", "version").contains(field.fieldCode())));
    }

    /** 对每种状态分别验证全部前置状态及重放请求。 */
    @Test
    void rejectStaleAndMismatchedTransitions() {
        // 用同一版本验证三个不同状态，防止版本正确时绕过操作前置条件。
        var row = new DevelopmentEntity();
        row.setVersion(8);
        for (var state : DevelopmentStatus.values()) {
            row.setStatus(state.name());
            for (var expected : DevelopmentStatus.values()) {
                if (expected == state) {
                    // 原状态正确且版本匹配时允许继续。
                    assertDoesNotThrow(() -> DevelopmentService.verify(row, 8, expected));
                } else {
                    // 旧操作即使持有最新版本也不可执行。
                    assertThrows(BusinessException.class, () -> DevelopmentService.verify(row, 8, expected));
                }
            }
            // 旧版本和伪造新版本均拒绝。
            assertThrows(BusinessException.class, () -> DevelopmentService.verify(row, 7, state));
            assertThrows(BusinessException.class, () -> DevelopmentService.verify(row, 9, state));
        }
    }
}
