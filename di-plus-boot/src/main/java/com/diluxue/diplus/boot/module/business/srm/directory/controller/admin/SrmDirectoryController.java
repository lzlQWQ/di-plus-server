package com.diluxue.diplus.boot.module.business.srm.directory.controller.admin;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryAddDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.query.SrmDirectoryQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.srm.directory.service.SrmDirectoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

/**
 * 公司级供货目录，不以档案分组或原料节点代替规范路径。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·供货分类")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/srm/directory")
public class SrmDirectoryController {

    private final SrmDirectoryService service;

    /** 验证动作与参数 -> 查询供货分类树 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "查询供货分类树")
    @GetMapping("/list")
    @SaCheckPermission(value = "srm:directory:query", type = "admin")
    public ResponseDTO<List<SrmDirectoryVO>> queryList(@Validated(PageParam.Filter.class) @ModelAttribute SrmDirectoryQueryDTO input) {
        // 将查询供货分类树交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.queryList(input));
    }

    /** 验证动作与参数 -> 分页查询供货分类 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "分页查询供货分类")
    @GetMapping("/page")
    @SaCheckPermission(value = "srm:directory:query", type = "admin")
    public ResponseDTO<PageResult<SrmDirectoryVO>> queryPage(@Valid @ModelAttribute SrmDirectoryQueryDTO input) {
        // 将分页查询供货分类交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 验证动作与参数 -> 查询供货分类详情 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "查询供货分类详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "srm:directory:query", type = "admin")
    public ResponseDTO<SrmDirectoryVO> queryDetail(@PathVariable Long id) {
        // 将查询供货分类详情交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 验证动作与参数 -> 查询启用供货分类选项 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "查询启用供货分类选项")
    @GetMapping("/options")
    @SaCheckPermission(value = "srm:directory:query", type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Validated(PageParam.Filter.class) @ModelAttribute SrmDirectoryQueryDTO input) {
        // 将查询启用供货分类选项交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.queryOptions(input));
    }

    /** 验证动作与参数 -> 查询去重供货名单 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "查询去重供货名单")
    @GetMapping("/{id}/partners")
    @SaCheckPermission(value = {"srm:directory:query", "srm:directory:partners"}, type = "admin")
    public ResponseDTO<List<SrmDirectoryVO.Partner>> queryPartners(@PathVariable Long id) {
        // 将查询去重供货名单交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.queryPartners(id));
    }

    /** 验证动作与参数 -> 新增供货分类 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "新增供货分类")
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:directory:query", "srm:directory:add"}, type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody SrmDirectoryAddDTO input) {
        // 将新增供货分类交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.create(input));
    }

    /** 验证动作与参数 -> 修改供货分类 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "修改供货分类")
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:directory:query", "srm:directory:update"}, type = "admin")
    public ResponseDTO<Void> update(@Valid @RequestBody SrmDirectoryUpdateDTO input) {
        // 将修改供货分类交给目录服务，避免在控制器拼装业务数据。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 验证动作与参数 -> 启停供货分类 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "启停供货分类")
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:directory:query", "srm:directory:status"}, type = "admin")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody SrmDirectoryUpdateDTO.Status input) {
        // 将启停供货分类交给目录服务，避免在控制器拼装业务数据。
        service.updateStatus(input);
        return ResponseDTO.ok();
    }

    /** 验证动作与参数 -> 预检供货分类导入行 -> 返回统一响应，业务拒绝沿用异常处理。 */
    @Operation(summary = "预检供货分类导入行")
    @PostMapping("/precheck")
    @RepeatSubmit
    @SaCheckPermission(value = {"srm:directory:query", "srm:directory:precheck", "srm:directory:add"}, type = "admin")
    public ResponseDTO<List<SrmDirectoryVO.Check>> previewRows(@Valid @RequestBody SrmDirectoryAddDTO.Batch input) {
        // 将预检供货分类导入行交给目录服务，避免在控制器拼装业务数据。
        return ResponseDTO.ok(service.checkRows(input));
    }
}
