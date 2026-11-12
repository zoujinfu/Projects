package com.mnd.healthhub.db.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【med_appointment_limit(体检预约限流配置表)】的数据库操作Mapper
* @createDate 2026-09-10 17:04:49
* @Entity com.mnd.healthhub.db.entity.MedAppointmentLimitEntity
*/
public interface MedAppointmentLimitMapper {

    List<Map<String, Object>> selectByOrderId(Integer orderId);

    List<Map<String, Object>> selectLimitRulesByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    Map<String, Object> selectByAppointmentDate(String dateStr);

    int saveOrUpdateAppointmentLimit(Map<String, Object> limitMap);

    /**
     * 按预约主键查询预约号与该预约所属订单的快照ID。
     *
     * <p>必须按主键查：早前按「身份证号 + 当天」查，同一人当天买两个套餐就会查到两行，
     * MyBatis selectOne 抛异常导致签到失败；且无法保证预约号与快照来自同一条预约。</p>
     *
     * @param appointmentId 预约记录主键
     * @return 含 appointmentNo、snapshotId 的 Map
     */
    Map<String, Object> selectAppointmentNoAndSnapshotId(@Param("appointmentId") Integer appointmentId);

    Map<String, Object> selectSummaryById(Integer id);
}




