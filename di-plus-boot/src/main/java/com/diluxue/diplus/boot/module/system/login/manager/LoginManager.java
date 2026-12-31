package com.diluxue.diplus.boot.module.system.login.manager;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.constant.AdminCacheConst;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * 登录身份组装、双来源有效权限实时合并、登录菜单构建与按代次隔离的缓存管理器。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Slf4j
@Service
public class LoginManager {

    /** 后端接口权限码的逗号分隔符。 */
    private static final String PERMISSION_DELIMITER = ",";

    /** 有效业务主键的最小正数边界。 */
    private static final long MIN_VALID_ID = 1L;

    /** 菜单列表排序比较器：先按 sort 升序（空值置后），再按主键升序保证确定性。 */
    private static final Comparator<MenuVO> MENU_ORDER_COMPARATOR = Comparator
            .comparing(MenuVO::getSort, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(MenuVO::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    @Autowired(required = false)
    @Lazy
    private DepartmentService departmentService;

    @Autowired(required = false)
    private IFileStorageService fileStorageService;

    @Autowired(required = false)
    private FieldAccess fieldAccess;

    @Resource
    private UserService userService;

    @Resource
    private UserRoleService userRoleService;

    @Resource
    private RoleMenuService roleMenuService;

    @Resource
    @Lazy
    private RoleDataScopeService roleDataScopeService;

    @Resource
    private RoleFieldPermissionDao roleFieldPermissionDao;

    @Resource
    private UserDirectPermissionDao userDirectPermissionDao;

    @Resource
    private MenuDao menuDao;

    /**
     * 按账号与固定代次读取或回填管理端登录身份缓存。
     *
     * 执行流程：步骤一 -> 校验账号主键与代次合法 ->
     * 步骤二 -> 缓存缺失时查询数据库账号 ->
     * 步骤三 -> 调用类内纯计算方法构建身份对象并由 Spring Cache 写入本代缓存。
     *
     * @param requestUserId 目标账号主键
     * @param generation    请求固定的缓存代次
     * @return 管理端请求用户身份；账号不存在时返回 {@code null}
     */
    @Cacheable(value = AdminCacheConst.Login.REQUEST_USER, key = "'admin:' + #requestUserId + ':' + #generation")
    public AdminRequestUser getRequestAdminUser(Long requestUserId, String generation) {
        if (requestUserId == null) {
            return null;
        }
        // 校验代次非空白，防止拼出脏缓存键
        requireGeneration(generation, requestUserId);
        // 缓存未命中时读取当前数据库账号实体
        UserEntity userEntity = userService.getById(requestUserId);
        if (userEntity == null) {
            return null;
        }
        // 复用类内纯计算逻辑组装身份对象，避免本类自调绕过或重复触发缓存注解
        return buildLoginInfo(userEntity);
    }

    /**
     * 登录复核后基于最新账号实体组装身份并覆盖写入指定代次缓存。
     *
     * 执行流程：步骤一 -> 校验账号实体与代次合法 ->
     * 步骤二 -> 调用类内纯计算方法组装身份并由 @CachePut 覆盖本代缓存键。
     *
     * @param userEntity 已通过状态与凭据复核的最新账号实体
     * @param generation 登录前固定的缓存代次
     * @return 组装完成的管理端请求用户身份
     */
    @CachePut(value = AdminCacheConst.Login.REQUEST_USER, key = "'admin:' + #userEntity.id + ':' + #generation")
    public AdminRequestUser loadLoginInfo(UserEntity userEntity, String generation) {
        if (userEntity == null || userEntity.getId() == null) {
            IllegalArgumentException exception = new IllegalArgumentException("加载登录身份时账号实体不能为空");
            log.error("登录身份 - 账号实体缺失, userId: {}", (Object) null, exception);
            throw exception;
        }
        // 校验代次非空白后再覆盖本代身份缓存
        requireGeneration(generation, userEntity.getId());
        // 调用纯计算组装身份信息
        return buildLoginInfo(userEntity);
    }

    /**
     * 按账号与固定代次读取或回填有效权限缓存。
     *
     * 执行流程：步骤一 -> 账号主键为空时返回 null ->
     * 步骤二 -> 校验代次合法 ->
     * 步骤三 -> 缓存缺失时实时合并双来源权限并由 @Cacheable 回填本代缓存键。
     *
     * @param userId     目标账号主键
     * @param generation 请求固定的缓存代次
     * @return 合并后的账号有效权限快照
     */
    @Cacheable(value = AdminCacheConst.Login.USER_PERMISSION, key = "'admin:' + #userId + ':' + #generation")
    public UserPermission getUserPermission(Long userId, String generation) {
        if (userId == null) {
            return null;
        }
        // 校验代次非空白，避免缓存写入错误键空间
        requireGeneration(generation, userId);
        // 缓存缺失时直接调用实时权限合并纯计算
        return resolveUserPermission(userId);
    }

    /**
     * 登录时实时计算有效权限并覆盖写入指定代次缓存。
     *
     * 执行流程：步骤一 -> 校验账号主键与代次合法 ->
     * 步骤二 -> 调用实时权限合并计算并由 @CachePut 覆盖本代权限缓存键。
     *
     * @param userId     目标账号主键
     * @param generation 登录前固定的缓存代次
     * @return 最新计算并写入缓存的有效权限快照
     */
    @CachePut(value = AdminCacheConst.Login.USER_PERMISSION, key = "'admin:' + #userId + ':' + #generation")
    public UserPermission loadUserPermission(Long userId, String generation) {
        if (userId == null) {
            IllegalArgumentException exception = new IllegalArgumentException("加载有效权限时账号标识不能为空");
            log.error("有效权限 - 账号标识缺失, userId: {}", (Object) null, exception);
            throw exception;
        }
        // 校验代次非空白后再覆盖本代权限缓存
        requireGeneration(generation, userId);
        // 实时合并双来源授权供登录响应与本代缓存共享
        return resolveUserPermission(userId);
    }

    /**
     * 实时计算指定账号的有效权限（按角色和个人直接授权四个维度独立取并集），不读写登录缓存。
     *
     * 执行流程：步骤一 -> 读取目标账号并校验存在性；不存在时返回各维度为空列表的权限快照 ->
     * 步骤二 -> 批量读取有效角色与个人直接授权，读取返回 null 或抛出异常时立即中止 ->
     * 步骤三 -> 超级管理员分支直接汇总全量有效菜单、全业务全范围规则及全目录字段权限 ->
     * 步骤四 -> 普通用户分支分维度独立合并页面与操作、数据范围规则（只有非仓库业务的角色全未配时补本人）及字段动作并集 ->
     * 步骤五 -> 返回全部集合使用可序列化 ArrayList 承载的完整 UserPermission。
     *
     * @param userId 目标员工账号主键
     * @return 实时合并后的账号有效权限快照
     */
    public UserPermission resolveUserPermission(Long userId) {
        // 构造全部列表均使用 ArrayList 初始化的权限快照，确保 Redis 多态 JSON 序列化可无损往返
        UserPermission userPermission = emptyPermission();
        if (userId == null || userId < MIN_VALID_ID) {
            return userPermission;
        }
        // 读取目标账号真实状态与超管标记
        UserEntity userEntity = userService.getById(userId);
        if (userEntity == null) {
            return userPermission;
        }

        // 查询 user_role 与 role 均未删除的有效角色列表；返回 null 视为读取失败立即中止
        List<RoleVO> roleList = userRoleService.getRoleIdList(userId);
        if (roleList == null) {
            throw readFailure("用户有效角色读取失败", userId);
        }
        // 提取去重后的有效角色编码与角色主键集合
        Set<String> roleCodeSet = new LinkedHashSet<>();
        Set<Long> roleIdSet = new LinkedHashSet<>();
        for (RoleVO role : roleList) {
            if (role == null) {
                continue;
            }
            if (StringUtils.isNotBlank(role.getRoleCode())) {
                roleCodeSet.add(role.getRoleCode());
            }
            if (role.getId() != null && role.getId() >= MIN_VALID_ID) {
                roleIdSet.add(role.getId());
            }
        }
        userPermission.setRoleList(new ArrayList<>(roleCodeSet));
        List<Long> roleIdList = new ArrayList<>(roleIdSet);

        // 超级管理员拥有全量有效页面与操作、全业务 ALL 范围及目录全部字段查看权（修改权仍受业务可写声明约束）
        if (Boolean.TRUE.equals(userEntity.getAdministratorFlag())) {
            List<MenuVO> allMenus = roleMenuService.getMenuList(Collections.emptyList(), Boolean.TRUE);
            if (allMenus == null) {
                throw readFailure("超级管理员全量菜单读取失败", userId);
            }
            populateMenusAndApiPerms(userPermission, allMenus);
            userPermission.setDataScopeItemList(buildSuperAdminScopeRules());
            userPermission.setFieldPermissions(buildSuperAdminFieldGrants());
            return userPermission;
        }

        // 普通用户独立读取个人有效直接授权明细；返回 null 视为读取失败立即中止
        List<UserDirectPermissionEntity> directRows = userDirectPermissionDao.listByUser(userId, false);
        if (directRows == null) {
            throw readFailure("个人直接授权读取失败", userId);
        }

        // 维度一与二：合并角色侧与个人侧有效页面及操作，并从同一组有效项提取接口权限码
        List<MenuVO> effectiveMenus = loadOrdinaryEffectiveMenus(userId, roleIdList, directRows);
        populateMenusAndApiPerms(userPermission, effectiveMenus);

        // 维度三：按业务类型合并角色侧（非仓库业务全未配时补本人）与个人侧（未配不补）的数据范围规则
        List<UserPermission.ScopeRule> mergedScopeRules = resolveOrdinaryScopeRules(userId, roleIdList, directRows);
        userPermission.setDataScopeItemList(mergedScopeRules);

        // 维度四：按已登记字段目录合并角色侧与个人侧的查看和修改授权并集
        List<UserPermission.FieldGrant> mergedFieldGrants = resolveOrdinaryFieldGrants(userId, roleIdList, directRows);
        userPermission.setFieldPermissions(mergedFieldGrants);

        return userPermission;
    }

    /**
     * 按已合并的有效权限菜单 ID 列表生成登录菜单，仅为已授页面补齐导航目录，绝不从操作反推页面。
     *
     * 执行流程：步骤一 -> 若权限对象或菜单 ID 列表为空则返回空列表 ->
     * 步骤二 -> 读取全部未删除且启用的菜单并按主键建立索引 ->
     * 步骤三 -> 筛选已授有效页面（2）与操作（3）按主键去重 ->
     * 步骤四 -> 仅为已授页面沿 parentId 向上补齐类型为目录（1）的祖先节点 ->
     * 步骤五 -> 按显示顺序和主键升序返回登录菜单列表。
     *
     * @param permissions 已合并的有效权限快照
     * @return 包含已授页面、已授操作及必要导航目录的有效登录菜单列表
     */
    public List<MenuVO> buildLoginMenus(UserPermission permissions) {
        if (permissions == null || permissions.getMenuIdList() == null || permissions.getMenuIdList().isEmpty()) {
            return new ArrayList<>();
        }
        // 读取全部未删除且未停用的菜单用于校验当前有效性与补齐页面导航目录
        List<MenuVO> activeMenus = menuDao.queryMenuList(DeletedEnum.NOT_DELETED.getValue(), Boolean.FALSE, null);
        if (activeMenus == null) {
            throw readFailure("有效菜单列表读取失败", null);
        }
        // 建立有效菜单按主键索引，同时兜底过滤停用项
        Map<Long, MenuVO> activeById = new HashMap<>(activeMenus.size());
        for (MenuVO menu : activeMenus) {
            if (menu != null && menu.getId() != null && !Boolean.TRUE.equals(menu.getDisabledFlag())) {
                activeById.put(menu.getId(), menu);
            }
        }
        // 仅收录已授且仍有效的页面（MENU）与操作（POINTS），过滤停用、删除项并按主键去重
        Map<Long, MenuVO> selectedById = new LinkedHashMap<>();
        List<MenuVO> grantedPages = new ArrayList<>();
        for (Long menuId : permissions.getMenuIdList()) {
            if (menuId == null) {
                continue;
            }
            MenuVO menu = activeById.get(menuId);
            if (menu == null || !isPageOrPoint(menu.getMenuType())) {
                continue;
            }
            if (selectedById.putIfAbsent(menu.getId(), menu) == null
                    && MenuTypeEnum.MENU.getValue().equals(menu.getMenuType())) {
                grantedPages.add(menu);
            }
        }
        // 仅为已授页面沿父级链补齐导航目录（CATALOG），绝不从操作补页面或推算未授父页面
        for (MenuVO page : grantedPages) {
            Long parentId = page.getParentId();
            // 记录本次向上追溯访问过的节点，防止异常数据成环导致死循环
            Set<Long> visited = new HashSet<>();
            visited.add(page.getId());
            while (parentId != null && parentId >= MIN_VALID_ID && visited.add(parentId)) {
                MenuVO parent = activeById.get(parentId);
                if (parent == null || !MenuTypeEnum.CATALOG.getValue().equals(parent.getMenuType())) {
                    break;
                }
                selectedById.putIfAbsent(parent.getId(), parent);
                parentId = parent.getParentId();
            }
        }
        // 按菜单显示顺序与主键稳定排序后输出
        List<MenuVO> result = new ArrayList<>(selectedById.values());
        result.sort(MENU_ORDER_COMPARATOR);
        return result;
    }

    /**
     * 按账号与旧代次驱逐有效权限缓存键。
     *
     * 执行流程：步骤一 -> 经 Spring Cache 切面删除 {@code user-permission} 中对应 {@code admin:{userId}:{generation}} 缓存项。
     *
     * @param userId     目标账号主键
     * @param generation 待清理的旧缓存代次
     */
    @CacheEvict(
            value = AdminCacheConst.Login.USER_PERMISSION,
            key = "'admin:' + #userId + ':' + #generation",
            condition = "#userId != null and #generation != null and !#generation.isBlank()"
    )
    public void clearUserPermission(Long userId, String generation) {
    }

    /**
     * 按账号与旧代次驱逐登录身份缓存键。
     *
     * 执行流程：步骤一 -> 经 Spring Cache 切面删除 {@code login-user} 中对应 {@code admin:{userId}:{generation}} 缓存项。
     *
     * @param userId     目标账号主键
     * @param generation 待清理的旧缓存代次
     */
    @CacheEvict(
            value = AdminCacheConst.Login.REQUEST_USER,
            key = "'admin:' + #userId + ':' + #generation",
            condition = "#userId != null and #generation != null and !#generation.isBlank()"
    )
    public void clearUserLoginInfo(Long userId, String generation) {
    }

    /**
     * 类内纯计算方法：基于数据库账号实体组装管理端请求用户身份视图，不触发缓存注解。
     *
     * 执行流程：步骤一 -> 复制账号基本属性并固定用户类型与超管标记 ->
     * 步骤二 -> 若存在所属部门则查询并回填部门名称 ->
     * 步骤三 -> 若存在头像存储键则通过文件服务解析访问地址后返回。
     *
     * @param userEntity 数据库账号实体
     * @return 组装后的管理端请求用户身份
     */
    private AdminRequestUser buildLoginInfo(UserEntity userEntity) {
        // 复制账号基础身份属性并固定为管理端账号类型
        AdminRequestUser requestAdminUser = BeanUtil.copy(userEntity, AdminRequestUser.class);
        requestAdminUser.setUserType(UserTypeEnum.ADMIN_USER);
        requestAdminUser.setAdministratorFlag(Boolean.TRUE.equals(userEntity.getAdministratorFlag()));
        if (userEntity.getDepartmentId() != null && departmentService != null) {
            // 按当前所属部门主键补全展示用部门名称
            DepartmentEntity department = departmentService.getById(userEntity.getDepartmentId());
            requestAdminUser.setDepartmentName(department == null ? null : department.getDepartmentName());
        } else {
            requestAdminUser.setDepartmentName(null);
        }
        // 复制账号时可能带有过期的存储键。未通过归属校验或签名失败时不回传原键，也不改写历史资料。
        String avatar = userEntity.getAvatar();
        requestAdminUser.setAvatar(null);
        if (StringUtils.isNotBlank(avatar) && userService.ownsAvatar(userEntity.getId(), avatar)) {
            if (fileStorageService == null) {
                BusinessException exception = new BusinessException(SystemErrorCode.SYSTEM_ERROR, "文件存储尚未配置");
                log.error("登录身份 - 解析头像文件存储未配置, userId: {}", userEntity.getId(), exception);
                throw exception;
            }
            // 将头像对象键转换为可访问链接
            ResponseDTO<String> fileUrlResponse = fileStorageService.getFileUrl(avatar);
            if (BooleanUtils.isTrue(fileUrlResponse.getOk())) {
                requestAdminUser.setAvatar(fileUrlResponse.getData());
            }
        }
        return requestAdminUser;
    }

    /**
     * 为普通用户合并角色侧与个人直接授权侧的有效页面与操作菜单列表。
     *
     * 执行流程：步骤一 -> 角色列表非空时批量查询角色菜单，空角色集合直接跳过角色侧查询 ->
     * 步骤二 -> 提取个人直接授权中的菜单主键并按主键批量读取有效菜单 ->
     * 步骤三 -> 合并双来源并过滤停用与删除项后返回。
     *
     * @param userId     目标员工主键
     * @param roleIdList 有效角色主键集合
     * @param directRows 有效个人直接授权明细列表
     * @return 合并后的候选菜单列表
     */
    private List<MenuVO> loadOrdinaryEffectiveMenus(Long userId,
                                                    List<Long> roleIdList,
                                                    List<UserDirectPermissionEntity> directRows) {
        List<MenuVO> combined = new ArrayList<>();
        // 普通用户无有效角色时直接跳过角色菜单查询，允许仅凭个人授权生效
        if (!roleIdList.isEmpty()) {
            List<MenuVO> roleMenus = roleMenuService.getMenuList(roleIdList, Boolean.FALSE);
            if (roleMenus == null) {
                throw readFailure("角色菜单读取失败", userId);
            }
            combined.addAll(roleMenus);
        }
        // 提取个人直接授权的去重有效菜单主键集合
        Set<Long> directMenuIds = new LinkedHashSet<>();
        for (UserDirectPermissionEntity row : directRows) {
            if (row != null && row.getMenuId() != null && row.getMenuId() >= MIN_VALID_ID) {
                directMenuIds.add(row.getMenuId());
            }
        }
        if (!directMenuIds.isEmpty()) {
            // 按菜单主键独立读取个人直接授权对应的未删除菜单实体（由 ORM 自动注入逻辑删除条件），并过滤停用项
            List<MenuEntity> directMenus = menuDao.selectBatchIds(directMenuIds);
            if (directMenus == null) {
                throw readFailure("个人直接授权菜单读取失败", userId);
            }
            for (MenuEntity entity : directMenus) {
                if (entity == null || Boolean.TRUE.equals(entity.getDisabledFlag())) {
                    continue;
                }
                combined.add(BeanUtil.copy(entity, MenuVO.class));
            }
        }
        return combined;
    }

    /**
     * 将有效页面与操作列表去重排序后写入权限快照的 menuIdList 与 permissionList。
     *
     * 执行流程：步骤一 -> 过滤停用项及非页面/非操作项并按主键去重 ->
     * 步骤二 -> 按 sort 与主键升序排列，提取 menuIdList ->
     * 步骤三 -> 从同一组有效项按逗号拆分、去空白并去重提取 apiPerms 写入 permissionList。
     *
     * @param target 待填充的有效权限快照
     * @param menus  已过滤未删除的候选菜单列表
     */
    private void populateMenusAndApiPerms(UserPermission target, List<MenuVO> menus) {
        // 按菜单主键去重，仅保留启用中的页面（MENU）与操作（POINTS）
        Map<Long, MenuVO> deduplicated = new LinkedHashMap<>();
        for (MenuVO menu : menus) {
            if (menu == null || menu.getId() == null || Boolean.TRUE.equals(menu.getDisabledFlag())) {
                continue;
            }
            if (!isPageOrPoint(menu.getMenuType())) {
                continue;
            }
            deduplicated.putIfAbsent(menu.getId(), menu);
        }
        List<MenuVO> orderedMenus = new ArrayList<>(deduplicated.values());
        orderedMenus.sort(MENU_ORDER_COMPARATOR);

        // 同步生成登录菜单主键集合与 Sa-Token 接口权限码集合，保证两者取自完全相同的有效项
        List<Long> menuIdList = new ArrayList<>(orderedMenus.size());
        Set<String> permissionSet = new LinkedHashSet<>();
        for (MenuVO menu : orderedMenus) {
            menuIdList.add(menu.getId());
            if (menu.getPermsType() == null || StringUtils.isBlank(menu.getApiPerms())) {
                continue;
            }
            // 按原逗号分隔契约拆分多权限码，剔除空白片段后去重
            String[] tokens = menu.getApiPerms().split(PERMISSION_DELIMITER);
            for (String token : tokens) {
                String trimmed = token.trim();
                if (!trimmed.isEmpty()) {
                    permissionSet.add(trimmed);
                }
            }
        }
        target.setMenuIdList(menuIdList);
        target.setPermissionList(new ArrayList<>(permissionSet));
    }

    /**
     * 为普通用户按业务类型合并角色侧与个人侧的数据范围规则（保留未展开的规则形式）。
     *
     * 执行流程：步骤一 -> 角色列表非空时批量查询未删除角色数据范围，空角色集合跳过查询 ->
     * 步骤二 -> 分别按业务类型归集角色规则与个人规则 ->
     * 步骤三 -> 逐业务类型应用“仓库未设无权、其他角色侧全部未设才补仅本人、个人未设不补”原则并合并去重规则 ->
     * 步骤四 -> 任一来源为 ALL 时单列 ALL，否则保留本人、本部门、本部门及以下与各自合并后的指定部门或仓库规则。
     *
     * @param userId     目标员工主键
     * @param roleIdList 有效角色主键集合
     * @param directRows 有效个人直接授权明细列表
     * @return 合并后的不可展开数据范围规则列表
     */
    private List<UserPermission.ScopeRule> resolveOrdinaryScopeRules(Long userId,
                                                                     List<Long> roleIdList,
                                                                     List<UserDirectPermissionEntity> directRows) {
        // 按业务类型分别收集角色侧规则与个人侧规则，便于准确判定角色侧缺省规则
        Map<Integer, List<RawScopeRule>> roleRulesByType = new HashMap<>();
        if (!roleIdList.isEmpty()) {
            List<RoleDataScopeEntity> roleScopes = roleDataScopeService.list(
                    Wrappers.lambdaQuery(RoleDataScopeEntity.class)
                            .select(RoleDataScopeEntity::getRoleId,
                                    RoleDataScopeEntity::getDataScopeType,
                                    RoleDataScopeEntity::getViewType,
                                    RoleDataScopeEntity::getDepartmentIds,
                                    RoleDataScopeEntity::getWarehouseIds)
                            .in(RoleDataScopeEntity::getRoleId, roleIdList)
            );
            if (roleScopes == null) {
                throw readFailure("角色数据范围读取失败", userId);
            }
            for (RoleDataScopeEntity scope : roleScopes) {
                if (scope == null) {
                    continue;
                }
                if (scope.getDataScopeType() == null) {
                    throw readFailure("角色数据范围缺少业务类型", userId);
                }
                roleRulesByType.computeIfAbsent(scope.getDataScopeType(), key -> new ArrayList<>())
                        .add(new RawScopeRule(scope.getViewType(), scope.getDepartmentIds(), scope.getWarehouseIds()));
            }
        }

        // 收集个人直接授权中的数据范围行，不因个人未配置补齐本人范围
        Map<Integer, List<RawScopeRule>> directRulesByType = new HashMap<>();
        for (UserDirectPermissionEntity row : directRows) {
            if (row == null || row.getDataScopeType() == null) {
                continue;
            }
            directRulesByType.computeIfAbsent(row.getDataScopeType(), key -> new ArrayList<>())
                    .add(new RawScopeRule(row.getViewType(), row.getDepartmentIds(), row.getWarehouseIds()));
        }

        // 历史未登记类型原样保留在库，不进入有效授权。仅为已登记的非仓库业务补本人范围。
        List<UserPermission.ScopeRule> merged = new ArrayList<>();
        for (DataScopeTypeEnum type : DataScopeTypeEnum.values()) {
            Integer dataScopeType = type.getValue();
            List<RawScopeRule> roleRules = roleRulesByType.getOrDefault(dataScopeType, List.of());
            List<RawScopeRule> directRules = directRulesByType.getOrDefault(dataScopeType, List.of());
            List<RawScopeRule> combined = new ArrayList<>(roleRules.size() + directRules.size() + 1);
            if (roleRules.isEmpty() && !DataScopeTypeEnum.isWarehouse(dataScopeType)) {
                // 仅当全部有效角色均未配置该业务（含无角色）时，角色侧按默认仅本人参与合并
                combined.add(new RawScopeRule(DataScopeViewTypeEnum.ME.getValue(), List.of(), List.of()));
            } else {
                combined.addAll(roleRules);
            }
            // 个人侧直接并入，未设置时不追加任何默认规则
            combined.addAll(directRules);
            merged.addAll(normalizeMergedScopeRules(userId, dataScopeType, combined));
        }
        return merged;
    }

    /**
     * 对单个业务类型的全部候选范围规则执行校验与规则级合并去重。
     *
     * 执行流程：步骤一 -> 逐条校验 viewType 合法性与指定部门集合非空正数 ->
     * 步骤二 -> 命中 ALL 时直接返回单条 ALL 规则 ->
     * 步骤三 -> 否则分别保留 ME、DEPARTMENT、DEPARTMENT_AND_SUB 及去重升序后的指定部门或指定仓库规则。
     *
     * @param userId        目标员工主键（用于异常日志定位）
     * @param dataScopeType 业务类型编码
     * @param candidates    待合并的候选规则列表
     * @return 规范化后的缓存范围规则列表
     */
    private List<UserPermission.ScopeRule> normalizeMergedScopeRules(Long userId,
                                                                       Integer dataScopeType,
                                                                       List<RawScopeRule> candidates) {
        boolean hasMe = false;
        boolean hasDepartment = false;
        boolean hasDepartmentAndSub = false;
        // 升序去重存储所有指定部门主键，保证缓存内容稳定且不重复
        Set<Long> customDepartmentIds = new TreeSet<>();
        // 同类型角色和个人指定仓库取并集，查询与操作的合并交给解析器。
        Set<Long> warehouseIds = new TreeSet<>();

        for (RawScopeRule rule : candidates) {
            DataScopeViewTypeEnum viewType = resolveViewType(userId, rule.viewType());
            // 未配置仓库的旧角色仍按原部门规则处理，拒绝混合两类标识。
            if (DataScopeTypeEnum.isWarehouse(dataScopeType)) {
                if (rule.departmentIds() != null && !rule.departmentIds().isEmpty()) {
                    throw readFailure("仓库范围不能包含部门", userId);
                }
                if (viewType == DataScopeViewTypeEnum.CUSTOM_WAREHOUSES) {
                    // 指定仓库不得由空集合提升为全部。
                    if (rule.warehouseIds() == null || rule.warehouseIds().isEmpty()
                            || rule.warehouseIds().stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                        throw readFailure("指定仓库范围无效", userId);
                    }
                    warehouseIds.addAll(rule.warehouseIds());
                    continue;
                }
                if (viewType != DataScopeViewTypeEnum.ALL) {
                    throw readFailure("仓库范围类型无效", userId);
                }
            }
            if (viewType == DataScopeViewTypeEnum.CUSTOM_WAREHOUSES
                    || (rule.warehouseIds() != null && !rule.warehouseIds().isEmpty())) {
                throw readFailure("数据范围与指定仓库不匹配", userId);
            }
            if (viewType == DataScopeViewTypeEnum.ALL) {
                List<UserPermission.ScopeRule> allOnly = new ArrayList<>(1);
                allOnly.add(new UserPermission.ScopeRule(
                        dataScopeType, DataScopeViewTypeEnum.ALL.getValue(), new ArrayList<>()));
                return allOnly;
            }
            if (viewType == DataScopeViewTypeEnum.ME) {
                hasMe = true;
            } else if (viewType == DataScopeViewTypeEnum.DEPARTMENT) {
                hasDepartment = true;
            } else if (viewType == DataScopeViewTypeEnum.DEPARTMENT_AND_SUB) {
                hasDepartmentAndSub = true;
            } else if (viewType == DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS) {
                List<Long> ids = rule.departmentIds();
                if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                    throw readFailure("指定部门数据范围缺少有效部门标识", userId);
                }
                customDepartmentIds.addAll(ids);
            }
        }

        List<UserPermission.ScopeRule> result = new ArrayList<>();
        // 无指定且无全部授权时不生成仓库规则。
        if (!warehouseIds.isEmpty()) {
            result.add(new UserPermission.ScopeRule(dataScopeType, DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.getValue(),
                    new ArrayList<>(), new ArrayList<>(warehouseIds)));
        }
        if (hasMe) {
            result.add(new UserPermission.ScopeRule(
                    dataScopeType, DataScopeViewTypeEnum.ME.getValue(), new ArrayList<>()));
        }
        if (hasDepartment) {
            result.add(new UserPermission.ScopeRule(
                    dataScopeType, DataScopeViewTypeEnum.DEPARTMENT.getValue(), new ArrayList<>()));
        }
        if (hasDepartmentAndSub) {
            result.add(new UserPermission.ScopeRule(
                    dataScopeType, DataScopeViewTypeEnum.DEPARTMENT_AND_SUB.getValue(), new ArrayList<>()));
        }
        if (!customDepartmentIds.isEmpty()) {
            result.add(new UserPermission.ScopeRule(
                    dataScopeType, DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.getValue(), new ArrayList<>(customDepartmentIds)));
        }
        return result;
    }

    /**
     * 为普通用户按已登记字段目录合并角色侧与个人侧的字段查看和修改授权。
     *
     * 执行流程：步骤一 -> 角色列表非空时批量查询有效角色字段授权 ->
     * 步骤二 -> 将角色侧与个人侧的有效 VIEW/EDIT 动作按 (resourceCode, fieldCode) 取并集 ->
     * 步骤三 -> 按字段目录顺序输出已授字段，只读字段及无查看权字段不得授予修改权，未授字段省略。
     *
     * @param userId     目标员工主键
     * @param roleIdList 有效角色主键集合
     * @param directRows 有效个人直接授权明细列表
     * @return 去重并按目录排序的有效字段授权列表
     */
    private List<UserPermission.FieldGrant> resolveOrdinaryFieldGrants(Long userId,
                                                                       List<Long> roleIdList,
                                                                       List<UserDirectPermissionEntity> directRows) {
        FieldAccess activeFieldAccess = resolveFieldAccess();
        if (activeFieldAccess == null) {
            return new ArrayList<>();
        }
        // 记录所有有效来源授予的查看动作与修改动作集合
        Set<String> viewKeys = new HashSet<>();
        Set<String> editKeys = new HashSet<>();

        if (!roleIdList.isEmpty()) {
            // 批量读取角色有效字段授权，空角色集合跳过查询
            List<RoleFieldPermissionEntity> roleFields = roleFieldPermissionDao.listByRoles(roleIdList, false);
            if (roleFields == null) {
                throw readFailure("角色字段授权读取失败", userId);
            }
            for (RoleFieldPermissionEntity row : roleFields) {
                if (row == null) {
                    continue;
                }
                collectFieldAction(row.getResourceCode(), row.getFieldCode(), row.getActionType(), viewKeys, editKeys);
            }
        }
        // 合并个人直接授权中的字段动作行
        for (UserDirectPermissionEntity row : directRows) {
            if (row == null) {
                continue;
            }
            collectFieldAction(row.getResourceCode(), row.getFieldCode(), row.getActionType(), viewKeys, editKeys);
        }

        // 仅按已登记业务目录输出有效授权项，自动过滤退役或未登记脏数据并尊重只读声明
        List<UserPermission.FieldGrant> grants = new ArrayList<>();
        for (FieldAccess.Definition definition : activeFieldAccess.catalog()) {
            String key = fieldKey(definition.resourceCode(), definition.fieldCode());
            boolean canView = viewKeys.contains(key);
            if (!canView) {
                continue;
            }
            // 修改权必须同时满足业务允许编辑、已获授查看与已获授修改三个条件
            boolean canEdit = definition.editable() && editKeys.contains(key);
            grants.add(new UserPermission.FieldGrant(
                    definition.resourceCode(), definition.fieldCode(), Boolean.TRUE, canEdit));
        }
        return grants;
    }

    /**
     * 构造超级管理员全业务数据范围规则列表。
     *
     * 执行流程：步骤一 -> 遍历全部已登记数据范围业务类型，逐项生成 ALL 范围规则。
     *
     * @return 超级管理员范围规则列表
     */
    private List<UserPermission.ScopeRule> buildSuperAdminScopeRules() {
        List<UserPermission.ScopeRule> rules = new ArrayList<>(DataScopeTypeEnum.values().length);
        for (DataScopeTypeEnum type : DataScopeTypeEnum.values()) {
            rules.add(new UserPermission.ScopeRule(
                    type.getValue(), DataScopeViewTypeEnum.ALL.getValue(), new ArrayList<>()));
        }
        return rules;
    }

    /**
     * 返回当前身份可见的字段。布局发布不切换登录代次，旧缓存可能缺少新定义或仍含已删除字段。
     * 超级管理员按服务端已核实的账号标记读取当前目录。普通账号只收窄同代快照，不因新建字段扩权。
     * 执行时只读一次目录，不修改共享缓存，也不影响同一会话的菜单及记录范围。
     *
     * @param user 本次请求的登录身份
     * @param permissions 本次鉴权固定的有效权限
     * @return 经过现行字段定义复核的授权副本
     */
    public List<UserPermission.FieldGrant> loginFields(AdminRequestUser user, UserPermission permissions) {
        if (user == null || user.getUserId() == null || Boolean.TRUE.equals(user.getDisabledFlag())
                || permissions == null || permissions.getFieldPermissions() == null) {
            return new ArrayList<>();
        }
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return buildSuperAdminFieldGrants();
        }
        List<UserPermission.FieldGrant> result = new ArrayList<>();
        Map<String, Boolean> dynamic = null;
        for (var grant : permissions.getFieldPermissions()) {
            if (grant == null || !Boolean.TRUE.equals(grant.getCanView())
                    || StringUtils.isBlank(grant.getResourceCode()) || StringUtils.isBlank(grant.getFieldCode())) {
                continue;
            }
            boolean edit = Boolean.TRUE.equals(grant.getCanEdit());
            if (grant.getFieldCode().startsWith("ext_")) {
                if (dynamic == null) {
                    dynamic = new HashMap<>();
                    FieldAccess access = resolveFieldAccess();
                    if (access != null) {
                        for (var definition : access.catalog()) {
                            if (definition.fieldCode().startsWith("ext_")) {
                                dynamic.put(fieldKey(definition.resourceCode(), definition.fieldCode()), definition.editable());
                            }
                        }
                    }
                }
                Boolean allowed = dynamic.get(fieldKey(grant.getResourceCode(), grant.getFieldCode()));
                if (allowed == null) continue;
                edit &= allowed;
            }
            result.add(new UserPermission.FieldGrant(grant.getResourceCode(), grant.getFieldCode(), true, edit));
        }
        return result;
    }

    /**
     * 构造超级管理员全目录字段授权列表（全部可查，仅业务允许写字段可改）。
     *
     * 执行流程：步骤一 -> 获取当前生效字段注册表 ->
     * 步骤二 -> 遍历全部目录定义生成 canView=true、canEdit=definition.editable() 的授权列表。
     *
     * @return 超级管理员字段授权列表
     */
    private List<UserPermission.FieldGrant> buildSuperAdminFieldGrants() {
        FieldAccess activeFieldAccess = resolveFieldAccess();
        if (activeFieldAccess == null) {
            return new ArrayList<>();
        }
        List<FieldAccess.Definition> definitions = activeFieldAccess.catalog();
        List<UserPermission.FieldGrant> grants = new ArrayList<>(definitions.size());
        for (FieldAccess.Definition definition : definitions) {
            grants.add(new UserPermission.FieldGrant(
                    definition.resourceCode(), definition.fieldCode(), Boolean.TRUE, definition.editable()));
        }
        return grants;
    }

    /**
     * 将单条字段动作行归入查看或修改集合。
     *
     * 执行流程：步骤一 -> 忽略非字段授权行 ->
     * 步骤二 -> 按 FieldActionEnum 将查看或修改动作加入对应集合。
     *
     * @param resourceCode 资源标识
     * @param fieldCode    字段标识
     * @param actionType   动作编码
     * @param viewKeys     查看权集合
     * @param editKeys     修改权集合
     */
    private void collectFieldAction(String resourceCode,
                                    String fieldCode,
                                    Integer actionType,
                                    Set<String> viewKeys,
                                    Set<String> editKeys) {
        if (StringUtils.isBlank(resourceCode) || StringUtils.isBlank(fieldCode) || actionType == null) {
            return;
        }
        String key = fieldKey(resourceCode, fieldCode);
        if (FieldActionEnum.VIEW.equalsValue(actionType)) {
            viewKeys.add(key);
        } else if (FieldActionEnum.EDIT.equalsValue(actionType)) {
            editKeys.add(key);
        }
    }

    /**
     * 校验缓存代次非空白，避免生成无效缓存键。
     *
     * 执行流程：步骤一 -> 代次为空白时记录错误日志并抛出 IllegalArgumentException。
     *
     * @param generation 缓存代次
     * @param userId     目标账号主键
     */
    private void requireGeneration(String generation, Long userId) {
        if (StringUtils.isBlank(generation)) {
            IllegalArgumentException exception = new IllegalArgumentException("缓存代次不能为空");
            log.error("缓存代次 - 缓存读写缺少代次, userId: {}", userId, exception);
            throw exception;
        }
    }

    /**
     * 解析并校验数据范围可见类型编码。
     *
     * 执行流程：步骤一 -> 遍历枚举匹配编码 -> 未命中时抛出系统读取异常中止权限计算。
     *
     * @param userId        目标账号主键
     * @param viewTypeValue 持久化可见范围编码
     * @return 对应的可见范围枚举
     */
    private DataScopeViewTypeEnum resolveViewType(Long userId, Integer viewTypeValue) {
        for (DataScopeViewTypeEnum candidate : DataScopeViewTypeEnum.values()) {
            if (Objects.equals(candidate.getValue(), viewTypeValue)) {
                return candidate;
            }
        }
        throw readFailure("数据范围配置包含非法可见类型", userId);
    }

    /**
     * 解析当前生效的字段注册表，优先使用容器注入 Bean，未注入时回退 FieldAccess.current()。
     *
     * 执行流程：步骤一 -> 优先返回注入字段 -> 步骤二 -> 为空时回退全局默认或线程激活实例。
     *
     * @return 当前生效字段注册表，可为空
     */
    private FieldAccess resolveFieldAccess() {
        return fieldAccess != null ? fieldAccess : FieldAccess.current();
    }

    /**
     * 判断菜单类型是否属于可授权的页面或操作项。
     *
     * 执行流程：步骤一 -> 仅菜单类型等于 MENU 或 POINTS 时返回 true。
     *
     * @param menuType 菜单类型编码
     * @return 页面或操作返回 {@code true}
     */
    private boolean isPageOrPoint(Integer menuType) {
        return MenuTypeEnum.MENU.getValue().equals(menuType) || MenuTypeEnum.POINTS.getValue().equals(menuType);
    }

    /**
     * 拼接资源标识与字段标识的复合查找键。
     *
     * 执行流程：步骤一 -> 使用冒号连接资源标识与字段标识。
     *
     * @param resourceCode 资源标识
     * @param fieldCode    字段标识
     * @return 复合字段键
     */
    private String fieldKey(String resourceCode, String fieldCode) {
        return resourceCode + ":" + fieldCode;
    }

    /**
     * 构造各集合属性均已初始化为空 ArrayList 的空权限快照。
     *
     * 执行流程：步骤一 -> 创建 UserPermission 并依次赋值为空 ArrayList。
     *
     * @return 空权限快照
     */
    private UserPermission emptyPermission() {
        UserPermission permission = new UserPermission();
        permission.setRoleList(new ArrayList<>());
        permission.setPermissionList(new ArrayList<>());
        permission.setMenuIdList(new ArrayList<>());
        permission.setDataScopeItemList(new ArrayList<>());
        permission.setFieldPermissions(new ArrayList<>());
        return permission;
    }

    /**
     * 构造权限数据源读取失败或非法配置异常并打印错误日志，绝不降级为空集合。
     *
     * 执行流程：步骤一 -> 创建系统错误 BusinessException -> 步骤二 -> 打印错误日志后返回。
     *
     * @param message 错误说明
     * @param userId  目标账号主键，可为空
     * @return 待抛出的业务异常
     */
    private BusinessException readFailure(String message, Long userId) {
        BusinessException exception = new BusinessException(SystemErrorCode.SYSTEM_ERROR, message);
        log.error("有效权限 - 读取授权数据失败, userId: {}", userId, exception);
        return exception;
    }

    /**
     * 合并阶段临时承载单条数据范围配置的内部记录。
     *
     * @param viewType      可见范围编码
     * @param departmentIds 指定部门主键集合
     * @param warehouseIds 指定仓库主键集合
     */
    private record RawScopeRule(Integer viewType, List<Long> departmentIds, List<Long> warehouseIds) {
    }
}
