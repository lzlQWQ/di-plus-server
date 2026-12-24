package com.diluxue.diplus.boot.module.business.partner.factory.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryActionDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryExportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;

import java.util.List;

/**
 * 加工厂档案及生产线核心业务服务接口。
 *
 * <p>封装加工厂分页查询、详情读取、新建/编辑事务写入、专用批量动作（启停、快捷修改备用字段 1、移动加工类型）、
 * 当前页受控导出、20 列 Excel 导入单事务落库及生产线明细增改删查。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerFactoryService extends IService<PartnerFactoryEntity> {

    /**
     * 按筛选条件、表头过滤与排序分页查询加工厂档案列表，并批量补齐有序关联名称、受控图片与受控联系人。
     *
     * @param query 加工厂分页、左侧筛选与表头条件参数
     * @return 当前页加工厂受控展示视图分页结果
     */
    PageResult<PartnerFactoryVO> queryPage(PartnerFactoryQueryDTO query);

    /**
     * 按主键查询单个有效加工厂档案详情（含主表版本、扩展版本、多选类型/分类、图片预览与受控其他联系人）。
     *
     * @param id 加工厂档案主键 ID
     * @return 加工厂详情视图对象；不存在或非加工厂身份时抛出业务异常
     */
    PartnerFactoryVO queryDetail(Long id);

    /**
     * 在可重复读本地事务内新增加工厂主档、扩展资料、多选分类及加工类型关系。
     *
     * @param input 经过字段权限过滤与参数校验的新增请求体
     * @return 新建加工厂档案雪花主键 ID
     */
    Long create(PartnerFactoryAddDTO input);

    /**
     * 在可重复读本地事务内锁定主档与扩展资料、按字段权限合并差异并同步分类与加工类型关系。
     *
     * @param input 含主档与扩展定位版本号及变更字段的编辑请求体
     */
    void update(PartnerFactoryUpdateDTO input);

    /**
     * 批量切换加工厂启停状态（严格 0→1 或 1→0，不改收款账户），按目标状态精确复核操作权与状态字段修改权。
     *
     * @param input 仅含 {@code targets} 与目标 {@code status} 的批量动作参数
     */
    void changeStatus(PartnerFactoryActionDTO input);

    /**
     * 批量快捷修改加工厂备用字段 1（仅改 {@code extendStr1}，验 {@code partnerFactory.extendStr1} 修改权）。
     *
     * @param input 仅含 {@code targets} 与 {@code extendStr1} 的批量动作参数
     */
    void changeExtension(PartnerFactoryActionDTO input);

    /**
     * 批量移动所选加工厂的加工类型（将原加工类型全部替换为单一目标 {@code typeId}，不动分类关系）。
     *
     * @param input 仅含 {@code targets} 与单一目标 {@code typeId} 的批量动作参数
     */
    void moveTypes(PartnerFactoryActionDTO input);

    /**
     * 批量将所选加工厂生成或复用绑定为客户档案（单事务按主键升序锁厂并双向绑定，验 {@code isGenCustomer} 修改权）。
     *
     * @param input 仅含 {@code targets} 的批量动作参数
     */
    void genCustomer(PartnerFactoryActionDTO input);

    /**
     * 按同一读视图重查当前页，校验提交行集与当前页一致后按请求行序构造导出视图列表。
     *
     * @param exportDTO 包含当前页查询条件、有序行 ID 列表与有序导出列键的导出参数
     * @return 按请求行顺序排列的加工厂导出视图列表
     */
    List<PartnerFactoryExcelVO> queryExport(PartnerFactoryExportDTO exportDTO);

    /**
     * 在单事务可重复读隔离级别下加锁重验并保存整批 20 列加工厂导入数据，任一失败全部回滚。
     *
     * @param rows 已通过整批预检的 20 列导入行列表
     */
    void saveImported(List<PartnerFactoryImportDTO> rows);

    /**
     * 查询指定加工厂下的全部有效生产线明细列表（按序号升序、创建时间与主键降序）。
     *
     * @param id 加工厂档案主键 ID
     * @return 该加工厂全部有效生产线展示列表
     */
    List<PartnerFactoryLineVO> queryLines(Long id);

    /**
     * 批量新增指定加工厂的生产线明细，增行不反写基本信息 {@code workLineQty}。
     *
     * @param input 含父档两级版本与新增生产线行列表的请求体
     */
    void createLines(PartnerFactoryLineAddDTO input);

    /**
     * 批量编辑（支持混合新增）指定加工厂的生产线明细，逐行核对归属、行版本与字段权限。
     *
     * @param input 含父档两级版本与生产线行列表的请求体
     */
    void updateLines(PartnerFactoryLineUpdateDTO input);

    /**
     * 批量逻辑删除指定加工厂的生产线明细，删行不反写基本信息 {@code workLineQty}。
     *
     * @param input 含父档两级版本与仅定位行列表的删除请求体
     */
    void deleteLines(PartnerFactoryLineUpdateDTO input);
}
