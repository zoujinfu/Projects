package com.mnd.healthhub.schedule;

import cn.hutool.core.collection.CollUtil;
import com.mnd.healthhub.async.AsyncCreateReport;
import com.mnd.healthhub.db.mapper.MedExamReportMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class MedExamReportSchedule {

    private final MedExamReportMapper medExamReportMapper;
    private final AsyncCreateReport asyncCreateReport;

    /**
     * 每天凌晨1~5点，每隔20分钟，生成一批10天前的体检报告。
     * 如果体检结果数据并未录入结束，自动把该体检信息发送给相关领导
     */
    @Scheduled(cron = "0 0,20,40 1,2,3,4,5 * * ?")
    //@Scheduled(cron = "0 0/1 * * * ? ")
    public void createReport() {
        //查询10天以前的体检记录，每次提取50条记录
        List<Integer> list = medExamReportMapper.select50NonReport();
        if (CollUtil.isEmpty(list)) {
            return;
        }
        //让异步线程去生成体检报告
        list.forEach(asyncCreateReport::createReport);
        log.debug("体检报告生成{}份", list.size());
    }
}
