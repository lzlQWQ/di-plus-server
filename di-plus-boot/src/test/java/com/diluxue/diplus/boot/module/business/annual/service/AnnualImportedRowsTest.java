package com.diluxue.diplus.boot.module.business.annual.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAllocationDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualAssignmentDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualPlanDao;
import com.diluxue.diplus.boot.module.business.annual.dao.AnnualQuotaDao;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualAllocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAllocationEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageNotifications;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 年度原单复用真实操作权限和页面版本核对，越过入口后在首个明细读取处停止。
 * @author DiPlus
 * @since 2027/01/01
 */
class AnnualImportedRowsTest {
    /** 已确认布局对应旧版本，切换发布版本不改变业务单据版本。 */
    private final PageDesignDao layouts = mock(PageDesignDao.class);
    /** 保留真实的发布版本检查，其他依赖无联网或持久化行为。 */
    private final PageDesignService design = new PageDesignService(layouts, mock(FieldAccess.class),
            mock(SnowflakeIdGenerator.class), mock(PageNotifications.class));
    /** 已过原单查询范围且处于可修改草稿状态。 */
    private final AnnualAccess access = mock(AnnualAccess.class);
    /** 真实明细查询边界，正常原单授权必须到达此处，权限或版本不符时必须在此之前失败。 */
    private final IllegalStateException reached = new IllegalStateException("进入原单明细校验");

    /** 按给定权限建立本次合成请求，既有修改权不包含同资源的导入权。 */
    private void login(String... actions) {
        // 此处只设置按次授权，不授管理员身份。
        var permissions = new UserPermission();
        // 每次完全替换模拟的有效权限，避免沿用撤权前的集合。
        permissions.setPermissionList(List.of(actions));
        // 保留实际权限解析与范围判断，用户对象只作线程内测试。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
    }

    /** 步骤一 -> 验证换版与业务撤权 -> 步骤二 -> 复核应用导入权和纯手工编辑 -> 步骤三 -> 拒绝旧业务版本。 */
    private void checkImport(String resource, String prefix, Executable save, Runnable removeMarker,
                             Runnable restoreMarker, Runnable changeVersion) {
        // 同一原单版本，布局再次发布后不能将旧导入列按新结构保存。
        login("annual:plan:query", "annual:allocation:query", prefix + "update", prefix + "import");
        when(layouts.current(resource)).thenReturn(new PageDesignDao.Page(resource, 6, "{}"));
        assertThrows(BusinessException.class, save);
        verify(layouts).current(resource);

        // 撤导入权但仍保留原单修改权，旧导入必须拒绝而手工录入仍可继续。
        login("annual:plan:query", "annual:allocation:query", prefix + "update");
        assertThrows(BusinessException.class, save);
        removeMarker.run();
        assertSame(reached, assertThrows(IllegalStateException.class, save));
        verifyNoMoreInteractions(layouts);

        // 后续采用重新导出的同版文件，复核通过后进入原单原有行检查。
        restoreMarker.run();
        login("annual:plan:query", "annual:allocation:query", prefix + "update", prefix + "import");
        assertSame(reached, assertThrows(IllegalStateException.class, save));
        verify(layouts, times(2)).current(resource);

        // 仍有用户导入权时，单独撤销本应用对当前单据的明细导入路径。
        verifyOpenImport(resource, save, removeMarker, restoreMarker);

        // 即便页面版本正确，业务版本变化后仍先拒绝原单。
        changeVersion.run();
        assertThrows(BusinessException.class, save);
        verifyNoMoreInteractions(layouts);
    }

    /**
     * 步骤一 -> 仅拒绝本单导入接口 -> 步骤二 -> 纯手工更新仍可继续 -> 步骤三 -> 恢复授权后核对路径及版本。
     * @param resource 当前原单的资源编码
     * @param save 真实更新入口，至首个明细读取处中止
     * @param removeMarker 切换为无导入标记的手工更新
     * @param restoreMarker 恢复本次确认的布局版本
     */
    private void verifyOpenImport(String resource, Executable save, Runnable removeMarker, Runnable restoreMarker) {
        // 企划和分配的工作簿须各自授权，分配额外复核上游查询不应被误拒。
        String route = "annualPlan".equals(resource) ? "POST /openapi/annual/plan/{id}/row-fields/import"
                : "POST /openapi/annual/allocation/{id}/row-fields/import";
        // 通过同一异常对象确认失败来自应用准入，并非用户缺权或版本冲突。
        var denied = new BusinessException("本应用未获该工作簿导入授权");
        // 仅为当前请求设置测试应用，完成后由 release 清理全部线程状态。
        RequestUtil.setOpenAccount(31L);
        // 阻断应发生在读取布局和明细之前。
        RequestUtil.setOpenRouteVerifier(key -> {
            if (route.equals(key)) throw denied;
            assertEquals("GET /openapi/annual/plan/{id}", key);
        });
        assertSame(denied, assertThrows(BusinessException.class, save));
        verifyNoMoreInteractions(layouts);
        // 去掉标记后只沿用手工编辑权限，不扩大原有更新入口的授权要求。
        removeMarker.run();
        assertSame(reached, assertThrows(IllegalStateException.class, save));
        verifyNoMoreInteractions(layouts);
        // 复授后准确记录下游路径，仍须检查同版布局。
        var checked = new ArrayList<String>();
        RequestUtil.setOpenRouteVerifier(checked::add);
        restoreMarker.run();
        assertSame(reached, assertThrows(IllegalStateException.class, save));
        assertTrue(checked.contains(route));
        verify(layouts, times(3)).current(resource);
    }

    /** 已有企划导入后继续改值，提交到真实保存入口验证次序。 */
    @Test
    void planChecksImportedEdits() {
        // 固定本人可改原单，业务版本与布局版本特意不同。
        var doc = new AnnualPlanEntity();
        doc.setId(17L);
        doc.setVersion(2);
        doc.setStatus("DRAFT");
        when(access.plan(17L, true)).thenReturn(doc);
        when(access.quotas(17L, true)).thenThrow(reached);
        // 行键和列编码均出自合成原单，保留导入后继续编辑的值。
        var line = new AnnualPlanUpdateDTO.Line();
        line.setId(101L);
        line.setRowExtensions(Map.of("ext_2", List.of("继续编辑")));
        // 预览后换版，单据仍为旧记录版本。
        var input = new AnnualPlanUpdateDTO();
        input.setId(17L);
        input.setVersion(2);
        input.setRowImportRevision(5);
        input.setLines(List.of(line));
        // 仅在真实旧行读取处中止，测试不会进入写库分支。
        var service = new AnnualPlanService(access, mock(AnnualSources.class), mock(AnnualPlanDao.class),
                mock(AnnualQuotaDao.class), mock(DataScopeOperations.class), mock(BizNoUtil.class), design);
        checkImport("annualPlan", "annual:plan:", () -> service.update(input),
                () -> input.setRowImportRevision(null), () -> input.setRowImportRevision(6), () -> input.setVersion(1));
    }

    /** 分配引用同一上游，工作簿明确清空也要复核导入权限和页面版本。 */
    @Test
    void allocationChecksImportedClears() {
        // 上游归属查询与原单锁定由模拟对象给出同一份原记录。
        var parent = new AnnualPlanEntity();
        var doc = new AnnualAllocationEntity();
        doc.setId(18L);
        doc.setVersion(2);
        doc.setStatus("DRAFT");
        when(access.parent(18L, true)).thenReturn(parent);
        when(access.batch(18L, parent, true)).thenReturn(doc);
        when(access.lines(18L, true)).thenThrow(reached);
        // 带键的空数组必须保留清空含义。
        var line = new AnnualAllocationUpdateDTO.Line();
        line.setId(102L);
        line.setRowExtensions(Map.of("ext_3", List.of()));
        // 该布局在填稿后升版，业务记录保持原版。
        var input = new AnnualAllocationUpdateDTO();
        input.setId(18L);
        input.setVersion(2);
        input.setRowImportRevision(5);
        input.setLines(List.of(line));
        // 同时保留来源企划查询条件和分配原操作权。
        var service = new AnnualAllocationService(access, mock(AnnualSources.class), mock(AnnualAllocationDao.class),
                mock(AnnualAssignmentDao.class), mock(DataScopeOperations.class), mock(BizNoUtil.class), design,
                mock(ProductItemService.class));
        checkImport("annualAllocation", "annual:allocation:", () -> service.update(input),
                () -> input.setRowImportRevision(null), () -> input.setRowImportRevision(6), () -> input.setVersion(1));
    }

    /** 移除线程身份，避免测试之间共享权限。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }
}
