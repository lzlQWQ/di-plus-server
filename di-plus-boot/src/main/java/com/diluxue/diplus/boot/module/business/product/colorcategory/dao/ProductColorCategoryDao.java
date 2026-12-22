package com.diluxue.diplus.boot.module.business.product.colorcategory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity.ProductColorCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 颜色分类数据库访问，锁及引用检查使用当前读。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Mapper
public interface ProductColorCategoryDao extends BaseMapper<ProductColorCategoryEntity> {

    /**
     * 锁定可写档案，等待后读取最新版本。
     *
     * @param id 档案主键
     * @param scope 由服务端解析的档案范围
     * @return 当前行，不存在或越界返回空
     */
    ProductColorCategoryEntity lockTarget(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 按原业务键锁定可恢复的已删除记录。
     *
     * @param source 待创建档案的唯一键来源
     * @param scope 由服务端解析的档案范围
     * @return 可恢复记录，未匹配返回空
     */
    ProductColorCategoryEntity lockDeleted(@Param("source") ProductColorCategoryEntity source, @Param("scope") ResolvedDataScope scope);

    /**
     * 按原删除状态和版本切换逻辑删除标记。
     *
     * @param target 含原版本及变更人时间的目标记录
     * @param deleted 目标删除标志
     * @param scope 由服务端解析的档案范围
     * @return 单行命中为成功，其他情况由业务回滚
     */
    int changeDeletion(@Param("target") ProductColorCategoryEntity target, @Param("deleted") boolean deleted, @Param("scope") ResolvedDataScope scope);

    /**
     * 检查全部有效引用，仅判断是否阻止删除，不暴露引用方资料。
     *
     * @param id 档案主键
     * @return 是否已有引用
     */
    boolean hasReferences(@Param("id") Long id);

    /**
     * 按实际显示顺序锁定可操作同级节点，供位置调整。
     *
     * @param parentId 当前父级，空表示根层
     * @param scope 由服务端解析的档案范围
     * @return 排序及版本信息
     */
    List<ProductColorCategoryEntity> lockSiblings(@Param("parentId") Long parentId, @Param("scope") ResolvedDataScope scope);
}
