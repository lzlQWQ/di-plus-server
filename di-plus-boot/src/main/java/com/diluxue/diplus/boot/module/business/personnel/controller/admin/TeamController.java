package com.diluxue.diplus.boot.module.business.personnel.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.query.TeamQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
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
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;

/** 生产班组管理入口。 */
@RestController
@RequiredArgsConstructor
@Tag(name = "生产班组")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/business/personnel/teams")
public class TeamController {
    private final PersonnelService service;

    /** 分页条件校验 -> 应用字段和部门范围 -> 返回同条件总数。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "personnel:team:query", type = "admin")
    @Operation(summary = "分页查询生产班组")
    public ResponseDTO<PageResult<TeamVO>> queryPage(@Valid @ModelAttribute TeamQueryDTO query) {
        // 在领域侧完成授权投影。
        return ResponseDTO.ok(service.queryTeamPage(query));
    }

    /** 校验查询权 -> 按权限读取单条记录，范围外拒绝。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "personnel:team:query", type = "admin")
    @Operation(summary = "查询生产班组详情")
    public ResponseDTO<TeamVO> queryDetail(@PathVariable Long id) {
        // 与分页复用领域侧授权。
        return ResponseDTO.ok(service.queryTeam(id));
    }

    /** 接收关键字 -> 仅返回当前可选来源。 */
    @GetMapping("/options")
    @SaCheckPermission(value = "personnel:team:query", type = "admin")
    @Operation(summary = "选择生产班组")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) String keyword) {
        // 名称、编码分别复核查看权。
        return ResponseDTO.ok(service.queryTeamOptions(keyword));
    }

    /** 校验新增权 -> 提交主档与动态字段 -> 返回新主键。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:team:query", "personnel:team:add"}, type = "admin")
    @Operation(summary = "新增生产班组")
    public ResponseDTO<String> create(@Valid @RequestBody TeamAddDTO input) {
        // 业务失败由全局异常处理接管。
        return ResponseDTO.ok(service.createTeam(input));
    }

    /** 校验修改权 -> 按版本合并授权提交项，冲突拒绝。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"personnel:team:query", "personnel:team:update"}, type = "admin")
    @Operation(summary = "修改生产班组")
    public ResponseDTO<Void> update(@Valid @RequestBody TeamUpdateDTO input) {
        // 仅在更新事务成功时确认。
        service.updateTeam(input);
        return ResponseDTO.ok();
    }
}
