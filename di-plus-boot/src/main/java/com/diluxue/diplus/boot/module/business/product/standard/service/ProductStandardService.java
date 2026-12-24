package com.diluxue.diplus.boot.module.business.product.standard.service;

import com.diluxue.diplus.boot.module.business.product.standard.domain.vo.ProductStandardExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardAddDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.query.ProductStandardQueryDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.entity.ProductStandardEntity;
import com.diluxue.diplus.boot.module.business.product.standard.domain.vo.ProductStandardVO;

/**
 * 执行标准档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface ProductStandardService extends IService<ProductStandardEntity> {

    /**
     * 分页查询执行标准档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductStandardVO> queryPage(ProductStandardQueryDTO query);

    /**
     * 查询执行标准档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductStandardVO queryDetail(Long id);

    /** 对来源、目标字段分别复核，仅读取启用的标准。 */
    ProductStandardVO queryReference(Long id);

    /**
     * 新增执行标准档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductStandardAddDTO input);

    /**
     * 编辑执行标准档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductStandardUpdateDTO input);

    /**
     * 删除执行标准档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductStandardUpdateDTO input);

    /**
     * 执行标准档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(ProductStandardUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<ProductStandardExcelVO> exportRows(ProductStandardQueryDTO query);

    void saveImported(List<ProductStandardAddDTO> prepared);
}
