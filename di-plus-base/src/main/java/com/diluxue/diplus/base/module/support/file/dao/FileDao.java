package com.diluxue.diplus.base.module.support.file.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface FileDao extends BaseMapper<FileEntity> {

    /**
     * 文件key单个查询
     *
     * @param fileKey 文件对象键
     * @return 文件视图对象
     */
    FileVO getByFileKey(@Param("fileKey") String fileKey);

    /**
     * 按文件主键锁定未删除的文件记录，用于并发绑定前串行化临时文件归属检查。
     *
     * @param fileId 公共文件主键标识
     * @return 已锁定的有效文件实体；不存在或已删除时返回 {@code null}
     */
    FileEntity selectByIdForUpdate(@Param("fileId") Long fileId);


    /**
     * 批量获取
     */
    List<FileVO> selectByFileKeyList(@Param("fileKeyList") Collection<String> fileKeyList);

    /**
     * 分页 查询
     *
     * @param page
     * @param queryDTO
     * @return
     */
    List<FileVO> queryPage(Page page, @Param("queryDTO") FileQueryDTO queryDTO);

}
