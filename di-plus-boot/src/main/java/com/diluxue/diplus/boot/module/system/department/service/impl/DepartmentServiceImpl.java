package com.diluxue.diplus.boot.module.system.department.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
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

    @Override
    public List<DepartmentTreeVO> queryTree() {
        List<DepartmentVO> all = super.baseMapper.listAll();
        return buildTree(all);
    }

    @Override
    public List<DepartmentVO> queryList() {
        return super.baseMapper.listAll();
    }

    @Override
    public DepartmentVO queryDetail(Long id) {
        DepartmentVO detail = super.baseMapper.selectDetailById(id);
        if (detail == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "部门不存在");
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

    @Override
    public void delete(Long id) {
        DepartmentEntity existing = super.baseMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "部门不存在");
        }
        if (super.baseMapper.countChildren(id) > 0) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请先删除下级子部门");
        }
        if (super.baseMapper.countUsersByDepartmentId(id) > 0) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "该部门下存在关联用户，无法删除");
        }
        super.baseMapper.deleteById(id);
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
