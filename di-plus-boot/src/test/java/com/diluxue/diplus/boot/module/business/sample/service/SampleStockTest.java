package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleStockDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleStockEntity;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleStockActionEnum.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleStockService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 逐件实存与授权边界，避免通过重复过账、错仓、错借样行绕过库存。
 * @author DiPlus
 * @since 2026/12/29
 */
class SampleStockTest {
    /** 模拟样品订单有权而结存隐藏 -> 拒绝排序和过账 -> 无查询或写入副作用。 */
    @Test
    void hiddenBalanceCannotSortOrPost() {
        // 当前账号具备操作权限，独立收回结存查看。
        var fields=mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canView("sampleOrder","stockBalance")).thenReturn(false);
        var ledger=mock(SampleStockDao.class);
        var service=new SampleStockService(ledger,null,null,fields,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 隐藏列不允许借助排序探测库存。
            var input=new SampleStockQueryDTO();
            var sort=new PageParam.HeaderSort();
            sort.setField("balance");
            sort.setAsc(true);
            input.setHeaderSort(sort);
            assertThrows(BusinessException.class,() -> service.history(new SampleDocument(),input));
            // 同一账号也不能通过借还隐式扣库。
            assertThrows(BusinessException.class,() -> service.loanMovement(new SampleDocument(),new SampleDocument(),List.of(),BORROW));
            verifyNoInteractions(ledger);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 扫描两件不同仓的标签 -> 仅一仓可操作 -> 整批在第一笔写入之前失败。 */
    @Test
    void oneUnauthorizedWarehouseStopsWholeBatch() {
        // 查看两仓，但只允许操作 7 号仓。
        var resolver=mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,1L,List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(7L)));
        var fields=mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var ledger=mock(SampleStockDao.class);
        var warehouses=mock(BasicWarehouseDao.class);
        var service=new SampleStockService(ledger,warehouses,resolver,fields,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 仅同一订单下的两个标签参与过账。
            var source=new SampleDocument();
            source.id=9L;
            var a=new SampleLine();
            a.pieceCode="S-1-1";
            var b=new SampleLine();
            b.pieceCode="S-1-2";
            var first=move(null,RECEIPT,7L,null,null);
            first.setPieceCode(a.pieceCode);
            var second=move(null,RECEIPT,8L,null,null);
            second.setPieceCode(b.pieceCode);
            when(ledger.current(9L,Set.of(a.pieceCode,b.pieceCode))).thenReturn(List.of(first,second));
            assertThrows(BusinessException.class,() -> service.loanMovement(source,new SampleDocument(),List.of(a,b),BORROW));
            verifyNoInteractions(warehouses);
            verify(ledger,never()).insert(any(SampleStockEntity.class));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 正常入库 -> 普通出库 -> 依次冲销 -> 以最新版本重新入库。 */
    @Test
    void issueAndReverseMustUseLastEvent() {
        // 一件首次收货，不能重复入库或从别仓发出。
        var receipt=move(null,RECEIPT,7L,null,null);
        receipt.setId(100L);
        assertEquals(1,receipt.getBalance());
        assertThrows(BusinessException.class,() -> move(receipt,RECEIPT,7L,null,null));
        assertThrows(BusinessException.class,() -> move(receipt,ISSUE,8L,null,null));
        // 出库后不能再发出同件，旧流水冲销也会拒绝。
        var out=move(receipt,ISSUE,7L,null,null);
        out.setId(101L);
        assertEquals(100L,out.getPreviousId());
        assertEquals(-1,out.getDelta());
        assertThrows(BusinessException.class,() -> move(out,BORROW,7L,77L,88L));
        assertThrows(BusinessException.class,() -> reversal(out,100L));
        // 撤销出库后才能撤销原收货。
        var restored=move(out,reversal(out,101L),7L,null,null);
        restored.setId(102L);
        var cancelled=move(restored,reversal(restored,102L),7L,null,null);
        assertEquals(REVERSE_IN,cancelled.getActionCode());
        assertEquals(0,cancelled.getBalance());
        assertEquals(1,move(cancelled,RECEIPT,8L,null,null).getBalance());
    }

    /** 先借出 -> 拒绝错行、错仓及手工入库 -> 正确归还或撤审恢复原仓。 */
    @Test
    void loanCannotBeReversedByManualReceipt() {
        // 仅允许指向原单原行的一次回补。
        var borrowed=move(move(null,RECEIPT,7L,null,null),BORROW,7L,77L,88L);
        borrowed.setId(23L);
        assertThrows(BusinessException.class,() -> reversal(borrowed,23L));
        assertThrows(BusinessException.class,() -> move(borrowed,RECEIPT,7L,null,null));
        assertThrows(BusinessException.class,() -> move(borrowed,RETURN,8L,77L,88L));
        assertThrows(BusinessException.class,() -> move(borrowed,RETURN,7L,77L,89L));
        assertThrows(BusinessException.class,() -> move(borrowed,REVOKE,7L,78L,88L));
        // 归还或撤审后允许重新借出。
        for (var action:List.of(REVOKE,RETURN)) {
            var restored=move(borrowed,action,7L,77L,88L);
            restored.setId(24L);
            if (action==REVOKE) assertEquals(REVERSE_IN,reversal(restored,24L));
            else assertThrows(BusinessException.class,() -> reversal(restored,24L));
            assertEquals(1,restored.getBalance());
            assertThrows(BusinessException.class,() -> move(restored,action,7L,77L,88L));
            assertEquals(0,move(restored,BORROW,7L,78L,90L).getBalance());
        }
    }

    /** 核对可用仓、类型、仓库范围 -> 越权时拒绝。 */
    @Test
    void warehouseRequiresCorrectTypeAndScope() {
        // 不接受通用仓、根节点、停用仓。
        var row=new BasicWarehouseEntity();
        row.setType(WarehouseTypeEnum.SAMPLE.getValue());
        row.setEnabled(true);
        assertFalse(usable(row));
        row.setParentId(10L);
        assertTrue(usable(row));
        row.setEnabled(false);
        assertFalse(usable(row));
        row.setEnabled(true);
        row.setType(WarehouseTypeEnum.GENERAL.getValue());
        assertFalse(usable(row));
        // 仅允许仓库集合明确覆盖的编号。
        var scope=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(10L));
        assertTrue(includes(scope,10L));
        assertFalse(includes(scope,11L));
        assertFalse(includes(null,10L));
    }

    /** 解析实际 XML -> 检查混合授权、库存视图和空仓拒绝条件均进入分页 SQL。 */
    @Test
    void queryRestrictsWarehouseAndLoanBeforePagination() throws Exception {
        // 仅编译 SQL 绑定，不连接数据库。
        var path="mapper/business/sample/SampleStockDao.xml";
        var config=new Configuration();
        try (var stream=Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream,config,path,config.getSqlFragments()).parse();
        }
        // 混合授权须保留括号，最新流水判定不可提前按仓排除。
        var data=new SampleStockQueryDTO();
        data.setSourceId(9L);
        data.setCurrentOnly(true);
        var scope=new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS,1L,List.of(4L));
        var statement=config.getMappedStatement(SampleStockDao.class.getName()+".history");
        var sql=statement.getBoundSql(Map.of("query",data,"warehouses",Set.of(6L),"loans",scope)).getSql();
        assertTrue(sql.contains("h.department_id IN"));
        assertTrue(sql.contains("OR h.create_by="));
        assertTrue(sql.contains("n.previous_id=e.id"));
        assertTrue(sql.contains("e.warehouse_id IN"));
        // 直接请求手工过账不能跳过借单字段和范围校验。
        var previous=config.getMappedStatement(SampleStockDao.class.getName()+".visible");
        assertTrue(previous.getBoundSql(Map.of("eventId",1L)).getSql().contains("1=0"));
        assertTrue(previous.getBoundSql(Map.of("eventId",1L,"loans",scope)).getSql().contains("OR h.create_by="));
        assertTrue(statement.getBoundSql(Map.of("query",data,"warehouses",Set.of(),"loans",scope)).getSql().contains("1=0"));
    }
}
