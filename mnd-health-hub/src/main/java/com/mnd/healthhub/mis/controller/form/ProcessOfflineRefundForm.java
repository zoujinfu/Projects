package com.mnd.healthhub.mis.controller.form;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "线下退款表单")
public class ProcessOfflineRefundForm {

    @Schema(description = "订单号",requiredMode = Schema.RequiredMode.REQUIRED,example = "MD202609081833240000000000000002")
    @NotBlank(message = "订单号不能为空")
    @Size(min = 16,max = 32,message = "订单号长度必须在16到32之间")
    // 订单号有两种历史形态：32 位大写 hex（旧数据），以及 "MD" + yyyyMMddHHmmss + 8 位数字
    // （见 PayOrderServiceImpl.generateOutTradeNo）。原正则 ^[0-9A-F]+$ 只认 hex，
    // 会把所有 MD 开头的单号判成非法——线上 78 条订单里有 60 条过不了校验。
    @Pattern(regexp = "^[0-9A-Za-z]{16,32}$",message = "订单号只能包含字母和数字")
    private String outTradeNo;
}
