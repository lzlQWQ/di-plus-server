package com.diluxue.diplus.boot.module.business.partner.category.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerCategoryVO;

import java.util.List;

/**
 * 往来单位分类树核心服务接口。
 *
 * <p>加工厂分类与供应商分类共用本事务服务，严格依据服务端可信身份 {@link PartnerArchiveEnum} 隔离树结构、
 * 编码唯一性、操作权限与字段权限；另提供三级路径解析/补建能力供供应商普通导入在同事务复用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerCategoryService extends IService<PartnerCategoryEntity> {

    /** 调序上移方向指令字面量。 */
    String DIRECTION_UP = "up";

    /** 调序下移方向指令字面量。 */
    String DIRECTION_DOWN = "down";

    /**
     * 按可信分类身份查询整棵有效分类树平铺节点列表（按同级排序号升序、创建时间与主键降序）。
     *
     * <p>返回的每个元素均为对应身份的静态注册子类实例（加工厂或供应商），确保序列化按各自字段资源裁剪。</p>
     *
     * @param type 可信往来单位身份枚举
     * @return 按展示顺序排列的有效分类视图列表
     */
    List<PartnerCategoryVO> queryTree(PartnerArchiveEnum type);

    /**
     * 按可信分类身份与静态视图类型查询有效分类树平铺节点列表，供强类型控制器直接返回。
     *
     * @param type   可信往来单位身份枚举
     * @param voType 与身份匹配的静态注册视图子类
     * @param <T>    静态注册视图子类泛型
     * @return 按展示顺序排列的有效分类视图列表
     */
    <T extends PartnerCategoryVO> List<T> queryTree(PartnerArchiveEnum type, Class<T> voType);

    /**
     * 在当前分类身份树下新增分类节点，校验上级归属、多语言配置及全树编码唯一性。
     *
     * @param type  可信往来单位身份枚举
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建分类雪花主键 ID
     */
    Long create(PartnerArchiveEnum type, PartnerCategoryAddDTO input);

    /**
     * 编辑当前分类身份下的既有节点属性，本地按权限维护下发分类，禁止改写类型、上级与来源标识。
     *
     * @param type  可信往来单位身份枚举
     * @param input 经过字段权限过滤的编辑请求参数（仅接收定位与允许编辑字段）
     */
    void update(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input);

    /**
     * 将当前分类节点及其整棵子树移动到目标上级下（目标上级为 {@code null} 时移至一级），
     * 校验移动字段权限、来源保护与防环约束，保留既有档案分类引用。
     *
     * @param type  可信往来单位身份枚举
     * @param input 仅包含 {@code id}、{@code version} 与 {@code parentId} 的移动请求参数
     */
    void move(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input);

    /**
     * 在同一分类身份、同一上级下与指定相邻节点交换顺序；存在并列同序号时先按显示顺序排开再交换相邻项。
     *
     * @param type  可信往来单位身份枚举
     * @param input 仅包含 {@code id}、{@code version}、{@code adjacentId}、{@code adjacentVersion} 与 {@code direction} 的调序参数
     */
    void changeOrder(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input);

    /**
     * 逻辑删除当前分类身份下的叶子无引用节点，删后释放有效编码同时保留历史记录。
     *
     * @param type  可信往来单位身份枚举
     * @param input 仅包含 {@code id} 与 {@code version} 的删除请求参数
     */
    void delete(PartnerArchiveEnum type, PartnerCategoryUpdateDTO input);

    /**
     * 解析或按级补建一/二/三级分类路径并返回末级分类主键，供供应商普通导入在同事务内调用。
     *
     * <p>仅当三级名称均非空时执行解析与补建；缺任意一级时直接返回 {@code null}，不建半条路径。
     * 按同级名称唯一命中复用并保留原编码；同名歧义或同码异项抛出业务异常；新建节点校验新建操作权与字段修改权，
     * 补建缺码节点时按分类身份自动发号，手填旧码需编码修改权并校验长度及整树唯一性。</p>
     *
     * @param type  可信往来单位身份枚举
     * @param names 长度为 3 的一/二/三级分类名称列表
     * @param codes 可选的长度为 3 的一/二/三级分类编码列表
     * @return 解析或新建得到的第三级分类主键；路径不完整时返回 {@code null}
     */
    Long resolveOrCreatePath(PartnerArchiveEnum type, List<String> names, List<String> codes);

    /**
     * 查询指定分类节点及其全部有效后代主键列表（含自身），供加工厂与供应商按分类筛选含下级复用。
     *
     * @param type   可信往来单位身份枚举
     * @param rootId 起始分类主键标识
     * @return 含自身在内的有效分类主键列表；起始节点不存在或异身份时返回空列表
     */
    List<Long> querySubtreeIds(PartnerArchiveEnum type, Long rootId);
}
