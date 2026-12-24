package com.diluxue.diplus.boot.module.system.menu.service;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.IService;
import com.google.common.collect.Lists;
import com.diluxue.diplus.boot.module.system.menu.constant.MenuTypeEnum;
import com.diluxue.diplus.boot.module.system.menu.dao.MenuDao;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuAddDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuLayoutDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.dto.MenuUpdateDTO;
import com.diluxue.diplus.boot.module.system.menu.domain.entity.MenuEntity;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuTreeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.EnableStatusUpdateDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUrlVO;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.util.CollectionUtils;

/**
 * 菜单
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface MenuService extends IService<MenuEntity> {

    String addMenu(MenuAddDTO menuAddDTO);

    String updateMenu(MenuUpdateDTO menuUpdateDTO);

    /**
     * 保存完整导航次序，仅写入位置实际变化的目录与页面。
     * @param layout 全部导航项原位置和拟定位置
     * @throws BusinessException 原位置失效、父子关系不合法或条件更新失败时回滚
     */
    void updateLayout(MenuLayoutDTO layout);

    /**
     * 单独设置菜单启用状态，成功时无需返回数据。
     *
     * @param dto 记录标识和目标启用状态
     * @throws BusinessException 菜单不存在或已删除时抛出
     */
    void updateStatus(EnableStatusUpdateDTO dto);

    String batchDeleteMenu(List<Long> menuIdList, Long userId);

    List<MenuVO> queryMenuList(Boolean disabledFlag);

    List<MenuTreeVO> queryMenuTree(Boolean onlyMenu);

    MenuVO getMenuDetail(Long menuId);

    List<RequestUrlVO> getAuthUrl();
}
