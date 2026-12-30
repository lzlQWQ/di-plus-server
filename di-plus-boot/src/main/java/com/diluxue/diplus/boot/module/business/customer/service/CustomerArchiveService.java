package com.diluxue.diplus.boot.module.business.customer.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerActionDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerOrderDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerConfigurationVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerExcelVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerTranslationExcelVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 客户档案核心业务服务契约。
 *
 * <p>同时承载客户主档 20 个管理端接口业务、私有图片访问校验以及供加工厂（B02）与款号（B22）调用的跨模块协同方法。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface CustomerArchiveService extends IService<CustomerArchiveEntity> {

    /**
     * 查询客户档案生效配置（多语言动态开关与 26 列普通 / 6 列多语言导入模板元信息）。
     *
     * @return 客户档案生效配置视图
     */
    CustomerConfigurationVO queryConfiguration();

    /**
     * 分页查询客户档案列表，默认按 {@code sort_order ASC, create_time DESC, id DESC} 排序。
     *
     * @param query 分页、筛选与表头条件参数
     * @return 客户档案分页结果
     */
    PageResult<CustomerArchiveVO> queryPage(CustomerArchiveQueryDTO query);

    /**
     * 按主键查询单个有效客户档案详情。
     *
     * @param id 客户档案主键 ID
     * @return 客户档案详情视图
     */
    CustomerArchiveVO queryDetail(Long id);

    /** 投递前复核映射选用的关联资料。 */
    CustomerArchiveVO queryWebhook(Long id, java.util.Set<String> paths);

    /** 预览动态列导入时也必须核验审核状态及开放应用来源范围。 */
    CustomerArchiveVO editableDetail(Long id);

    /**
     * 查询客户下拉可选项（按当前用户对客户编码与名称的查看权拼接标签，均无查看权时按契约回退为客户 ID）。
     *
     * @param parentCompanyOnly 是否仅返回母公司客户（可空，默认不过滤）
     * @param includeDisabled   是否包含已停用客户（可空，默认仅返回启用客户）
     * @param excludeId         需排除的客户主键 ID（编辑选总公司时排除自身，可空）
     * @return 客户下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Boolean parentCompanyOnly, Boolean includeDisabled, Long excludeId);

    /**
     * 受控解析指定启用业务员所属部门，供前端选择业务员后回显只读业务部门。
     *
     * @param userId 目标业务员用户主键 ID
     * @return 所属部门选项（无部门时返回 {@code null}）
     */
    SelectOptionVO querySalesmanDepartment(Long userId);

    /**
     * 新增客户档案（含自动发号 CU、母公司加锁复核、业务员范围校验、品牌有序保存与私有图片归属校验）。
     *
     * @param input 客户档案新增请求参数
     * @return 新建客户档案雪花主键 ID
     */
    Long create(CustomerArchiveAddDTO input);

    /**
     * 编辑客户档案（按升序锁定目标行与母公司行，校验版本/未审/开放应用来源限制/编码唯一性/加工厂生成锁，按字段权合并差异）。
     *
     * @param input 客户档案编辑请求参数
     */
    void update(CustomerArchiveUpdateDTO input);

    /**
     * 批量启用或停用客户档案（服务层按目标状态二次精确鉴权并校验 {@code customer.status} 修改权）。
     *
     * @param input 仅含定位列表与目标状态的请求体
     */
    void changeStatus(CustomerActionDTO input);

    /**
     * 批量办理业务审核或撤销业务审核（0/0 ↔ 1/0，服务层按动作方向二次精确鉴权）。
     *
     * @param input 仅含定位列表与审核动作标记的请求体
     */
    void changeApproval(CustomerActionDTO input);

    /**
     * 批量办理财务审核或撤销财务审核（1/0 ↔ 1/1，服务层按动作方向二次精确鉴权）。
     *
     * @param input 仅含定位列表与财审动作标记的请求体
     */
    void changeFinanceApproval(CustomerActionDTO input);

    /**
     * 仅供档案接收事务处理衣智删除，保留客户主键、历史单据与来源对照。
     * @param sourceKey 衣智客户键
     * @param id 已核对的本地客户键
     * @param version 锁定的版本号
     */
    void deleteSourceCustomer(String sourceKey, Long id, Integer version);

    /** 在已锁定的客户下按品牌数据范围读取有序关系，含可用原主键恢复的已移除关系。 */
    List<CustomerBrandEntity> querySourceBrands(Long customerId);

    /**
     * 接收来源审核结果，审核人、时间走已核实的来源对照，执行人仍为专用账号。
     * @param input 单条审核或撤审请求
     * @param finance 是否财审
     * @param reviewer 已对照的本地审核人
     * @param reviewedAt 原审核时间
     * @param financeName 来源财审人名称快照
     */
    void applySourceApproval(CustomerActionDTO input, boolean finance, Long reviewer,
                             java.time.LocalDateTime reviewedAt, String financeName);

    /**
     * 列表上下移调整客户排序序号（仅默认排序下开放，锁后复核本页相邻性，处理同序号/撞号最小连续行段）。
     *
     * @param input 当前行与相邻行定位版本、方向及当前列表筛选/分页参数
     */
    void changeOrder(CustomerOrderDTO input);

    /**
     * 按当前完整筛选条件与排序跨页查询普通导出数据（上限 10,000 行，超出或空数据均抛业务异常）。
     *
     * @param query 客户档案筛选与表头排序参数
     * @return 服务端转换后的受控导出行列表
     */
    List<CustomerExcelVO> queryExport(CustomerArchiveQueryDTO query);

    /** 按仓库来源权限过滤普通导出的列键。 */
    List<String> exportColumns();

    /**
     * 按当前完整筛选条件与排序跨页查询多语言 6 列导出数据（受 {@code partner.use_intl} 开关与 10,000 行上限约束）。
     *
     * @param query 客户档案筛选与表头排序参数
     * @return 服务端转换后的多语言 6 列受控导出行列表
     */
    List<CustomerTranslationExcelVO> queryTranslationExport(CustomerArchiveQueryDTO query);

    /**
     * 分页查询指定客户档案的受控变更摘要日志（强制绑定业务类型 6 与路径主键）。
     *
     * @param id    客户档案主键 ID
     * @param query 分页与筛选参数
     * @return 受控操作日志分页结果
     */
    PageResult<CustomerLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 在单次本地事务内整批保存普通 26 列导入预检结果（锁行复核版本/动作、空码批量发号、冲突整批回滚并逐档提交后发审计）。
     *
     * @param prepared 预检转换后的内部准备对象列表
     */
    void saveImported(List<CustomerPreparedBO> prepared);

    /**
     * 在单次本地事务内整批保存多语言 6 列导入预检结果（锁行复核版本与中文名一致、冲突整批回滚并逐档提交后发审计）。
     *
     * @param prepared 预检转换后的多语言准备对象列表
     */
    void saveTranslationImported(List<CustomerPreparedBO> prepared);

    /**
     * 校验客户档案私有目录（{@code private/customer/archive/}）文件访问权限；非客户私有目录键直接放行。
     *
     * @param fileKeys 单个文件对象键或逗号分隔的多个对象键
     */
    void checkFileAccess(String fileKeys);

    /**
     * B02 跨模块只读协同：按编码与名称无锁预查有效客户主键 ID，供加工厂端先确定目标客户并统一“先客后厂”锁序。
     *
     * @param code 加工厂编码
     * @param name 加工厂名称
     * @return 匹配的有效客户主键 ID；未命中返回 {@code null}
     */
    Long findActiveIdByCodeAndName(String code, String name);

    /**
     * B02 跨模块防漂移当前读协同：按编码与名称执行非阻塞当前读（{@code FOR SHARE NOWAIT}），
     * 供加工厂端在锁厂后复核并发新建客户漂移，遇锁冲突转为乐观锁并发冲突异常。
     *
     * @param code 加工厂编码
     * @param name 加工厂名称
     * @return 匹配的有效客户主键 ID；未命中返回 {@code null}
     */
    Long findActiveIdByCodeAndNameCurrentRead(String code, String name);

    /**
     * B02 跨模块协同：加工厂生成、同步或复用并绑定客户档案（在调用方同一本地事务内执行，遵循“先客后厂”锁序）。
     *
     * @param factoryId     当前加工厂主键 ID
     * @param code          加工厂最新编码
     * @param name          加工厂最新名称
     * @param oldCustomerId 加工厂当前已绑定的原客户主键 ID；首次绑定时传 {@code null}
     * @return 绑定或新建后的客户档案主键 ID
     */
    Long bindOrGenerateForFactory(Long factoryId, String code, String name, Long oldCustomerId);

    /**
     * B02 跨模块协同：加工厂取消绑定客户档案（校验客户未审及开放应用来源限制、推进客户版本号并发布审计事件，保留客户不删除）。
     *
     * @param factoryId  当前加工厂主键 ID
     * @param customerId 原绑定客户档案主键 ID
     */
    void unbindFromFactory(Long factoryId, Long customerId);

    /**
     * 跨模块只读协同：按主键集合批量查询有效客户最小基础列映射，供加工厂 B02 与款号 B22 反查使用。
     *
     * @param ids 客户档案主键集合
     * @return 客户主键到基础实体的映射
     */
    Map<Long, CustomerArchiveEntity> queryBasicMapByIds(Collection<Long> ids);

    /**
     * 跨模块并发协同：按主键升序批量锁定有效客户档案记录，供款号 B22 绑定校验使用。
     *
     * @param ids 待锁定的客户档案主键集合
     * @return 按主键升序锁定的有效客户实体列表
     */
    List<CustomerArchiveEntity> lockByIds(Collection<Long> ids);
}
