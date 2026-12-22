package com.diluxue.diplus.boot.module.system.datascope.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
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

    public List<DataScopeAndViewTypeVO> dataScopeList() {
        List<DataScopeDTO> dataScopeList = this.getDataScopeType();
        List<DataScopeAndViewTypeVO> dataScopeAndTypeList = BeanUtil.copyList(dataScopeList, DataScopeAndViewTypeVO.class);
        List<DataScopeViewTypeVO> typeList = this.getViewType();
        dataScopeAndTypeList.forEach(e -> e.setViewTypeList(BeanUtil.copyList(typeList, DataScopeViewTypeVO.class)));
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
        if (!validView) {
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
            // 逐个校验指定部门在部门表中存在且未删除，防止写入失效或伪造部门标识
            for (Long deptId : sortedIds) {
                if (departmentService == null || !departmentService.existsDepartment(deptId)) {
                    BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "指定部门不存在: " + deptId);
                    log.error("数据范围 - 指定部门不存在, departmentId: {}", deptId, exception);
                    throw exception;
                }
            }
            normalized.setDepartmentIds(new ArrayList<>(sortedIds));
        } else {
            // 仅本人、本部门、本部门及以下和全部范围均不携带指定部门，统一返回空数组
            normalized.setDepartmentIds(new ArrayList<>());
        }
        return normalized;
    }
}
