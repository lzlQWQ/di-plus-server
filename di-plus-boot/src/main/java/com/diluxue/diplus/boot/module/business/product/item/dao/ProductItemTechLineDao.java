package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;

/** 款号技术资料子表，调用者须先按范围核对款号。 */
@Mapper
public interface ProductItemTechLineDao extends BaseMapper<ProductItemTechLineEntity> {
    /**
     * 复核文件来源。读取通用目录文件的所有技术归属，历史归属不授予读取权。
     * @param fileKey 实际存储键
     * @param scope 当前款号读取范围
     * @param allowed 可读组与字段组合
     * @return 0 无技术归属，1 无可见来源，2 至少一个有效归属可见
     */
    int fileAccess(@Param("fileKey") String fileKey, @Param("scope") ResolvedDataScope scope,
                   @Param("allowed") Set<String> allowed);

    /** 沿用通用文件分页过滤条件，计数前按款号与技术资料可读组裁剪。 */
    List<FileVO> queryFilePage(Page<?> page, @Param("queryDTO") FileQueryDTO query,
                               @Param("scope") ResolvedDataScope scope, @Param("groups") Set<String> groups,
                               @Param("allowed") Set<String> allowed);

    /** 从候选对象键中批量取出只有历史关系或当前不可见的款号文件。 */
    Set<String> blockedFileKeys(@Param("sourceKeys") Set<String> sourceKeys, @Param("scope") ResolvedDataScope scope,
                                @Param("groups") Set<String> groups, @Param("allowed") Set<String> allowed);

    /**
     * 停用指定款号和分组的当前绑定，保留历史避免删除后退回通用权限。
     * @param itemId 已锁定的可写款号
     * @param group 目标技术分组
     * @return 本次停用的归属数量
     */
    int retireFiles(@Param("itemId") Long itemId, @Param("group") String group);

    /**
     * 重建分组某列的有效文件归属，重复组合恢复为有效状态。
     * @param itemId 已锁定的可写款号
     * @param group 目标分组
     * @param field 受保护文件列
     * @param ids 分组内去重的有效文件编号
     * @return 数据库受影响行数，失败由事务回滚
     */
    int bindFiles(@Param("itemId") Long itemId, @Param("group") String group,
                  @Param("field") String field, @Param("ids") Set<Long> ids);

    /** 主档修改前后只核查已引用的尺码，避免读取技术明细无关字段。 */
    default List<ProductItemTechLineEntity> sizedRows(Long itemId) {
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .select(ProductItemTechLineEntity::getStyleSize)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .in(ProductItemTechLineEntity::getGroupCode, List.of("grade", "fill", "box"))
                .isNotNull(ProductItemTechLineEntity::getStyleSize));
    }

    /**
     * 反查技术资料引用的款色。按已授权款号定位 -> 只取标准包装和报关非空款色 -> 沿用行顺序。
     * @param itemId 已在主档写事务核验的款号
     * @return 当前有效的技术行款色，未引用时为空列表
     */
    default List<ProductItemTechLineEntity> coloredRows(Long itemId) {
        // 沿用款号、分组复合索引，不读取价格、文件或其他组资料。
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .select(ProductItemTechLineEntity::getStyleColor)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .in(ProductItemTechLineEntity::getGroupCode, List.of("standard", "customs"))
                .isNotNull(ProductItemTechLineEntity::getStyleColor)
                .orderByAsc(ProductItemTechLineEntity::getSortOrder)
                .orderByAsc(ProductItemTechLineEntity::getId));
    }

    /** 按固定分组和保留顺序取得当前有效行。 */
    default List<ProductItemTechLineEntity> rows(Long itemId, String group) {
        return selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .eq(ProductItemTechLineEntity::getGroupCode, group)
                .orderByAsc(ProductItemTechLineEntity::getSortOrder)
                .orderByAsc(ProductItemTechLineEntity::getId));
    }
}
