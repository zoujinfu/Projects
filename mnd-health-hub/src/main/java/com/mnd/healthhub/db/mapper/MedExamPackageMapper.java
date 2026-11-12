package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.MedExamPackageEntity;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【med_exam_package(体检套餐表)】的数据库操作Mapper
* @createDate 2026-09-10 17:05:43
* @Entity com.mnd.healthhub.db.entity.MedExamPackageEntity
*/
public interface MedExamPackageMapper {

    Long selectPageCount(Map<String, Object> params);

    List<Map<String, Object>> selectPageList(Map<String, Object> params);

    MedExamPackageEntity selectByMd5Hash(String md5Hash);

    /**
     * 统计指定套餐编码的数量，用于新增前的编码唯一性校验。
     */
    int countByPackageCode(String packageCode);

    int insert(MedExamPackageEntity entity);

    Map<String, Object> selectById(Integer id);

    int update(MedExamPackageEntity entity);

    MedExamPackageEntity selectEntityById(Integer id);

    int updateExamItems(Map<String, Object> param);

    void updateStatus(MedExamPackageEntity entity);

    List<String> selectImagesByIds(@NotEmpty(message = "ids不能为空") Integer[] ids);

    int deleteByIds(@NotEmpty(message = "ids不能为空") Integer[] ids);

    List<Map<String, Object>> selectTop4ByCategoryIds(@NotEmpty(message = "categoryIds不能为空") Integer categoryId1, @NotEmpty(message = "categoryIds不能为空") Integer categoryId2, @NotEmpty(message = "categoryIds不能为空") Integer categoryId3);

    long selectPageCountListForFront(Map<String, Object> params);

    List<Map<String, Object>> selectPageListForFront(Map<String, Object> param);

    Map<String, Object> selectPackageWithPromotionForOrder(Integer goodsId);

    int updateSalesVolume(Integer goodsId, Integer buyCount);

    Integer selectCountByPromotionId(Integer ruleId);
}




