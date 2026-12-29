package com.diluxue.diplus.boot.module.business.product.craft.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.query.ProductCraftQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工艺说明数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductCraftDao extends BaseMapper<ProductCraftEntity> {

    /**
     * 按分类（含子孙展开列表）、关键词与静态表头筛选排序分页查询工艺说明。
     *
     * @param page        MyBatis-Plus 分页对象
     * @param query       校验并转义后的安全查询参数
     * @param categoryIds 展开后的分类及子孙主键列表（不按分类筛选时为 {@code null}）
     * @return 当前页工艺说明视图列表
     */
    List<ProductCraftVO> queryPage(Page<?> page,
                                   @Param("query") ProductCraftQueryDTO query,
                                   @Param("categoryIds") List<Long> categoryIds);

    /**
     * 按完整筛选条件与排序查询全量导出数据（受上限条数控制）。
     *
     * @param query       校验并转义后的安全查询参数
     * @param categoryIds 展开后的分类及子孙主键列表
     * @param limit       最大返回条数（含判界余量）
     * @return 符合条件的工艺说明视图列表
     */
    List<ProductCraftVO> queryExportList(@Param("query") ProductCraftQueryDTO query,
                                         @Param("categoryIds") List<Long> categoryIds,
                                         @Param("limit") int limit);

    /**
     * 悲观锁定单条未删除工艺说明记录。
     *
     * @param id 工艺说明主键 ID
     * @return 锁定的最新实体；不存在或已删除返回 {@code null}
     */
    ProductCraftEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除工艺说明记录。
     *
     * @param ids 按升序排列的主键集合
     * @return 锁定的实体列表
     */
    List<ProductCraftEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 统计指定分类下未删除工艺说明数量（加行锁，供分类删前拦截提示）。
     *
     * @param categoryId 工艺说明分类 ID
     * @return 未删除工艺说明数量
     */
    int countByCategoryIdForUpdate(@Param("categoryId") Long categoryId);

    /**
     * 判断受保护文件 ID 是否已被其他未删除工艺说明占用（兼容 JSON 数字与字符串形态）。
     *
     * @param fileId    受保护文件主键 ID
     * @param excludeId 排除的当前工艺说明主键（新建传 {@code null}）
     * @return 已被其他有效记录绑定返回 {@code true}
     */
    boolean existsOtherFileBinding(@Param("fileId") Long fileId, @Param("excludeId") Long excludeId);

    /**
     * 反查绑定指定受保护文件 ID 的全部未删除工艺说明记录（用于流式读取鉴权）。
     *
     * @param fileId 受保护文件主键 ID
     * @return 绑定该文件的工艺说明实体列表
     */
    List<ProductCraftEntity> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 在工艺锁内反查供货分类的实时映射。
     * @param ids 已锁定且版本有效的非空工艺主键集合
     * @return 任一工艺已映射时返回 true，查询异常交由事务回滚
     */
    boolean referencedBySupplyCategory(@Param("ids") List<Long> ids);

    /**
     * 按主键与期望版本号执行单条逻辑删除。
     *
     * @param id              工艺说明主键 ID
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);
}
