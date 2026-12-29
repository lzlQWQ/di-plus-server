package com.diluxue.diplus.boot.module.system.department.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentOptionVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import org.springframework.transaction.annotation.Transactional;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 部门管理服务实现。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Slf4j
@Service
public class DepartmentServiceImpl extends ServiceImpl<DepartmentDao, DepartmentEntity> implements DepartmentService {

    /** 顶级部门父主键常量。 */
    public static final long ROOT_PARENT_ID = 0L;

    @Resource
    private BasicWarehouseDao warehouseDao;

    @Resource
    @Lazy
    private DataScopeResolver dataScopeResolver;

    @Resource
    private ProcessCategoryDao processCategoryDao;

    @Resource
    private ApsWorkflowDao apsWorkflowDao;

    /**
     * 查询部门管理树，部门列表不变，负责人姓名按员工数据范围在左连接条件中过滤。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围 ->
     * 步骤二 -> 调用持久层查询全部部门并按范围关联负责人姓名 ->
     * 步骤三 -> 组装部门管理树返回。
     *
     * @return 部门管理树列表
     */
    @Override
    public List<DepartmentTreeVO> queryTree() {
        // 解析用户管理数据权限范围，用于限定部门负责人姓名左连接匹配条件
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        // 查询全部未删除部门，仅范围内负责人带出 managerName
        List<DepartmentVO> all = super.baseMapper.listAll(dataScope);
        // 保持原顺序构建管理树返回
        return buildTree(all);
    }

    /**
     * 查询全部部门平铺列表，负责人姓名按员工数据范围在左连接条件中过滤。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围 ->
     * 步骤二 -> 调用持久层按范围查询全部部门返回。
     *
     * @return 全部未删除部门平铺视图列表
     */
    @Override
    public List<DepartmentVO> queryList() {
        // 解析用户管理数据权限范围，用于限定负责人姓名左连接条件
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        // 查询全部部门并保留负责人主键关联
        return super.baseMapper.listAll(dataScope);
    }

    /**
     * 单表查询全部未删除部门并按原顺序组装不含负责人资料的精简树选项。
     *
     * 执行流程：步骤一 -> 使用单表最小字段查询按 sort 与 id 升序读取全部未删除部门 ->
     * 步骤二 -> 空集合返回空列表 ->
     * 步骤三 -> 构造仅含 id、departmentName、children 的精简节点并挂载父子层级，叶子固定为空列表。
     *
     * @return 部门精简选项树列表
     */
    @Override
    public List<DepartmentOptionVO> queryOptions() {
        // 仅查询构建部门精简选项树所需的最小字段集合，不关联员工表
        LambdaQueryWrapper<DepartmentEntity> queryWrapper = Wrappers.lambdaQuery(DepartmentEntity.class)
                .select(DepartmentEntity::getId, DepartmentEntity::getDepartmentName, DepartmentEntity::getParentId)
                .orderByAsc(DepartmentEntity::getSort, DepartmentEntity::getId);
        // 单表查询全部未删除部门并保持与管理树一致的排序顺序
        List<DepartmentEntity> departments = super.baseMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(departments)) {
            return List.of();
        }
        // 按原排序顺序索引全部精简选项节点，供后续父子关系挂载
        Map<Long, DepartmentOptionVO> nodeMap = new LinkedHashMap<>(departments.size());
        // 记录每个节点对应的上级部门主键，避免在对外 VO 中暴露 parentId
        Map<Long, Long> parentIdMap = new HashMap<>(departments.size());
        for (DepartmentEntity department : departments) {
            // 构造不含负责人与审计信息的精简部门节点，叶子节点默认初始化空集合
            DepartmentOptionVO option = new DepartmentOptionVO();
            option.setId(department.getId());
            option.setDepartmentName(department.getDepartmentName());
            option.setChildren(new ArrayList<>());
            nodeMap.put(department.getId(), option);
            parentIdMap.put(department.getId(), department.getParentId());
        }
        // 收集顶级部门节点列表并按原顺序挂载下级子部门
        List<DepartmentOptionVO> roots = new ArrayList<>();
        for (DepartmentOptionVO node : nodeMap.values()) {
            // 获取当前节点的上级部门主键以判断其属于根节点还是子部门
            Long parentId = parentIdMap.get(node.getId());
            DepartmentOptionVO parent = parentId == null || parentId == ROOT_PARENT_ID ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * 查询单个部门详情，负责人姓名按员工数据范围在左连接条件中过滤。
     *
     * 执行流程：步骤一 -> 解析当前操作者的员工数据范围 ->
     * 步骤二 -> 调用持久层按主键与范围查询部门详情 ->
     * 步骤三 -> 不存在时记录错误日志并抛出 DATA_NOT_EXIST，存在则返回详情。
     *
     * @param id 目标部门主键标识
     * @return 部门详情视图
     */
    @Override
    public DepartmentVO queryDetail(Long id) {
        // 解析用户管理数据权限范围，用于限定详情中负责人姓名左连接匹配条件
        ResolvedDataScope dataScope = dataScopeResolver.resolve(DataScopeTypeEnum.USER);
        // 按主键查询部门详情，范围内负责人方返回姓名
        DepartmentVO detail = super.baseMapper.selectDetailById(id, dataScope);
        if (detail == null) {
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "部门不存在");
            log.error("部门管理 - 查询部门详情不存在, departmentId: {}", id, exception);
            throw exception;
        }
        return detail;
    }

    @Override
    public Long create(DepartmentCreateDTO createDTO) {
        Long parentId = createDTO.getParentId() == null ? ROOT_PARENT_ID : createDTO.getParentId();
        validateParentExists(parentId);
        validateDuplicateName(parentId, createDTO.getDepartmentName().trim(), null);

        DepartmentEntity entity = new DepartmentEntity();
        entity.setDepartmentName(createDTO.getDepartmentName().trim());
        entity.setParentId(parentId);
        entity.setSort(createDTO.getSort() == null ? 0 : createDTO.getSort());
        entity.setManagerId(createDTO.getManagerId());
        entity.setRemark(createDTO.getRemark());
        entity.setDeleted(0);
        super.baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public void update(Long id, DepartmentUpdateDTO updateDTO) {
        DepartmentEntity existing = super.baseMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "部门不存在");
        }
        Long parentId = updateDTO.getParentId() == null ? ROOT_PARENT_ID : updateDTO.getParentId();
        if (Objects.equals(id, parentId)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "上级部门不能是自己");
        }
        validateParentExists(parentId);
        if (parentId != ROOT_PARENT_ID) {
            List<Long> descendants = listDescendantDepartmentIds(id);
            if (descendants.contains(parentId)) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "上级部门不能是当前部门的下级部门");
            }
        }
        validateDuplicateName(parentId, updateDTO.getDepartmentName().trim(), id);

        existing.setDepartmentName(updateDTO.getDepartmentName().trim());
        existing.setParentId(parentId);
        existing.setSort(updateDTO.getSort() == null ? 0 : updateDTO.getSort());
        existing.setManagerId(updateDTO.getManagerId());
        existing.setRemark(updateDTO.getRemark());
        super.baseMapper.updateById(existing);
    }

    /**
     * 删除部门。执行流程：锁根和部门 -> 不存在或仍有下级、员工、工序分类、仓库或单据引用时拒绝 ->
     * 无引用时逻辑删除，影响行数不符则回滚。
     * @param id 待删除部门主键
     * @throws BusinessException 部门不存在、已被引用或并发冲突
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        // 与仓库变更保持同样的锁顺序，避免删除和新绑定同时成功。
        warehouseDao.lockRoot();
        // 锁内确认部门仍存在。
        if (super.baseMapper.lockId(id) == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "部门不存在");
        }
        // 保留原有子部门限制。
        if (super.baseMapper.countChildren(id) > 0) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请先删除下级子部门");
        }
        // 保留在职和停用员工的部门归属。
        if (super.baseMapper.countUsersByDepartmentId(id) > 0) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该部门下存在关联用户，无法删除");
        }
        // 反向删除保护：存在未删除工序分类关联当前部门时禁止删除
        if (processCategoryDao != null && processCategoryDao.existsByDepartmentId(id)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该部门已被工序分类引用，无法删除");
        }
        // 反向删除保护：存在未删除生产流程生产单位关联当前部门时禁止删除（跨范围拦截，不泄露受限流程）
        if (apsWorkflowDao != null && apsWorkflowDao.existsByDepartmentId(id)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该部门存在关联，无法删除");
        }
        // 仓库停用后仍保留部门引用。
        if (super.baseMapper.referencedByWarehouse(id)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已有仓库引用该部门，无法删除");
        }
        // 人员转岗后也要保留单据的建档部门，提示不暴露权限范围外的单据。
        if (super.baseMapper.referencedByDocuments(id)) {
            // 所有业务域使用同一提示，不查询单号或关联人员。
            var exception = new BusinessException(UserErrorCode.PARAM_ERROR, "已有单据引用该部门，无法删除");
            // 仅记录本次删除目标，便于定位失败操作。
            log.error("部门管理 - 删除受单据引用限制, departmentId: {}", id, exception);
            throw exception;
        }
        // 全部检查通过后才允许逻辑删除。
        if (super.baseMapper.deleteById(id) != 1) {
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "部门已变化，请刷新");
        }
    }

    @Override
    public List<Long> listDescendantDepartmentIds(Long departmentId) {
        if (departmentId == null || departmentId <= 0L) {
            return List.of();
        }
        List<DepartmentEntity> all = super.baseMapper.selectList(new LambdaQueryWrapper<DepartmentEntity>()
                .select(DepartmentEntity::getId, DepartmentEntity::getParentId));
        if (CollectionUtils.isEmpty(all)) {
            return List.of();
        }
        Set<Long> existingIds = all.stream().map(DepartmentEntity::getId).collect(Collectors.toSet());
        if (!existingIds.contains(departmentId)) {
            return List.of();
        }
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        for (DepartmentEntity item : all) {
            if (item.getParentId() != null) {
                childrenMap.computeIfAbsent(item.getParentId(), key -> new ArrayList<>()).add(item.getId());
            }
        }
        Set<Long> visited = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        visited.add(departmentId);
        queue.add(departmentId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            List<Long> children = childrenMap.getOrDefault(current, Collections.emptyList());
            for (Long childId : children) {
                if (visited.add(childId)) {
                    queue.add(childId);
                }
            }
        }
        return List.copyOf(visited);
    }

    @Override
    public boolean existsDepartment(Long departmentId) {
        if (departmentId == null || departmentId <= 0L) {
            return false;
        }
        return super.baseMapper.selectById(departmentId) != null;
    }

    @Override
    public Map<Long, String> getDepartmentNameMap(Collection<Long> departmentIds) {
        if (CollectionUtils.isEmpty(departmentIds)) {
            return Map.of();
        }
        List<DepartmentEntity> list = super.baseMapper.selectBatchIds(departmentIds);
        if (CollectionUtils.isEmpty(list)) {
            return Map.of();
        }
        return list.stream().collect(Collectors.toMap(
                DepartmentEntity::getId,
                DepartmentEntity::getDepartmentName,
                (first, second) -> first
        ));
    }

    private void validateParentExists(Long parentId) {
        if (parentId == null || parentId == ROOT_PARENT_ID) {
            return;
        }
        if (super.baseMapper.selectById(parentId) == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "上级部门不存在");
        }
    }

    private void validateDuplicateName(Long parentId, String departmentName, Long excludeId) {
        LambdaQueryWrapper<DepartmentEntity> wrapper = new LambdaQueryWrapper<DepartmentEntity>()
                .eq(DepartmentEntity::getParentId, parentId)
                .eq(DepartmentEntity::getDepartmentName, departmentName);
        if (excludeId != null) {
            wrapper.ne(DepartmentEntity::getId, excludeId);
        }
        if (super.baseMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "同级目录下已存在同名部门");
        }
    }

    private List<DepartmentTreeVO> buildTree(List<DepartmentVO> flatList) {
        if (CollectionUtils.isEmpty(flatList)) {
            return List.of();
        }
        Map<Long, DepartmentTreeVO> nodeMap = new LinkedHashMap<>(flatList.size());
        for (DepartmentVO vo : flatList) {
            DepartmentTreeVO node = BeanUtil.copy(vo, DepartmentTreeVO.class);
            node.setChildren(new ArrayList<>());
            nodeMap.put(node.getId(), node);
        }
        List<DepartmentTreeVO> roots = new ArrayList<>();
        for (DepartmentTreeVO node : nodeMap.values()) {
            Long parentId = node.getParentId();
            DepartmentTreeVO parent = parentId == null || parentId == ROOT_PARENT_ID ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }
}
