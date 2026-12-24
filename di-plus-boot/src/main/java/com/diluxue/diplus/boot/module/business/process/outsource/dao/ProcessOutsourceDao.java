package com.diluxue.diplus.boot.module.business.process.outsource.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query.ProcessOutsourceQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 外发工序档案数据访问接口。
 *
 * <p>同源承载分页查询、全量导出查询、行锁读取、带版本条件逻辑删除、专管加工类型反向引用检查，
 * 以及工序领域内对 {@code process_group} 与 {@code process_operation} 的轻量只读基础投影查询。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessOutsourceDao extends BaseMapper<ProcessOutsourceEntity> {

    /**
     * 同源分页查询外发工序列表，支持查询区筛选、表头过滤、表头排序及默认创建时间降序。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 已转义与校验后的外发工序查询参数
     * @return 当前页外发工序基础视图列表
     */
    List<ProcessOutsourceVO> queryPage(Page<?> page, @Param("query") ProcessOutsourceQueryDTO query);

    /**
     * 按完整筛选与排序条件查询受限条数的全量导出视图列表（多查 1 条做 10,000 行上限判界）。
     *
     * @param query 已转义与校验后的外发工序查询参数
     * @param limit 查询行数上限（通常为 10,001）
     * @return 符合条件的外发工序视图列表
     */
    List<ProcessOutsourceVO> queryExportList(@Param("query") ProcessOutsourceQueryDTO query,
                                             @Param("limit") int limit);

    /**
     * 按主键锁定单条未删除外发工序记录，用于编辑与行内快捷开关并发控制。
     *
     * @param id 外发工序主键 ID
     * @return 已加排他行锁的有效实体；不存在或已删除返回 {@code null}
     */
    ProcessOutsourceEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按升序主键集合批量锁定未删除外发工序记录，供批量删除事务防死锁核验使用。
     *
     * @param ids 按主键升序排列的外发工序 ID 列表
     * @return 已按主键升序加锁的有效实体列表
     */
    List<ProcessOutsourceEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按主键与期望旧版本号执行条件逻辑删除，同步推进版本号并记录操作人及时间。
     *
     * @param id              外发工序主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        操作人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示删除成功）
     */
    int logicDeleteByIdAndVersion(@Param("id") Long id,
                                  @Param("expectedVersion") Integer expectedVersion,
                                  @Param("updateBy") Long updateBy,
                                  @Param("updateTime") LocalDateTime updateTime);

    /**
     * 检查指定加工厂分类字典项是否被任意未删除外发工序引用，供专管字典删前拦截使用。
     *
     * @param factoryTypeId 专管字典 {@code partner_factory_type} 字典项主键 ID
     * @return 存在未删除外发工序引用时返回 {@code true}
     */
    boolean existsByFactoryTypeId(@Param("factoryTypeId") Long factoryTypeId);

    /**
     * 轻量只读投影查询有效工序组基础标识、编码与名称（零耦合读取 {@code process_group} 表）。
     *
     * @param ids 工序组主键集合
     * @return 匹配的有效工序组基础投影列表
     */
    List<RefBasicRow> selectGroupsByIds(@Param("ids") Collection<Long> ids);

    /**
     * 轻量只读投影查询有效工序基础标识、编码、名称与启停状态（零耦合读取 {@code process_operation} 表）。
     *
     * @param ids 工序主键集合
     * @return 匹配的有效工序基础投影列表
     */
    List<RefBasicRow> selectOperationsByIds(@Param("ids") Collection<Long> ids);

    /**
     * 工序组与工序跨子模块只读基础投影行（避免并行开发期的实体类编译耦合）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    class RefBasicRow {

        /** 关联档案主键 ID。 */
        private Long id;

        /** 关联档案编码。 */
        private String code;

        /** 关联档案名称。 */
        private String name;

        /** 关联档案启停状态（工序为 0/1，工序组恒为 {@code null}）。 */
        private Integer status;
    }

    /** 仅用于已锁定的档案删除校验，不返回下游单号。 */
    boolean referencedBySupply(@Param("id") Long id);
}
