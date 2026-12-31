package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductVolumeDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductOptionAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductOptionVO;
import java.util.List;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductSampleMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;

/**
 * 款号聚合，所有款内明细由所属款号控制权限与并发版本。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductItemService extends IService<ProductItemEntity> {

    /**
     * 在已按款号范围锁定实际目标后检查正文修改权。独立审核、状态与新建不借用该权限。
     * @param designFlag 来自数据库的阶段，不得从请求、历史快照或裁剪过的返回对象取值
     * @throws BusinessException 阶段缺失或无正文维护权限
     */
    static void requireFormalEdit(Boolean designFlag) {
        if (Boolean.TRUE.equals(designFlag)) return;
        if (Boolean.FALSE.equals(designFlag)) {
            var user = RequestUtil.getRequestUser();
            if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return;
            // 直接复用当前请求的最终授权，包含开放应用和代办人的权限交集。
            var rights = RequestUtil.getUserPermission();
            if (rights != null && rights.getPermissionList() != null
                    && rights.getPermissionList().contains("product:item:editFormalItem")) return;
        }
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有该款号的资料修改权限");
    }

    /** 下载或签发新地址前，检查当前身份至少可见一个仍有效的款图、款色图或技术附件来源。 */
    void checkImageAccess(String fileKey);

    /**
     * 查询款号分页。
     *
     * @param query 筛选和分页条件
     * @return 权限范围内的款号页
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    PageResult<ProductItemVO> queryPage(ProductItemQueryDTO query);

    /**
     * 读取款号档案。
     *
     * @param id 待查款号
     * @param ownerSetId 内建款限定的套装 ID
     * @return 授权范围内的款号详情
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    ProductItemVO queryDetail(Long id, Long ownerSetId);

    /**
     * 新增款号。
     *
     * @param input 本次新增款号请求
     * @return 新增款号 ID
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    String create(ProductItemAddDTO input);

    /** 同步原建款号，不允许按同码恢复历史记录。 */
    String createFromArchive(ProductItemAddDTO input);

    /** 来源改码保留完整原文，其他校验与普通编辑相同。 */
    void updateFromArchive(ProductItemUpdateDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductItemAddDTO> rows);

    /**
     * 编辑款号。
     *
     * @param input 本次编辑款号请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void update(ProductItemUpdateDTO input);

    /**
     * 删除款号。
     *
     * @param input 本次删除款号请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void delete(ProductItemActionDTO input);

    /**
     * 切换款号启停。
     *
     * @param input 本次切换款号启停请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateStatus(ProductItemActionDTO input);

    /**
     * 生成缺失规格。
     *
     * @param input 本次生成缺失规格请求
     * @return 实际影响的规格数
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    Integer generateSkus(ProductItemActionDTO input);

    /**
     * 切换规格启停。
     *
     * @param input 本次切换规格启停请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateSkuStatus(ProductItemActionDTO input);

    /**
     * 按默认价刷新未审规格。
     *
     * @param input 本次按默认价刷新未审规格请求
     * @return 实际影响的规格数
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    Integer updatePrices(ProductItemActionDTO input);

    /**
     * 变更规格价格审核状态。
     *
     * @param input 本次变更规格价格审核状态请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void approvePrice(ProductItemActionDTO input);

    /**
     * 维护套装规格对照。
     *
     * @param input 本次维护套装规格对照请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateMappings(ProductItemActionDTO input);

    /**
     * 按同一来源事务的套装款色、款码换算规格对照，保留未改的组成。
     * @param itemId 已核实归属的本地套装款号
     * @param rows 已换号的套装颜色与尺码变更，含修改前后的编码
     * @throws BusinessException 映射不完整、规格不唯一或权限及状态不符
     */
    void syncSetMappings(Long itemId, List<Change> rows);

    /** 按当前字段查看权加载款号字典项。 */
    List<ProductOptionVO> options();

    /** 校验操作、字段和目标记录后，将选项加入对应共享字典。 */
    ProductOptionVO addOption(ProductOptionAddDTO input);
    /** 按主档版本更新选中的面辅料快照。 */
    void syncMaterial(Long id, Integer version, Long materialId, Integer sourceVersion, ProductMaterialVO.Snapshot snapshot);
    /** 档案合并时，在款号授权范围内按行替换来源并记录款号审计。 */
    void redirectMaterial(Long id, Integer version, Long previous, Long target, Integer targetVersion);
    /** 锁定款号并批量确认可访问的用料。 */
    void confirmMaterial(ProductMaterialActionDTO input);
    /** 锁定款号并撤回所选行的确认记录。 */
    void unconfirmMaterial(ProductMaterialActionDTO input);
    /** 按所选用料行独立审核或撤审。 */
    void reviewMaterial(ProductMaterialActionDTO input, boolean approve);

    /** 仅供档案同步事务调用，保留已核实的来源确认或审核记录。 */
    void syncMaterialState(ProductMaterialActionDTO input, boolean review,
            com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity before,
            com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity after);
    /** 回拷本款已审样品订单的选中用料行。 */
    void copySampleMaterials(ProductSampleMaterialDTO input);
    /** 按独立授权审核或撤审套装组成、款图、技术附件。 */
    void reviewGroup(ProductItemActionDTO input, String group, boolean approve);

    /**
     * 在同一主档版本上审核或撤审多行款图、技术附件。
     *
     * @param input 已保存的文件行与版本
     * @param group 控制器限定的资料组
     * @param approve 审核为真，撤审为假
     */
    void reviewFileRows(ProductItemFileReviewDTO input, String group, boolean approve);
    void batch(ProductBatchDTO input, boolean pictures);
    /** 逐款核对版本和权限，批量保存款号体积。 */
    void updateVolumes(ProductVolumeDTO input);
    List<ProductItemVO> exportDetails(ProductItemQueryDTO query);

    /**
     * 整批执行款号流转，任一版本、字段权或状态冲突即整批失败。
     * @param input 所选目标和来源
     * @param flow 控制器固定动作
     */
    void applyFlow(ProductBatchDTO input, ProductItemFlowEnum flow);

    /** 来源款号送审或撤回不得联动创建、修改本地报价单。 */
    void syncQuote(ProductBatchDTO input, boolean submit);

    /**
     * 供事务代理逐款记录变更。校验失败抛出业务异常。
     * @param row 当前目标版本
     * @param input 已验证批次
     * @param flow 本次固定动作
     */
    void applyFlowRow(ProductBatchDTO.Row row, ProductBatchDTO input, ProductItemFlowEnum flow);

    /**
     * 在保留字段权、不可变编码及规格约束的条件下强制更正已审款号。
     * @param input 已审档案增量，不满足条件时抛出业务异常
     */
    void forceUpdate(ProductItemUpdateDTO input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
