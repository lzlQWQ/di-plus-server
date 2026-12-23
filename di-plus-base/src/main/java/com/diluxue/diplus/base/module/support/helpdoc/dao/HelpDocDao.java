package com.diluxue.diplus.base.module.support.helpdoc.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocRelationDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocViewRecordQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocRelationVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocViewRecordVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 帮助文档 dao
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface HelpDocDao extends BaseMapper<HelpDocEntity> {

    // ================================= 帮助文档【主表 help_doc 】   =================================


    /**
     * 查询 全部相关文档
     *
     * @return
     */
    List<HelpDocVO> queryAllHelpDocList();

    /**
     * 后管分页查询帮助文档
     *
     * @param page
     * @param queryDTO
     * @return
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param page 业务请求参数
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    List<HelpDocVO> queryPage(Page<?> page, @Param("query") HelpDocQueryDTO queryDTO);


    /**
     * 更新 阅读量
     * @param id
     * @param userViewCountIncrease
     * @param pageViewCountIncrease
     */
    void updateViewCount(@Param("id") Long id, @Param("userViewCountIncrease") Integer userViewCountIncrease, @Param("pageViewCountIncrease") Integer pageViewCountIncrease);


    /**
     * 根据目录，查询文档
     *
     * @param helpDocCatalogId
     * @return
     */
    List<HelpDocVO> queryHelpDocByCatalogId( @Param("helpDocCatalogId") Long helpDocCatalogId);

    /**
     * 根据关联文档id，查询文档
     *
     * @param relationId
     * @return
     */
    List<HelpDocVO> queryHelpDocByRelationId( @Param("relationId") Long relationId);

    // ================================= 关联项目 【子表 help_doc_relation 】 =================================

    /**
     * 保存 关联
     *
     * @param helpDocId
     * @param relationList
     */
    void insertRelation(@Param("helpDocId") Long helpDocId, @Param("relationList") List<HelpDocRelationDTO> relationList);

    /**
     * 删除关联
     *
     * @param helpDocId
     */
    void deleteRelation(@Param("helpDocId") Long helpDocId);

    /**
     * 查询关联
     *
     * @param helpDocId
     */
    List<HelpDocRelationVO> queryRelationByHelpDoc(@Param("helpDocId") Long helpDocId);

    // ================================= 查看记录【子表 help_doc_view_record】   =================================

    /**
     * 查询某个用户的指定文档的阅读量
     * @param helpDocId
     * @param userId
     * @return
     */
    long  viewRecordCount(@Param("helpDocId")Long helpDocId, @Param("userId")Long userId);

    /**
     * 查询帮助文档的 查看记录
     * @param page
     * @param helpDocViewRecordQueryDTO
     * @return
     */
    List<HelpDocViewRecordVO> queryViewRecordList(Page page, @Param("queryDTO") HelpDocViewRecordQueryDTO helpDocViewRecordQueryDTO, @Param("employeeScope") ResolvedDataScope employeeScope);

    /**
     * 保存查看记录
     *
     * @param id 浏览记录 Snowflake 主键
     * @param helpDocId 帮助文档 Snowflake 主键
     * @param userId 浏览用户 Snowflake 主键
     * @param userName 浏览用户名称
     * @param ip 首次浏览 IP 地址
     * @param userAgent 首次浏览客户端标识
     * @param pageViewCount 首次写入的浏览次数
     */
    void insertViewRecord(@Param("id") Long id, @Param("helpDocId") Long helpDocId, @Param("userId") Long userId, @Param("userName") String userName, @Param("ip") String ip, @Param("userAgent") String userAgent,@Param("pageViewCount") Integer pageViewCount);

    /**
     * 更新查看记录
     * @param helpDocId
     * @param userId
     * @param ip
     * @param userAgent
     */
    void updateViewRecord(@Param("helpDocId")Long helpDocId, @Param("userId")Long userId,@Param("ip") String ip, @Param("userAgent")String userAgent);

}
