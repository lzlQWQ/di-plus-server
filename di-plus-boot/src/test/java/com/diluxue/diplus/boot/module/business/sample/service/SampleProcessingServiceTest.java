package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.time.LocalDate;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 样单端预览与转单的独立拒绝条件。未授权、状态不符及已占用时不读取任何原配码。 */
class SampleProcessingServiceTest {
    private final SampleDocumentDao documents=mock(SampleDocumentDao.class);
    private final FieldAccess fields=mock(FieldAccess.class);
    private final DataScopeOperations scopes=mock(DataScopeOperations.class,call -> call.getArgument(0));
    private final SampleService service=new SampleService(documents,null,fields,null,scopes,null,null,
            null,null,null,null,null,null,null);
    private final SampleDocument source=new SampleDocument();

    /** 仅准备范围内的已审样单，未授权路径不能进入档案与配码查询。 */
    @BeforeEach void setup() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"sample-processing"),SampleDocument.class);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        source.id=11L;
        source.styleId=21L;
        source.version=1;
        source.status="APPROVED";
        source.dueDate=LocalDate.of(2027,1,20);
        when(documents.lock(11L)).thenReturn(11L);
        when(documents.selectOne(any())).thenReturn(source);
    }

    /** 清除本次模拟身份。 */
    @AfterEach void clear() { RequestUtil.remove(); }

    /** 普通预览不锁原单。真实提交锁后重查全公司占用，拒绝重复转出。 */
    @Test void occupiedSourceIsRejectedInPreviewAndUnderLock() {
        when(documents.processingTaken(11L)).thenReturn(true);
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,false));
        verify(documents,never()).lock(anyLong());
        clearInvocations(documents);
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,true));
        var order=inOrder(documents);
        order.verify(documents).lock(11L);
        order.verify(documents).selectOne(any());
        order.verify(documents).processingTaken(11L);
    }

    /** 原单必须已审且仍在操作范围，人员关联查看不能用于转单。 */
    @Test void staleStatusAndOutOfScopeDoNotRevealOccupancy() {
        source.status="DRAFT";
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,false));
        when(documents.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,false));
        verify(documents,never()).processingTaken(anyLong());
    }

    /** 失去数量查看权时预览和锁定都拒绝。来源号被撤权后既不回显，也不能借逆向操作穿透。 */
    @Test void revokedSourceFieldsFailClosed() {
        when(fields.canView("sampleOrder","quantity")).thenReturn(false);
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,false));
        assertThrows(BusinessException.class,()->service.processingSource(11L,true,true));
        when(fields.canView("sampleOrder","number")).thenReturn(false);
        assertNull(service.processingNumber(11L,false));
        assertThrows(BusinessException.class,()->service.processingNumber(11L,true));
        verifyNoInteractions(documents);
    }
}
