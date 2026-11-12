package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateField;
import cn.hutool.core.date.DateTime;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import com.mnd.healthhub.common.CheckupReportUtil;
import com.mnd.healthhub.common.MinIO;
import com.mnd.healthhub.common.OcrUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.CheckupResultEntity;
import com.mnd.healthhub.db.mapper.CheckupResultDao;
import com.mnd.healthhub.db.mapper.MedExamAppointmentMapper;
import com.mnd.healthhub.db.mapper.MedExamReportMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.controller.form.ReportPageQueryForm;
import com.mnd.healthhub.mis.service.MedExamReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*;

@Service("misMedExamReportServiceImpl")
@RequiredArgsConstructor
@Slf4j
public class MedExamReportServiceImpl implements MedExamReportService {

    private final MedExamReportMapper medExamReportMapper;
    private final MedExamAppointmentMapper medExamAppointmentMapper;
    private final MinIO minIO;
    private final CheckupResultDao checkupResultDao;
    private final CheckupReportUtil checkupReportUtil;
    private final OcrUtil ocrUtil;

    @Override
    public PageResult<Map<String, Object>> queryPage(ReportPageQueryForm form) {
        String startDate = form.getStartDate();
        String endDate = form.getEndDate();

        if ((StrUtil.isNotBlank(startDate) && StrUtil.isBlank(endDate)) || (StrUtil.isBlank(startDate) && StrUtil.isNotBlank(endDate))) {
            throw new HisException("开始时间和结束时间不能为空");
        }

        Map<String, Object> params = BeanUtil.beanToMap(form);

        if (StrUtil.isNotBlank(startDate)) {
            DateTime start = DateUtil.parseDate(startDate);
            DateTime end = DateUtil.parseDate(endDate);
            if (start.isAfter(end)) {
                throw new HisException("开始时间不能晚于结束时间");
            }
            // Mapper 里直接和 create_time(datetime) 比较，展开成左闭右开区间，避免漏掉结束日当天的记录
            params.put("startTime", DateUtil.format(DateUtil.beginOfDay(start), "yyyy-MM-dd HH:mm:ss"));
            params.put("endTime", DateUtil.format(DateUtil.beginOfDay(DateUtil.offsetDay(end, 1)), "yyyy-MM-dd HH:mm:ss"));
        }

        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();

        params.put("startIndex", (pageNo - 1) * pageSize);
        long total = medExamReportMapper.selectPageCountForMis(params);

        List<Map<String, Object>> records = new ArrayList<>();
        if (total > 0) {
            records = medExamReportMapper.selectPageListForMis(params);
        }

        return PageResult.of(total, records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createReport(Integer id) {

        long startTime = System.currentTimeMillis();
        log.info("开始生成体检报告，id={}", id);

        Map<String, Object> report = medExamReportMapper.selectById(id);

        if (CollUtil.isEmpty(report)) {
            log.error("体检报告不存在，id={}", id);
            throw new HisException("不存在体检报告记录");
        }

        int appointmentId = MapUtil.getInt(report, "appointmentId");
        String reportId = MapUtil.getStr(report, "reportId");
        int status = MapUtil.getInt(report, "status");

        DateTime examDate = DateUtil.parseDate(MapUtil.getStr(report, "examDate"));
        DateTime today = new DateTime(DateUtil.today());

        if (today.offsetNew(DateField.DAY_OF_MONTH,-10).isBefore(examDate)) {
            log.warn("生成报告失败,体检时间:{},当前时间:{},不能早于10天",examDate,today);
            throw new HisException("体检报告生成时间不能早于10天");
        }

        if (status != 1) {
            log.debug("体检报告已经生成过了,id: {},状态: {},当前任务已经完成",id,status);
            return true;
        }

        log.debug("体检报告状态校验通过,当前状态:未生成");

        log.debug("查询预约数据,预约id: {}", appointmentId);
        Map<String,Object> reportData = medExamAppointmentMapper.selectDataForReport(appointmentId);

        if (reportData == null || reportData.isEmpty()) {
            log.error("预约数据不存在，预约id={}", appointmentId);
            throw new HisException("获取预约数据失败");
        }

        log.debug("查询预约数据,预约ID: {}", appointmentId);
        CheckupResultEntity entity = checkupResultDao.selectById(reportId);

        if (entity == null) {
            log.error("体检报告数据不存在，reportId={}", reportId);
            throw new HisException("体检结果数据不存在");
        }

        List<Map> checkup = entity.getCheckup();
        if (checkup == null || checkup.isEmpty()) {
            log.error("体检项目数据不存在，reportId={}", reportId);
        }

        reportData.put("checkup", checkup);
        reportData.put("result", entity.getResult());

        Set<String> allPlaceSet = new HashSet<>();
        if (checkup != null) {
            for (Map one : checkup) {
                String place = MapUtil.getStr(one, "place");
                if (place != null && !place.trim().isEmpty()) {
                    allPlaceSet.add(place);
                }
            }
        }

        List<String> completePlaceList = entity.getPlace();
        log.debug("所有科室: {},已录入科室数: {}", allPlaceSet.size(),completePlaceList != null ? completePlaceList.size() : 0);

        if (completePlaceList == null || completePlaceList.size() < allPlaceSet.size()) {
            Set<String> missingPlace = new HashSet<>(allPlaceSet);
            if (completePlaceList != null) {
                missingPlace.removeAll(completePlaceList);
            }

            log.warn("体检结果不完整,缺失科室: {},报告ID: {}", String.join(", ",missingPlace),id);

            // TODO: 发送告警邮箱或短信通知相关领导

            return false;
        }

        log.debug("体检结果完整性校验通过");

        try {
            // 生成Word文档
            log.debug("开始生成Word文档，报告ID: {}", reportId);
            XWPFDocument document = checkupReportUtil.createReport((HashMap<String, Object>) reportData);

            // 转换为字节流
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                document.write(out);
                out.flush();

                try (InputStream in = new ByteArrayInputStream(out.toByteArray())) {
                    String fileUrl = "report/checkup/" + reportId + ".docx";
                    log.debug("开始上传Word文档至MinIO，路径: {}", fileUrl);

                    // 上传至MinIO
                    minIO.uploadWord(fileUrl, in);
                    log.debug("Word文档上传成功，路径: {}", fileUrl);

                    // 更新报告状态
                    Map<String, Object> updateParams = new HashMap<>();
                    updateParams.put("status", 2);
                    updateParams.put("fileUrl", fileUrl);
                    updateParams.put("id", id);

                    int updateCount = medExamReportMapper.update(updateParams);
                    if (updateCount <= 0) {
                        log.error("更新报告状态失败，ID: {}", id);
                        throw new HisException("更新报告状态失败");
                    }

                    log.info("体检报告生成成功，ID: {}，文件路径: {}，耗时: {}ms", id, fileUrl, (System.currentTimeMillis() - startTime));
                    return true;
                }
            } finally {
                if (document != null) {
                    document.close();
                }
            }
        } catch (HisException e) {
            throw e;
        } catch (Exception e) {
            log.error("生成体检报告异常，ID: {}", id, e);
            throw new HisException("生成体检报告失败: " + e.getMessage());
        }
    }



    @Override
    public Map<String, String> recognizeWaybill(String imageBase64) {
        return ocrUtil.identifyWaybill(imageBase64);
    }

    @Override
    public void saveWaybill(Map<String, Object> param) {
        int rows = medExamReportMapper.update(param);
        if (rows != 1) {
            throw new HisException("保存运单信息失败");
        }

        log.info("运单信息保存成功，运单号: {}", param.get("expressNo"));
    }


}