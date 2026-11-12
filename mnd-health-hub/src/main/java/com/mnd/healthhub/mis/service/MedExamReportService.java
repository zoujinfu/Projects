package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.mis.controller.form.ReportPageQueryForm;

import java.util.Map;

/**
 * 体检报告 Service
 */
public interface MedExamReportService {

    /**
     * （mis 端）体检报告列表分页查询。
     */
    PageResult<Map<String, Object>> queryPage(ReportPageQueryForm form);

    public boolean createReport(Integer id);

    Map<String, String> recognizeWaybill(String imageBase64);

    void saveWaybill(Map<String, Object> param);
}