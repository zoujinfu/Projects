package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.CrmCustomerImEntity;
import org.apache.ibatis.annotations.Param;

/**
* @author sky
* @description 针对表【crm_customer_im(客户IM账号表)】的数据库操作Mapper
* @createDate 2026-09-10 17:04:27
* @Entity com.mnd.healthhub.db.entity.CrmCustomerImEntity
*/
public interface CrmCustomerImMapper {

    /**
     * 记录客户 IM 账号的最后登录时间：没有记录就插入，已存在就更新。
     *
     * <p>依赖 {@code crm_customer_im.customer_id} 上的唯一索引 {@code idx_customer_id}，
     * {@code ON DUPLICATE KEY UPDATE} 才能命中。返回值 1 表示插入、2 表示更新。</p>
     *
     * @param customerId 客户id
     * @return 影响行数（1 插入 / 2 更新）
     */
    int insertOrUpdate(@Param("customerId") Integer customerId);

}
