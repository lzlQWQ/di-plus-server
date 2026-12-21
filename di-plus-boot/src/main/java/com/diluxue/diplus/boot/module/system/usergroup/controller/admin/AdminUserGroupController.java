package com.diluxue.diplus.boot.module.system.usergroup.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupMemberAddDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.UserGroupUpdateDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupVO;
import com.diluxue.diplus.boot.module.system.usergroup.service.UserGroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端系统用户分组管理接口控制器。
 *
 * <p>全部接口仅面向平台工作人员开放，由服务层统一执行 {@code DataScopeResolver.requirePlatform()} 身份校验。</p>
 *
 * @author lzl
 * @since 2026/12/09
 */
@RestController
@RequiredArgsConstructor
@OperateLog
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_USER_GROUP)
@RequestMapping("/admin/system/user-groups")
public class AdminUserGroupController {

    private final UserGroupService userGroupService;

    /**
     * 分页查询系统用户分组列表。
     *
     * 执行流程：步骤一 -> 接收并校验分组分页筛选参数 ->
     * 步骤二 -> 调用用户分组服务执行平台身份校验与分页查询 -> 步骤三 -> 封装统一响应返回。
     *
     * @param dto 用户分组分页筛选参数
     * @return 用户分组分页结果响应
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询用户分组")
    @SaCheckPermission(value = "system:userGroup:query", type = "admin")
    public ResponseDTO<PageResult<UserGroupVO>> queryPage(@ModelAttribute @Valid UserGroupQueryDTO dto) {
        // 调用用户分组服务分页查询分组列表及成员数
        PageResult<UserGroupVO> pageResult = userGroupService.queryPage(dto);
        // 封装统一分页响应返回
        return ResponseDTO.ok(pageResult);
    }

    /**
     * 查询所有启用状态的系统用户分组下拉选项。
     *
     * 执行流程：步骤一 -> 调用用户分组服务获取按排序号升序、创建时间降序排列的启用分组选项 ->
     * 步骤二 -> 封装统一响应返回。
     *
     * @return 启用用户分组下拉选项列表响应
     */
    @GetMapping("/options")
    @Operation(summary = "查询启用用户分组选项")
    @SaCheckPermission(value = {"system:userGroup:query", "coupon:user:grant"}, mode = SaMode.OR, type = "admin")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 调用用户分组服务查询启用分组下拉选项
        List<SelectOptionVO> options = userGroupService.queryOptions();
        // 封装统一响应返回
        return ResponseDTO.ok(options);
    }

    /**
     * 新增系统用户分组。
     *
     * 执行流程：步骤一 -> 校验请求体新增分组参数 ->
     * 步骤二 -> 调用用户分组服务完成唯一性校验与落库 -> 步骤三 -> 返回新建分组主键响应。
     *
     * @param dto 新增用户分组请求参数
     * @return 新建用户分组主键响应
     */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "新增用户分组")
    @SaCheckPermission(value = "system:userGroup:add", type = "admin")
    public ResponseDTO<Long> create(@RequestBody @Valid UserGroupAddDTO dto) {
        // 调用用户分组服务新增分组并取得新建主键
        Long groupId = userGroupService.create(dto);
        // 封装新建主键响应返回
        return ResponseDTO.ok(groupId);
    }

    /**
     * 修改系统用户分组信息。
     *
     * 执行流程：步骤一 -> 校验请求体修改分组参数（主键置于请求体） ->
     * 步骤二 -> 调用用户分组服务更新分组信息 -> 步骤三 -> 返回布尔成功响应。
     *
     * @param dto 修改用户分组请求参数
     * @return true 表示修改成功
     */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改用户分组")
    @SaCheckPermission(value = "system:userGroup:update", type = "admin")
    public ResponseDTO<Boolean> update(@RequestBody @Valid UserGroupUpdateDTO dto) {
        // 调用用户分组服务执行分组信息修改
        userGroupService.update(dto);
        // 封装统一布尔响应返回
        return ResponseDTO.ok(Boolean.TRUE);
    }

    /**
     * 单独修改用户分组启用状态。
     * 执行流程：步骤一 -> 校验更新权限和目标状态 -> 步骤二 -> 按主键设置状态 -> 步骤三 -> 返回操作结果。
     *
     * @param dto 记录标识和目标启用状态
     * @return 修改成功返回真，失败由统一异常处理器返回错误
     */
    @PutMapping("/status")
    @RepeatSubmit
    @Operation(summary = "修改用户分组启用状态")
    @SaCheckPermission(value = "system:userGroup:update", type = "admin")
    public ResponseDTO<Boolean> updateStatus(@RequestBody @Valid EnableStatusUpdateDTO dto) {
        // 单独写入启用状态，不接受其他业务字段。
        userGroupService.updateStatus(dto);
        // 服务正常完成后告知客户端刷新列表。
        return ResponseDTO.ok(Boolean.TRUE);
    }

    /**
     * 删除空的系统用户分组。
     *
     * 执行流程：步骤一 -> 接收路径中的用户分组主键 ->
     * 步骤二 -> 调用用户分组服务校验空组约束并执行删除 -> 步骤三 -> 返回布尔成功响应。
     *
     * @param id 待删除的用户分组主键
     * @return true 表示删除成功
     */
    @DeleteMapping("/{id}")
    @RepeatSubmit
    @Operation(summary = "删除用户分组")
    @SaCheckPermission(value = "system:userGroup:delete", type = "admin")
    public ResponseDTO<Boolean> delete(@PathVariable Long id) {
        // 调用用户分组服务校验空组条件并删除分组
        userGroupService.delete(id);
        // 封装统一布尔响应返回
        return ResponseDTO.ok(Boolean.TRUE);
    }

    /**
     * 分页查询指定用户分组内的成员列表。
     *
     * 执行流程：步骤一 -> 接收分组主键与成员分页筛选参数 ->
     * 步骤二 -> 调用用户分组服务分页查询并脱敏成员信息 -> 步骤三 -> 封装统一分页响应返回。
     *
     * @param id  目标用户分组主键
     * @param dto 分组成员分页查询条件
     * @return 脱敏后的分组成员分页结果响应
     */
    @GetMapping("/{id}/members/page")
    @Operation(summary = "分页查询用户分组成员")
    @SaCheckPermission(value = "system:userGroup:query", type = "admin")
    public ResponseDTO<PageResult<UserGroupMemberVO>> queryMemberPage(@PathVariable Long id,
                                                                      @ModelAttribute @Valid UserGroupMemberQueryDTO dto) {
        // 调用用户分组服务查询指定分组的脱敏成员分页列表
        PageResult<UserGroupMemberVO> pageResult = userGroupService.queryMemberPage(id, dto);
        // 封装统一分页响应返回
        return ResponseDTO.ok(pageResult);
    }

    /**
     * 批量向指定用户分组添加顾客成员。
     *
     * 执行流程：步骤一 -> 接收分组主键并校验待添加顾客主键列表 ->
     * 步骤二 -> 调用用户分组服务校验顾客资格并幂等批量写入 -> 步骤三 -> 返回本次实际新增成员数。
     *
     * @param id  目标用户分组主键
     * @param dto 批量添加成员请求参数
     * @return 本次实际新增入组的成员人数响应
     */
    @PostMapping("/{id}/members")
    @RepeatSubmit
    @Operation(summary = "批量添加用户分组成员")
    @SaCheckPermission(value = "system:userGroup:member", type = "admin")
    public ResponseDTO<Integer> addMembers(@PathVariable Long id, @RequestBody @Valid UserGroupMemberAddDTO dto) {
        // 调用用户分组服务校验顾客资格并幂等添加成员
        int insertedCount = userGroupService.addMembers(id, dto);
        // 封装实际新增人数响应返回
        return ResponseDTO.ok(insertedCount);
    }

    /**
     * 从指定用户分组移出单个成员。
     *
     * 执行流程：步骤一 -> 接收路径中的分组主键与顾客主键 ->
     * 步骤二 -> 调用用户分组服务物理移出分组成员 -> 步骤三 -> 返回布尔成功响应。
     *
     * @param id     目标用户分组主键
     * @param userId 待移出的顾客账号主键
     * @return true 表示移出成功
     */
    @DeleteMapping("/{id}/members/{userId}")
    @RepeatSubmit
    @Operation(summary = "移出用户分组成员")
    @SaCheckPermission(value = "system:userGroup:member", type = "admin")
    public ResponseDTO<Boolean> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        // 调用用户分组服务移出指定分组成员
        userGroupService.removeMember(id, userId);
        // 封装统一布尔响应返回
        return ResponseDTO.ok(Boolean.TRUE);
    }
}
