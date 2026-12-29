package com.diluxue.diplus.boot.module.business.srm.directory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 规范二级目录的组合汇总及物料类型复核。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface SrmDirectoryDao extends BaseMapper<SrmDirectoryEntity> {
    /**
     * 仅统计具备来源查看权的分类。无关系时返回零。
     * @param ids 授权的末级分类
     * @return 按分类聚合的有效、暂停、淘汰、可选家数
     */
    List<SrmDirectoryVO> countPartners(@Param("ids") List<Long> ids);

    /**
     * 使用与统计相同的关联条件，不以同名合并档案。
     * @param id 授权的末级分类
     * @return 去重后的供货名单，无关联时返回空列表
     */
    List<SrmDirectoryVO.Partner> queryPartners(@Param("id") Long id);

    /**
     * 判断分类是否存在历史组合或询价行，解除关系不解除编码锁。
     * @param ids 分类主键集合
     * @return 已使用的主键，未命中时为空列表
     */
    List<Long> usedIds(@Param("ids") List<Long> ids);

    /**
     * 改编码或主类时验证最新引用，等待并发提交后不能使用原一致性快照。
     * @param id 已经锁定的规范分类
     * @return 任一组合或询价已引用则返回真
     */
    boolean referenced(@Param("id") Long id);

    /**
     * 取物料类型的稳定值并复核字典状态，失效返回空。
     * @param id 物料分类所指定的类型
     * @param locking 正式写入时锁定，预检只读
     * @return 启用的类型值
     */
    String kindValue(@Param("id") Long id, @Param("locking") boolean locking);
}
