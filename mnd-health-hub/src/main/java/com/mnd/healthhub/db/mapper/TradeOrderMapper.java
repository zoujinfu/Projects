package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.TradeOrderEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
* @author sky
* @description 针对表【trade_order(交易订单表)】的数据库操作Mapper
* @createDate 2026-09-10 17:06:17
* @Entity com.mnd.healthhub.db.entity.TradeOrderEntity
*/
public interface TradeOrderMapper {

    Map<String,?> selectSummaryByCustomerId(Integer id);

    /**
     * 新增交易订单，并把自增主键回填到 orderId。
     */
    int insert(TradeOrderEntity order);

    /**
     * 按商户订单号查询订单。
     */
    TradeOrderEntity selectByOutTradeNo(String outTradeNo);

    /**
     * 支付成功后更新订单状态与微信支付订单号。
     * SQL 里带 {@code and order_status = 1} 守卫，保证「回调重复到达」或「回调与关单并发」时只会生效一次（幂等）。
     */
    int updateStatusAndTransactionId(@Param("outTradeNo") String outTradeNo,
                                     @Param("transactionId") String transactionId,
                                     @Param("status") Integer status);

    /**
     * MIS 端「同步付款结果」：把「未付款(1) 或 已关闭(2)」的订单补成指定状态并写入微信支付订单号。
     *
     * <p>与 {@link #updateStatusAndTransactionId} 的唯一区别是状态守卫：支付回调只允许改 1，
     * 而「超时被关单、但微信侧其实已付款」的订单要由客服手动从 2 补回 3，所以守卫放开到 {@code order_status in (1, 2)}。</p>
     */
    int updatePayment(@Param("outTradeNo") String outTradeNo,
                      @Param("transactionId") String transactionId,
                      @Param("status") Integer status);

    /**
     * 关闭超时未支付订单：把「未付款且下单超过 minutes 分钟」的订单置为「超期未付款」。
     */
    int closeExpiredOrders(@Param("minutes") int minutes);

    boolean isCustomerReachedDailyLimit(int customerId);

    int closeOrder();

    int closeOrderByOutTradeNo(String outTradeNo);

    Integer findCustomerIdByOutTradeNo(String outTradeNo);

    /**
     * 统计当前客户符合条件的订单数。
     * 必须接收与 {@link #selectPageList(Map)} 相同的参数 Map（customerId + orderStatus + keyword），
     * 否则筛选条件对不上：单参数 Integer 时 #{orderStatus}/#{keyword} 会被当成 customerId 绑定，total 恒为 0。
     */
    long selectCountByCustomerId(Map<String, Object> param);

    List<Map<String, Object>> selectPageList(Map<String, Object> param);

    /**
     * 按订单主键查询订单（退款入口用：一次拿全归属、状态、金额、退款单号）。
     */
    TradeOrderEntity selectByOrderId(Integer orderId);

    /**
     * 查询订单已有的商户退款单号；为空表示还没发起过退款。
     */
    String findOutRefundNoByOrderId(Integer orderId);

    /**
     * 查询可退款订单的支付信息：必须属于当前客户且状态为「已付款」。
     * 返回 transactionId / totalAmount / outTradeNo。
     */
    Map<String, Object> findTransactionInfoByOrderIdAndCustomerId(@Param("orderId") Integer orderId,
                                                                  @Param("customerId") Integer customerId);

    /**
     * 登记退款单号与退款流水时间；SQL 带 {@code order_status = 3 and out_refund_no is null} 守卫，
     * 并发重复申请时只有一次能成功（返回 1），其余返回 0。
     */
    int updateOutRefundNoByOrderId(@Param("orderId") Integer orderId,
                                   @Param("outRefundNo") String outRefundNo);

    /**
     * 退款成功：订单状态改为「已退款」（伪 4）。SQL 带 {@code order_status = 3} 守卫，回调重复到达天然幂等。
     */
    int updateStatusToRefunded(String outTradeNo);

    /**
     * 统计订单下已产生的体检预约数（>0 表示已占用服务，不允许退款）。
     */
    int countAppointmentsByOrderId(Integer orderId);

    /**
     * 统计某客户名下引用了指定商品快照的订单数。
     *
     * <p>业务端预览商品快照（{@code GET /front/goods/snapshot}）的归属校验依据：
     * 只有下过单、且订单里记录着该 {@code snapshot_id} 的客户才允许查看，
     * 防止客户拿到别人的快照 ID 越权预览。</p>
     *
     * @param customerId 当前登录客户 id
     * @param snapshotId MongoDB 商品快照 _id
     * @return 命中的订单数，0 表示该客户并不拥有此快照
     */
    int countByCustomerIdAndSnapshotId(@Param("customerId") Integer customerId,
                                       @Param("snapshotId") String snapshotId);

    /**
     * （mis 端）订单管理列表分页总数统计。
     */
    long selectPageCountForMis(Map<String, Object> params);

    /**
     * （mis 端）订单管理列表分页查询。
     */
    List<Map<String, Object>> selectPageListForMis(Map<String, Object> params);

    int deleteByOrderId(Long id);

    int updateStatus(Integer orderId, int orderStatus);

    boolean checkOrderOwnerShip(int customerId, Integer orderId);

    /**
     * 按预约号查订单主键与体检份数。
     *
     * <p><b>只用来定位订单，不要用返回的 n1/n2 做结算判断。</b>
     * 完成体检的场景里，调用它之前刚把预约状态改成 3；
     * 读写分离下这次读可能落到从库，拿到的是改之前的值，
     * 「份数 == 已完成数」永远不成立，订单就结算不了（实测踩过）。</p>
     *
     * <p>结算判断统一交给 {@link #settleOrderIfAllFinished(Integer)}。</p>
     *
     * @param appointmentNo 预约号
     * @return 含 orderId、n1（体检份数）、n2（已完成数）的 Map
     */
    Map<String, Object> selectOrderIsFinished(String appointmentNo);

    /**
     * 该订单的体检份数已全部完成时，把订单置为「已完成(6)」。
     *
     * <p>把「判断 + 更新」放在同一条写语句里：UPDATE 必然路由到写节点，
     * 子查询也在同一节点执行，因此能看到本事务刚提交的预约状态，
     * 不受主从复制延迟影响。</p>
     *
     * <p>份数还没齐时影响 0 行，属正常情况，不是错误。</p>
     *
     * @param orderId 订单主键
     * @return 1-已结算；0-份数未齐或已是完成态
     */
    int settleOrderIfAllFinished(@Param("orderId") Integer orderId);
}