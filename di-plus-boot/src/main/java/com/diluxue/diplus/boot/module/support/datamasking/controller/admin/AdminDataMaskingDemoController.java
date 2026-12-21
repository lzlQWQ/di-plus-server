package com.diluxue.diplus.boot.module.support.datamasking.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.util.RandomUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.datamasking.DataMasking;
import com.diluxue.diplus.base.module.support.datamasking.DataMaskingTypeEnum;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 数据脱敏demo
 *
 * @author lzl
 * @date 2026-08-19
 */

@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.DATA_MASKING)
@RequestMapping("/admin/support/dataMasking")
public class AdminDataMaskingDemoController extends SupportBaseController {

    @Operation(summary = "数据脱敏demo")
    @GetMapping("/demo")
    /**
     * Controller 端点 queryDemo 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:dataMasking:query", type = "admin")
    public ResponseDTO<List<DataVO>> queryDemo() {

        List<DataVO> list = new ArrayList<>();
        for (int i = 0; i < RandomUtil.randomInt(10,16); i++) {
            DataVO data = new DataVO();
            data.setUserId(RandomUtil.randomLong(1328479238, 83274298347982L));
            data.setPhone("1" + RandomUtil.randomNumbers(10));
            data.setIdCard("410" + RandomUtil.randomNumbers(3) + RandomUtil.randomInt(1980, 2010) + RandomUtil.randomInt(10, 12) + RandomUtil.randomInt(10, 30) + RandomUtil.randomNumbers(4));
            data.setAddress(RandomUtil.randomBoolean() ? "公司所在地服务中心A区" : "公司所在地服务中心B区");
            data.setPassword(RandomUtil.randomString(10));
            data.setEmail(RandomUtil.randomString(RandomUtil.randomInt(6, 10)) + "@" + RandomUtil.randomString(2) + ".com");
            data.setCarLicense("豫" + RandomStringUtils.randomAlphabetic(1).toUpperCase()+" " + RandomStringUtils.randomAlphanumeric(5).toUpperCase());
            data.setBankCard("6225" + RandomStringUtils.randomNumeric(14));
            data.setOther(RandomStringUtils.randomAlphanumeric(1, 12));
            list.add(data);
        }

        return ResponseDTO.ok(list);
    }


    @Data
    public static class DataVO {

        @DataMasking(DataMaskingTypeEnum.USER_ID)
        private Long userId;

        @DataMasking(DataMaskingTypeEnum.PHONE)
        private String phone;

        @DataMasking(DataMaskingTypeEnum.ID_CARD)
        private String idCard;

        @DataMasking(DataMaskingTypeEnum.ADDRESS)
        private String address;

        @DataMasking(DataMaskingTypeEnum.PASSWORD)
        private String password;

        @DataMasking(DataMaskingTypeEnum.EMAIL)
        private String email;

        @DataMasking(DataMaskingTypeEnum.CAR_LICENSE)
        private String carLicense;

        @DataMasking(DataMaskingTypeEnum.BANK_CARD)
        private String bankCard;

        @DataMasking
        private String other;

    }

}
