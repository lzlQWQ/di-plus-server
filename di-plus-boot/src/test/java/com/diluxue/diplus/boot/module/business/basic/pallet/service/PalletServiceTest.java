package com.diluxue.diplus.boot.module.business.basic.pallet.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletAddDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletExcelVO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 托盘字段、手填编码锁定与装卸汇总边界。
 * @author Codex
 * @since 2026/12/29
 */
class PalletServiceTest {
    /** 检查输入输出映射与只读列无冲突。 */
    @Test
    void registersFields() {
        assertDoesNotThrow(() -> new FieldAccess(PalletVO.class, PalletVO.Create.class, PalletVO.Line.class,
                PalletVO.LineCreate.class, PalletVO.Report.class, PalletAddDTO.class, PalletUpdateDTO.class,
                PalletUpdateDTO.Key.class, PalletExcelVO.class));
    }

    /** 旧码保留前导零，自动编码不允许改写。 */
    @Test
    void preservesIdentity() {
        var row = new PalletEntity();
        row.setCode("001");
        row.setAutoCode(false);
        assertEquals("0002", PalletService.editedCode(row, " 0002 "));
        row.setAutoCode(true);
        assertEquals("001", PalletService.editedCode(row, "001"));
        assertThrows(BusinessException.class, () -> PalletService.editedCode(row, "002"));
        assertThrows(BusinessException.class, () -> PalletService.editedCode(row, " "));
    }

    /** 最后一箱卸盘后件数必须归零，禁止负数以及空箱占位。 */
    @Test
    void checksOccupancy() {
        assertDoesNotThrow(() -> PalletService.checkTotals(0, 0));
        assertDoesNotThrow(() -> PalletService.checkTotals(2, 12));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(0, 1));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(1, 0));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(-1, -1));
    }

    /** 换仓必须空盘，同仓移动保持在盘数量。 */
    @Test
    void requiresEmptyBeforeWarehouseChange() {
        var row = new PalletEntity();
        row.setWarehouseId(1L);
        row.setBoxCount(1);
        assertDoesNotThrow(() -> PalletService.checkMove(row, 1L));
        assertThrows(BusinessException.class, () -> PalletService.checkMove(row, 2L));
        assertThrows(BusinessException.class, () -> PalletService.checkMove(row, null));
        row.setBoxCount(0);
        assertDoesNotThrow(() -> PalletService.checkMove(row, 2L));
    }
}
