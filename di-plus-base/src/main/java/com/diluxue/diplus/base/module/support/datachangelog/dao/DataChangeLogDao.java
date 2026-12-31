package com.diluxue.diplus.base.module.support.datachangelog.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 数据变更审计日志数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface DataChangeLogDao extends BaseMapper<DataChangeLogEntity> {

    /** 辅料与面料共用审计类型，单独保留辅料的范围键。 */
    int ACCESSORY_SCOPE = 202;

    /** 对照当前仓库范围复核日志详情，已删除库位沿用最后归属。 */
    boolean canReadWarehouseLog(@Param("id") Long id, @Param("warehouseScope") ResolvedDataScope warehouseScope,
                                @Param("canQueryLocation") boolean canQueryLocation);

    /** 日志读取沿用面辅料主档的部门与创建人范围。 */
    boolean canReadMaterial(@Param("id") Long id, @Param("materialScope") ResolvedDataScope materialScope,
            @Param("accessoryScope") ResolvedDataScope accessoryScope);

    /** 款号当前不可见返回 0，仅可见操作时间返回 1，允许按字段权限读取变更返回 2。 */
    int itemAccess(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 按筛选条件与可见商户范围分页查询数据变更日志。
     *
     * @param page 分页参数对象
     * @param scopes 服务端按业务汇集的范围，未授权时为空
     * @param canQueryLocation 是否另有库位查询权限
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 当前页数据变更日志视图列表
     */
    List<DataChangeLogVO> queryPage(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO,
            @Param("scopes") Map<Integer, ResolvedDataScope> scopes, @Param("canQueryLocation") boolean canQueryLocation);

    /**
     * 按筛选条件与可见商户范围查询导出候选数据（SQL 侧限制最多返回 10001 条供服务层校验上限）。
     *
     * @param scopes 服务端按业务汇集的范围，未授权时为空
     * @param canQueryLocation 是否另有库位查询权限
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 导出候选数据变更日志视图列表
     */
    List<DataChangeLogVO> queryExport(@Param("query") DataChangeLogQueryDTO queryDTO,
            @Param("scopes") Map<Integer, ResolvedDataScope> scopes, @Param("canQueryLocation") boolean canQueryLocation);

    /**
     * 按可信业务类型与目标数据主键分页查询受控操作摘要，仅客户附带供服务端裁剪的字段差异。
     *
     * @param page 分页参数对象
     * @param queryDTO 业务服务覆盖目标业务类型与主键后的查询条件
     * @return 服务内部日志，禁止直接返回差异
     */
    List<DataChangeLogVO> queryByTarget(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO);
}
