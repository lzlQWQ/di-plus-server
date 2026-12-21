package com.diluxue.diplus.boot.module.support.dict.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.ValidateList;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.dict.domain.dto.*;
import com.diluxue.diplus.base.module.support.dict.domain.dto.query.*;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictVO;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 数据字典 Controller
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.DICT)
@OperateLog
@RestController
@RequestMapping("/admin/support/dict")
public class AdminDictController extends SupportBaseController {

    @Resource
    private DictService dictService;

    // -------------------  获取全部数据 -------------------

    @Operation(summary = "获取全部数据（供前端缓存使用）")
    @GetMapping("/data/list")
    /**
     * Controller 端点 queryDataList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:dict:query", type = "admin")
    public ResponseDTO<List<DictDataVO>> queryDataList() {
        return ResponseDTO.ok(dictService.getAll());
    }

    @Operation(summary = "获取所有字典code")
    @GetMapping("/list")
    /**
     * Controller 端点 queryList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:dict:query", type = "admin")
    public ResponseDTO<List<DictVO>> queryList() {
        return ResponseDTO.ok(dictService.getAllDict());
    }

    // -------------------  字典 -------------------

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:dict:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<DictVO>> queryPage(@ModelAttribute @Valid DictQueryDTO queryDTO) {
        return ResponseDTO.ok(dictService.queryPage(queryDTO));
    }

    @Operation(summary = "添加")
    @PostMapping
    @SaCheckPermission(value = "support:dict:add", type = "admin")
    /**
     * Controller 端点 add 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> add(@RequestBody @Valid DictAddDTO addDTO) {
        return ResponseDTO.ok(dictService.add(addDTO));
    }

    @Operation(summary = "更新")
    @PutMapping
    @SaCheckPermission(value = "support:dict:update", type = "admin")
    /**
     * Controller 端点 update 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> update(@RequestBody @Valid DictUpdateDTO updateDTO) {
        return ResponseDTO.ok(dictService.update(updateDTO));
    }

    @Operation(summary = "启用/禁用")
    @PutMapping("/status")
    @SaCheckPermission(value = "support:dict:updateDisabled", type = "admin")
    /**
     * Controller 端点 updateStatus 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> updateStatus(@Valid @RequestBody DictStatusUpdateDTO form) {
        return ResponseDTO.ok(dictService.updateDisabled(form.getId()));
    }

    @Operation(summary = "批量删除")
    @DeleteMapping
    @SaCheckPermission(value = "support:dict:delete", type = "admin")
    /**
     * Controller 端点 batchDelete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param idList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDelete(@RequestBody ValidateList<Long> idList) {
        return ResponseDTO.ok(dictService.batchDelete(idList));
    }

    @Operation(summary = "单个删除")
    @DeleteMapping("/{id}")
    @SaCheckPermission(value = "support:dict:delete", type = "admin")
    /**
     * Controller 端点 delete 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> delete(@PathVariable Long id) {
        return ResponseDTO.ok(dictService.delete(id));
    }

    // -------------------  字典数据 -------------------

    @Operation(summary = "字典数据 分页查询")
    @GetMapping("/data/list/{dictId}")
    @SaCheckPermission(value = "support:dictData:query", type = "admin")
    /**
     * Controller 端点 queryDataList 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param dictId 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<List<DictDataVO>> queryDataList(@PathVariable Long dictId) {
        return ResponseDTO.ok(dictService.queryDictData(dictId));
    }

    @Operation(summary = "字典数据 启用/禁用")
    @PutMapping("/data/status")
    @SaCheckPermission(value = "support:dictData:updateDisabled", type = "admin")
    /**
     * Controller 端点 updateDataStatus 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param form 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> updateDataStatus(@Valid @RequestBody DictStatusUpdateDTO form) {
        return ResponseDTO.ok(dictService.updateDictDataDisabled(form.getId()));
    }

    @Operation(summary = "字典数据 添加")
    @PostMapping("/data")
    @SaCheckPermission(value = "support:dictData:add", type = "admin")
    /**
     * Controller 端点 createData 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param addDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> createData(@RequestBody @Valid DictDataAddDTO addDTO) {
        return ResponseDTO.ok(dictService.addDictData(addDTO));
    }

    @Operation(summary = "字典数据 更新")
    @PutMapping("/data")
    @SaCheckPermission(value = "support:dictData:update", type = "admin")
    /**
     * Controller 端点 updateData 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param updateDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> updateData(@RequestBody @Valid DictDataUpdateDTO updateDTO) {
        return ResponseDTO.ok(dictService.updateDictData(updateDTO));
    }

    @Operation(summary = "字典数据 批量删除")
    @DeleteMapping("/data")
    @SaCheckPermission(value = "support:dictData:delete", type = "admin")
    /**
     * Controller 端点 batchDeleteData 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param idList 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> batchDeleteData(@RequestBody ValidateList<Long> idList) {
        return ResponseDTO.ok(dictService.batchDeleteDictData(idList));
    }

    @Operation(summary = "字典数据 单个删除")
    @DeleteMapping("/data/{id}")
    @SaCheckPermission(value = "support:dictData:delete", type = "admin")
    /**
     * Controller 端点 deleteData 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param id 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<String> deleteData(@PathVariable Long id) {
        return ResponseDTO.ok(dictService.deleteDictData(id));
    }

}
