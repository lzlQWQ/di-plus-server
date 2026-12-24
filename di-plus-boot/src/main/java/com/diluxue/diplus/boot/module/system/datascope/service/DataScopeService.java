package com.diluxue.diplus.boot.module.system.datascope.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeAndViewTypeVO;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeDTO;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeViewTypeVO;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 数据范围元数据与范围配置规范化服务。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class DataScopeService {

    /**
     * 有效业务主键的最小正整数边界。
     */
    private static final long MIN_VALID_ID = 1L;

    @Resource
    @Lazy
    private DepartmentService departmentService;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    private RoleDataScopeDao roleDataScopeDao;

    /**
     * 无参构造器，供 Spring 字段注入及离线元数据契约单测实例化使用。
     *
     * <p>执行流程：步骤一 -> 创建数据范围服务实例。</p>
     */
    public DataScopeService() {
    }

    /**
     * 显式传入部门服务的构造器，供不启动 Spring 容器的单元测试注入部门校验依赖。
     *
     * <p>执行流程：步骤一 -> 绑定部门管理服务实例。</p>
     *
     * @param departmentService 部门管理服务
     */
    public DataScopeService(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    /** 执行流程：加载业务与范围目录 -> 仅保留该业务支持的范围选项。 */
    public List<DataScopeAndViewTypeVO> dataScopeList() {
        List<DataScopeDTO> dataScopeList = this.getDataScopeType();
        List<DataScopeAndViewTypeVO> dataScopeAndTypeList = BeanUtil.copyList(dataScopeList, DataScopeAndViewTypeVO.class);
        List<DataScopeViewTypeVO> typeList = this.getViewType();
        // 全部是两类业务唯一共用的选项。
        dataScopeAndTypeList.forEach(e -> e.setViewTypeList(typeList.stream()
                .filter(view -> supports(e.getDataScopeType(), view.getViewType())).toList()));
        return dataScopeAndTypeList;
    }

    public List<DataScopeViewTypeVO> getViewType() {
        List<DataScopeViewTypeVO> viewTypeList = Lists.newArrayList();
        for (DataScopeViewTypeEnum viewTypeEnum : DataScopeViewTypeEnum.values()) {
            viewTypeList.add(DataScopeViewTypeVO.builder()
                    .viewType(viewTypeEnum.getValue())
                    .viewTypeLevel(viewTypeEnum.getLevel())
                    .viewTypeName(viewTypeEnum.getDesc())
                    .build());
        }
        viewTypeList.sort(Comparator.comparing(DataScopeViewTypeVO::getViewTypeLevel));
        return viewTypeList;
    }

    public List<DataScopeDTO> getDataScopeType() {
        List<DataScopeDTO> dataScopeTypeList = Lists.newArrayList();
        for (DataScopeTypeEnum typeEnum : DataScopeTypeEnum.values()) {
            dataScopeTypeList.add(DataScopeDTO.builder()
                    .dataScopeType(typeEnum.getValue())
                    .dataScopeTypeDesc(typeEnum.getDesc())
                    .dataScopeTypeName(typeEnum.getName())
                    .dataScopeTypeSort(typeEnum.getSort())
                    .build());
        }
        dataScopeTypeList.sort(Comparator.comparing(DataScopeDTO::getDataScopeTypeSort));
        return dataScopeTypeList;
    }

    /**
     * 校验并规范化单项业务数据范围配置，收拢业务类型、可见范围枚举、指定部门存在性、去重及升序排序逻辑。
     *
     * <p>执行流程：步骤一 -> 核验业务类型编码属于已定义 DataScopeTypeEnum ->
     * 步骤二 -> 核验可见范围编码属于已定义 DataScopeViewTypeEnum ->
     * 步骤三 -> 若为指定部门则校验非空、全为正整数、去重升序并逐个核实部门存在；其余范围统一返回空部门列表 ->
     * 步骤四 -> 组装并返回规范化后的 RoleDataScopeVO。</p>
     *
     * @param type          数据范围业务类型编码
     * @param viewType      数据可见范围编码
     * @param departmentIds 指定部门主键集合（仅指定部门范围生效）
     * @return 规范化后的业务数据范围视图对象
     */
    public RoleDataScopeVO normalizeScope(Integer type, Integer viewType, List<Long> departmentIds) {
        // 兼容旧部门调用方，在主动新增时校验部门存在性。
        return normalizeScope(type, viewType, departmentIds, List.of());
    }

    /**
     * 规范化新增授权。执行流程：校验结构 -> 校验部门；仓库存在性只在锁后核验新增主键。
     * @param type 业务编码
     * @param viewType 范围选项
     * @param departmentIds 部门主键
     * @param warehouseIds 仓库主键
     * @return 已校验的范围
     */
    public RoleDataScopeVO normalizeScope(Integer type, Integer viewType, List<Long> departmentIds, List<Long> warehouseIds) {
        // 与原值核对共用排序和去重规则。
        RoleDataScopeVO result = normalizeSelection(type, viewType, departmentIds, warehouseIds);
        // 历史原值不进入本分支，允许撤销已经失效的部门授权。
        for (Long id : result.getDepartmentIds()) {
            if (!departmentService.existsDepartment(id)) {
                log.error("数据范围 - 指定部门不存在, departmentId: {}", id);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "指定部门不存在: " + id);
            }
        }
        return result;
    }

    /**
     * 校验受理范围。执行流程：全部允许 -> 指定仓库仅属仓库类 -> 其他仅属原部门类。
     * @param type 业务编码
     * @param view 范围编码
     * @return 是否为匹配的选项
     */
    private boolean supports(Integer type, Integer view) {
        // 视图类型由目录枚举提供。
        return DataScopeViewTypeEnum.ALL.equalsValue(view)
                || DataScopeTypeEnum.isWarehouse(type) == DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(view);
    }

    /**
     * 原值和请求共用规范化。执行流程：验证枚举和集合互斥 -> 按业务校验主键并去重排序，失败拒绝。
     * @param type 业务编码
     * @param viewType 范围选项
     * @param departmentIds 部门主键
     * @param warehouseIds 仓库主键
     * @return 可用于前后比较的范围
     */
    public RoleDataScopeVO normalizeSelection(Integer type, Integer viewType, List<Long> departmentIds, List<Long> warehouseIds) {
        // 核验业务类型属于系统已登记枚举，拦截未知或空业务编码
        boolean validType = type != null && Arrays.stream(DataScopeTypeEnum.values())
                .anyMatch(candidate -> candidate.getValue().equals(type));
        if (!validType) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "数据范围类型无效");
            log.error("数据范围 - 业务类型无效, dataScopeType: {}", type, exception);
            throw exception;
        }
        // 核验数据可见范围编码属于系统已登记枚举
        boolean validView = viewType != null && Arrays.stream(DataScopeViewTypeEnum.values())
                .anyMatch(candidate -> candidate.getValue().equals(viewType));
        // 仓库集合不得进入部门业务，仓库业务也不接受非空部门。
        if (!validView || !supports(type, viewType)
                || (DataScopeTypeEnum.isWarehouse(type) && departmentIds != null && !departmentIds.isEmpty())
                || (!DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(viewType)
                && warehouseIds != null && !warehouseIds.isEmpty())) {
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "可见范围配置无效");
            log.error("数据范围 - 可见范围编码无效, viewType: {}", viewType, exception);
            throw exception;
        }
        // 构造规范化后的输出对象，确保非指定部门范围的部门集合对外统一为空列表
        RoleDataScopeVO normalized = new RoleDataScopeVO();
        normalized.setDataScopeType(type);
        normalized.setViewType(viewType);
        if (DataScopeViewTypeEnum.CUSTOM_DEPARTMENTS.equalsValue(viewType)) {
            if (departmentIds == null || departmentIds.isEmpty()
                    || departmentIds.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "指定部门范围必须包含有效部门");
                log.error("数据范围 - 指定部门主键为空或非正数, dataScopeType: {}", type, exception);
                throw exception;
            }
            // 对指定部门主键去重并按升序稳定排列，避免仅重排顺序触发误变更
            List<Long> sortedIds = departmentIds.stream().distinct().sorted().toList();
            normalized.setDepartmentIds(new ArrayList<>(sortedIds));
        } else {
            // 仅本人、本部门、本部门及以下和全部范围均不携带指定部门，统一返回空数组
            normalized.setDepartmentIds(new ArrayList<>());
        }
        // 授权原值可以包含历史失效主键，结构仍须有效。
        if (DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(viewType)) {
            if (warehouseIds == null || warehouseIds.isEmpty()
                    || warehouseIds.stream().anyMatch(id -> id == null || id < MIN_VALID_ID)) {
                log.error("仓库授权 - 指定集合无效, dataScopeType: {}", type);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "指定仓库范围必须包含有效仓库");
            }
            normalized.setWarehouseIds(warehouseIds.stream().distinct().sorted().toList());
        }
        return normalized;
    }

    /**
     * 裁剪角色只读项或标明编辑限制。执行流程：按用途解析操作人权限 -> 查询真实仓库 ->
     * 只读仅留可查交集，编辑保留原值并标记锁定、失效项。
     * @param item 角色或个人授权原值
     * @param edit 是否编辑
     */
    public void describeWarehouses(RoleDataScopeVO item, boolean edit) {
        // 仅读角色时，即使查看的是操作授权，也只用本人查询范围求交。
        ResolvedDataScope authority = dataScopeResolver.resolve(edit && DataScopeTypeEnum.WAREHOUSE_OPERATE.equalsValue(item.getDataScopeType())
                ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 失效主键没有业务标签，不能按编码重新匹配。
        List<Long> ids = item.getWarehouseIds();
        List<Long> existing = ids.isEmpty() ? List.of() : roleDataScopeDao.listExistingWarehouseIds(ids);
        if (!edit) {
            // 未授权仓库和历史失效主键均不出现在只读角色的响应中。
            item.setWarehouseIds(authority.kind() == ResolvedDataScope.Kind.ALL ? existing
                    : existing.stream().filter(authority.warehouseIds()::contains).toList());
            return;
        }
        // 不截断编辑原值，避免提交其他范围时覆盖已有授权。
        item.setWarehouseLocked(!canManage(authority, item));
        item.setInvalidWarehouseIds(item.getWarehouseLocked() ? List.of()
                : ids.stream().filter(id -> !existing.contains(id)).toList());
    }

    /**
     * 判断操作者能否管理整个授权项。执行流程：本人全部直接允许 -> 否则只能覆盖指定集合或空项。
     * @param scope 操作者对应范围
     * @param item 一条规范化的授权项
     * @return 是否可改
     */
    private boolean canManage(ResolvedDataScope scope, RoleDataScopeVO item) {
        // 原集合越界时锁定整项，禁止用局部可见的勾选覆盖。
        return item == null || scope.kind() == ResolvedDataScope.Kind.ALL
                || (DataScopeViewTypeEnum.CUSTOM_WAREHOUSES.equalsValue(item.getViewType())
                && scope.warehouseIds().containsAll(item.getWarehouseIds()));
    }

    /**
     * 仅在核对原值后校验仓库差异。执行流程：核对原项和目标可授范围 -> 仅锁定新增主键，遇已删或越界拒绝整批。
     * @param type 仓库业务类型
     * @param before 锁定的原值，新增为空
     * @param after 规范化的目标值，撤销为空
     */
    public void verifyWarehouseChange(Integer type, RoleDataScopeVO before, RoleDataScopeVO after) {
        // 不能信任客户端传回的锁定标记。
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE.equalsValue(type)
                ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (!canManage(scope, before) || !canManage(scope, after)) {
            log.error("仓库授权 - 超出可授范围, dataScopeType: {}", type);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "超出可授仓库范围");
        }
        // 失效原值可保留或移除，不允许重新添加。
        Set<Long> added = new TreeSet<>();
        if (after != null) {
            added.addAll(after.getWarehouseIds());
        }
        if (before != null) {
            added.removeAll(before.getWarehouseIds());
        }
        if (!added.isEmpty() && roleDataScopeDao.listExistingWarehouseIds(List.copyOf(added)).size() != added.size()) {
            log.error("仓库授权 - 新增仓库已失效, dataScopeType: {}", type);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "指定仓库已失效，请刷新后重试");
        }
    }
}
