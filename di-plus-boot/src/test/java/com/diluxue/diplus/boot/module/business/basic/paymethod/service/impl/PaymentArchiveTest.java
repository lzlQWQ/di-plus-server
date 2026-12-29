package com.diluxue.diplus.boot.module.business.basic.paymethod.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodAddDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO;
import com.diluxue.diplus.boot.module.business.basic.purpose.service.impl.BasicPurposeServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 付款分类、结算用途及三页的字段模型契约。 */
class PaymentArchiveTest {
    /** 真实字段目录构建 -> 编辑和新增权限互不替代。 */
    @Test
    void registerFields() {
        var access = new FieldAccess(BasicPayMethodVO.class, BasicPayMethodVO.Creation.class,
                BasicPayMethodAddDTO.class, BasicPayMethodUpdateDTO.class, BasicPurposeVO.class,
                BasicPurposeVO.Creation.class, BasicPurposeAddDTO.class, BasicPurposeUpdateDTO.class,
                PartnerAccountChangeVO.class, PartnerAccountChangeVO.Creation.class,
                PartnerAccountChangeAddDTO.class, PartnerAccountChangeUpdateDTO.class);
        assertNotNull(access.definition("basicPurpose", "systemPreset"));
        assertNull(access.definition("basicPurposeCreate", "systemPreset"));
        assertNotNull(access.definition("basicPayMethodCreate", "ncCode"));
        assertNull(access.definition("partnerAccountChangeCreate", "approved"));
        assertNotNull(access.definition("partnerAccountChange", "approved"));
    }

    /** 分类不得冒充方式，方式对照必须成对。 */
    @Test
    void requirePairedMapping() {
        BasicPayMethodServiceImpl.validateMapping(true, null, null);
        BasicPayMethodServiceImpl.validateMapping(false, "N1", "转账");
        assertThrows(BusinessException.class, () -> BasicPayMethodServiceImpl.validateMapping(true, "N1", "转账"));
        assertThrows(BusinessException.class, () -> BasicPayMethodServiceImpl.validateMapping(false, "N1", " "));
    }

    /** 模拟已锁定的预置用途，原版本也不得删除。 */
    @Test
    void presetCannotBeDeleted() {
        var service = spy(new BasicPurposeServiceImpl(null, null, null, null, null));
        var row = new BasicPurposeEntity();
        row.setSystemPreset(true);
        row.setVersion(1);
        doReturn(row).when(service).getOne(any(Wrapper.class));
        var input = new BasicPurposeUpdateDTO.Action();
        input.setId(10L);
        input.setVersion(1);
        assertThrows(BusinessException.class, () -> service.delete(input));
    }

    /** 模拟持锁分类，拒绝回挂自身及过期的移动命令。 */
    @Test
    void cannotMoveToSelfOrUseStaleVersion() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = spy(new BasicPayMethodServiceImpl(fields, null, null, null, null));
        var row = new BasicPayMethodEntity();
        row.setId(18L);
        row.setCategory(true);
        row.setVersion(3);
        row.setSortOrder(1);
        doReturn(row).when(service).getOne(any(Wrapper.class));
        var input = new BasicPayMethodUpdateDTO.Position();
        input.setId(18L);
        input.setParentId(18L);
        input.setSortOrder(1);
        input.setVersion(2);
        assertTrue(assertThrows(BusinessException.class, () -> service.move(input)).getMessage().contains("刷新"));
        input.setVersion(3);
        assertTrue(assertThrows(BusinessException.class, () -> service.move(input)).getMessage().contains("自身"));
    }
}
