package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 外协单据关联边界及生产行归属验证。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class CooperationReferencesTest {
    /** 逐项拒绝字段时，无权请求不能触达来源 DAO。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 查询和操作仓库分别配置，验证授权不对称。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 员工锁模拟停用、系统账号和普通员工。 */
    private final UserDao users = mock(UserDao.class);
    /** 其他依赖留空，若失权后仍进入数据库查询会直接失败。 */
    private final BasicLocationDao bins = mock(BasicLocationDao.class);
    private final CooperationReferences references = new CooperationReferences(fields, null, resolver,
            null, null, null, null, null, null, null, null, null, null, users, null, null, bins);

    /** 开放菜单 -> 模拟字段独立授权 -> 用例按需撤回字段。 */
    @BeforeEach
    void login() {
        // 管理员仅用于免除菜单依赖，字段和范围交由各自的模拟实现判定。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    /** 每例完成 -> 移除当前线程的测试账户。 */
    @AfterEach
    void logout() {
        // 保证同线程后续用例不会继承管理员身份。
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 访问同一批单据 -> 仓库查询范围只解析一次 -> 切换应用或用户时立即隔离。 */
    @Test
    void warehouseCacheIsLimitedToTheActingAccount() {
        // 模拟批量读取同一个 HTTP 请求中的多个仓库。
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        var user = RequestUtil.getRequestUser();
        when(user.getUserId()).thenReturn(9L);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 9L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 6L, List.of()));
        assertTrue(references.canSeeWarehouse(22L));
        assertTrue(references.canSeeWarehouse(23L));
        verify(resolver).resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 应用身份与其他用户不能命中初始账号的缓存。
        RequestUtil.setOpenAccount(88L);
        assertFalse(references.canSeeWarehouse(22L));
        when(user.getUserId()).thenReturn(6L);
        assertTrue(references.canSeeWarehouse(22L));
        verify(resolver, times(3)).resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
    }

    /** 先验证启用直属库位 -> 跨仓、停用、撤权和退货入口均不可指定。 */
    @Test
    void binMustBelongToAuthorizedReceiptWarehouse() {
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
        var bin = new BasicLocationEntity();
        bin.setWarehouseId(22L);
        bin.setEnabled(true);
        when(bins.shareByIds(List.of(110L))).thenReturn(List.of(bin));
        references.verifyBins(processin,22L,Set.of(110L));
        assertThrows(BusinessException.class,() -> references.verifyBins(buyin,21L,Set.of(110L)));
        assertThrows(BusinessException.class,() -> references.verifyBins(buyreturn,22L,Set.of(110L)));
        bin.setEnabled(false);
        assertThrows(BusinessException.class,() -> references.verifyBins(fabricin,22L,Set.of(110L)));
        bin.setEnabled(true);
        when(fields.canView("basicLocation","name")).thenReturn(false);
        assertThrows(BusinessException.class,() -> references.verifyBins(accessoryin,22L,Set.of(110L)));
    }

    /** 核验单头、子表与来源逐层授权 -> 任意缺失即禁止候选及历史回显。 */
    @Test
    void inaccessibleSourcesNeverReturnIdentifiers() {
        // 未登记的生产来源不允许跨模块探测。
        assertThrows(BusinessException.class, () -> references.options(buy, "productionId", null, null));
        when(fields.canView(process.resource, "lines")).thenReturn(false);
        assertNull(references.label(process, "styleId", 1L));
        assertThrows(BusinessException.class, () -> references.options(process, "size", null, 1L));
        // 明细字段恢复后，来源 PO 撤权仍不得读取生产明细。
        when(fields.canView(process.resource, "lines")).thenReturn(true);
        when(fields.canView("productionOrderLine", "po")).thenReturn(false);
        assertNull(references.label(process, "productionLineId", 1L));
        assertThrows(BusinessException.class, () -> references.options(process, "productionLineId", null, 3L));
        // 只有面料权限不能探测辅料，反向同理。
        when(fields.canView("materialAccessory", "code")).thenReturn(false);
        assertNull(references.label(accessoryin, "materialId", 1L));
        assertThrows(BusinessException.class, () -> references.options(accessorypick, "materialId", null, null));
        when(fields.canView("materialItem", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> references.options(fabricissue, "materialId", null, null));
        // 合同类型和姓名不可见时，不能通过名称选项反查。
        when(fields.canView("basicCovenant", "covenantType")).thenReturn(false);
        when(fields.canView("systemUser", "realName")).thenReturn(false);
        assertNull(references.label(process, "contractId", 1L));
        assertThrows(BusinessException.class, () -> references.options(material, "employeeId", null, null));
    }

    /** 混合预载历史单与带制单的加工单 -> 撤销配码权限 -> 隐藏关联并拒绝用制单号筛选。 */
    @Test
    void revokedMpsLinesDoNotBlockOtherRecordsInTheSamePage() {
        // 只模拟查询所需的制单列，其他档案不参与本次预载。
        var linked = new CooperationDocument();
        linked.mpsId = 19L;
        // 旧单没有制单，和新单在同一页读取。
        var page = List.of(new CooperationDocument(), linked);
        // 制单自身按配码和款号权限判定，初始允许，随后撤销。
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(references, "mps", mps);
        when(mps.authorized("lines")).thenReturn(true);
        assertTrue(references.visible(process, "mpsId"));
        // 模拟撤权之后的新请求，历史查询不再接收无权主键。
        when(mps.authorized("lines")).thenReturn(false);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertDoesNotThrow(() -> references.preload(process, page, List.of()));
        assertNull(references.label(process, "mpsId", linked.mpsId));
        verify(mps, never()).historySources(anySet());
        // 生产单自身仍可见，不能借筛选或转单获知已隐藏的制单。
        assertTrue(references.visible(process, "productionId"));
        assertThrows(BusinessException.class, () -> references.mpsIds("QA"));
        assertThrows(BusinessException.class, () -> references.options(process, "mpsId", null, 2L));
    }

    /** 仅获准查看单个仓 -> 不能选仓或保存 -> 缺名称权时连仓库标签也不返回。 */
    @Test
    void warehouseQueryDoesNotPermitPosting() {
        // 当前只可查看 12 号仓，没有任何可操作仓。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(12L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(scope);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        assertTrue(references.canSeeWarehouse(12L));
        assertFalse(references.canSeeWarehouse(13L));
        assertTrue(references.options(buyin, "warehouseId", null, null).isEmpty());
        // 直接夹带查询可见仓也必须拒绝。
        var doc = new CooperationDocument();
        doc.warehouseId = 12L;
        assertThrows(BusinessException.class, () -> references.verify(buyin, doc, List.of()));
        when(fields.canView("basicWarehouse", "name")).thenReturn(false);
        assertFalse(references.canSeeWarehouse(12L));
        assertNull(references.label(buyin, "warehouseId", 12L));
    }

    /** 同一业务人员 -> 分别模拟专用账号、禁用、在职和范围外 -> 仅在职员工可用。 */
    @Test
    void employeeMustBeActiveVisibleAndHuman() {
        // 员工原授权范围由服务端解析后用于锁定。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        var doc = new CooperationDocument();
        doc.employeeId = 1L;
        var person = new UserEntity();
        person.setRealName("样例跟单员");
        person.setDisabledFlag(false);
        person.setUserUid("open:example");
        when(users.lockTarget(1L, scope)).thenReturn(person);
        assertThrows(BusinessException.class, () -> references.verify(process, doc, List.of()));
        // 禁用和范围外均不可用，普通在职授权员工可通过。
        person.setUserUid("regular");
        person.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> references.verify(process, doc, List.of()));
        person.setDisabledFlag(false);
        assertDoesNotThrow(() -> references.verify(process, doc, List.of()));
        when(users.lockTarget(1L, scope)).thenReturn(null);
        assertThrows(BusinessException.class, () -> references.verify(process, doc, List.of()));
    }

    /** 同款生产行 -> 逐项更改来源、PO、颜色及尺码 -> 校验 BOM 不混用生产额度。 */
    @Test
    void productionLineMustMatchEveryDimension() {
        // 一行授权生产订单明细及其空 PO 历史值。
        var line = new OrderLineEntity();
        line.setItemId(72L);
        line.setColor("灰");
        line.setSizeName("S");
        var sources = Map.of(42L, line);
        // 忽略历史空白，其他字段严格匹配。
        var row = new CooperationLine();
        row.lineType = "OUTPUT";
        row.styleId = 72L;
        row.color = "灰";
        row.size = "S";
        row.po = " ";
        row.productionLineId = 42L;
        assertTrue(CooperationReferences.matchesProduction(row, sources));
        assertFalse(CooperationReferences.matchesProduction(row, Map.of()));
        row.po = "PO-2";
        assertFalse(CooperationReferences.matchesProduction(row, sources));
        line.setPo("PO-2");
        row.size = "s";
        assertFalse(CooperationReferences.matchesProduction(row, sources));
        row.size = "S";
        row.color = "红";
        assertFalse(CooperationReferences.matchesProduction(row, sources));
        row.color = "灰";
        row.styleId = 73L;
        assertFalse(CooperationReferences.matchesProduction(row, sources));
        // 用料不能携带生产明细，手工单同样不能伪造来源。
        row.lineType = "BOM";
        assertFalse(CooperationReferences.matchesProduction(row, sources));
        row.productionLineId = null;
        assertTrue(CooperationReferences.matchesProduction(row, sources));
    }
}
