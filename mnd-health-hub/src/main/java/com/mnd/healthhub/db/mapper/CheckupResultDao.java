package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.CheckupResultEntity;
import com.mnd.healthhub.exception.HisException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 体检结果数据访问层
 * 负责体检结果数据的数据库操作
 */
@Repository  // 标识为数据访问层组件，由Spring管理
@RequiredArgsConstructor
@Slf4j
public class CheckupResultDao {

    private final MongoTemplate mongoTemplate;

    /**
     * 插入体检结果记录
     *
     * @param uuid    体检记录唯一标识符，用于关联体检单或体检人
     * @param checkup 体检项目列表，包含具体的检查项目和数据
     * @return boolean 插入是否成功，true-成功，false-失败
     */
    public boolean insert(String uuid, List<Map> checkup) {
        // 创建体检结果实体对象
        CheckupResultEntity entity = new CheckupResultEntity();

        // 设置实体属性
        entity.setUuid(uuid);        // 设置唯一标识
        entity.setCheckup(checkup);  // 设置体检项目数据

        // 初始化空的地点列表
        entity.setPlace(new ArrayList<>());

        // 初始化空的结果列表
        entity.setResult(new ArrayList<>());

        // 执行数据库插入操作
        // mongoTemplate.insert()方法会将实体插入到对应的MongoDB集合中
        // 插入成功后，MongoDB会自动生成_id字段并回填到实体对象中
        entity = mongoTemplate.insert(entity);

        // 判断插入是否成功：检查_id字段是否不为null
        // 如果_id不为null，说明MongoDB成功生成了主键，插入操作成功
        return entity.get_id() != null;
    }

    public String findIdByAppointNo(String appointmentNo) {
        Criteria criteria = Criteria.where("uuid").is(appointmentNo);
        Query query = new Query(criteria);
        CheckupResultEntity entity = mongoTemplate.findOne(query, CheckupResultEntity.class);
        if (entity != null) {
            return entity.get_id();
        }
        return null;
    }

    public List<Map> selectCheckupByPlace(String uuid, String place) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.project("checkup","uuid"),
                Aggregation.unwind("$checkup"),
                Aggregation.match(Criteria.where("uuid").is(uuid).and("check.place").is(place))
        );

        AggregationResults<Map> results = mongoTemplate.aggregate(aggregation, "checkup_result", Map.class);

        List<Map> list = new ArrayList<>();
        results.getMappedResults().forEach(one -> {
            HashMap map = (HashMap) one.get("checkup");
            list.add(map);
        });
        return list;
    }


    public boolean hasCheckupResults(String uuid, String place) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.project("result", "uuid"),
                Aggregation.unwind("$result"),
                Aggregation.match(Criteria.where("uuid").is(uuid).and("result.place").is(place))
        );
        AggregationResults<Map> results = mongoTemplate.aggregate(aggregation, "checkup_result", Map.class);
        return !results.getMappedResults().isEmpty();
    }

    /**
     * 添加或更新体检结果
     */
    public void addResult(String uuid, String place, Map map) {
        log.info("添加/更新体检结果，uuid={}, place={}", uuid, place);

        Query query = new Query(Criteria.where("uuid").is(uuid));
        CheckupResultEntity entity = mongoTemplate.findOne(query, CheckupResultEntity.class);

        if (entity == null) {
            log.error("未找到体检记录，uuid={}", uuid);
            throw new HisException("未找到体检记录");
        }

        List<String> placeList = entity.getPlace();
        List<Map> resultList = entity.getResult();

        int index = placeList.indexOf(place);
        if (index != -1) {
            resultList.set(index, map);
            log.info("更新体检结果，uuid={}, place={}", uuid, place);
        } else {
            placeList.add(place);
            resultList.add(map);
            log.info("新增体检结果，uuid={}, place={}", uuid, place);
        }

        mongoTemplate.save(entity);
    }

    public CheckupResultEntity selectById(String id ) {
        return mongoTemplate.findById(id, CheckupResultEntity.class);
    }
}