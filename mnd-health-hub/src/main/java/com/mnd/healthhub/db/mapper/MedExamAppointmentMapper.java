package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.MedExamAppointmentEntity;
import jakarta.validation.constraints.NotEmpty;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【med_exam_appointment(体检预约记录表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:11
* @Entity com.mnd.healthhub.db.entity.MedExamAppointmentEntity
*/
public interface MedExamAppointmentMapper {

    int insert(MedExamAppointmentEntity entity);

    long selectPageCount(Map<String, Object> params);

    List<Map<String, Object>> selectPageList(Map<String, Object> params);

    long selectPageCountForMis(Map<String, Object> params);

    List<Map<String, Object>> selectPageListForMis(Map<String, Object> params);

    int deleteBatchIds(@NotEmpty @Param("ids") List<Integer> ids);

    /**
     * 查询体检人当天的预约记录（身份证号+姓名+性别三要素匹配）。
     *
     * <p>用于体检签到前的身份核验：查得到记录说明当天有预约，
     * 返回的 status 用于区分「未签到」与「已签到/已结束」。
     * 同一人当天有多条预约时优先返回未签到的那条（见 XML 里的 order by）。</p>
     *
     * @param param idCardNo、patientName、gender
     * @return 含 id、status 的 Map；当天无预约时返回 null
     */
    Map<String, Object> selectAppointInToday(Map<String, Object> param);

    /**
     * 按主键把预约置为「已签到」并记录签到时间。
     *
     * <p>带 {@code status = 1} 作为乐观锁，重复签到只会有一行受影响。</p>
     *
     * @param id 预约记录主键
     * @return 受影响行数，正常签到为 1
     */
    int updateStatusById(@Param("id") Integer id);

    int updateStatusByAppointNo(String appointmentNo, Integer status);

    /**
     * 按预约号查预约主键与当前状态。
     *
     * <p>完成体检前要先做存在性与状态校验，再决定是否落库；
     * 顺手把主键带出来，后面写体检报告时直接用，不用再查一次。</p>
     *
     * @param appointmentNo 预约号
     * @return 含 id、status 的 Map；预约不存在时返回 null
     */
    Map<String, Object> selectByAppointNo(@Param("appointmentNo") String appointmentNo);

    Map<String, Object> selectByAppointmentNo(String appointmentNo);

    Map<String, Object> selectDataForReport(Integer id);


}