package com.diluxue.diplus.boot.module.business.partner.category.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 往来单位分类数据访问接口。
 *
 * <p>封装按可信分类身份的行级锁定、同级集合锁定、递归后代查询、引用核对及条件逻辑删除，
 * 保障两棵分类树并发修改、移动、调序与删除的强一致性。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerCategoryDao extends BaseMapper<PartnerCategoryEntity> {

    /**
     * 按可信分类类型与主键升序锁定一组有效分类节点，防止并发更新与死锁。
     *
     * @param type 分类身份类型编码（1 供应商分类、2 加工厂分类）
     * @param ids  待锁定分类主键列表（调用方须保证非空）
     * @return 按主键升序返回的有效分类实体列表
     */
    List<PartnerCategoryEntity> lockNodes(@Param("type") Integer type, @Param("ids") List<Long> ids);

    /**
     * 按显示顺序锁定指定分类身份、指定上级下的全部有效同级分类节点。
     *
     * @param type     分类身份类型编码
     * @param parentId 上级分类主键；为 {@code null} 时锁定一级分类集合
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的同级有效节点列表
     */
    List<PartnerCategoryEntity> lockSiblings(@Param("type") Integer type, @Param("parentId") Long parentId);

    /**
     * 在当前事务中加锁核对指定分类是否存在任一未删除下级分类。
     *
     * @param type 分类身份类型编码
     * @param id   目标分类主键标识
     * @return 存在有效下级分类返回 {@code true}
     */
    boolean hasChildren(@Param("type") Integer type, @Param("id") Long id);

    /**
     * 在当前事务中加锁核对指定分类是否被任一有效往来单位档案引用（包含停用档案及多选非首位归属）。
     *
     * @param id 目标分类主键标识
     * @return 存在任一有效档案引用返回 {@code true}
     */
    boolean hasReferences(@Param("id") Long id);

    /**
     * 递归查询指定分类身份下某个节点的所有有效后代主键（不含自身）。
     *
     * @param type   分类身份类型编码
     * @param rootId 起始分类主键标识
     * @return 所有有效后代分类主键列表
     */
    List<Long> selectDescendantIds(@Param("type") Integer type, @Param("rootId") Long rootId);

    /**
     * 按可信分类身份、有效状态与旧版本号执行条件逻辑删除并递增版本号，释放有效编码。
     *
     * @param type            分类身份类型编码
     * @param id              目标分类主键标识
     * @param expectedVersion 期望旧版本号
     * @param updateBy        操作人主键标识
     * @param updateTime      操作业务时间
     * @return 实际影响行数（1 表示成功）
     */
    int softDelete(@Param("type") Integer type,
                   @Param("id") Long id,
                   @Param("expectedVersion") Integer expectedVersion,
                   @Param("updateBy") Long updateBy,
                   @Param("updateTime") LocalDateTime updateTime);
}
