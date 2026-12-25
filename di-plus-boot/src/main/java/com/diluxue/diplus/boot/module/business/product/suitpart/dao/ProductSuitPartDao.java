package com.diluxue.diplus.boot.module.business.product.suitpart.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.query.ProductSuitPartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity.ProductSuitPartEntity;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 套装部位档案数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductSuitPartDao extends BaseMapper<ProductSuitPartEntity> {

    /**
     * 按筛选条件与静态表头条件分页查询套装部位档案。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 校验并转义后的安全查询参数
     * @return 当前页套装部位视图列表
     */
    List<ProductSuitPartVO> queryPage(Page<?> page, @Param("query") ProductSuitPartQueryDTO query);

    /**
     * 按完整筛选与排序条件查询全量导出数据（受上限条数控制）。
     *
     * @param query 校验并转义后的安全查询参数
     * @param limit 最大返回条数（含判界余量）
     * @return 符合条件的套装部位视图列表
     */
    List<ProductSuitPartVO> queryExportList(@Param("query") ProductSuitPartQueryDTO query, @Param("limit") int limit);

    /**
     * 悲观锁定单条未删除套装部位记录。
     *
     * @param id 套装部位主键 ID
     * @return 锁定的最新实体；不存在或已删除返回 {@code null}
     */
    ProductSuitPartEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除套装部位记录，防止批量删除死锁。
     *
     * @param ids 按升序排列的主键集合
     * @return 锁定的实体列表
     */
    List<ProductSuitPartEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按主键与期望版本号执行单条逻辑删除。
     *
     * @param id              套装部位主键 ID
     * @param expectedVersion 期望乐观锁版本号
     * @param operatorId      当前操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);
}
