package com.mnd.healthhub.db.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【med_exam_report(体检报告表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:47
* @Entity com.mnd.healthhub.db.entity.MedExamReportEntity
*/
public interface MedExamReportMapper {

    int insert(Map<String, Object> param);

    /**
     * 统计某条预约已生成的体检报告数。
     *
     * <p>med_exam_report.appointment_id 上有唯一约束，重复完成体检时
     * 直接 insert 会抛 DuplicateKeyException，被全局兜底包成 500「未知异常」，
     * 操作员看不懂。改成插入前先查一次，命中就走业务异常给出可读提示。</p>
     *
     * @param appointmentId 预约记录主键
     * @return 已有报告数，0 表示还没生成
     */
    int countByAppointmentId(@Param("appointmentId") Integer appointmentId);

    /**
     * （mis 端）体检报告列表分页总数统计。
     */
    long selectPageCountForMis(Map<String, Object> params);

    /**
     * （mis 端）体检报告列表分页查询。
     */
    List<Map<String, Object>> selectPageListForMis(Map<String, Object> params);

    Map<String, Object> selectById(Integer id);

    int update(Map<String, Object> updateParams);

    List<Integer> select50NonReport();
}




