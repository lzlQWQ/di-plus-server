package com.diluxue.diplus.boot.module.business.product.size.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 尺码档案数据库访问，锁及引用检查使用当前读。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Mapper
public interface ProductSizeDao extends BaseMapper<ProductSizeEntity> {

    /**
     * 锁定可写档案，等待后读取最新版本。
     *
     * @param id 档案主键
     * @param scope 由服务端解析的档案范围
     * @return 当前行，不存在或越界返回空
     */
    ProductSizeEntity lockTarget(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 按原业务键锁定可恢复的已删除记录。
     *
     * @param source 待创建档案的唯一键来源
     * @param scope 由服务端解析的档案范围
     * @return 可恢复记录，未匹配返回空
     */
    ProductSizeEntity lockDeleted(@Param("source") ProductSizeEntity source, @Param("scope") ResolvedDataScope scope);

    /**
     * 按原删除状态和版本切换逻辑删除标记。
     *
     * @param target 含原版本及变更人时间的目标记录
     * @param deleted 目标删除标志
     * @param scope 由服务端解析的档案范围
     * @return 单行命中为成功，其他情况由业务回滚
     */
    int changeDeletion(@Param("target") ProductSizeEntity target, @Param("deleted") boolean deleted, @Param("scope") ResolvedDataScope scope);

    /**
     * 检查全部有效引用，仅判断是否阻止删除，不暴露引用方资料。
     *
     * @param id 档案主键
     * @return 是否已有引用
     */
    boolean hasReferences(@Param("id") Long id);

    /**
     * 按尺码组校验唯一键占用，已删除的编码也不可分配给另一尺码，不返回占用方资料。
     *
     * @param groupId 已校验的目标组
     * @param code 本次提交的规范化编码
     * @param id 当前移动的尺码，排除自身
     * @return 目标组内是否已有该编码
     */
    boolean occupied(@Param("groupId") Long groupId, @Param("code") String code, @Param("id") Long id);
}
