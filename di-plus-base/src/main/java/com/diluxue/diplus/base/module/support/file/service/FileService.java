package com.diluxue.diplus.base.module.support.file.service;

import java.io.InputStream;
import java.io.IOException;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.google.common.collect.Lists;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface FileService extends IService<FileEntity> {

    /**
     * 业务模块在通用分页和签名前按实际绑定批量鉴权，避免基础模块依赖业务服务。
     *
     * @author lzl
     * @since 2026/12/31
     */
    interface ProductFiles {
        /** 按真实业务来源过滤后再统计和分页，共享文件仅出现一次。 */
        List<FileVO> queryFilePage(Page<?> page, FileQueryDTO query);

        /** 仅返回有款号来源且当前无权访问的对象键，未绑定的普通文件不受影响。 */
        Set<String> blockedFileKeys(Set<String> sourceKeys);
    }

    /**
     * 文件上传（无子目录分组）。
     * 执行流程：以空业务关联和空子目录调用上传入口 -> 返回上传结果或校验失败信息。
     *
     * @param file        上传文件
     * @param folderType  文件夹类型
     * @param requestUser 可信请求用户
     * @return 上传结果或校验失败信息
     */
    default ResponseDTO<FileUploadVO> upload(MultipartFile file, Integer folderType, RequestUser requestUser) {
        // 通用上传不关联业务记录，存储路径仍由文件分类决定。
        return upload(file, folderType, null, null, requestUser);
    }

    /**
     * 文件上传，支持子目录分组（如按业务id归档，子目录名会做安全过滤）。
     * 执行流程：组装原有上传字段 -> 不设置 OCR 类型 -> 委托统一上传入口并返回结果。
     *
     * @param file        上传文件
     * @param folderType  文件夹类型
     * @param subFolder   子目录名，可为空
     * @param businessId  所属业务记录主键，可为空，不参与目录生成
     * @param requestUser 请求用户
     * @return 上传结果
     */
    default ResponseDTO<FileUploadVO> upload(MultipartFile file, Integer folderType, String subFolder, Long businessId, RequestUser requestUser) {
        // 内部历史入口只组装原上传字段，默认不请求 OCR。
        FileUploadDTO uploadDTO = new FileUploadDTO();
        // 保留原始文件用于存储与安全检查。
        uploadDTO.setFile(file);
        // 保留原有分类，业务专用入口仍按已有权限边界调用。
        uploadDTO.setFolder(folderType);
        // 保留原有存储子目录。
        uploadDTO.setSubFolder(subFolder);
        // 关联业务记录不参与存储目录生成。
        uploadDTO.setBusinessId(businessId);
        // 委托统一编排入口，未设置识别类型。
        return upload(uploadDTO, requestUser);
    }

    /**
     * 保存上传文件，并按需执行身份证识别。
     *
     * @param uploadDTO   上传表单及可选识别类型
     * @param requestUser 可信登录用户
     * @return 上传结果；预期 OCR 失败保留文件，非预期异常进入统一异常链
     */
    ResponseDTO<FileUploadVO> upload(FileUploadDTO uploadDTO, RequestUser requestUser);

    /**
     * 按文件存储键集合批量查询文件信息。
     *
     * @param fileKeyList 文件存储键集合
     * @return 文件信息列表
     */
    List<FileVO> getFileList(List<String> fileKeyList);

    /**
     * 按文件主键集合批量查询文件信息。
     *
     * @param fileIdList 文件主键集合
     * @return 文件信息列表
     */
    List<FileVO> getFileListByIds(List<Long> fileIdList);

    ResponseDTO<String> getUrl(String fileKeys);

    ResponseDTO<FileDownloadVO> download(String fileKey, String userAgent);

    PageResult<FileVO> queryPage(FileQueryDTO queryDTO);
}
