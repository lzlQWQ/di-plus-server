package com.diluxue.diplus.boot.module.business.product.sizetranslate.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.query.ProductSizeTranslateQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateVO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.service.ProductSizeTranslateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 码制翻译参数维护和业务引用。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·码制翻译")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/size-translate")
public class ProductSizeTranslateController {

    private final ProductSizeTranslateService service;

    /** 码制翻译·分页查询，校验授权后按当前公司执行。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"product:sizeTranslate:query"}, type = "admin")
    @Operation(summary = "码制翻译·分页查询")
    public ResponseDTO<PageResult<ProductSizeTranslateVO>> queryPage(@Valid @ModelAttribute ProductSizeTranslateQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 码制翻译·查询详情，校验授权后按当前公司执行。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"product:sizeTranslate:query"}, type = "admin")
    @Operation(summary = "码制翻译·查询详情")
    public ResponseDTO<ProductSizeTranslateVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 码制翻译·新增，校验授权后按当前公司执行。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:sizeTranslate:query", "product:sizeTranslate:add"}, type = "admin")
    @Operation(summary = "码制翻译·新增")
    public ResponseDTO<String> create(@Valid @RequestBody ProductSizeTranslateAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 码制翻译·修改，校验授权后按当前公司执行。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:sizeTranslate:query", "product:sizeTranslate:update"}, type = "admin")
    @Operation(summary = "码制翻译·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductSizeTranslateUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 码制翻译·删除，校验授权后按当前公司执行。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"product:sizeTranslate:query", "product:sizeTranslate:delete"}, type = "admin")
    @Operation(summary = "码制翻译·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductSizeTranslateUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        return ResponseDTO.ok();
    }

    /** 码制翻译·导出，校验授权后按当前公司执行。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"product:sizeTranslate:query", "product:sizeTranslate:export"}, type = "admin")
    @Operation(summary = "码制翻译·导出")
    public void export(@Valid @ModelAttribute ProductSizeTranslateQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "码制翻译.xlsx", ProductSizeTranslateExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 码制翻译·查询条码译文，校验授权后按当前公司执行。 */
    @GetMapping("/translations")
    @SaCheckPermission(value = {"product:sizeTranslate:query", "product:sizeTranslate:resolve", "product:item:query", "product:barcode:query"}, type = "admin")
    @Operation(summary = "码制翻译·查询条码译文")
    public ResponseDTO<ProductSizeTranslateVO.Result> queryTranslation(@Valid @ModelAttribute ProductSizeTranslateQueryDTO.Lookup input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.resolve(input));
    }
}
