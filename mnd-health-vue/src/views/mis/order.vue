<template>
  <div v-if="isAuth(['ROOT', 'ORDER:SELECT'])">
    <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
      <el-form-item prop="packageCode">
        <el-input
          v-model="dataForm.packageCode"
          placeholder="套餐编号"
          maxlength="20"
          class="input"
          clearable
        />
      </el-form-item>
      <el-form-item prop="keyword">
        <el-input
          v-model="dataForm.keyword"
          placeholder="套餐名称"
          class="keyword"
          maxlength="50"
          clearable
        />
      </el-form-item>
      <el-form-item prop="phone">
        <el-input
          v-model="dataForm.phone"
          placeholder="电话号码"
          maxlength="11"
          class="input"
          clearable
        />
      </el-form-item>
      <el-form-item class="range">
        <el-date-picker
          v-model="dataForm.dateRange"
          type="daterange"
          range-separator="~"
          start-placeholder="起始日期"
          end-placeholder="结束日期"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
        />
      </el-form-item>
      <el-form-item>
        <el-select v-model="dataForm.orderStatus" class="input" placeholder="订单状态" clearable>
          <el-option label="未付款" value="1" />
          <el-option label="已关闭" value="2" />
          <el-option label="已付款" value="3" />
          <el-option label="已退款" value="4" />
          <el-option label="已预约" value="5" />
          <el-option label="已完成" value="6" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="searchHandle()">查询</el-button>
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          v-if="isAuth(['ROOT', 'ORDER:UPDATE'])"
          :icon="Refresh"
          @click="checkPaymentResultHandle()"
          >同步付款结果</el-button
        >
      </el-form-item>
    </el-form>
  <el-table
    :data="data.dataList"
    :header-cell-style="{ background: '#f5f7fa' }"
    border
    v-loading="data.loading"
    @selection-change="selectionChangeHandle"
    @expand-change="expand"
    :row-key="data.getRowKeys"
    :expand-row-keys="data.expands"
  >
    <el-table-column type="expand">
      <template #default="scope">
        <div class="content-container">
          <div class="left-panel">
            <el-card class="box-card" shadow="never">
              <div class="info">
                <div class="left">
                  <el-avatar :size="57" shape="square" :src="scope.row.photoUrl">
                    <el-icon size="35"><UserFilled /></el-icon>
                  </el-avatar>
                </div>
                <div class="right">
                  <h4 class="customer-name">{{ scope.row.customerName }}</h4>
                  <p class="customer-desc">
                    <el-icon class="icon"><User /></el-icon>
                    <span class="value">{{ scope.row.gender }}</span>
                    <el-icon class="icon"><Phone /></el-icon>
                    <span class="value">{{ scope.row.phone }}</span>
                    <el-icon class="icon"><Calendar /></el-icon>
                    <span class="value">{{ scope.row.registerTime }}</span>
                  </p>
                </div>
              </div>
              <el-divider />
              <el-row :gutter="16">
                <el-col :span="6">
                  <div class="statistic-card">
                    <el-statistic :value="scope.row.quantity - scope.row.num" suffix="个">
                      <template #title>
                        <div class="title">可预约体检</div>
                      </template>
                    </el-statistic>
                  </div>
                </el-col>
                <el-col :span="6">
                  <div class="statistic-card">
                    <el-statistic :value="scope.row.num" suffix="个">
                      <template #title>
                        <div class="title">已预约体检</div>
                      </template>
                    </el-statistic>
                  </div>
                </el-col>
                <el-col :span="6">
                  <div class="statistic-card">
                    <el-statistic :value="scope.row.quantity" suffix="个">
                      <template #title>
                        <div class="title">总计数量</div>
                      </template>
                    </el-statistic>
                  </div>
                </el-col>
              </el-row>
            </el-card>
            <el-descriptions :column="1" class="order-code" border>
              <el-descriptions-item label="订单编号：" label-align="center">
                {{ scope.row.outTradeNo }}
              </el-descriptions-item>
              <el-descriptions-item label="付款编号：" label-align="center">
                {{ scope.row.transactionId == null ? '无' : scope.row.transactionId }}
              </el-descriptions-item>
              <el-descriptions-item label="退款编号：" label-align="center">
                {{ scope.row.outRefundNo == null ? '无' : scope.row.outRefundNo }}
              </el-descriptions-item>
            </el-descriptions>
          </div>
          <div class="right-panel">
            <el-table
              :data="data.appointment"
              :header-cell-style="{ background: '#f5f7fa' }"
              height="350"
              border
            >
              <el-table-column
                label="序号"
                type="index"
                header-align="center"
                align="center"
                min-width="90"
              >
                <template #default="scope">
                  <span>{{ scope.$index + 1 }}</span>
                </template>
              </el-table-column>
              <el-table-column
                prop="patientName"
                label="体检人"
                header-align="center"
                align="center"
                min-width="180"
              />
              <el-table-column
                prop="gender"
                label="性别"
                header-align="center"
                align="center"
                min-width="120"
              />
              <el-table-column
                prop="age"
                label="年龄"
                header-align="center"
                align="center"
                min-width="120"
              />
              <el-table-column
                prop="phone"
                label="电话"
                header-align="center"
                align="center"
                min-width="180"
              />
              <el-table-column
                prop="appointmentDate"
                label="体检日"
                header-align="center"
                align="center"
                min-width="180"
              />
              <el-table-column
                prop="status"
                label="状态"
                header-align="center"
                align="center"
                min-width="130"
              />
            </el-table>
          </div>
        </div>
      </template>
    </el-table-column>
    <el-table-column
      type="selection"
      header-align="center"
      align="center"
      width="50"
      :selectable="selectable"
    />
    <el-table-column type="index" header-align="center" align="center" width="60" label="序号">
      <template #default="scope">
        <span>{{ (data.pageIndex - 1) * data.pageSize + scope.$index + 1 }}</span>
      </template>
    </el-table-column>
    <el-table-column
      prop="goodsTitle"
      header-align="left"
      align="left"
      min-width="220"
      label="套餐名称"
    />
    <el-table-column header-align="center" align="center" min-width="80" label="价格">
      <template #default="scope">
        <span>￥{{ scope.row.goodsPrice }}</span>
      </template>
    </el-table-column>
    <el-table-column
      prop="quantity"
      header-align="center"
      align="center"
      min-width="100"
      label="数量"
    />
    <el-table-column header-align="center" align="center" min-width="100" label="总计">
      <template #default="scope">
        <span>￥{{ scope.row.totalAmount }}</span>
      </template>
    </el-table-column>
    <el-table-column
      prop="orderStatus"
      header-align="center"
      align="center"
      min-width="100"
      label="状态"
    />
    <el-table-column
      prop="createTime"
      header-align="center"
      align="center"
      min-width="100"
      label="下单时间"
    />
    <el-table-column
      prop="refundTime"
      header-align="center"
      align="center"
      min-width="100"
      label="退款时间"
    />
    <el-table-column header-align="center" align="center" width="200" label="操作">
      <template #default="scope">
        <el-button
          type="text"
          v-if="isAuth(['ROOT', 'ORDER:SELECT'])"
          @click="viewHandle(scope.row.snapshotId)"
        >
          预览
        </el-button>
        <el-button
          type="text"
          v-if="isAuth(['ROOT', 'ORDER:DELETE'])"
          :disabled="scope.row.orderStatus != '已关闭'"
          @click="deleteHandle(scope.row.orderId)"
        >
          删除
        </el-button>
        <el-button
          type="text"
          v-if="isAuth(['ROOT', 'ORDER:UPDATE'])"
          :disabled="scope.row.orderStatus != '已付款'"
          @click="updateHandle(scope.row.outTradeNo)"
        >
          线下退款
        </el-button>
      </template>
    </el-table-column>
  </el-table>
  <el-pagination
    @size-change="sizeChangeHandle"
    @current-change="currentChangeHandle"
    :current-page="data.pageIndex"
    :page-sizes="[10, 20, 50]"
    :page-size="data.pageSize"
    :total="data.totalCount"
    layout="total, sizes, prev, pager, next, jumper"
  >
  </el-pagination>
  </div>
</template>

<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import { Calendar, Phone, Refresh, User, UserFilled } from '@element-plus/icons-vue'
import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { reactive, ref } from 'vue'
import router from '@/router'

const dataForm = reactive({
  packageCode: null,
  keyword: null,
  phone: null,
  dateRange: [],
  orderStatus: null,
})

const dataRule = reactive({
  packageCode: [
    { min: 6, message: '编号不能少于6个字符' },
    { pattern: /^[a-zA-Z0-9]{6,20}$/, message: '编号格式错误' },
  ],
  keyword: [{ pattern: /^[a-zA-Z0-9\u4e00-\u9fa5]{1,50}$/, message: '名称格式错误' }],
  phone: [{ pattern: /^1[1-9]\d{9}$/, message: '电话号码格式错误' }],
})

const data = reactive({
  dataList: [],
  pageIndex: 1,
  pageSize: 10,
  totalCount: 0,
  loading: false,
  selections: [] as any[],
  expands: [] as any[],
  getRowKeys(row: any) {
    return row.orderId
  },
  appointment: [],
})

const loadPageList = async () => {
  data.loading = true

  const [startDate, endDate] = dataForm.dateRange || []

  try {
    const response = await axios.get('/api/mis/order/list', {
      params: {
        packageCode: dataForm.packageCode,
        keyword: dataForm.keyword,
        phone: dataForm.phone,
        orderStatus: dataForm.orderStatus,
        pageNo: data.pageIndex,
        pageSize: data.pageSize,
        startDate: startDate || undefined,
        endDate: endDate || undefined,
      },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code === 200) {
      const pageResult = response.data.data.pageResult
      const orderStatusMap: Record<string, string> = {
        '1': '未付款',
        '2': '已关闭',
        '3': '已付款',
        '4': '已退款',
        '5': '已预约',
        '6': '已完成',
      }

      const list = pageResult.records
      for (const one of list) {
        one.orderStatus = orderStatusMap[String(one.orderStatus)]
      }

      data.dataList = list
      data.totalCount = pageResult.total
    } else {
      ElMessage.error(response.data.msg || '订单查询失败')
    }
  } catch (error) {
    console.error(error)
    ElMessage.error('网络异常，稍后再试')
  } finally {
    data.loading = false
  }
}

loadPageList()

const form = ref()

const searchHandle = async () => {
  try {
    await form.value.validate()
    data.pageIndex = 1
    loadPageList()
  } catch {}
}

const selectionChangeHandle = (rows: any[]) => {
  // 勾选变化时记录当前选中行，供「同步付款结果」批量提交
  data.selections = rows
}
const expand = async (row: any) => {
  // 决定了永远只展开一个
  data.expands = data.expands.includes(row.orderId) ? [] : [row.orderId]

  // 条件成立说明是折叠操作：清空预约列表
  if (!data.expands.length) {
    data.appointment = []
    return
  }

  // 执行到这里说明是展开操作，发送ajax请求加载数据
  try {
    const response = await axios.get('/api/mis/appointment', {
      params: { orderId: row.orderId },
      headers: { satoken: localStorage.getItem('token') },
    })
    if (response.data.code === 200) {
      const statusMap: Record<string, string> = {
        '1': '未签到',
        '2': '已签到',
        '3': '已完成',
        '4': '已取消',
      }
      const list = response.data.data?.result || []
      for (const one of list) {
        one.status = statusMap[String(one.status)]
      }
      data.appointment = list
    } else {
      ElMessage.error(response.data.msg || '预约记录加载失败')
      data.appointment = []
    }
  } catch (error) {
    console.error('加载预约记录失败:', error)
    data.appointment = []
  }
}
// 只有「未付款」「已关闭」的订单才可能被同步成已付款：其余状态后端 updatePayment
// 的 order_status in (1,2) 守卫会挡掉，提前禁选避免用户勾了却提示「状态未变更」。
// 注意此处 orderStatus 已在 loadPageList 中映射为中文文案，不能写数字。
const selectable = (row: any) => {
  return row.orderStatus === '未付款' || row.orderStatus === '已关闭'
}
// 跳转商品快照预览页。mode=mis 走 /api/front/goods/mis/snapshot，服务端不做客户归属校验，
// 方便客服在后台查看任意订单当时的商品内容。
const viewHandle = (snapshotId: string) => {
  if (!snapshotId) {
    ElMessage.warning('该订单没有关联商品快照')
    return
  }
  router.push({
    name: 'FrontGoodsSnapshot',
    params: {
      id: snapshotId,
      mode: 'mis',
    },
  })
}
const updateHandle = async (outTradeNo: string) => {
  try {
    await ElMessageBox.confirm('你确定要执行线下退款吗?', '提示信息', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    // 用户点了取消，不需要提示失败
    return
  }

  try {
    // 后端是 @RequestBody + @Valid，必须发 JSON body 并带上订单号。
    // 原来写 axios.post(url, null, ...) 会发出 application/x-www-form-urlencoded 的空体，
    // 直接被 Spring 判成 415 Content-Type not supported。
    const response = await axios.post(
      '/api/mis/order/refund/offline',
      { outTradeNo },
      {
        headers: { satoken: localStorage.getItem('token') },
      },
    )

    if (response.data.code === 200) {
      ElMessageBox.alert('订单退款成功', '提示信息', {
        confirmButtonText: '确定',
        callback: () => loadPageList(),
      })
    } else {
      ElMessage.error(response.data.msg || '退款失败')
    }
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.msg || '退款失败')
  }
}

const sizeChangeHandle = (pageSize: number) => {
  data.pageSize = pageSize
  data.pageIndex = 1
  loadPageList()
}
const currentChangeHandle = (pageNo: number) => {
  data.pageIndex = pageNo
  loadPageList()
}

const deleteHandle = async (orderId: number) => {
  try {
    await ElMessageBox.confirm('确认删除订单吗？', '删除确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    const respones = await axios.delete(`/api/mis/order/${orderId}`, {
      headers: { satoken: localStorage.getItem('token') },
    })

    if (respones.data.code === 200) {
      ElMessage.success({
        message: '删除成功',
        duration: 1200,
        onClose: () => loadPageList(),
      })
    } else {
      ElMessage.error({
        message: '删除失败',
        duration: 1200,
      })
    }
  } catch (error) {
    if (error != 'cancel') {
      ElMessage.error({
        message: '删除失败',
        duration: 1200,
      })
    }
  }
}

const checkPaymentResultHandle = async () => {
  // 后端按商户订单号逐条向支付渠道查单，必须先在列表里勾选
  if (!data.selections.length) {
    ElMessage.warning('请先勾选要同步的订单')
    return
  }

  const outTradeNos = data.selections
    .map((row: any) => row.outTradeNo)
    .filter((one: string) => !!one)
  if (!outTradeNos.length) {
    ElMessage.warning('选中的订单缺少订单号')
    return
  }

  data.loading = true
  try {
    const response = await axios.post(
      '/api/mis/order/sync-results',
      { outTradeNos },
      { headers: { satoken: localStorage.getItem('token') } }
    )

    if (response.data.code === 200) {
      // rows 是真正被更新的记录数：微信侧未付款的订单查单后不会变动，所以可能小于勾选数
      const rows = response.data.data?.rows ?? 0
      if (rows > 0) {
        ElMessage.success(`同步成功，已更新 ${rows} 条订单`)
      } else {
        ElMessage.warning('所选订单在支付渠道均未查到付款记录，状态未变更')
      }
      data.selections = []
      await loadPageList()
    } else {
      ElMessage.error(response.data.msg || '同步付款结果失败')
    }
  } catch (error) {
    console.error('同步付款结果失败:', error)
    ElMessage.error('网络异常，稍后再试')
  } finally {
    data.loading = false
  }
}
</script>

<style lang="less" scoped>
@import url('order.less');
</style>
