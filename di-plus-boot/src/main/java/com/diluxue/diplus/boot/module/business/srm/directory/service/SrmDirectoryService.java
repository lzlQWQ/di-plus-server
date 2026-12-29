package com.diluxue.diplus.boot.module.business.srm.directory.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryAddDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.query.SrmDirectoryQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import java.util.List;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;

/**
 * 公司供货目录，供物料及组合共用规范二级主键。
 * @author Codex
 * @since 2026/12/29
 */
public interface SrmDirectoryService extends IService<SrmDirectoryEntity> {

    /**
     * 查询供货分类树。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 授权筛选条件
     * @return 授权范围内的查询供货分类树结果
     */
    List<SrmDirectoryVO> queryList(SrmDirectoryQueryDTO input);

    /**
     * 分页查询供货分类。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 授权筛选条件
     * @return 授权范围内的分页查询供货分类结果
     */
    PageResult<SrmDirectoryVO> queryPage(SrmDirectoryQueryDTO input);

    /**
     * 查询供货分类详情。缺权、数据冲突或校验失败均按业务异常返回。
     * @param id 规范二级主键
     * @return 授权范围内的查询供货分类详情结果
     */
    SrmDirectoryVO queryDetail(Long id);

    /**
     * 查询启用供货分类选项。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 授权筛选条件
     * @return 授权范围内的查询启用供货分类选项结果
     */
    List<SelectOptionVO> queryOptions(SrmDirectoryQueryDTO input);

    /**
     * 查询去重供货名单。缺权、数据冲突或校验失败均按业务异常返回。
     * @param id 规范二级主键
     * @return 授权范围内的查询去重供货名单结果
     */
    List<SrmDirectoryVO.Partner> queryPartners(Long id);

    /**
     * 新增供货分类。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 本次操作参数
     * @return 新建记录主键
     */
    String create(SrmDirectoryAddDTO input);

    /**
     * 修改供货分类。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 本次操作参数
     */
    void update(SrmDirectoryUpdateDTO input);

    /**
     * 启停供货分类。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 本次操作参数
     */
    void updateStatus(SrmDirectoryUpdateDTO.Status input);

    /**
     * 预检供货分类导入行。缺权、数据冲突或校验失败均按业务异常返回。
     * @param input 本次操作参数
     * @return 授权范围内的预检供货分类导入行结果
     */
    List<SrmDirectoryVO.Check> checkRows(SrmDirectoryAddDTO.Batch input);
}
