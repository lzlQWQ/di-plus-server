package com.diluxue.diplus.boot.module.business.material.item.service;

import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;

/**
 * 面辅料档案服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface MaterialItemService extends IService<MaterialItemEntity> {
    /**
     * 批次校验及归档物料来源，不改变物料业务字段。
     * @param targetId 已人工对应的物料主键
     * @param sourceId 源系统和原标识
     * @param purchaseUnitText 原始采购单位
     * @param categoryAlias 原分类文本
     * @param save 为假只校验，为真在迁移事务内保存
     * @throws BusinessException 未授权、目标不可用或已有不同来源时拒绝
     */
    void importOrigin(Long targetId, String sourceId, String purchaseUnitText, String categoryAlias, boolean save);

    /** 查询规格条码。 */
    java.util.List<MaterialBatchDTO.Barcode> queryBarcodes(Long id, MaterialArchive archive);
    /** 生成规格条码。 */
    void generateBarcodes(MaterialBatchDTO.Target input);
    /** 提交变更申请。 */
    void applyChange(MaterialBatchDTO.Change input);
    /** 审核变更申请。 */
    void approveChange(MaterialBatchDTO.Target input);
    /** 撤销变更申请。 */
    void revokeChange(MaterialBatchDTO.Target input);
    /** 合并物料并重定向款号用料。 */
    void mergeMaterial(MaterialBatchDTO.Merge input);
    /** 批量合并时由事务代理逐份记录来源审计。 */
    void mergeSingle(MaterialBatchDTO.Merge input);

    /**
     * 分页查询面辅料档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<MaterialItemVO> queryPage(MaterialItemQueryDTO query);

    /**
     * 查询面辅料档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    MaterialItemVO queryDetail(Long id);
    /** 沿用详情授权，任一已映射的来源档案不可见就拒发。 */
    MaterialItemVO queryWebhook(Long id, java.util.Set<String> paths);

    MaterialItemVO querySource(Long id, MaterialArchive archive);

    /**
     * 新增面辅料档案。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(MaterialItemAddDTO input);

    /** 接收事务按当前档案类型和数据范围锁定记录，返回当前版本和原值。 */
    MaterialItemEntity lockSource(Long id);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<MaterialItemAddDTO> rows);

    /**
     * 编辑面辅料档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(MaterialItemUpdateDTO input);

    /**
     * 删除面辅料档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(MaterialItemUpdateDTO input);

    /**
     * 面辅料档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(MaterialItemUpdateDTO.Status input);
    /** 通过事务代理逐条记录导入变更，批次失败时统一回滚。 */
    String createImported(MaterialItemAddDTO input);
    /** 批量移动分类。 */
    void move(MaterialBatchDTO.Move input);
    /** 导入前的只读全行校验。 */
    void validateImport(MaterialItemAddDTO input);

    /** 按授权筛选导出全部档案。 */
    java.util.List<MaterialItemVO> exportRows(MaterialItemQueryDTO query);
    /** 使用当前已保存的档案换算。 */
    java.math.BigDecimal calculate(MaterialBatchDTO.Trial input);
}
