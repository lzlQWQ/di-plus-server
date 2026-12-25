package com.diluxue.diplus.boot.module.business.product.sizepart.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query.ProductSizePartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 尺寸部位档案数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductSizePartDao extends BaseMapper<ProductSizePartEntity> {

    /**
     * 查询单条尺寸部位已保存记录，用于授权页面按钮。
     * @param id 主记录标识
     * @return 尺寸部位视图
     */
    ProductSizePartVO queryDetail(@Param("id") Long id);

    /**
     * 汇总分页查询尺寸部位档案（默认按 category_id ASC, sort_order ASC, create_time DESC, id DESC）。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 安全查询参数
     * @return 当前页尺寸部位视图列表
     */
    List<ProductSizePartVO> queryPage(Page<?> page, @Param("query") ProductSizePartQueryDTO query);

    /**
     * 按筛选与排序条件查询全量导出数据（受上限控制）。
     *
     * @param query 安全查询参数
     * @param limit 最大返回条数（含判界余量）
     * @return 符合条件的尺寸部位视图列表
     */
    List<ProductSizePartVO> queryExportList(@Param("query") ProductSizePartQueryDTO query, @Param("limit") int limit);

    /**
     * 按指定分类与可选筛选条件查询矩阵尺寸部位列表（按 sort_order ASC, create_time DESC, id DESC）。
     *
     * @param categoryId 所属分类 ID
     * @param query      可选筛选参数
     * @return 分类下有序尺寸部位视图列表
     */
    List<ProductSizePartVO> queryMatrixRows(@Param("categoryId") Long categoryId,
                                            @Param("query") ProductSizePartQueryDTO query);

    /**
     * 悲观锁定单条未删除尺寸部位。
     *
     * @param id 尺寸部位主键 ID
     * @return 锁定的最新实体；不存在或已删除返回 {@code null}
     */
    ProductSizePartEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除尺寸部位。
     *
     * @param ids 按升序排列的主键集合
     * @return 锁定的实体列表
     */
    List<ProductSizePartEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按默认序悲观锁定指定分类下的全部未删除尺寸部位（供分类内调序使用）。
     *
     * @param categoryId 所属分类 ID
     * @return 有序锁定实体列表
     */
    List<ProductSizePartEntity> selectByCategoryForOrderMove(@Param("categoryId") Long categoryId);

    /**
     * 查询指定分类下未删除尺寸部位的最大排序号。
     *
     * @param categoryId 所属分类 ID
     * @return 最大排序号，无行返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("categoryId") Long categoryId);

    /**
     * 统计指定分类下未删除尺寸部位数量（加行锁，供分类删前拦截）。
     *
     * @param categoryId 所属分类 ID
     * @return 未删除尺寸部位数量
     */
    int countByCategoryIdForUpdate(@Param("categoryId") Long categoryId);

    /**
     * 判断目标分类下是否已存在指定编码的未删除尺寸部位（排除给定主键列表）。
     *
     * @param categoryId 目标分类 ID
     * @param code       待检查编码
     * @param excludeIds 需排除的主键集合（可空）
     * @return 已存在冲突返回 {@code true}
     */
    boolean existsCodeInCategory(@Param("categoryId") Long categoryId,
                                 @Param("code") String code,
                                 @Param("excludeIds") List<Long> excludeIds);

    /**
     * 判断受保护测量图文件 ID 是否已被其他未删除尺寸部位占用。
     *
     * @param fileId    受保护文件 ID
     * @param excludeId 排除的当前部位 ID（新建传 {@code null}）
     * @return 已被其他有效记录绑定返回 {@code true}
     */
    boolean existsOtherFileBinding(@Param("fileId") Long fileId, @Param("excludeId") Long excludeId);

    /**
     * 反查绑定指定测量图文件 ID 的未删除尺寸部位列表。
     *
     * @param fileId 受保护文件 ID
     * @return 绑定该文件的尺寸部位实体列表
     */
    List<ProductSizePartEntity> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 带版本更新单条尺寸部位排序号。
     *
     * @param id              尺寸部位主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("operatorId") Long operatorId,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带前置状态与期望版本号条件更新尺寸部位启停状态。
     *
     * @param id              尺寸部位主键 ID
     * @param expectedStatus  期望前置状态
     * @param targetStatus    目标状态
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int conditionalUpdateStatus(@Param("id") Long id,
                                @Param("expectedStatus") Integer expectedStatus,
                                @Param("targetStatus") Integer targetStatus,
                                @Param("expectedVersion") Integer expectedVersion,
                                @Param("operatorId") Long operatorId,
                                @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带版本更新尺寸部位所属分类与末尾排序号（跨分类移动）。
     *
     * @param id               尺寸部位主键 ID
     * @param targetCategoryId 目标分类 ID
     * @param sortOrder        目标分类末尾排序号
     * @param expectedVersion  期望版本号
     * @param operatorId       操作人 ID
     * @param updateTime       业务当前时间
     * @return 受影响行数
     */
    int updateCategoryAndSortOrder(@Param("id") Long id,
                                   @Param("targetCategoryId") Long targetCategoryId,
                                   @Param("sortOrder") Integer sortOrder,
                                   @Param("expectedVersion") Integer expectedVersion,
                                   @Param("operatorId") Long operatorId,
                                   @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按主键与期望版本号执行单条逻辑删除。
     *
     * @param id              尺寸部位主键 ID
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);
}
