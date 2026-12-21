package com.diluxue.diplus.base.module.support.helpdoc.manager;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocRelationDTO;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 帮助文档 manager
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class HelpDocManager {

    @Resource
    private HelpDocDao helpDocDao;

    /**
     * 手写帮助文档关联 SQL 使用的 Snowflake 主键生成器。
     */
    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 保存
     *
     * @param helpDocEntity
     * @param relationList
     */
    @Transactional(rollbackFor = Throwable.class)
    public void save(HelpDocEntity helpDocEntity, List<HelpDocRelationDTO> relationList) {
        helpDocDao.insert(helpDocEntity);
        Long helpDocId = helpDocEntity.getId();
        // 保存关联
        if (CollectionUtils.isNotEmpty(relationList)) {
            // 为每条关联记录生成主键，避免手写批量 SQL 依赖数据库自增值。
            assignRelationIds(relationList);
            // 批量写入已具备 Snowflake 主键的关联记录。
            helpDocDao.insertRelation(helpDocId, relationList);
        }
    }

    /**
     * 更新
     *
     * @param helpDocEntity
     * @param relationList
     */
    @Transactional(rollbackFor = Throwable.class)
    public void update(HelpDocEntity helpDocEntity, List<HelpDocRelationDTO> relationList) {
        helpDocDao.updateById(helpDocEntity);
        Long helpDocId = helpDocEntity.getId();
        // 保存关联
        if (CollectionUtils.isNotEmpty(relationList)) {
            // 删除旧关联前预先生成新记录主键，保证替换后的每行均有明确主键。
            assignRelationIds(relationList);
            // 清除本次更新覆盖的旧关联记录。
            helpDocDao.deleteRelation(helpDocId);
            // 批量写入已具备 Snowflake 主键的新关联记录。
            helpDocDao.insertRelation(helpDocId, relationList);
        }
    }

    /**
     * 为帮助文档关联记录分配 Snowflake 主键。
     *
     * <p>执行流程：遍历待保存关联列表 -> 为每条关联调用主键生成器 ->
     * 将生成值写入仅供 Mapper 使用的内部字段。</p>
     *
     * @param relationList 本次需要批量写入的帮助文档关联记录
     */
    private void assignRelationIds(List<HelpDocRelationDTO> relationList) {
        // 逐条填充批量 INSERT 所需的唯一主键，避免数据库端自增依赖。
        for (HelpDocRelationDTO relation : relationList) {
            // 为当前关联记录生成可直接绑定到 Mapper XML 的 Snowflake Long 主键。
            relation.setId(snowflakeIdGenerator.nextLongId());
        }
    }
}
