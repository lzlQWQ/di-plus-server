package com.diluxue.diplus.base.common.util;

import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@link ExcelUtil#exportExcelWithDynamicColumns} 固定受控列裁剪、动态追加列合并与异常拦截契约。
 *
 * @author lzl
 * @since 2026/12/24
 */
class ExcelUtilDynamicColumnTest {

    /**
     * 每次测试结束后清理请求上下文，防止权限与会话复核状态残留到其他用例。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清除当前线程全部上下文。</p>
     */
    @AfterEach
    void tearDown() {
        // 清理线程本地变量，保障各测试方法权限与会话回调互不污染
        RequestUtil.remove();
    }

    /**
     * 验证固定受控列按字段权限裁剪并与动态追加列按行对齐合并导出，同时在开流前复核会话。
     *
     * <p>执行流程：步骤一 -> 注册受控导出模型并仅授予 code 查看权（隐藏 secretNote） ->
     * 步骤二 -> 传入 2 条数据与 2 个动态列调用 exportExcelWithDynamicColumns ->
     * 步骤三 -> 读回工作簿核对页签名、列顺序、单元格值及会话复核触发。</p>
     *
     * @throws Exception 工作簿解析或导出异常时抛出
     */
    @Test
    void mergesAuthorizedFixedColumnsAndDynamicColumnsInWorkbook() throws Exception {
        // 构造受控字段权限注册表并激活至当前线程
        FieldAccess access = new FieldAccess(SampleControlledExportVO.class);
        // 准备两条待导出样本记录
        SampleControlledExportVO row1 = new SampleControlledExportVO("ZP01", "衣长", "内部备注1");
        SampleControlledExportVO row2 = new SampleControlledExportVO("ZP02", "胸围", "内部备注2");
        // 构造业务层已授权的动态尺码列清单
        List<ExcelUtil.DynamicColumn> dynamicColumns = List.of(
                new ExcelUtil.DynamicColumn("S", List.of("68.5", "96.0")),
                new ExcelUtil.DynamicColumn("M", List.of("70.0", "100.0"))
        );

        try (FieldAccess.Scope ignored = access.activate()) {
            // 统计开流前会话复核被执行的次数
            AtomicInteger sessionChecks = new AtomicInteger();
            RequestUtil.setSessionVerifier(sessionChecks::incrementAndGet);
            // 仅授予编码与名称查看权，隐藏内部备注列
            RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                    new UserPermission.FieldGrant("demoSizePart", "code", true, false),
                    new UserPermission.FieldGrant("demoSizePart", "name", true, false)
            )));

            // 执行固定受控列 + 动态追加列合并导出
            MockHttpServletResponse response = new MockHttpServletResponse();
            ExcelUtil.exportExcelWithDynamicColumns(
                    response,
                    "尺寸部位档案.xlsx",
                    SampleControlledExportVO.class,
                    List.of(row1, row2),
                    dynamicColumns
            );

            // 验证会话复核已在开流前被调用
            assertTrue(sessionChecks.get() >= 1);
            // 读回生成的 XLSX 校验页签名、裁剪后的固定列与动态追加列内容
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                assertEquals("尺寸部位档案", workbook.getSheetName(0));
                Sheet sheet = workbook.getSheetAt(0);
                Row header = sheet.getRow(0);
                Row firstData = sheet.getRow(1);
                Row secondData = sheet.getRow(2);

                assertEquals(4, header.getPhysicalNumberOfCells());
                assertEquals("编码", header.getCell(0).getStringCellValue());
                assertEquals("名称", header.getCell(1).getStringCellValue());
                assertEquals("S", header.getCell(2).getStringCellValue());
                assertEquals("M", header.getCell(3).getStringCellValue());

                assertEquals("ZP01", firstData.getCell(0).getStringCellValue());
                assertEquals("衣长", firstData.getCell(1).getStringCellValue());
                assertEquals("68.5", firstData.getCell(2).getStringCellValue());
                assertEquals("70.0", firstData.getCell(3).getStringCellValue());

                assertEquals("ZP02", secondData.getCell(0).getStringCellValue());
                assertEquals("胸围", secondData.getCell(1).getStringCellValue());
                assertEquals("96.0", secondData.getCell(2).getStringCellValue());
                assertEquals("100.0", secondData.getCell(3).getStringCellValue());
            }
        }
    }

    /**
     * 验证固定列全无查看权但存在已授权动态列时可仅导出动态列，均无可见列时返回 30005 且不写流。
     *
     * <p>执行流程：步骤一 -> 撤销全部固定列查看权 ->
     * 步骤二 -> 传入非空动态列验证仅输出动态列 ->
     * 步骤三 -> 传入空动态列验证抛出 NO_PERMISSION(30005) 且不设下载头、不写流。</p>
     *
     * @throws Exception 工作簿解析或导出异常时抛出
     */
    @Test
    void allowsDynamicOnlyWhenFixedHiddenAndRejects30005WhenAllColumnsHidden() throws Exception {
        // 构造受控字段权限注册表并激活至当前线程
        FieldAccess access = new FieldAccess(SampleControlledExportVO.class);
        // 准备单条导出样本
        SampleControlledExportVO row = new SampleControlledExportVO("ZP01", "衣长", "内部备注");

        try (FieldAccess.Scope ignored = access.activate()) {
            // 不授予任何固定列查看权限
            RequestUtil.setPermissionSource(() -> permissionOf(List.of()));

            // 1. 固定列全部隐藏但存在已授权动态列时，仅写出动态列
            MockHttpServletResponse dynamicOnlyResponse = new MockHttpServletResponse();
            ExcelUtil.exportExcelWithDynamicColumns(
                    dynamicOnlyResponse,
                    "仅动态列.xlsx",
                    SampleControlledExportVO.class,
                    List.of(row),
                    List.of(new ExcelUtil.DynamicColumn("L", List.of("72.0")))
            );
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(dynamicOnlyResponse.getContentAsByteArray()))) {
                Sheet sheet = workbook.getSheetAt(0);
                assertEquals(1, sheet.getRow(0).getPhysicalNumberOfCells());
                assertEquals("L", sheet.getRow(0).getCell(0).getStringCellValue());
                assertEquals("72.0", sheet.getRow(1).getCell(0).getStringCellValue());
            }

            // 2. 固定列与动态列均无可见列时必须抛出 30005 且不输出响应体与下载头
            MockHttpServletResponse deniedResponse = new MockHttpServletResponse();
            BusinessException noPermission = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcelWithDynamicColumns(
                            deniedResponse,
                            "无可见列.xlsx",
                            SampleControlledExportVO.class,
                            List.of(row),
                            List.of()
                    ));
            assertEquals(UserErrorCode.NO_PERMISSION, noPermission.getErrorCode());
            assertEquals(0, deniedResponse.getContentAsByteArray().length);
            assertNull(deniedResponse.getHeader("Content-Disposition"));
        }
    }

    /**
     * 验证空数据、动态列行数错位与会话失效均在开流前中止且不污染响应。
     *
     * <p>执行流程：步骤一 -> 授予固定列查看权 ->
     * 步骤二 -> 分别验证空数据返回 DATA_NOT_EXIST、行数不对齐返回 PARAM_ERROR、会话失效返回 LOGIN_STATE_INVALID。</p>
     */
    @Test
    void rejectsEmptyDataMismatchedRowsAndExpiredSessionBeforeWritingStream() {
        // 构造受控字段权限注册表并激活至当前线程
        FieldAccess access = new FieldAccess(SampleControlledExportVO.class);
        // 准备单条导出样本
        SampleControlledExportVO row = new SampleControlledExportVO("ZP01", "衣长", "内部备注");

        try (FieldAccess.Scope ignored = access.activate()) {
            // 授予编码查看权以越过零可见列检查
            RequestUtil.setPermissionSource(() -> permissionOf(List.of(
                    new UserPermission.FieldGrant("demoSizePart", "code", true, false)
            )));

            // 1. 空数据按原业务返回 DATA_NOT_EXIST 且不写响应
            MockHttpServletResponse emptyDataResponse = new MockHttpServletResponse();
            BusinessException emptyError = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcelWithDynamicColumns(
                            emptyDataResponse,
                            "空数据.xlsx",
                            SampleControlledExportVO.class,
                            List.of(),
                            List.of()
                    ));
            assertEquals(UserErrorCode.DATA_NOT_EXIST, emptyError.getErrorCode());
            assertEquals(0, emptyDataResponse.getContentAsByteArray().length);
            assertNull(emptyDataResponse.getHeader("Content-Disposition"));

            // 2. 动态列单元格数量与导出数据条数不匹配返回 PARAM_ERROR
            MockHttpServletResponse mismatchResponse = new MockHttpServletResponse();
            BusinessException mismatchError = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcelWithDynamicColumns(
                            mismatchResponse,
                            "行数不匹配.xlsx",
                            SampleControlledExportVO.class,
                            List.of(row),
                            List.of(new ExcelUtil.DynamicColumn("S", List.of("68.5", "70.0")))
                    ));
            assertEquals(UserErrorCode.PARAM_ERROR, mismatchError.getErrorCode());
            assertEquals(0, mismatchResponse.getContentAsByteArray().length);

            // 3. 会话失效时拒绝导出且不设置下载头
            RequestUtil.setSessionVerifier(() -> {
                throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
            });
            MockHttpServletResponse expiredResponse = new MockHttpServletResponse();
            BusinessException sessionError = assertThrows(BusinessException.class, () ->
                    ExcelUtil.exportExcelWithDynamicColumns(
                            expiredResponse,
                            "失效会话.xlsx",
                            SampleControlledExportVO.class,
                            List.of(row),
                            List.of(new ExcelUtil.DynamicColumn("S", List.of("68.5")))
                    ));
            assertEquals(UserErrorCode.LOGIN_STATE_INVALID, sessionError.getErrorCode());
            assertEquals(0, expiredResponse.getContentAsByteArray().length);
            assertNull(expiredResponse.getHeader("Content-Disposition"));
        }
    }

    /**
     * 构造仅含指定字段授权集合的测试权限对象。
     *
     * <p>执行流程：步骤一 -> 创建 UserPermission 并写入字段授权清单返回。</p>
     *
     * @param grants 字段授权列表
     * @return 测试用户权限对象
     */
    private static UserPermission permissionOf(List<UserPermission.FieldGrant> grants) {
        // 封装当前用例所需的字段授权视图
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(grants);
        return permission;
    }

    /**
     * 用于验证动态追加列受控导出的测试模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    @FieldResource(value = "demoSizePart", name = "示例尺寸部位", purpose = FieldResource.Purpose.EXPORT)
    static class SampleControlledExportVO {

        /** 部位编码。 */
        @ExcelProperty("编码")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", order = 1)
        private String code;

        /** 部位名称。 */
        @ExcelProperty("名称")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", order = 2)
        private String name;

        /** 内部备注（用于测试无权裁剪）。 */
        @ExcelProperty("内部备注")
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "内部备注", order = 3)
        private String secretNote;

        /**
         * 构造测试导出行。
         *
         * <p>执行流程：步骤一 -> 赋值编码、名称与内部备注字段。</p>
         *
         * @param code 编码
         * @param name 名称
         * @param secretNote 内部备注
         */
        SampleControlledExportVO(String code, String name, String secretNote) {
            this.code = code;
            this.name = name;
            this.secretNote = secretNote;
        }
    }
}
