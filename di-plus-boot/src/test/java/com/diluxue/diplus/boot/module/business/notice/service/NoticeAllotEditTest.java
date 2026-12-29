package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeLineDao;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.DeliverySignatureDao;
import com.diluxue.diplus.boot.module.business.supply.service.DeliverySignatureGuard;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/**
 * 按真实服务入口验证智能调拨的正反向写保护。具备所有菜单权限也不能改写自动生成单。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeAllotEditTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final StockDocumentDao transfers = mock(StockDocumentDao.class);
    private final NoticeDao documents = mock(NoticeDao.class);
    private final NoticeLineDao demands = mock(NoticeLineDao.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final NoticeSource sources = mock(NoticeSource.class);
    private final NoticeDocument notice = new NoticeDocument();
    private NoticeService notices;

    /** 模拟已授权、已锁定的未审通知，并设置有效调拨关联。 */
    @BeforeEach
    void prepare() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        notice.id = 7L;
        notice.kind = NoticeKind.fabric.name();
        notice.sourceType = "plan";
        notice.sourceId = 15L;
        notice.status = "DRAFT";
        notice.version = 2;
        notice.warehouseId = 8L;
        when(documents.exists(any())).thenReturn(true);
        when(documents.lock(notice.id)).thenReturn(notice.id);
        when(documents.selectById(notice.id)).thenReturn(notice);
        when(documents.selectOne(any())).thenReturn(notice);
        when(transfers.exists(any())).thenReturn(true);
        notices = new NoticeService(documents, demands, sources, null, mock(DataScopeOperations.class), resolver,
                fields, null, null, warehouses, null, null, null);
        var guard = new NoticeAllot(null, null, null, null, null, null, transfers, null);
        ReflectionTestUtils.setField(notices, "allot", guard);
    }

    @AfterEach
    void cleanup() {
        RequestUtil.remove();
    }

    /** 强制断言错误来自调拨关联校验，而非缺失登录或仓库权限。 */
    private static void blocked(String message, Executable write) {
        var failure = assertThrows(BusinessException.class, write);
        assertTrue(failure.getMessage().contains(message), failure.getMessage());
    }

    /** 进入已配库待复核 -> 拦截本人强审及旁路 -> 检查撤权和旧版本，均不得进入领料步骤。 */
    @Test
    void forcedIssueCannotBeSelfReviewedOrReleasedBeforeReview() {
        // 按持锁的通知记录识别申请人，不能在审核正文中覆盖。
        notice.status = "ALLOCATED";
        notice.forceReason = "急件领料";
        notice.forceBy = 91L;
        when(RequestUtil.getRequestUser().getUserId()).thenReturn(notice.forceBy);
        var input = new NoticeUpdateDTO.Transition(notice.id, notice.version, null);
        blocked("申请人不能复核", () -> notices.transition(NoticeKind.fabric, "forceReview", input));
        // 处于待审时，普通转单、二次发起、作废或直接释放均不得改变原配库预占。
        for (var action : List.of("transfer", "forceOut", "release", "void")) {
            blocked("强制出库待审状态", () -> notices.transition(NoticeKind.fabric, action, input));
        }
        // 即使换成他人复核，也要求最新版本及原因查看权。
        when(RequestUtil.getRequestUser().getUserId()).thenReturn(92L);
        var stale = new NoticeUpdateDTO.Transition(notice.id, notice.version - 1, null);
        blocked("通知已变化", () -> notices.transition(NoticeKind.fabric, "forceReview", stale));
        when(fields.canView(NoticeKind.fabric.resource, "forceReason")).thenReturn(false);
        blocked("权限", () -> notices.transition(NoticeKind.fabric, "forceReview", input));
        verifyNoInteractions(sources, warehouses, transfers);
    }

    @Test
    void lockedTransferRejectsFormHeaderExtensionAndLineWorkbook() {
        var transfer = new StockDocument();
        transfer.id = 9L;
        transfer.status = "DRAFT";
        transfer.version = 1;
        transfer.warehouseId = 11L;
        transfer.targetWarehouseId = notice.warehouseId;
        transfer.noticeAllotId = notice.id;
        when(transfers.selectList(any())).thenReturn(List.of(transfer));
        when(transfers.lock(transfer.id)).thenReturn(transfer.id);
        when(transfers.selectOne(any())).thenReturn(transfer);
        var lines = mock(StockLineDao.class);
        var stock = new StockService(transfers, lines, fields, null, mock(DataScopeOperations.class), resolver,
                null, mock(StockReferences.class), null, null, null, null);
        var input = new StockUpdateDTO();
        input.setId(transfer.id);
        input.setVersion(transfer.version);
        var kind = StockKind.transfer;
        blocked("智能调拨单不能改写", () -> stock.save(kind, input, false));
        blocked("智能调拨单不能改写", () -> stock.lockExtensionUpdates(kind, List.of(transfer.id)));
        blocked("智能调拨单不能改写", () -> stock.workbook(kind, transfer.id, true));
        blocked("智能调拨单不能改写", () -> stock.recordExtensionChange(kind, transfer.id, transfer.version));
        verify(transfers, times(3)).lock(transfer.id);
        verifyNoInteractions(lines);
    }

    @Test
    void linkedNoticeRejectsFormHeaderExtensionAndLineWorkbook() {
        var kind = NoticeKind.accessory;
        var input = new NoticeUpdateDTO();
        input.setId(notice.id);
        input.setVersion(notice.version);
        blocked("存在有效调拨", () -> notices.save(kind, input, false));
        blocked("存在有效调拨", () -> notices.verifyExtensionUpdate(kind, notice.id));
        blocked("存在有效调拨", () -> notices.workbook(kind, notice.id, true));
        blocked("存在有效调拨", () -> notices.recordExtensionChange(kind, notice.id, notice.version));
        verify(documents, times(3)).lock(notice.id);
        verifyNoInteractions(demands);
    }

    @Test
    void everyTransferTransitionRequiresVisibleOriginalNotice() {
        var transfer = new StockDocument();
        transfer.id = 9L;
        transfer.version = 1;
        transfer.warehouseId = 11L;
        transfer.targetWarehouseId = notice.warehouseId;
        transfer.noticeAllotId = notice.id;
        when(transfers.selectList(any())).thenReturn(List.of(transfer));
        when(transfers.lock(transfer.id)).thenReturn(transfer.id);
        when(transfers.selectOne(any())).thenReturn(transfer);
        // 调拨仍可操作，原通知已不在经办人范围内。
        when(documents.exists(any())).thenReturn(false);
        var lines = mock(StockLineDao.class);
        var stock = new StockService(transfers, lines, fields, null, mock(DataScopeOperations.class), resolver,
                null, mock(StockReferences.class), null, null, null, null);
        var beans = new StaticListableBeanFactory();
        beans.addBean("notices", notices);
        ReflectionTestUtils.setField(stock, "notices", beans.getBeanProvider(NoticeService.class));
        // 删除必须先通过真实签收保护，再复核通知权限。普通调拨默认未签收。
        var deliveries = mock(DeliverySignatureDao.class);
        ReflectionTestUtils.setField(stock, "deliverySignatures", new DeliverySignatureGuard(deliveries));
        var input = new StockUpdateDTO.Transition(transfer.id, transfer.version);
        for (var action : List.of("approve", "post", "unapprove", "reverse", "void", "delete")) {
            transfer.status = switch (action) {
                case "post", "unapprove" -> "APPROVED";
                case "reverse" -> "POSTED";
                default -> "DRAFT";
            };
            blocked("请核对通知", () -> stock.transition(StockKind.transfer, action, input));
        }
        verify(documents, times(6)).exists(any());
        verify(deliveries).exists(any());
        verifyNoInteractions(lines);
        // 即使可以查看原通知，已被送货签收引用的调拨也不得直接删除。
        when(documents.exists(any())).thenReturn(true);
        when(deliveries.exists(any())).thenReturn(true);
        transfer.status = "DRAFT";
        blocked("请先撤销签收", () -> stock.transition(StockKind.transfer, "delete", input));
        verify(deliveries, times(2)).exists(any());
        verify(transfers, never()).delete(any());
        verifyNoInteractions(lines);
        // 授权恢复后仍不能手工反审自动调拨，冲销后作废是独立释放路径。
        var disabled = new BasicWarehouseEntity();
        disabled.setEnabled(false);
        when(warehouses.selectList(any())).thenReturn(List.of(disabled));
        when(warehouses.shareByIds(any())).thenReturn(List.of(disabled));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        transfer.status = "APPROVED";
        blocked("智能调拨单不能反审核", () -> stock.transition(StockKind.transfer, "unapprove", input));
        verifyNoInteractions(lines);
    }

    @Test
    void releaseChecksHistoricalOrderAndBothWarehousesWithoutDemandingActiveArchives() {
        notice.status = "APPROVED";
        var disabled = new BasicWarehouseEntity();
        disabled.setEnabled(false);
        disabled.setIsAutoAllot(false);
        when(warehouses.selectList(any())).thenReturn(List.of(disabled));
        when(warehouses.shareByIds(any())).thenReturn(List.of(disabled));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        notices.guardAllot(notice.id, 11L, notice.warehouseId, true);
        verify(sources).header(NoticeKind.fabric, notice);
        verify(warehouses).shareByIds(List.of(11L));
        verify(warehouses).shareByIds(List.of(notice.warehouseId));
        verifyNoInteractions(demands);
    }

    @Test
    void pendingTransferBlocksApprovalAllocationIssueAndSourceRemoval() {
        var input = new NoticeUpdateDTO.Transition(notice.id, notice.version, null);
        for (var action : List.of("approve", "void", "delete", "allocate", "transfer")) {
            notice.status = switch (action) {
                case "allocate" -> "APPROVED";
                case "transfer" -> "ALLOCATED";
                default -> "DRAFT";
            };
            var reason = List.of("approve", "allocate", "transfer").contains(action) ? "关联调拨全部过账" : "存在有效调拨";
            blocked(reason, () -> notices.transition(NoticeKind.fabric, action, input));
        }
        verify(documents, times(5)).lock(notice.id);
        verify(transfers, times(5)).exists(any());
    }
}
