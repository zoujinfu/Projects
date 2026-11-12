package com.mnd.healthhub.async;

import com.mnd.healthhub.mis.service.MedExamReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class AsyncCreateReport {
    private final MedExamReportService medExamReportService;

    @Async("ioTaskExecutor")
    public void createReport(Integer id) {
        medExamReportService.createReport(id);
    }
}