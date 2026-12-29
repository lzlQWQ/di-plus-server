package com.diluxue.diplus.boot.module.business.aps.node.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeActionDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 排产档案生产节点管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/aps/node}，仅负责参数校验、操作权限、防重、操作审计语义与统一响应包装。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "排产档案·生产节点")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/aps/node")
public class ApsNodeController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "生产节点_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "生产节点";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ApsNodeService apsNodeService;

    /**
     * 分页查询生产节点列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权限与筛选参数 -> 步骤二 -> 委托服务层按数据范围与表头过滤排序分页返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 生产节点分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ApsNodeEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "分页查询生产节点")
    public ResponseDTO<PageResult<ApsNodeVO>> queryPage(@Valid @ModelAttribute ApsNodeQueryDTO query) {
        // 委托服务层执行同源分页、关联回显与动态字段装配
        return ResponseDTO.ok(apsNodeService.queryPage(query));
    }

    /**
     * 查询单条生产节点详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权限 -> 步骤二 -> 委托服务层按主键与数据范围返回完整详情。</p>
     *
     * @param id 生产节点主键 ID
     * @return 生产节点详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ApsNodeEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产节点详情")
    public ResponseDTO<ApsNodeVO> queryDetail(@PathVariable Long id) {
        // 委托服务层校验范围并补齐多选关联、来源名称及动态字段
        return ResponseDTO.ok(apsNodeService.queryDetail(id));
    }

    /**
     * 查询生产节点下拉候选选项。
     *
     * <p>执行流程：步骤一 -> 校验查询权限与候选筛选条件 -> 步骤二 -> 委托服务层按数据范围和字段查看权返回选项列表。</p>
     *
     * @param query 候选查询参数（支持适用订单类型与排除子流程类型 7）
     * @return 生产节点下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ApsNodeEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产节点下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Validated(PageParam.Filter.class) @ModelAttribute ApsNodeQueryDTO query) {
        // 委托服务层返回受数据范围与名称查看权裁剪的选项列表
        return ResponseDTO.ok(apsNodeService.queryOptions(query));
    }

    /**
     * 新建生产节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、新增权限与受控请求体 -> 步骤二 -> 委托服务层完成取数条件校验与落库并返回主键 ID。</p>
     *
     * @param input 生产节点新增请求参数
     * @return 新建生产节点主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsNodeEntity.PERM_ADD, type = "admin")
    @Operation(summary = "新建生产节点")
    public ResponseDTO<Long> create(@Valid @RequestBody ApsNodeAddDTO input) {
        // 委托服务层在事务内锁检来源、写入主表、多选关联与动态字段
        return ResponseDTO.ok(apsNodeService.create(input));
    }

    /**
     * 编辑生产节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权限与版本参数 -> 步骤二 -> 委托服务层差异更新并返回空成功响应。</p>
     *
     * @param input 生产节点编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsNodeEntity.PERM_UPDATE, type = "admin")
    @Operation(summary = "编辑生产节点")
    public ResponseDTO<Void> update(@Valid @RequestBody ApsNodeUpdateDTO input) {
        // 委托服务层合并有权差异、核验来源切换清除权及乐观锁更新
        apsNodeService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除生产节点。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权限与定位版本列表 -> 步骤二 -> 委托服务层锁检跨表及订单引用后软删。</p>
     *
     * @param input 批量删除定位与版本号配对参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsNodeEntity.PERM_DELETE, type = "admin")
    @Operation(summary = "删除生产节点")
    public ResponseDTO<Void> delete(@Validated(ApsNodeActionDTO.Delete.class) @RequestBody ApsNodeActionDTO input) {
        // 委托服务层全量核验版本与工厂、流程、子流程、订单引用后批量软删
        apsNodeService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 相邻上下移调整生产节点序号。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权限与相邻双方参数 -> 步骤二 -> 委托服务层校验真实全序、权限并原子调序。</p>
     *
     * @param input 相邻调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/sequence")
    @RepeatSubmit
    @SaCheckPermission(value = ApsNodeEntity.PERM_SORT, type = "admin")
    @Operation(summary = "调整生产节点排序")
    public ResponseDTO<Void> updateSequence(@Validated(ApsNodeActionDTO.Sequence.class) @RequestBody ApsNodeActionDTO input) {
        // 委托服务层核验 sortOrder 写权、相邻真实顺序与受影响段全员范围后更新
        apsNodeService.moveOrder(input);
        return ResponseDTO.ok();
    }

    /**
     * 按当前完整筛选条件与排序跨页全量导出生产节点（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权限与筛选参数 -> 步骤二 -> 委托服务层查询并转换可读文字 ->
     * 步骤三 -> 调用 ExcelUtil 在开流前按字段查看权裁剪表头与列并写出工作簿。</p>
     *
     * @param query    筛选与排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ApsNodeEntity.PERM_EXPORT, type = "admin")
    @Operation(summary = "导出生产节点")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ApsNodeQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层核验非空与上限并完成枚举、布尔与关联名称转换
        List<ApsNodeExcelVO> rows = apsNodeService.queryExport(query);
        // 按上海时区业务日期拼接下载文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 开流前同步裁剪无查看权列（无可见列抛 30005）
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ApsNodeExcelVO.class, rows);
    }
}
