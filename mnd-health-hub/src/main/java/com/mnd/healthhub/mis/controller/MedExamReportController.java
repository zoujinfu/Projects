package com.mnd.healthhub.mis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.mnd.healthhub.common.MinIO;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.controller.form.CreateReportForm;
import com.mnd.healthhub.mis.controller.form.ReportPageQueryForm;
import com.mnd.healthhub.mis.controller.form.SaveWaybillForm;
import com.mnd.healthhub.mis.service.MedExamReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.xmlbeans.impl.common.IOUtil;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.Map;

@RequiredArgsConstructor
@RequestMapping("/mis/report")
@RestController("misMedExamReportController")
@Slf4j
@Tag(name = "体检报告管理", description = "体检报告管理接口")
public class MedExamReportController {

    private final MedExamReportService medExamReportService;

    @GetMapping("/list")
    @Operation(summary = "分页查询体检报告列表")
    @SaCheckPermission(value = {"ROOT", "CHECKUP_REPORT:SELECT"}, mode = SaMode.OR)
    public R getReportList(@ParameterObject @Valid ReportPageQueryForm form) {
        PageResult<Map<String, Object>> pageResult = medExamReportService.queryPage(form);
        return R.ok().put("pageResult", pageResult);
    }

    @PostMapping
    @Operation(summary = "生成体检报告", description = "根据体检报告ID生成对应的Word文档并上传至MinIO")
    @SaCheckPermission(value = {"ROOT", "CHECKUP_REPORT:CREATE"}, mode = SaMode.OR)
    public R createReport(@RequestBody @Valid CreateReportForm form) {
        boolean result = medExamReportService.createReport(form.getId());
        return R.ok().put("result", result);
    }

    private final MinIO minIO;

    @GetMapping("/download")
    @Operation(summary = "下载体检报告", description = "根据文件路径下载对应的体检报告Word文档")
    @SaCheckPermission(value = {"ROOT", "CHECKUP_REPORT:SELECT"}, mode = SaMode.OR)
    public void downloadReport(
            @Parameter(description = "文件路径", required = true, example = "report/checkup/REP20260115001.docx")
            @RequestParam String fileUrl,
            @Parameter(description = "体检人姓名", required = true, example = "张三")
            @RequestParam String name,
            HttpServletResponse response) {

        // 参数校验
        if (StrUtil.isBlank(name)) {
            throw new HisException("姓名不能为空");
        }
        if (!ReUtil.isMatch("^[\\u4e00-\\u9fa5]{2,10}$", name)) {
            throw new HisException("姓名格式不正确，请输入2-10位中文");
        }
        if (StrUtil.isBlank(fileUrl)) {
            throw new HisException("文件路径不能为空");
        }

        log.info("开始下载体检报告，文件路径: {}，姓名: {}", fileUrl, name);

        try (InputStream in = minIO.downloadFile(fileUrl); OutputStream out = response.getOutputStream()) {

            response.reset();
            response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

            String filename = URLEncoder.encode(name + "的体检报告.docx", "UTF-8").replaceAll("\\+", "%20");
            response.setHeader("Content-Disposition", "attachment;filename=\"" + filename + "\"");

            IOUtil.copyCompletely(in, out);
            out.flush();

            log.info("体检报告下载成功，文件路径: {}", fileUrl);

        } catch (Exception e) {
            log.error("下载体检报告失败，文件路径: {}", fileUrl, e);
            throw new HisException("下载体检报告失败: " + e.getMessage());
        }
    }

    @PostMapping("/waybill")
    @Operation(summary = "识别快递运单", description = "上传快递运单图片，OCR识别收件人姓名,电话,运单号")
    @SaCheckPermission(value = {"ROOT", "CHECKUP_REPORT:UPDATE"}, mode = SaMode.OR)
    public R recognizeWaybill(@Parameter(description = "快递运单图片", required = true)
                              @RequestParam("file") MultipartFile file) {

        if (file ==null || file.isEmpty()) {
            throw new HisException("请上传快递运单图片");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new HisException("请上传图片文件");
        }

        log.info("开始识别快递运单，文件名: {},大小: {}", file.getOriginalFilename(), file.getSize());

        try(InputStream in = file.getInputStream()) {

            BufferedImage image = ImgUtil.read(in);
            String imageBase64 = "data:image/jpg;base64," + ImgUtil.toBase64(image,"jpg");

            Map<String ,String> result = medExamReportService.recognizeWaybill(imageBase64);
            log.info("运单识别成功,运单号: {}", result.get("expressNo"));
            return R.ok().put("result", result);
        } catch (Exception e) {
            log.error("识别运单失败", e);
            throw new HisException("识别运单失败: " + e.getMessage());
        }

    }

    @PutMapping("/waybill/save")
    @Operation(summary = "保存运单信息", description = "根据运单号更新体检报告的快递运单信息")
    @SaCheckPermission(value = {"ROOT", "CHECKUP_REPORT:UPDATE"}, mode = SaMode.OR)
    public R saveWaybill(@RequestBody @Valid SaveWaybillForm form) {
        Map<String, Object> param = BeanUtil.beanToMap(form);
        param.put("status", 3);
        medExamReportService.saveWaybill(param);
        return R.ok("运单保存成功");
    }
}