package com.diluxue.diplus.boot.module.business.partner.factory.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryLineEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 加工厂扩展资料与列表查询数据访问接口。
 *
 * <p>列表、计数与当前页导出共用 {@link #queryPage(Page, PartnerFactoryQueryDTO)} 同源 SQL；
 * 扩展行锁、加工类型软删原键恢复、批量条件更新与生产线行锁均在 {@code PartnerFactoryDao.xml} 中显式限定未删除与乐观锁版本号。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerFactoryDao extends BaseMapper<PartnerFactoryEntity> {

    /**
     * 同源分页查询加工厂主档与扩展资料，分类与加工类型筛选均采用存在性子查询保证记录不重复计行。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 加工厂筛选、表头过滤与排序参数
     * @return 当前页加工厂视图列表（主档与扩展基础列，关联名称与受控联系人由服务层批量补齐）
     */
    List<PartnerFactoryVO> queryPage(Page<?> page, @Param("query") PartnerFactoryQueryDTO query);

    /**
     * 按主键锁定单条有效加工厂扩展资料行，供编辑、批量动作、移动类型及生产线写操作核对扩展版本号。
     *
     * @param id 加工厂档案主键 ID
     * @return 已加行锁的有效加工厂扩展实体；不存在或已删除时返回 {@code null}
     */
    PartnerFactoryEntity lockExtension(@Param("id") Long id);

    /**
     * 仅关联关系发生变化时按旧版本号推进加工厂扩展表乐观锁版本。
     *
     * @param id              加工厂主键 ID
     * @param expectedVersion 期望旧扩展版本号
     * @param updateBy        操作人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示推进成功）
     */
    int bumpExtensionVersion(@Param("id") Long id,
                             @Param("expectedVersion") Integer expectedVersion,
                             @Param("updateBy") Long updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按旧扩展版本号原子更新加工厂客户绑定状态、关联客户 ID 与乐观锁版本号（支持置 NULL 解绑）。
     *
     * @param id              加工厂主键 ID
     * @param isGenCustomer   目标是否生成客户标志（0 否、1 是）
     * @param customerId      目标关联客户主键 ID，解绑时为 {@code null}
     * @param expectedVersion 期望旧扩展版本号
     * @param updateBy        操作人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示更新成功）
     */
    int updateCustomerBinding(@Param("id") Long id,
                              @Param("isGenCustomer") Integer isGenCustomer,
                              @Param("customerId") Long customerId,
                              @Param("expectedVersion") Integer expectedVersion,
                              @Param("updateBy") Long updateBy,
                              @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按主键集合无锁预查有效加工厂编码、名称与当前关联客户 ID，供跨模块“先客后厂”统一加锁顺序预探测使用。
     *
     * @param ids 目标加工厂主键列表
     * @return 仅含 {@code id}、{@code code}、{@code name}、{@code customerId} 的只读快照列表
     */
    List<PartnerFactoryVO> selectBindingPrecheckByIds(@Param("ids") List<Long> ids);

    /**
     * 按编码集合无锁预查有效加工厂主键、编码、名称与当前关联客户 ID，供导入改名“先客后厂”统一加锁顺序预探测使用。
     *
     * @param codes 目标加工厂编码列表
     * @return 仅含 {@code id}、{@code code}、{@code name}、{@code customerId} 的只读快照列表
     */
    List<PartnerFactoryVO> selectBindingPrecheckByCodes(@Param("codes") List<String> codes);

    /**
     * 按稳定主键顺序锁定指定加工厂的全部加工类型关系行（显式包含已逻辑删除行），
     * 用于加工类型重选或移动时原地恢复软删原键，避免 {@code uk_factory_type} 唯一键冲突。
     *
     * @param factoryId 加工厂主键 ID
     * @return 含有效与已删除状态的全部加工类型关系行
     */
    List<PartnerFactoryTypeEntity> selectAllFactoryTypesForUpdate(@Param("factoryId") Long factoryId);

    /**
     * 恢复已逻辑删除的加工厂加工类型关系行并更新顺序号与乐观锁版本号。
     *
     * @param id              关系行主键 ID
     * @param sortOrder       新选择顺序号（从 1 起）
     * @param expectedVersion 期望旧版本号
     * @param updateBy        操作人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示恢复成功）
     */
    int restoreFactoryType(@Param("id") Long id,
                           @Param("sortOrder") Integer sortOrder,
                           @Param("expectedVersion") Integer expectedVersion,
                           @Param("updateBy") Long updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    /**
     * 在主档与扩展已加锁的批量状态切换中，按前置状态与主表旧版本执行原子条件更新。
     *
     * @param patch           承载加工厂主键、目标状态、操作人与操作时间的主档实体
     * @param expectedStatus  严格对立的前置状态
     * @param expectedVersion 期望主表旧版本号
     * @return 实际受影响行数（1 表示更新成功）
     */
    int updateArchiveStatus(@Param("patch") PartnerArchiveEntity patch,
                            @Param("expectedStatus") Integer expectedStatus,
                            @Param("expectedVersion") Integer expectedVersion);

    /**
     * 在主档与扩展已加锁的快捷备用字段修改中，按主表旧版本仅更新 {@code extend_str1} 列。
     *
     * @param patch           承载加工厂主键、目标备用字段 1（可为 null）、操作人与操作时间的主档实体
     * @param expectedVersion 期望主表旧版本号
     * @return 实际受影响行数（1 表示更新成功）
     */
    int updateArchiveExtendStr1(@Param("patch") PartnerArchiveEntity patch,
                                @Param("expectedVersion") Integer expectedVersion);

    /**
     * 按所属加工厂与升序主键集合锁定指定有效生产线行，跨厂或已删除行不会被命中。
     *
     * @param factoryId 所属加工厂主键 ID
     * @param ids       按主键升序排列的目标生产线 ID 列表
     * @return 已加行锁的本厂有效生产线实体列表
     */
    List<PartnerFactoryLineEntity> lockLineRows(@Param("factoryId") Long factoryId,
                                                @Param("ids") List<Long> ids);

    /**
     * 按所属加工厂与乐观锁旧版本号执行单条生产线条件逻辑删除。
     *
     * @param id              生产线主键 ID
     * @param factoryId       所属加工厂主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        操作人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示删除成功）
     */
    int logicDeleteLine(@Param("id") Long id,
                        @Param("factoryId") Long factoryId,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("updateBy") Long updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 查询引用指定外发工序的未删除加工厂名称列表（按主键升序限量返回），供外发工序删除前拦截提示使用。
     *
     * @param processId 外发工序主键 ID
     * @param limit     最多返回的加工厂名称数量
     * @return 引用该外发工序的未删除加工厂名称列表
     */
    List<String> selectReferencingFactoryNamesByProcessId(@Param("processId") Long processId,
                                                          @Param("limit") int limit);

    /** 仅用于已锁定的档案删除校验，不返回下游单号。 */
    boolean referencedBySupply(@Param("id") Long id);

    /**
     * 批量查询指定加工厂集合在 {@code partner_factory_node} 中的全部有效生产节点关联行（按主键升序）。
     *
     * @param factoryIds 加工厂主键列表
     * @return 有效生产节点关联行列表
     */
    List<FactoryNodeRow> queryNodeIds(@Param("factoryIds") List<Long> factoryIds);

    /**
     * 批量新增指定加工厂的生产节点关联行（主键由服务层通过 {@code SnowflakeIdGenerator} 预生成）。
     *
     * @param factoryId  加工厂主键 ID
     * @param rows       待插入的生产节点关联行列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 实际插入行数
     */
    int insertNodes(@Param("factoryId") Long factoryId,
                    @Param("rows") List<FactoryNodeRow> rows,
                    @Param("operatorId") Long operatorId,
                    @Param("now") LocalDateTime now);

    /**
     * 按加工厂主键与节点主键集合逻辑删除 {@code partner_factory_node} 中的有效关联行，保留未列及受限既有关系。
     *
     * @param factoryId  加工厂主键 ID
     * @param nodeIds    待移除的生产节点主键集合
     * @param updateBy   操作人用户主键
     * @param updateTime 更新时间
     * @return 实际逻辑删除行数
     */
    int deleteNodes(@Param("factoryId") Long factoryId,
                    @Param("nodeIds") List<Long> nodeIds,
                    @Param("updateBy") Long updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * {@code partner_factory_node} 加工厂可承接生产节点关联行传输载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class FactoryNodeRow {

        /** 关联行雪花主键 ID。 */
        private Long id;

        /** 所属加工厂主键 ID。 */
        private Long factoryId;

        /** 关联生产节点主键 ID。 */
        private Long nodeId;
    }
}
