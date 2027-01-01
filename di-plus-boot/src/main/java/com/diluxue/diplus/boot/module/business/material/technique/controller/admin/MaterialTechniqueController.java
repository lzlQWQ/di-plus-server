package com.diluxue.diplus.boot.module.business.material.technique.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueAddDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.query.MaterialTechniqueQueryDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueExcelVO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueVO;
import com.diluxue.diplus.boot.module.business.material.technique.service.MaterialTechniqueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 面料工艺目录主级与明细独立维护。
 * @author Codex
 * @since 2026/12/31
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "物料管理·面料工艺目录")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/material/technique")
public class MaterialTechniqueController {

    private final MaterialTechniqueService service;

    /** 面料工艺目录·分页查询，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"material:technique:query"}, type = "admin")
    @Operation(summary = "面料工艺目录·分页查询")
    public ResponseDTO<PageResult<MaterialTechniqueVO>> queryPage(@Valid @ModelAttribute MaterialTechniqueQueryDTO query) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 面料工艺目录·查询详情，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"material:technique:query"}, type = "admin")
    @Operation(summary = "面料工艺目录·查询详情")
    public ResponseDTO<MaterialTechniqueVO> queryDetail(@PathVariable Long id) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 面料工艺目录·新增，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:technique:query", "material:technique:add"}, type = "admin")
    @Operation(summary = "面料工艺目录·新增")
    public ResponseDTO<String> create(@Valid @RequestBody MaterialTechniqueAddDTO input) {
        // 服务层处理来源、字段和状态校验。
        return ResponseDTO.ok(service.create(input));
    }

    /** 面料工艺目录·修改，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:technique:query", "material:technique:update"}, type = "admin")
    @Operation(summary = "面料工艺目录·修改")
    public ResponseDTO<Void> update(@Valid @RequestBody MaterialTechniqueUpdateDTO input) {
        // 服务层处理来源、字段和状态校验。
        service.update(input);
        // 更新不回显受控数据，调用方重新读取当前版本。
        return ResponseDTO.ok();
    }

    /** 面料工艺目录·删除，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:technique:query", "material:technique:delete"}, type = "admin")
    @Operation(summary = "面料工艺目录·删除")
    public ResponseDTO<Void> delete(@Valid @RequestBody MaterialTechniqueUpdateDTO.Action input) {
        // 服务层处理来源、字段和状态校验。
        service.delete(input);
        // 删除成功不返回旧内容。
        return ResponseDTO.ok();
    }

    /** 面料工艺目录·导出，校验入参 -> 调用同范围业务服务 -> 返回授权结果。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:technique:query", "material:technique:export"}, type = "admin")
    @Operation(summary = "面料工艺目录·导出")
    public void export(@Valid @ModelAttribute MaterialTechniqueQueryDTO query, HttpServletResponse response) throws IOException {
        // 服务层处理来源、字段和状态校验。
        var sheet = service.exportRows(query);
        // 固定列由统一字段注册裁剪，动态列按同次查询的授权布局追加。
        ExcelUtil.exportExcelWithDynamicColumns(response, "面料工艺目录.xlsx", MaterialTechniqueExcelVO.class, sheet.rows(), sheet.columns());
    }
}
