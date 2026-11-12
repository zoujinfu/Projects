package com.mnd.healthhub.front.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.MedExamAppointmentEntity;

import java.util.Map;

public interface AppointmentService {

    /**
     * 保存体检预约
     *
     * @param entity 预约实体对象
     * @return 预约结果：SUCCESS / FULL / FAIL
     */
    String save(MedExamAppointmentEntity entity);

    PageResult<Map<String, Object>> getAppointmentList(Map<String, Object> params);
}