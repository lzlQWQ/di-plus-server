package com.diluxue.diplus.boot.module.system.user.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.apiencrypt.annotation.ApiDecrypt;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import com.diluxue.diplus.boot.constant.AdminSwaggerTagConst;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserIdDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateAvatarDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateCenterDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdatePasswordDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端员工与用户资源控制器。
 *
 * @author lzl
 * @since 2026-08-19
 */
@RestController
@Tag(name = AdminSwaggerTagConst.System.SYSTEM_USER)
@OperateLog
@RequestMapping("/admin/user")
@Slf4j
public class UserController {

    @Resource
    private UserService userService;

    @Resource
    private Level3ProtectConfigService level3ProtectConfigService;

    @GetMapping("/{id}")
    @SaCheckPermission(value = "system:user:query", type = "admin")
    @Operation(summary = "查询账号详情")
    public ResponseDTO<UserVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(userService.queryDetail(id));
    }

    @DeleteMapping("/sessions")
    @RepeatSubmit
    @SaCheckPermission(value = "system:user:disabled", type = "admin")
    @Operation(summary = "撤销账号全部会话")
    public ResponseDTO<String> deleteSessions(@Valid @RequestBody UserIdDTO form) {
        return ResponseDTO.ok(userService.revokeSessions(form.getId()));
    }

    @SaCheckPermission(value = "system:user:query", type = "admin")
    @GetMapping("/page")
    @Operation(summary = "员工管理查询")
    public ResponseDTO<PageResult<UserVO>> queryPage(@Valid @ModelAttribute UserQueryDTO query) {
        return ResponseDTO.ok(userService.queryPage(query));
    }

    @Operation(summary = "查询员工选择项")
    @SaCheckPermission(value = "system:user:query", type = "admin")
    @GetMapping("/options")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(userService.queryOptions());
    }

    @Operation(summary = "添加员工(返回添加员工的密码)")
    @PostMapping
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = "system:user:add", type = "admin")
    public ResponseDTO<String> create(@Valid @RequestBody UserAddDTO userAddDTO) {
        return ResponseDTO.ok(userService.addUser(userAddDTO));
    }

    @Operation(summary = "更新员工")
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "system:user:update", type = "admin")
    public ResponseDTO<String> update(@Valid @RequestBody UserUpdateDTO userUpdateDTO) {
        return ResponseDTO.ok(userService.updateUser(userUpdateDTO));
    }

    @Operation(summary = "更新员工个人中心信息")
    @PutMapping("/center")
    public ResponseDTO<String> update(@Valid @RequestBody UserUpdateCenterDTO updateCenterForm) {
        updateCenterForm.setId(RequestUtil.getRequestUserId());
        return ResponseDTO.ok(userService.updateCenter(updateCenterForm));
    }

    @Operation(summary = "更新登录人头像")
    @PutMapping("/avatar")
    public ResponseDTO<String> update(@Valid @RequestBody UserUpdateAvatarDTO userUpdateAvatarDTO) {
        userUpdateAvatarDTO.setId(RequestUtil.getRequestUserId());
        return ResponseDTO.ok(userService.updateAvatar(userUpdateAvatarDTO));
    }

    @Operation(summary = "更新员工禁用/启用状态")
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = "system:user:disabled", type = "admin")
    public ResponseDTO<String> updateStatus(@Valid @RequestBody UserIdDTO form) {
        return ResponseDTO.ok(userService.updateDisableFlag(form.getId()));
    }

    @Operation(summary = "批量删除员工")
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = "system:user:delete", type = "admin")
    public ResponseDTO<String> batchDelete(@RequestBody List<Long> userIdList) {
        return ResponseDTO.ok(userService.batchUpdateDeleteFlag(userIdList));
    }

    @Operation(summary = "批量调整员工所属部门")
    @PutMapping("/department")
    @RepeatSubmit
    @SaCheckPermission(value = "system:user:updateDepartment", type = "admin")
    public ResponseDTO<String> batchUpdateDepartment(@Valid @RequestBody UserBatchUpdateDepartmentDTO batchUpdateDepartmentDTO) {
        return ResponseDTO.ok(userService.batchUpdateDepartment(batchUpdateDepartmentDTO));
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    @ApiDecrypt
    public ResponseDTO<String> update(@Valid @RequestBody UserUpdatePasswordDTO updatePasswordForm) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        updatePasswordForm.setId(RequestUtil.getRequestUserId());
        return ResponseDTO.ok(userService.updatePassword(currentUser, updatePasswordForm));
    }

    @Operation(summary = "获取密码复杂度")
    @GetMapping("/password/config")
    @ApiDecrypt
    public ResponseDTO<Boolean> queryPasswordConfig() {
        return ResponseDTO.ok(level3ProtectConfigService.isPasswordComplexityEnabled());
    }

    @Operation(summary = "重置员工密码")
    @PutMapping("/defaultPassword")
    @RepeatSubmit
    @OperateLog(recordResponseData = false)
    @SaCheckPermission(value = "system:user:password:reset", type = "admin")
    public ResponseDTO<String> reset(@Valid @RequestBody UserIdDTO form) {
        return ResponseDTO.ok(userService.resetPassword(form.getId()));
    }

    @Operation(summary = "查询所有员工")
    @SaCheckPermission(value = "system:user:query", type = "admin")
    @GetMapping("/list")
    public ResponseDTO<List<UserVO>> queryList(@RequestParam(value = "disabledFlag", required = false) Boolean disabledFlag) {
        return ResponseDTO.ok(userService.queryAllUser(disabledFlag));
    }
}
