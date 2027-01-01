package com.diluxue.diplus.boot.module.business.material.gallery.category.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.query.MaterialGalleryCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryExcelVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.service.MaterialGalleryCategoryService;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryPreviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 材质分类授权查询、原档管理及受保护图片。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·材质分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/gallery-category")
public class MaterialGalleryCategoryController {

    private final MaterialGalleryCategoryService service;

    /** 材质分类·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"material:galleryCategory:query"}, type = "admin")
    @Operation(summary = "材质分类·分页查询")
    public ResponseDTO<PageResult<MaterialGalleryCategoryVO>> queryPage(@Valid @ModelAttribute MaterialGalleryCategoryQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 材质分类·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"material:galleryCategory:query"}, type = "admin")
    @Operation(summary = "材质分类·查询详情")
    public ResponseDTO<MaterialGalleryCategoryVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 材质分类·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:add"}, type = "admin")
    @Operation(summary = "材质分类·新增")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialGalleryCategoryAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 材质分类·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:update"}, type = "admin")
    @Operation(summary = "材质分类·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialGalleryCategoryUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 材质分类·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:delete"}, type = "admin")
    @Operation(summary = "材质分类·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialGalleryCategoryUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 材质分类·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:export"}, type = "admin")
    @Operation(summary = "材质分类·导出")
    public void export(@Valid @ModelAttribute MaterialGalleryCategoryQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "材质分类.xlsx", MaterialGalleryCategoryExcelVO.class, sheet.rows(), sheet.columns());
    }

    /** 新增时上传暂存图片 -> 原档保存时按用途和本人绑定。 */
    @PostMapping(value = "/pictures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:add", "support:file:upload"}, type = "admin")
    @Operation(summary = "材质分类·上传新档图片")
    public ResponseDTO<String> upload(@RequestParam MultipartFile file) {
        // 未保存的图片不提供下载地址。
        return ResponseDTO.ok(service.upload(null, null, file));
    }

    /** 编辑时先查原档权限和版本，暂存图片只可替换本行。 */
    @PostMapping(value = "/{id}/pictures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "material:galleryCategory:update", "support:file:upload"}, type = "admin")
    @Operation(summary = "材质分类·上传替换图片")
    public ResponseDTO<String> updatePicture(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero Integer version,
                                        @RequestParam MultipartFile file) {
        // 上传失败不改变当前生效的图片。
        return ResponseDTO.ok(service.upload(id, version, file));
    }

    /** 用户放弃编辑 -> 复核所有权 -> 逻辑废弃未绑定图片。 */
    @DeleteMapping("/pictures/{fileId}")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:galleryCategory:query", "support:file:upload"}, type = "admin")
    @Operation(summary = "材质分类·丢弃暂存图片")
    public ResponseDTO<Void> removeDraftPicture(@PathVariable @Positive Long fileId, @RequestParam(required = false) @Positive Long id,
                                     @RequestParam(required = false) @PositiveOrZero Integer version) {
        // 写入前按新增或编辑权限和当前用途复核。
        service.discard(id, version, fileId);
        return ResponseDTO.ok();
    }

    /** 每次请求重新检查来源和版本 -> 按档案绑定返回图片流。 */
    @GetMapping("/{id}/picture")
    @SaCheckPermission(value = "material:galleryCategory:query", type = "admin")
    @Operation(summary = "材质分类·读取当前私有附件")
    public void downloadPicture(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero Integer version,
                        HttpServletResponse response) throws IOException {
        // 未授权文件不暴露原文件名或地址。
        service.download(id, version, response);
    }

    /** 按实际原件及原档版本生成受限文字，不执行工作簿逻辑。 */
    @GetMapping("/{id}/picture/preview")
    @SaCheckPermission(value = "material:galleryCategory:query", type = "admin")
    @Operation(summary = "材质分类·预览 Excel 原件")
    public ResponseDTO<MaterialGalleryPreviewVO> previewWorkbook(@PathVariable @Positive Long id,
            @RequestParam @PositiveOrZero Integer version, HttpServletResponse response) throws IOException {
        // 不让客户端中间缓存保留可能已经撤权的文字。
        response.setHeader("Cache-Control", "private, no-store");
        return ResponseDTO.ok(service.previewWorkbook(id, version));
    }

    /** 分类下拉，按当前账号的有效范围返回有权查看的编码和名称。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "material:galleryCategory:query", type = "admin")
    @Operation(summary = "材质分类·下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 成功回读后才可使用所选分类及其最新版本。
        return ResponseDTO.ok(service.queryOptions());
    }
}
