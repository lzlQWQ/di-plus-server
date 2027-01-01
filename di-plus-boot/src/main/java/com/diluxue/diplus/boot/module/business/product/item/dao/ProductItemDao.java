package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemFactoryVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemFactoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemFileReviewDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemAttachmentVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemImageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 款号与规格跨表查询，所有范围参数由服务端解析。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Mapper
public interface ProductItemDao extends BaseMapper<ProductItemEntity> {
    /** 款号锁内按真实本款尺码行键检查所有有效的版单系数，不暴露版单身份。 */
    Long linkedPatternRatio(@Param("sizeIds") Collection<Long> sizeIds);


    /** 返回 0 无关联、1 存在关联但均不可见、2 至少一个有效来源可见。 */
    int imageAccess(@Param("fileKey") String fileKey, @Param("scope") ResolvedDataScope scope,
                    @Param("images") boolean images, @Param("colors") boolean colors, @Param("parts") boolean parts,
                    @Param("attachments") boolean attachments);

    /** 按所属款号和文件键读取有效附件关系，顺序仍按技术资料正文。 */
    List<ProductItemAttachmentVO> readAttachments(@Param("itemId") Long itemId, @Param("scope") ResolvedDataScope scope);

    /** 删除主档及内建子款前同时保护两个文件组中的独立已审行。 */
    boolean hasApprovedFiles(@Param("itemId") Long itemId, @Param("scope") ResolvedDataScope scope);

    /** 只移除实际删除的未审附件。保留行不得因全组提交而被重新绑定。 */
    int retireAttachments(@Param("itemId") Long itemId, @Param("ids") Collection<Long> ids,
                          @Param("scope") ResolvedDataScope scope);

    /** 按资料组、主档原值和每条关系的版本批量变更文件审核状态。 */
    int changeFileReviews(@Param("item") ProductItemEntity item, @Param("images") boolean images,
                          @Param("rows") List<ProductItemFileReviewDTO.FileReviewRow> rows,
                          @Param("approve") boolean approve, @Param("whole") boolean whole,
                          @Param("actor") Long actor, @Param("time") LocalDateTime time, @Param("scope") ResolvedDataScope scope);

    /** 批量恢复或关联已授权文件。 */
    int bindAttachments(@Param("itemId") Long itemId, @Param("ids") Collection<Long> ids);

    /** 依来源类别、当前用户范围批量核对物料，确认时锁定有效来源。 */
    List<Long> materialSources(@Param("ids") Collection<Long> ids, @Param("accessory") boolean accessory,
                               @Param("scope") ResolvedDataScope scope, @Param("lock") boolean lock,
                               @Param("active") boolean active);

    /** 序列和条件查重共用的公司锁，避免并发提交同时校验通过。 */
    Long lockPolicy();

    /** 末级判定不按当前用户的子级可见范围裁剪。 */
    boolean hasChildCategory(@Param("id") Long id);

    /** 含历史录入空白的设计款号也须参与比对，仅返回是否冲突。 */
    boolean designConflict(@Param("id") Long id, @Param("number") String number);

    /**
     * 批量检查导入涉及的有效设计号。全公司查重，仅内部比对，不能返回冲突档案信息。
     * @param numbers 已去除空白的非空设计号集合
     * @return 已使用的规范化设计号，空结果表示当前没有冲突
     */
    List<String> occupiedDesignNumbers(@Param("numbers") Collection<String> numbers);

    /**
     * 只返回导入人有权使用的末级分类，判断是否末级时包含不可见下级。
     * @param ids 导入表内的非空分类集合
     * @param scope 当前操作者的款号分类范围
     * @return 可用分类主键，范围缺失时不返回分类
     */
    List<Long> importLeaves(@Param("ids") Collection<Long> ids, @Param("scope") ResolvedDataScope scope);

    /** 以最终客户关系集合判断与其他未删除款号的冲突。 */
    boolean customerConflict(@Param("id") Long id, @Param("numbers") Collection<String> numbers);

    /** 只判断是否已进入生产环节，禁止返回越权单据资料。 */
    boolean usedInProduction(@Param("id") Long id);

    /** 只读取本次允许的产品分类及选项，不加载备注、人员及无关字典。 */
    List<DictDataVO> optionRows(@Param("codes") Collection<String> codes);

    /**
     * 仅公开独立款与套装，条码搜索同样限定归属。
     *
     * @param page 分页参数
     * @param q 款号筛选条件
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemVO> queryPage(@Param("page") Page<?> page,
            @Param("q") ProductItemQueryDTO q,
            @Param("scope") ResolvedDataScope scope, @Param("filters") List<PageDesignService.Filter> filters);

    /**
     * 批量查询当前页每款的第一张有效图片，优先正面，其次背面及其他。
     *
     * @param owners 当前页款号 ID
     * @param scope 当前范围主体的记录权限
     * @return 每款至多一张图片，无图时无记录
     */
    List<ProductItemImageVO> pageImages(@Param("owners") Collection<Long> owners,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按主键升序锁定本次涉及的款号，部门或本人范围缺失时拒绝。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    /** 反查所有存续款号引用，防止删除或合并遗漏不可见用料。 */
    boolean hasActiveMaterialReference(@Param("id") Long id);


    List<ProductItemEntity> lockItems(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的分类归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockCategory(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的风格归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockStyle(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的尺码组归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockSizeGroup(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的品牌归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 停用标志，记录不可见或已删除时返回空
     */
    Boolean lockBrandDisabled(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的来源尺码归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @param groupId 来源尺码组
     * @return 命中记录，未命中时返回空结果
     */
    Long lockSize(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope,
            @Param("groupId") Long groupId);

    /**
     * 检查引用的标准色归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockColor(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 批量读取本页可见独立款号的有效品牌关系，品牌名称与范围另行校验。
     *
     * @param ids 款号分页结果主键
     * @param scope 当前款号读取范围
     * @return 仅含款号键和品牌键的关系
     */
    List<ProductItemBrandVO> pageBrandLinks(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按品牌自身范围查询授权回显。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemBrandVO> queryBrandNames(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 已锁定的范围内款号再按规格主键加锁，防止并发切换状态。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSkuEntity> lockSkus(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 在款号范围内读取规格版本，用于不含条码、品牌和价格内容的变更审计。
     * @param id 所属款号
     * @param scope 当前款号范围
     * @return 规格主键与版本，超出范围时返回空集合
     */
    List<ProductSkuEntity> skuRevisions(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /** 只获取有权组成下的对照行和版本，避免客户款号、条码或价格进入变更快照。 */
    List<ProductSetSkuEntity> mappingRevisions(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 全局依赖检查，只返回是否被已启用套装使用，不暴露他人档案。
     *
     * @param id 目标主键
     * @return 命中记录，未命中时返回空结果
     */
    boolean inEnabledSet(@Param("id") Long id);

    /**
     * 版本化删除无下游使用的款号。
     *
     * @param id 目标主键
     * @param version 预期版本
     * @param actor 当前员工
     * @param now 业务操作时间
     * @param scope 当前范围主体的记录权限
     * @return 实际影响行数，不等于一时回滚
     */
    int retireItem(@Param("id") Long id,
            @Param("version") Integer version,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取款号品牌明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemBrandEntity> readBrands(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款号品牌。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changeBrandsDeleted(@Param("row") ProductItemBrandEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按删除状态读取单个款号的客户关系明细，供详情展示与四步法同步核对历史唯一键使用。
     *
     * @param owner 所属款号 ID
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前款号记录范围
     * @return 命中记录列表，未命中返回空集合
     */
    List<ProductItemCustomerEntity> readCustomers(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 批量读取多个款号的有效客户关系明细，供分页列表批量组装使用。
     *
     * @param owners 当前页款号 ID 集合
     * @param scope 当前款号记录范围
     * @return 有效客户关系列表
     */
    List<ProductItemCustomerEntity> readCustomersByItems(@Param("owners") Collection<Long> owners,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 在原归属与版本约束内软删或恢复款号客户关系，并同步将主客户标记归零以释放唯一索引。
     *
     * @param row 已核对的客户关系主键、所属款号及旧版本
     * @param deleted 目标逻辑删除状态
     * @param scope 当前款号记录范围
     * @return 实际影响行数，不等于一时由上层回滚
     */
    int changeCustomersDeleted(@Param("row") ProductItemCustomerEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 在原归属、有效态与行版本约束下条件更新款号客户关系的业务列与主客户标记并递增版本。
     *
     * @param row 包含目标列值、原归属款号及预期行版本的实体
     * @param scope 当前款号记录范围
     * @return 实际影响行数，不等于一时由上层回滚
     */
    int updateCustomerRow(@Param("row") ProductItemCustomerEntity row,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取款色明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemColorEntity> readColors(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款色。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changeColorsDeleted(@Param("row") ProductItemColorEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取款码明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemSizeEntity> readSizes(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款码。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changeSizesDeleted(@Param("row") ProductItemSizeEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取款号图片明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemImageEntity> readImages(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款号图片。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changeImagesDeleted(@Param("row") ProductItemImageEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取套装组成明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetPartEntity> readParts(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复套装组成。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changePartsDeleted(@Param("row") ProductSetPartEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取套装规格对照明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetSkuEntity> readMappings(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复套装规格对照。
     *
     * @param row 已核对的明细主键、所属记录及旧版本
     * @param deleted 目标删除状态
     * @param scope 当前款号范围
     * @return 实际影响行数，不等于一时回滚
     */
    int changeMappingsDeleted(@Param("row") ProductSetSkuEntity row,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 批量读取同款全部规格对照。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetSkuEntity> listMappings(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按创建范围和原始业务键锁定历史同款。
     *
     * @param row 款号编码及归属
     * @param scope 服务端计算的可写范围
     * @return 未命中或范围外返回空
     */
    ProductItemEntity lockDeleted(@Param("row") ProductItemEntity row, @Param("scope") ResolvedDataScope scope);

    /**
     * 恢复指定款号，使用加锁后的版本和范围。
     *
     * @param id 原款号 ID
     * @param version 旧版本
     * @param actor 操作人
     * @param now 上海业务时间
     * @param scope 授权范围
     * @return 未命中返回零，上层回滚
     */
    int restore(@Param("id") Long id, @Param("version") Integer version, @Param("actor") Long actor,
                @Param("now") LocalDateTime now, @Param("scope") ResolvedDataScope scope);
    /** 面辅料反查有权编辑的款号，按当前款号范围约束。 */
    List<ProductItemEntity> materialTargets(@Param("id") Long id, @Param("version") Integer version,
                                             @Param("scope") ResolvedDataScope scope);

    /** 按主档范围列出用料行版本，供数据变更审计。 */
    List<ProductItemMaterialEntity> materialRevisions(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /** 在套装日志中纳入可见内建子款的版本变更。 */
    List<String> partRevisions(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /** 校验年份的业务值，保留既有年份存储格式。 */
    boolean validProductYear(@Param("year") Integer year);
    /** 只允许从本账号可见的款号复制历史用料。 */
    boolean canCopyMaterial(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /** 在款号范围内读取指定加工厂，名称和编码由往来档案提供。 */
    List<ProductItemFactoryVO> factoryViews(@Param("owners") Collection<Long> owners, @Param("scope") ResolvedDataScope scope);

    /** 锁定主档后读取全部关系，包括需要恢复的历史唯一键。 */
    List<ProductItemFactoryEntity> factoryHistory(@Param("owner") Long owner, @Param("scope") ResolvedDataScope scope);

    /** 核对归属及版本后停用、恢复或修改关系。 */
    int changeFactory(@Param("row") ProductItemFactoryEntity row, @Param("scope") ResolvedDataScope scope);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);

    /** 转正改号仅检查外部引用，本款自身的技术资料仍按原主键保留。 */
    boolean usedByBusiness(@Param("id") Long id);
}
