<template>
  <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
    <el-form-item prop="keyword">
      <el-input
        v-model="dataForm.keyword"
        placeholder="套餐标题 / 订单编号"
        size="default"
        class="keyword"
        maxlength="32"
        clearable
      />
    </el-form-item>
    <el-form-item>
      <el-button size="default" type="primary" :icon="Search" @click="searchHandle()"
        >查询</el-button
      >
    </el-form-item>
    <el-form-item class="mold">
      <el-radio-group v-model="dataForm.statusLabel" size="default" @change="searchHandle()">
        <el-radio-button label="全部"></el-radio-button>
        <el-radio-button label="未付款"></el-radio-button>
        <el-radio-button label="已付款"></el-radio-button>
      </el-radio-group>
    </el-form-item>
  </el-form>
  <div class="order-list" v-show="!empty">
    <div class="order" v-for="one in data.dataList">
      <div class="header">
        <div class="datetime">{{ one.createTime }}</div>
        <div class="uuid">
          订单号：
          <span>{{ one.outTradeNo }}</span>
        </div>
        <div class="detail" @click="searchDetailHandle(one.snapshotId)">查看商品详情</div>
      </div>
      <div class="content">
        <img :src="one.goodsImage" class="image" />
        <div class="info">
          <h4>{{ one.goodsTitle }}</h4>
          <p>{{ one.goodsDescription }}</p>
        </div>
        <div class="price">
          <span class="label">套餐单价</span>
          <span class="value">￥{{ one.goodsPrice }}</span>
        </div>
        <div class="number">
          <span class="label">购买数量</span>
          <span class="value">×{{ one.quantity }}</span>
        </div>
        <div class="amount">
          <span class="label">合计</span>
          <span class="value">￥{{ one.totalAmount }}</span>
        </div>
        <div class="status">
          <span class="label">状态</span>
          <span class="value">{{ one.orderStatus }}</span>
        </div>
        <div class="operate">
          <el-button
            v-if="one.orderStatus == '未付款'"
            type="primary"
            :disabled="one.disabled"
            @click="paymentHandle(one.outTradeNo)"
          >
            付款
          </el-button>
          <el-button
            v-if="one.orderStatus == '未付款'"
            type="danger"
            @click="closeOrderHandle(one.id)"
          >
            取消订单
          </el-button>
          <el-button
            v-if="['已付款', '已预约'].includes(one.orderStatus)"
            type="primary"
            :disabled="one.appointCount == one.quantity"
            @click="appointHandle(one.id, one.quantity, one.appointCount)"
          >
            预约体检
          </el-button>
          <el-button v-if="one.orderStatus == '已完成'">获取发票</el-button>
          <el-button
            v-if="one.orderStatus == '已付款'"
            type="danger"
            :disabled="one.appointCount > 0"
            :title="one.appointCount > 0 ? '该订单已预约体检，不能退款' : ''"
            @click="refundHandle(one.id)"
          >
            退款
          </el-button>
        </div>
      </div>
    </div>
    <el-pagination
      @size-change="sizeChangeHandle"
      @current-change="currentChangeHandle"
      :current-page="data.pageIndex"
      :page-sizes="[10, 20, 50]"
      :page-size="data.pageSize"
      :total="data.totalCount"
      layout="total, sizes, prev, pager, next, jumper"
    ></el-pagination>
  </div>
  <div class="empty" v-show="empty">
    <el-empty :image-size="200" />
  </div>

  <!-- 未付款订单重新支付弹窗 -->
  <el-dialog
    title="订单支付"
    :close-on-click-modal="false"
    v-model="dialog.visible"
    width="305px"
    center
    @closed="stopPayPolling"
  >
    <img :src="dialog.qrCode" class="qrCode" v-if="!dialog.result" />
    <div class="pay-amount" v-if="!dialog.result && dialog.totalAmount">
      应付金额：¥{{ dialog.totalAmount }}
    </div>

    <div v-if="dialog.result" class="pay-success">
      <el-result icon="success" title="支付成功" subTitle="订单状态已更新"></el-result>
    </div>

    <div class="pay-tip" v-if="!dialog.result">支付完成后订单会自动更新为「已付款」</div>

    <div class="dialog-footer-style">
      <el-button size="default" v-if="!dialog.result" @click="dialog.visible = false">
        取消支付
      </el-button>
      <el-button
        type="primary"
        size="default"
        v-if="!dialog.result && dialog.payMode === 'mock'"
        :loading="dialog.paying"
        @click="mockPay"
      >
        模拟支付成功
      </el-button>
      <el-button type="primary" size="default" v-if="!dialog.result" @click="checkPaid">
        我已支付
      </el-button>
      <el-button type="primary" size="default" v-if="dialog.result" @click="dialog.visible = false">
        关闭窗口
      </el-button>
    </div>
  </el-dialog>

  <!-- 体检预约弹窗 -->
  <el-dialog
    title="体检预约"
    :close-on-click-modal="false"
    v-model="appointDialog.visible"
    width="550px"
  >
    <el-form
      :model="appointDialog.dataForm"
      ref="dialogForm"
      :rules="appointDialog.dataRule"
      label-width="80px"
    >
      <fieldset class="appointment">
        <legend>
          <h4>我的预约</h4>
        </legend>
        <el-form-item label="预约日期" prop="appointmentDate">
          <el-date-picker
            v-model="appointDialog.dataForm.appointmentDate"
            type="date"
            placeholder="选择日期"
            size="default"
            :editable="false"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            :disabled-date="disabledDate"
          />
          <span class="desc">提示：不可预约今日</span>
        </el-form-item>
        <el-form-item label="体检人" prop="patientName">
          <el-input
            v-model="appointDialog.dataForm.patientName"
            size="default"
            placeholder="输入姓名"
            maxlength="10"
            clearable
          />
        </el-form-item>
        <el-form-item label="身份证号" prop="idCardNo">
          <el-input
            v-model="appointDialog.dataForm.idCardNo"
            size="default"
            placeholder="输入身份证号"
            maxlength="18"
            clearable
          />
        </el-form-item>
        <el-form-item label="电话号码" prop="phone">
          <el-input
            v-model="appointDialog.dataForm.phone"
            size="default"
            placeholder="输入电话号码"
            maxlength="11"
            clearable
          />
        </el-form-item>
        <el-form-item label="邮寄地址" prop="address">
          <el-input
            v-model="appointDialog.dataForm.address"
            size="default"
            placeholder="输入接收体检报告的邮寄地址"
            maxlength="100"
            clearable
          />
        </el-form-item>
        <el-form-item label="公司名称" prop="company">
          <el-input
            v-model="appointDialog.dataForm.company"
            size="default"
            placeholder="输入公司名称"
            maxlength="100"
            clearable
          />
        </el-form-item>
      </fieldset>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button size="default" @click="appointDialog.visible = false">取消</el-button>
        <el-button type="primary" size="default" @click="dataFormSubmit">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script lang="ts" setup>
import { Search } from '@element-plus/icons-vue'
import { inject, nextTick, onUnmounted, reactive, ref } from 'vue'

import router from '@/router'
import axios from 'axios'
import isBetween from 'dayjs/plugin/isBetween'
import { dayjs, ElMessage, ElMessageBox } from 'element-plus'
dayjs.extend(isBetween)

let empty = ref(false)

interface Order {
  createTime: string
  outTradeNo: string
  snapshotId: string
  goodsImage: string
  goodsTitle: string
  goodsDescription: string
  goodsPrice: number
  quantity: number
  totalAmount: number
  orderStatus: string
  disabled: boolean
  appointCount: number
  id: number
}
interface Data {
  dataList: Order[]
  pageIndex: number
  pageSize: number
  totalCount: number
  loading: boolean
}
const data: Data = reactive({
  dataList: [],
  pageIndex: 1,
  pageSize: 10,
  totalCount: 0,
  loading: false,
})

const dataForm = reactive<{
  keyword: string | null
  statusLabel: string
  status: number | null
}>({
  keyword: null,
  statusLabel: '全部',
  status: null,
})

const dataRule = reactive({
  keyword: [
    {
      required: false,
      pattern: '^[a-zA-Z0-9\u4e00-\u9fa5]{1,32}$',
      message: '关键字内容不正确',
    },
  ],
})

const minioUrl = inject('minioUrl')

/* ---------------- 体检预约弹窗 ---------------- */
interface AppointForm {
  orderId: number | null
  appointmentDate: string | null
  patientName: string | null
  idCardNo: string | null
  phone: string | null
  address: string | null
  company: string | null
}
interface AppointDialog {
  visible: boolean
  dataForm: AppointForm
  dataRule: Record<string, any>
}
const appointDialog: AppointDialog = reactive({
  visible: false,
  dataForm: {
    orderId: null,
    appointmentDate: null,
    patientName: null,
    idCardNo: null,
    phone: null,
    address: null,
    company: null,
  },
  dataRule: {
    appointmentDate: [{ required: true, message: '日期不能为空' }],
    patientName: [
      { required: true, message: '姓名不能为空' },
      { pattern: '^[\u4e00-\u9fa5]{2,10}$', message: '姓名格式错误' },
    ],
    idCardNo: [
      { required: true, message: '身份证号不能为空' },
      { pattern: '^[0-9Xx]{18}$', message: '身份证号格式错误' },
    ],
    phone: [
      { required: true, message: '电话号码不能为空' },
      { pattern: '^1[1-9]\\d{9}$', message: '电话号码格式错误' },
    ],
    address: [
      { required: true, message: '邮寄地址不能为空' },
      {
        pattern: '^[0-9A-Za-z\u4e00-\u9fa5\\-_#]{10,100}$',
        message: '邮寄地址格式错误',
      },
    ],
    company: [
      {
        required: false,
        pattern: '^[0-9A-Za-z\u4e00-\u9fa5\\-_#]{2,100}$',
        message: '公司名称不正确',
      },
    ],
  },
})

const dialogForm = ref();
const appointHandle = async (
  orderId: any,
  quantity: number,
  appointCount: number,
) => {
  if (appointCount === 0) { // 如果是第一次预约，需要用户确认（因为预约后不可退款）
    try {
      await ElMessageBox.confirm(
        "预约成功后不支持退款，确定要预约吗？",
        "确认信息",
        {
          confirmButtonText: "确认",
          cancelButtonText: "取消",
        },
      );
    } catch {
      return;
    }
  }
  appointDialog.visible = true;
  appointDialog.dataForm.orderId = orderId;
  await nextTick();
  dialogForm.value.resetFields();
};

// el-date-picker 的回调参数是 Date，笔记里写成 string；dayjs 两者都能转，这里用 Date 过类型检查
const disabledDate = (date: Date) => {
  //只能预约未来60天的体检
  let ok = dayjs(date).isBetween(dayjs(), dayjs().add(61, 'day'))
  return !ok
}

const dataFormSubmit = async () => {
  try {
    await dialogForm.value.validate();

    await ElMessageBox.confirm("确认提交预约信息吗？", "提示", {
      confirmButtonText: "确认",
      cancelButtonText: "取消",
      type: "warning",
    });

    const response = await axios.post(
      "/api/front/appointment",
      {
        orderId: appointDialog.dataForm.orderId,
        appointmentDate: appointDialog.dataForm.appointmentDate,
        patientName: appointDialog.dataForm.patientName,
        idCardNo: appointDialog.dataForm.idCardNo,
        phone: appointDialog.dataForm.phone,
        address: appointDialog.dataForm.address,
        company: appointDialog.dataForm.company || "",
      },
      {
        headers: {
          satoken: localStorage.getItem("token"),
        },
      },
    );

    if (response.data.code === 200) {
      appointDialog.visible = false;
      ElMessage.success({
        message: "预约成功",
        duration: 1200,
        onClose: () => loadPageList(),
      });
    } else {
      ElMessage.error(response.data.data.result || "预约失败");
    }
  } catch (error) {
    if (error === "cancel") return;
    console.error("提交预约失败:", error);
    ElMessage.error("预约失败，请稍后重试");
  }
};

const loadPageList = async () => {
  // 显示加载进度条
  data.loading = true

  try {
    // 根据用户的选择，设置订单状态值
    if (dataForm.statusLabel === '全部') {
      dataForm.status = null
    } else if (dataForm.statusLabel === '未付款') {
      dataForm.status = 1
    } else {
      dataForm.status = 3
    }

    // 发送ajax请求
    const response = await axios.get('/api/front/order/list', {
      params: {
        keyword: dataForm.keyword,
        orderStatus: dataForm.status,
        pageNo: data.pageIndex,
        pageSize: data.pageSize,
      },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    const pageResult = response.data.data?.result

    const statusEnum: Record<string, string> = {
      '1': '未付款',
      '2': '已关闭',
      '3': '已付款',
      '4': '已退款',
      '5': '已预约',
      '6': '已完成',
    }

    const list = pageResult.records || []
    for (let one of list) {
      one.goodsImage = `${minioUrl}/${one.goodsImage}`
      one.orderStatus = statusEnum[one.orderStatus + '']
    }

    data.dataList = list
    data.totalCount = pageResult.total || 0
    empty.value = list.length === 0
  } catch (error) {
    console.error('加载订单列表失败:', error)
    ElMessage.error('网络异常，请稍后再试')
  } finally {
    data.loading = false
  }
}

loadPageList()

const form = ref();

const searchHandle = async () => {
  try {
    await form.value.validate()
    // 重置页码并加载数据
    data.pageIndex = 1
    loadPageList()
  } catch {
    // 验证失败，不做任何操作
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

const refundHandle = async (id: number) => {
  try {
    await ElMessageBox.confirm('退款后金额原路退回，且不可撤销，确定要申请退款吗？', '申请退款', {
      confirmButtonText: '确定退款',
      cancelButtonText: '再想想',
      type: 'warning',
    })
  } catch {
    // 用户点了取消
    return
  }

  try {
    const response = await axios.put(
      '/api/front/order/refund',
      { orderId: id },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )
    if (response.data.code !== 200) {
      ElMessage.error(response.data.msg || '退款申请失败')
      return
    }
    ElMessage.success('退款申请已提交，请稍后查看到账情况')
    loadPageList()
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.msg || '网络异常，请稍后再试')
  }
}
interface PayDialog {
  visible: boolean
  result: boolean
  qrCode?: string
  outTradeNo: string
  totalAmount: number
  payMode: string
  paying: boolean
}

const dialog = reactive<PayDialog>({
  visible: false,
  result: false,
  qrCode: undefined,
  outTradeNo: '',
  totalAmount: 0,
  payMode: 'mock',
  paying: false,
})

// 支付结果轮询定时器（WebSocket 推送之外的兜底）
let payTimer: number | undefined

const stopPayPolling = () => {
  if (payTimer !== undefined) {
    window.clearInterval(payTimer)
    payTimer = undefined
  }
}

const checkPaid = async () => {
  if (!dialog.outTradeNo || dialog.result) return
  try {
    const response = await axios.get('/api/front/order/payment-result', {
      params: { outTradeNo: dialog.outTradeNo },
      headers: { satoken: localStorage.getItem('token') },
    })
    const payResult = response.data?.data?.payResult
    if (payResult?.paid) {
      dialog.result = true
      stopPayPolling()
      ElMessage.success('支付成功，订单状态已更新')
      loadPageList()
    }
  } catch {
    // 轮询失败不打扰用户，等下一轮再查
  }
}

const startPayPolling = () => {
  stopPayPolling()
  payTimer = window.setInterval(checkPaid, 3000)
}

// 未付款订单重新发起支付：拿二维码 + 打开弹窗 + 轮询结果
const paymentHandle = async (no: string) => {
  if (!no) return
  try {
    const response = await axios.get('/api/front/order/pay', {
      params: { outTradeNo: no },
      headers: { satoken: localStorage.getItem('token') },
    })
    if (response.data.code !== 200) {
      ElMessage.error(response.data.msg || '发起支付失败')
      return
    }
    const result = response.data.result
    dialog.outTradeNo = result.outTradeNo
    dialog.qrCode = result.qrCodeBase64
    dialog.totalAmount = result.totalAmount
    dialog.payMode = result.payMode
    dialog.result = false
    dialog.visible = true
    startPayPolling()
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.msg || '网络异常，请稍后再试')
  }
}

// mock 模式下一键完成支付（真实微信模式不会显示该按钮）
const mockPay = async () => {
  if (!dialog.outTradeNo) return
  dialog.paying = true
  try {
    const response = await axios.post(`/api/front/pay/mock/notify/${dialog.outTradeNo}`, null, {
      headers: { satoken: localStorage.getItem('token') },
    })
    if (response.data.code !== 200) {
      ElMessage.error(response.data.msg || '模拟支付失败')
      return
    }
    await checkPaid()
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.msg || '模拟支付失败，请稍后重试')
  } finally {
    dialog.paying = false
  }
}

// 客户主动关闭未支付订单
const closeOrderHandle = async (id: number) => {
  try {
    await ElMessageBox.confirm('关闭后该订单将无法继续支付，确定要取消订单吗？', '取消订单', {
      confirmButtonText: '确定关闭',
      cancelButtonText: '再想想',
      type: 'warning',
    })
  } catch {
    // 用户点了取消
    return
  }

  try {
    const response = await axios.put(
      '/api/front/order/close',
      { orderId: id },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )
    if (response.data.code !== 200) {
      ElMessage.error(response.data.msg || '关闭订单失败')
      return
    }
    ElMessage.success('订单已关闭')
    loadPageList()
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.msg || '网络异常，请稍后再试')
  }
}

onUnmounted(() => stopPayPolling())


// 跳转商品快照预览页。mode=front 表示业务端，页面会请求 /api/front/goods/snapshot，
// 后端用当前登录客户做归属校验，非本人订单的快照 id 会返回 403。
const searchDetailHandle = (snapshotId: string) => {
  if (!snapshotId) {
    ElMessage.warning('该订单没有关联商品快照')
    return
  }
  router.push({
    name: 'FrontGoodsSnapshot',
    params: {
      id: snapshotId,
      mode: 'front',
    },
  })
}
</script>

<style lang="less" scoped>
@import url('order_list.less');
</style>
