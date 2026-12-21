package com.diluxue.diplus.base.module.support.changelog.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.changelog.dao.ChangeLogDao;
import com.diluxue.diplus.base.module.support.changelog.domain.entity.ChangeLogEntity;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogAddDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.query.ChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogUpdateDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.vo.ChangeLogVO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.changelog.service.ChangeLogService;

import java.util.List;

/**
 * 系统更新日志 Service
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
public class ChangeLogServiceImpl extends ServiceImpl<ChangeLogDao, ChangeLogEntity> implements ChangeLogService {
    /** 为手写更新日志插入 SQL 生成符合工程配置的 Snowflake 主键。 */
    @Resource
    private SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 分页查询
     */
    public PageResult<ChangeLogVO> queryPage(ChangeLogQueryDTO queryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<ChangeLogVO> list = super.baseMapper.queryPage(page, queryDTO);
        return PageUtil.convert2PageResult(page, list);
    }

    /**
     * 新增更新日志，并在版本唯一键已逻辑删除时恢复原记录。
     *
     * 执行流程：校验有效版本是否重复 -> 转换新增参数为实体 -> 按版本插入或恢复逻辑删除记录 -> 返回最终日志标识。
     *
     * @param addDTO 待新增的更新日志参数
     * @return 新增或恢复后的更新日志标识
     */
    public synchronized String add(ChangeLogAddDTO addDTO) {
        ChangeLogEntity existVersion = super.baseMapper.selectByVersion(addDTO.getUpdateVersion());
        if (existVersion != null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "此版本已经存在");
        }

        ChangeLogEntity changeLogEntity = BeanUtil.copy(addDTO, ChangeLogEntity.class);
        // 为手写插入 SQL 显式生成主键，避免绕过 MyBatis-Plus 标准 insert 后主键为空。
        changeLogEntity.setId(snowflakeIdGenerator.nextLongId());
        // 按版本唯一键写入日志，并在历史逻辑删除记录存在时恢复该记录。
        super.baseMapper.insertOrRestore(changeLogEntity);
        // 重新读取有效记录，确保恢复旧行时返回数据库中真实存在的主键。
        ChangeLogEntity savedChangeLog = super.baseMapper.selectByVersion(addDTO.getUpdateVersion());
        return String.valueOf(savedChangeLog.getId());
    }

    /**
     * 更新
     */
    public synchronized String update(ChangeLogUpdateDTO updateDTO) {
        ChangeLogEntity existVersion = super.baseMapper.selectByVersion(updateDTO.getUpdateVersion());
        if (existVersion != null && !updateDTO.getId().equals(existVersion.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "此版本已经存在");
        }
        ChangeLogEntity changeLogEntity = BeanUtil.copy(updateDTO, ChangeLogEntity.class);
        super.baseMapper.updateById(changeLogEntity);
        return null;
    }

    /**
     * 批量删除
     */
    public synchronized String batchDelete(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return null;
        }

        super.baseMapper.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除
     */
    public synchronized String delete(Long id) {
        if (null == id) {
            return null;
        }

        super.baseMapper.deleteById(id);
        return null;
    }

    public ChangeLogVO getById(Long id) {
        return BeanUtil.copy(super.baseMapper.selectById(id), ChangeLogVO.class);
    }
}
