package com.diluxue.diplus.boot.module.business.basic;

import cn.dev33.satoken.stp.StpLogic;
import cn.idev.excel.FastExcel;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationImportDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationExcelVO;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationImporter;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseImportDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseImporter;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 仓库和库位的真实工作簿往返、预检与分批输出。
 * @author lzl
 */
class WarehouseExcelTest {

    /** 注册实际目录，并为每个用例隔离当前用户。 */
    private final FieldAccess fields = MvcConfig.fieldAccess();
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final BasicLocationDao locations = mock(BasicLocationDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** 安装真实字段目录，隔离外部登录与授权存储。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(warehouses.lockRoot()).thenReturn(1L);
    }

    /** 清理当前线程权限。 */
    @AfterEach
    void logout() {
        RequestUtil.remove();
    }

    /** 将文本写回下载的模板，并核对列数。 */
    private static MockMultipartFile filled(MockHttpServletResponse response, String... values) throws Exception {
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()));
             var buffer = new ByteArrayOutputStream()) {
            var sheet = book.getSheetAt(0);
            assertEquals(values.length, sheet.getRow(0).getLastCellNum());
            var row = sheet.createRow(1);
            for (int i = 0; i < values.length; i++) row.createCell(i).setCellValue(values[i]);
            book.write(buffer);
            return new MockMultipartFile("file", "仓库档案.xlsx", null, buffer.toByteArray());
        }
    }

    /** 从第二行开始构造修正回传，保留原始行号。 */
    @SafeVarargs
    private static <T> ExcelImportRequestDTO<T> corrected(T... inputs) {
        var request = new ExcelImportRequestDTO<T>();
        request.setRows(IntStream.range(0, inputs.length).mapToObj(index -> {
            var row = new ExcelImportRowDTO<T>();
            row.setData(inputs[index]);
            row.setRowNumber(2 + index);
            return row;
        }).toList());
        return request;
    }

    /** 隔离登录信息，动作仍通过真实服务中的权限分支。 */
    private MockedStatic<StpAdminUtil> permissions() {
        var logic = mock(StpLogic.class);
        var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        auth.when(StpAdminUtil::getLogic).thenReturn(logic);
        return auth;
    }

    /** 上级依赖排序、循环、重码和模板枚举。 */
    @Test
    void warehouseWorkbookAndCorrections() throws Exception {
        var root = new BasicWarehouseEntity();
        root.setId(1L);
        root.setEnabled(true);
        root.setName("仓库");
        root.setCode("ROOT");
        when(warehouses.selectList(any())).thenReturn(List.of(root));
        var service = mock(BasicWarehouseService.class);
        var importer = new BasicWarehouseImporter(validator, service, fields, resolver, warehouses);
        try (var auth = permissions()) {
            var response = new MockHttpServletResponse();
            importer.downloadTemplate(response);
            var file = filled(response, "1", "001", "东区", "通用仓", "正品仓", "01", "收货");
            assertEquals(1, importer.importExcel(file).getSavedCount());
            verify(service).saveImported(argThat(rows -> rows.getFirst().getParentId().equals(1L)
                    && rows.getFirst().getType() == 9 && rows.getFirst().getCode().equals("001")));
            clearInvocations(service);
            var a = new BasicWarehouseImportDTO();
            a.setName("子仓");
            a.setCode("A");
            a.setParentCode("B");
            var b = new BasicWarehouseImportDTO();
            b.setName("父仓");
            b.setCode("B");
            b.setParentCode("A");
            assertEquals(2, importer.importRows(corrected(a, b)).getInvalidCount());
            assertEquals(2, importer.importRows(corrected(a, a)).getInvalidCount());
            verifyNoInteractions(service);
            b.setParentCode("ROOT");
            assertEquals(2, importer.importRows(corrected(a, b)).getSavedCount());
            verify(service).saveImported(argThat(rows -> rows.getFirst().getCode().equals("B")
                    && rows.getLast().getParentLabel().equals("B")));
            var tooMany = corrected(a);
            tooMany.setRows(Collections.nCopies(1001, tooMany.getRows().getFirst()));
            assertThrows(BusinessException.class, () -> importer.importRows(tooMany));
        }
    }

    /** 同一批预检后改仓名，事务必须在首次写入前中止。 */
    @Test
    void locationWorkbookRechecksWarehouseAtSave() throws Exception {
        var owner = new BasicWarehouseEntity();
        owner.setId(2L);
        owner.setParentId(1L);
        owner.setName("东区");
        owner.setCode("001");
        owner.setVersion(4);
        owner.setEnabled(true);
        when(warehouses.selectList(any())).thenReturn(List.of(owner));
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(owner));
        var service = mock(BasicLocationService.class);
        var importer = new BasicLocationImporter(validator, service, fields, resolver, warehouses);
        ReflectionTestUtils.setField(importer, "locations", locations);
        try (var auth = permissions()) {
            var response = new MockHttpServletResponse();
            importer.downloadTemplate(response);
            var file = filled(response, "001", "东区", "A2", "货架一", "停用", "1", "否", "0", "2", "3");
            assertEquals(1, importer.importExcel(file).getSavedCount());
            verify(StpAdminUtil.getLogic()).checkPermission("basic:location:disable");
            verify(service).saveImported(argThat(rows -> !rows.getFirst().getEnabled()
                    && rows.getFirst().getIsEmptyBox() && rows.getFirst().getShelfNo() == 0));
            var input = new BasicLocationImportDTO();
            input.setWarehouseCode("001");
            input.setWarehouseName("西区");
            input.setName("货架二");
            assertEquals(1, importer.importRows(corrected(input)).getInvalidCount());
            input.setWarehouseName("东区");
            var proxy = mock(BasicLocationService.class);
            var writer = WarehouseArchiveTest.locationService(warehouses, locations, resolver, fields, proxy);
            doAnswer(call -> {
                List<BasicLocationEntity> rows = call.getArgument(0);
                assertEquals(4, rows.getFirst().getExpectedWarehouseVersion());
                owner.setName("东区新仓");
                owner.setVersion(5);
                writer.saveImported(rows);
                return null;
            }).when(service).saveImported(anyList());
            assertEquals("记录已变更，请刷新后核对",
                    assertThrows(BusinessException.class, () -> importer.importRows(corrected(input))).getMessage());
            verifyNoInteractions(proxy);
        }
    }

    /** 只导出获准列，超过常见分页上限仍然按页序读完。 */
    @Test
    void exportKeepsFullOrderAndVisibleHeaders() throws Exception {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grant = new UserPermission();
        grant.setFieldPermissions(List.of(new UserPermission.FieldGrant("basicLocation", "name", true, false)));
        RequestUtil.setPermissionSource(() -> grant);
        try (var scope = fields.activate()) {
            var row = new BasicLocationExcelVO();
            row.setCode("不应导出");
            row.setName("东区");
            var last = new BasicLocationExcelVO();
            last.setName("西区");
            var response = new MockHttpServletResponse();
            ExcelUtil.exportBatches(response, "库位.xlsx", "库位", BasicLocationExcelVO.class,
                    page -> page <= 10 ? Collections.nCopies(1000, row) : page == 11 ? List.of(last) : List.of());
            try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                var sheet = workbook.getSheetAt(0);
                assertEquals(1, sheet.getRow(0).getLastCellNum());
                assertEquals("库位名称", sheet.getRow(0).getCell(0).getStringCellValue());
                assertEquals("东区", sheet.getRow(10000).getCell(0).getStringCellValue());
                assertEquals("西区", sheet.getRow(10001).getCell(0).getStringCellValue());
            }
            var denied = new MockHttpServletResponse();
            assertThrows(BusinessException.class, () -> ExcelUtil.exportBatches(denied, "库位.xlsx", "库位",
                    BasicLocationExcelVO.class, page -> List.of()));
            RequestUtil.setPermissionSource(UserPermission::new);
            assertThrows(BusinessException.class, () -> ExcelUtil.exportBatches(denied, "库位.xlsx", "库位",
                    BasicLocationExcelVO.class, page -> List.of(row)));
            assertEquals(0, denied.getContentAsByteArray().length);
        }
    }

    /** 缩小单个工作表的行上限，验证同一批横跨两张表且续表重新写标题。 */
    @Test
    void rollsOverWithinBatch() throws Exception {
        var row = new BasicWarehouseExcelVO();
        row.setName("西仓");
        var first = fields.prepareExport(BasicWarehouseExcelVO.class, List.of(row, row, row));
        var output = new ByteArrayOutputStream();
        try (var writer = FastExcel.write(output).build()) {
            IntFunction<FieldAccess.FilteredExport> next = page -> null;
            ReflectionTestUtils.invokeMethod(ExcelUtil.class, "writeBatches", writer, "仓库", first, next, 3);
        }
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(2, book.getNumberOfSheets());
            assertEquals(3, book.getSheetAt(0).getPhysicalNumberOfRows());
            assertEquals(2, book.getSheetAt(1).getPhysicalNumberOfRows());
            assertEquals(first.heads().getFirst().getFirst(), book.getSheetAt(1).getRow(0).getCell(0).getStringCellValue());
        }
    }
}
