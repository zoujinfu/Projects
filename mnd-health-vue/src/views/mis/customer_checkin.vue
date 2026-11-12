<template>
  <div v-if="isAuth(['ROOT', 'APPOINTMENT:SELECT'])">
    <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
      <el-form-item>
        <el-date-picker
          v-model="dataForm.appointmentDate"
          type="date"
          placeholder="选择日期"
          :editable="false"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
          :clearable="false"
        />
      </el-form-item>
      <el-form-item prop="patientName">
        <el-input
          v-model="dataForm.patientName"
          placeholder="姓名"
          maxlength="10"
          class="input"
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
      <el-form-item>
        <el-button type="primary" @click="searchHandle()">查询</el-button>
        <el-button type="success" @click="checkinHandle()">体检签到</el-button>
        <el-button type="danger" @click="finishHandle()">完成体检</el-button>
      </el-form-item>
      <el-form-item class="mold">
        <el-radio-group v-model="dataForm.statusLabel" @change="searchHandle()">
          <el-radio-button label="全部"></el-radio-button>
          <el-radio-button label="未签到"></el-radio-button>
          <el-radio-button label="已签到"></el-radio-button>
          <el-radio-button label="已结束"></el-radio-button>
          <el-radio-button label="已关闭"></el-radio-button>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <el-table
      :data="data.dataList"
      :header-cell-style="{ background: '#f5f7fa' }"
      border
      v-loading="data.loading"
      @selection-change="selectionChangeHandle"
    >
      <el-table-column
        type="selection"
        :selectable="selectable"
        header-align="center"
        align="center"
        width="50"
        fixed
      />
      <el-table-column
        type="index"
        header-align="center"
        align="center"
        width="120"
        label="序号"
        fixed
      >
        <template #default="scope">
          <span>{{ (data.pageIndex - 1) * data.pageSize + scope.$index + 1 }}</span>
        </template>
      </el-table-column>
      <el-table-column
        prop="patientName"
        header-align="center"
        align="center"
        label="姓名"
        width="200"
        fixed
      />
      <el-table-column
        prop="gender"
        header-align="center"
        align="center"
        label="性别"
        width="100"
      />
      <el-table-column prop="age" header-align="center" align="center" label="年龄" width="100" />
      <el-table-column
        prop="phone"
        header-align="center"
        align="center"
        label="联系电话"
        width="150"
      />
      <el-table-column
        prop="idCardNo"
        header-align="center"
        align="center"
        label="身份证号"
        width="190"
      />
      <el-table-column
        prop="company"
        header-align="center"
        align="center"
        label="公司名称"
        width="200"
      />
      <el-table-column
        prop="goodsTitle"
        header-align="center"
        align="center"
        label="体检套餐"
        min-width="200"
      />
      <el-table-column
        prop="status"
        header-align="center"
        align="center"
        label="状态"
        width="120"
      />
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button
            type="text"
            :disabled="!isAuth(['ROOT', 'APPOINTMENT:SELECT'])"
            @click="guidanceHandle(scope.row.id)"
          >
            导引单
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
    <el-dialog
      title="体检签到"
      v-if="isAuth(['ROOT', 'APPOINTMENT:UPDATE'])"
      :close-on-click-modal="false"
      v-model="checkinDialog.visible"
      width="500px"
      :before-close="closeHandle"
    >
      <div class="card-info">
        <div class="left">
          <el-form :model="checkinDialog.dataForm" ref="dialogForm" label-width="60px">
            <el-form-item label="姓名">
              <el-input v-model="checkinDialog.dataForm.name" disabled />
            </el-form-item>
            <el-form-item label="性别">
              <el-input v-model="checkinDialog.dataForm.sex" disabled />
            </el-form-item>
            <el-form-item label="身份证">
              <el-input v-model="checkinDialog.dataForm.pid" disabled />
            </el-form-item>
          </el-form>
        </div>
        <div class="right">
          <!-- 这两个控件是排他的，通过photo_1的状态来决定显示谁。-->
          <img
            :src="checkinDialog.dataForm.photo_1"
            class="photo"
            v-if="checkinDialog.dataForm.photo_1 != null"
          />
          <div class="empty" v-if="checkinDialog.dataForm.photo_1 == null">
            <el-icon :size="60" class="icon"><Avatar /></el-icon>
          </div>
        </div>
      </div>

      <!-- 
  控件排他显示实现原理：
  通过 v-show 控制三个视觉元素的显隐，确保同一时间只有一个元素可见
  showEmpty: 显示操作指引
  showVideo: 显示摄像头实时画面  
  showPhoto: 显示拍摄的照片
  这三个状态在业务逻辑中互斥，实现排他效果
  -->
      <div class="photo-container">
        <!-- 初始状态：显示操作指引 -->
        <div class="empty" v-show="checkinDialog.showEmpty">
          <SvgIcon name="camera" class="camera" />
          <ol>
            <li>完成体检人身份证刷卡验证后，系统将自动启用摄像头进行人脸采集。</li>
            <li>拍摄画面中须确保仅包含单一人脸特征，如检测到多张人脸将触发系统告警。</li>
            <li>要求采集正面免冠人脸图像，禁止佩戴墨镜、口罩等影响面部识别的遮挡物。</li>
          </ol>
        </div>

        <!-- 拍照状态：显示摄像头实时画面 -->
        <!--video标签：HTML5原生视频播放元素，用于在网页中嵌入和播放视频内容或显示摄像头实时流。-->
        <video id="video" autoplay v-show="checkinDialog.showVideo"></video>

        <!-- 完成状态：显示拍摄的照片 -->
        <!--canvas标签：HTML5原生画布元素，提供JavaScript绘图API，用于在网页上动态生成和操作图像图形-->
        <canvas id="photo" width="460" height="345" v-show="checkinDialog.showPhoto"> </canvas>
      </div>

      <template #footer>
        <span class="dialog-footer">
          <!-- 
          按钮状态控制：
          - 拍照按钮在showEmpty时为禁用状态（需要先刷身份证）
          - 签到按钮需要pid和photo_2同时存在才可用
          通过disabled属性实现功能逻辑的排他控制
          -->
          <el-button
            type="primary"
            :icon="checkinDialog.btnIcon"
            :disabled="checkinDialog.showEmpty"
            @click="takePhotoHandle"
          >
            {{ checkinDialog.btnText }}
          </el-button>
          <el-button @click="closeHandle">取消</el-button>
          <el-button
            type="success"
            :disabled="checkinDialog.dataForm.pid == null || checkinDialog.dataForm.photo_2 == null"
            @click="dataFormSubmit"
          >
            签到
          </el-button>
        </span>
      </template>
    </el-dialog>
    <el-dialog
      title="体检导引单"
      v-if="isAuth(['ROOT', 'APPOINTMENT:SELECT'])"
      v-model="guidanceDialog.visible"
      width="800px"
    >
      <div class="guidance" id="pdfDom" :name="guidanceDialog.name">
        <h2 class="title">美年大健康体检导引单</h2>
        <div class="summary">
          <table class="base-info">
            <tr>
              <td class="label">姓名:</td>
              <td class="value">{{ guidanceDialog.name }}</td>
              <td class="label">性别:</td>
              <td class="value">{{ guidanceDialog.sex }}</td>
              <td class="label">年龄:</td>
              <td class="value">{{ guidanceDialog.age }}</td>
            </tr>
            <tr>
              <td class="label">身份证:</td>
              <td class="value">{{ guidanceDialog.pid }}</td>
              <td class="label">电话:</td>
              <td class="value">{{ guidanceDialog.tel }}</td>
              <td class="label">日期:</td>
              <td class="value">{{ guidanceDialog.date }}</td>
            </tr>
            <tr>
              <td class="label">公司:</td>
              <td colspan="5" class="value">
                {{ guidanceDialog.company }}
              </td>
            </tr>
          </table>
          <!-- 以体检流水号做二维码 -->
          <img class="qrcode" :src="guidanceDialog.qrCodeBase64" />
        </div>
        <table class="checkup">
          <tr>
            <th>序号</th>
            <th align="left">检查地点</th>
            <th align="left">检查项目</th>
            <th>体检医生</th>
          </tr>
          <tr v-for="(one, index) in guidanceDialog.checkup">
            <td align="center">{{ index + 1 }}</td>
            <td>{{ one.place }}</td>
            <td>{{ one.name }}</td>
            <td></td>
          </tr>
        </table>
        <div class="desc">
          <p>
            请注意：体检结束10天后，即可在美年大健康网站（http://www.meinianhealth.com）查询到您的体检报告。之后的5个工作日之内，您将收到本体检中心邮寄的体检报告，请留意查收！
          </p>
          <ul>
            <li>
              <el-icon><PhoneFilled /></el-icon>
              <span>体检咨询：010-12345678</span>
            </li>
            <li>
              <el-icon><PhoneFilled /></el-icon>
              <span>体检咨询：010-12345679</span>
            </li>
            <li>
              <el-icon><PhoneFilled /></el-icon>
              <span>体检咨询：010-12345670</span>
            </li>
          </ul>
        </div>
      </div>
      <div class="operate">
        <el-button type="primary" size="large" :icon="Document" @click="getPdf()">
          下载导引单
        </el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script lang="ts" setup>
import { reactive, ref, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox, ElNotification } from 'element-plus'
import { Camera, RefreshRight, Document, Avatar } from '@element-plus/icons-vue'
import router from '../../router/index'
import axios from 'axios'
import { dayjs } from 'element-plus'
import isBetween from 'dayjs/plugin/isBetween'
import { isAuth } from '@/utils/auth'
import { getPdf as exportPdf } from '@/utils/pdf'

dayjs.extend(isBetween)

const dataForm = reactive<{
  patientName: string | null
  phone: string | null
  appointmentDate: string
  statusLabel: string
  status: number | null
}>({
  patientName: null,
  phone: null,
  appointmentDate: dayjs().format('YYYY-MM-DD'),
  statusLabel: '全部',
  status: null,
})

const dataRule = reactive({
  patientName: [{ pattern: '^[\u4e00-\u9fa5]{1,10}$', message: '姓名格式错误' }],
  phone: [{ pattern: '^1[1-9]\\d{9}$', message: '电话号码格式错误' }],
})

const data = reactive({
  dataList: [],
  pageIndex: 1,
  pageSize: 10,
  totalCount: 0,
  loading: false,
  selections: [],
})

const loadPageList = async () => {
  data.loading = true
  try {
    const statusLabelMap: Record<string, null | number> = {
      全部: null,
      未签到: 1,
      已签到: 2,
      已结束: 3,
      已关闭: 4,
    }
    dataForm.status = statusLabelMap[dataForm.statusLabel] ?? null
    const response = await axios.get('/api/mis/appointment/list', {
      params: {
        patientName: dataForm.patientName,
        phone: dataForm.phone,
        appointmentDate: dataForm.appointmentDate,
        status: dataForm.status,
        pageNo: data.pageIndex,
        pageSize: data.pageSize,
      },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })
    if (response.data.code === 200) {
      const { records, total } = response.data.data.pageResult
      let statusMap: Record<string, string> = {
        '1': '未签到',
        '2': '已签到',
        '3': '已结束',
        '4': '已关闭',
      }
      for (let one of records) {
        one.status = statusMap[String(one.status)]
      }
      data.dataList = records
      data.totalCount = total
    } else {
      ElMessage.error(response.data.msg || '加载失败')
    }
  } catch (error) {
    console.error('加载预约列表失败:', error)
    ElMessage.error('网络异常，请稍后重试')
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
// 签到弹窗（后端 /checkin 接口在笔记 09 后续小节实现，dataFormSubmit 留待接入）
const checkinDialog = reactive<{
  visible: boolean
  btnText: string
  btnIcon: any
  showEmpty: boolean
  showVideo: boolean
  showPhoto: boolean
  streamTrack: any
  dataForm: {
    name: string | null
    sex: string | null
    pid: string | null
    photo_1: string | null
    photo_2: string | null
  }
}>({
  visible: false,
  btnText: '拍照',
  btnIcon: Camera,
  showEmpty: true,
  showVideo: false,
  showPhoto: false,
  streamTrack: null,
  dataForm: {
    name: null,
    sex: null,
    pid: null,
    photo_1: null,
    photo_2: null,
  },
})

const checkinHandle = () => {
  const today = dayjs().format('YYYY-MM-DD')
  if (today !== dataForm.appointmentDate) {
    ElMessage.warning({
      message: `请将日期改为${today}`,
      duration: 1200,
    })
  } else {
    checkinDialog.dataForm.name = null
    checkinDialog.dataForm.sex = null
    checkinDialog.dataForm.pid = null
    checkinDialog.dataForm.photo_1 = null
    checkinDialog.dataForm.photo_2 = null
    checkinDialog.showEmpty = true
    checkinDialog.showVideo = false
    checkinDialog.showPhoto = false
    checkinDialog.visible = true
  }
}

/*
 * 鱼住科技的读卡器推送过来的数据是先经过base16编码，再进行base64编码，然后推送过来。
 * 我们接收到推送的数据后，要先经过base64解码，再经过base16解码，最终才能拿到原始的内容。
 * base64的解码函数JS内置就有：window.atob() 函数
 * base16的解码函数没有，以下这个函数就是base16的解码函数，从鱼住的index.js文件中拷贝过来的。
 */
function hex2a(hex: string) {
  let str_list = ''
  for (let i = 0; i < hex.length && hex.substr(i, 2) !== '00'; i += 2) {
    const a = hex.charCodeAt(i)
    const b = hex.charCodeAt(i + 1)
    const c = b * 256 + a
    str_list += String.fromCharCode(c)
  }

  return str_list.toString()
}

/*
 * 该函数用于把YYYYMMDD格式的日期字符串转换成YYYY-MM-DD格式
 * 这个函数也是从index.js文件中拷贝的
 */
function parseDateString(str: string, deco: string, zero: boolean) {
  let year = str.substr(0, 4)
  let month = str.substr(4, 2)
  let date = str.substr(6)
  if (zero) {
    // 如果zero为true则去掉月和日的前导0
    month = month.substr(0, 1) === '0' ? month.substr(1) : month
    date = date.substr(0, 1) === '0' ? date.substr(1) : date
  }
  return `${year}${deco}${month}${deco}${date}`
}

// 开启摄像头的函数
const startCamera = () => {
  // 1. 获取页面中的video元素，用于显示摄像头画面
  const video = document.querySelector('#video') as HTMLVideoElement

  // 2. 检测浏览器是否支持摄像头API（标准API或各浏览器前缀API）
  //    mediaDevices: 标准API  | webkitGetUserMedia: 旧版Chrome/Safari  | mozGetUserMedia: 旧版Firefox
  const mediaDevices =
    navigator.mediaDevices ||
    (navigator as any).webkitGetUserMedia ||
    (navigator as any).mozGetUserMedia

  // 3. 浏览器不支持摄像头，提示错误并返回
  if (!mediaDevices) {
    ElMessage.error('当前浏览器不支持摄像头')
    return
  }

  // 4. 调用浏览器摄像头API，获取视频流
  //    video: true 表示获取视频，audio: false 表示不获取音频
  navigator.mediaDevices
    .getUserMedia({ video: true, audio: false })
    .then((stream) => {
      // 5. 将获取到的视频流绑定到video元素，显示摄像头画面
      video.srcObject = stream

      // 6. 保存视频流轨道，便于关闭弹窗时释放摄像头资源
      checkinDialog.streamTrack = stream.getTracks()[0]

      // 7. 视频元数据加载完成后触发，开始播放
      video.onloadedmetadata = () => {
        video.play() // 开始播放摄像头画面

        // 8. 切换UI显示状态：隐藏空状态和照片，显示摄像头画面
        checkinDialog.showEmpty = false
        checkinDialog.showPhoto = false
        checkinDialog.showVideo = true
      }
    })
    .catch(() => {
      // 9. 用户拒绝授权或摄像头不可用等错误
      ElMessage.error('开启摄像头失败，请检查摄像头权限')
    })
}

// 浏览器是 WebSocket 客户端。读卡器是WebSocket服务器。
// 以下代码功能：连接本地读卡器服务，接收并解析身份证信息，并调用后端核验今日预约。

/*
 * 联调开关：身份证读卡器（鱼住未来科技）的 SDK 工具包只支持 Windows，
 * 在 Linux/Mac 上开发时拿不到真实读卡数据。把 MOCK_CARD 置为 true，
 * 弹窗打开后会跳过读卡器、直接用下面的假数据走「核验今日预约 → 开摄像头」，
 * 等价于刷了一次卡。接了读卡器后必须改回 false（false 时真实解析逻辑完全不变）。
 *
 * 后端按「身份证号 + 姓名 + 性别」三要素匹配当天的预约记录，
 * 所以这里的值必须和 med_exam_appointment 里当天那条预约一致才能核验成功。
 */
const MOCK_CARD = false
const MOCK_CARD_INFO = {
  name: '张三',
  sex: '男',
  pid: '110105199001011234',
  birthday: '1990-01-01',
  // 证件照：留空则弹窗显示默认头像占位，不影响核验
  image: '' as string,
}

// WebSocket 服务器地址（本地读卡器服务）
const webUrl = 'ws://127.0.0.1:30004/ws'
// 创建 WebSocket 连接实例
let ws: WebSocket | null = null
if (!MOCK_CARD) {
  ws = new WebSocket(webUrl)
}

// WebSocket 连接建立成功回调
if (ws)
  ws.onopen = function () {
    console.log('身份读取WebSocket已连接')
  }

// WebSocket 连接关闭回调
if (ws)
  ws.onclose = function () {
    console.log('身份读取WebSocket已关闭')
  }

/**
 * 调用后端核验体检人今日是否有预约，核验通过则开启摄像头。
 * @param name 姓名  @param sex 性别  @param pid 身份证号  @param image 证件照（可为空串）
 */
const verifyAppointmentAndStartCamera = async (
  name: string,
  sex: string,
  pid: string,
  image: string
) => {
  try {
    const response = await axios.get('/api/mis/appointment/today/status', {
      params: {
        patientName: name,
        gender: sex,
        idCardNo: pid,
      },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })
    const result = response.data.data?.result
    switch (result) {
      case -1:
        ElMessage.warning('已经签到，无需重复签到')
        break

      case 1:
        Object.assign(checkinDialog.dataForm, {
          name: name,
          sex: sex,
          pid: pid,
          photo_1: image ? image : null,
        })
        // 开启摄像头
        startCamera()
        break

      default:
        ElMessage.error('该体检人未预约')
    }
  } catch (error) {
    console.error('查询预约状态失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}

// MOCK 模式下：弹窗一打开就用假数据完成核验，等价于「刷了一次卡」
if (MOCK_CARD) {
  watch(
    () => checkinDialog.visible,
    (visible) => {
      if (visible && checkinDialog.showEmpty) {
        const { name, sex, pid, image } = MOCK_CARD_INFO
        console.log('[MOCK] 模拟读卡结果:', name, sex, pid)
        verifyAppointmentAndStartCamera(name, sex, pid, image)
      }
    }
  )
}

// WebSocket 接收到消息回调（核心处理逻辑）
if (ws)
  ws.onmessage = async function (messageEvent) {
    // 业务逻辑判断：只有在登记对话框可见且为空时才处理读卡信息
    if (!checkinDialog.visible || !checkinDialog.showEmpty) {
      return
    }

    // 解析WebSocket消息为JSON对象
    // 消息格式由读卡器SDK协议定义
    const jsonObject = JSON.parse(messageEvent.data)

    // 判断读卡操作是否成功：Ret=0表示成功，其他值表示失败
    if (jsonObject.Ret == 0) {
      // 判断消息类型：10001=被动接收读卡结果，10000=主动读取身份证内容
      // 这里处理的是读卡器感应到身份证后自动推送的结果
      if (jsonObject.Cmd == 10001) {
        // 将推送过来的数据，通过base64解码
        const userParam = JSON.parse(window.atob(jsonObject.UserParam))

        // ========== 开始提取和解析身份证信息 ==========
        // 姓名处理：Base64解码 → base16解码 → 去除尾部空格
        // 注意：身份证姓名字段固定为15字符，尾部用空格填充
        const name = hex2a(window.atob(userParam.CardInfo.Name)).trim()
        const maskedName = name.length > 1 ? name.substring(0, 1) + '**' : name

        // 性别处理：1=男，其他=女
        const sex = hex2a(window.atob(userParam.CardInfo.Sex)) === '1' ? '男' : '女'

        // 身份证号码
        const pid = hex2a(window.atob(userParam.CardInfo.No))

        // 生日处理：格式转换（如：19920315 → 1992-03-15）
        const temp = hex2a(window.atob(userParam.CardInfo.Birthday))
        const birthday = parseDateString(temp, '-', true)

        // 照片处理：构建Base64图片URL，供img标签直接显示
        const image = 'data:image/jpg;base64,' + userParam.BmpInfo

        // 身份证有效期起始日
        const validityPeriodBegin = hex2a(window.atob(userParam.CardInfo.ValidityPeriodBegin))
        const expiryBegin = parseDateString(validityPeriodBegin, '-', true)

        // 身份证有效期截止日处理：可能是具体日期或"长期"
        const validityPeriodEnd = hex2a(window.atob(userParam.CardInfo.ValidityPeriodEnd)).trim()
        const expiryEnd =
          validityPeriodEnd !== '长期'
            ? parseDateString(validityPeriodEnd, '-', true)
            : validityPeriodEnd

        // 有效期检查：如果不是长期有效，检查是否在有效期内
        if (expiryEnd !== '长期') {
          // 使用dayjs检查当前时间是否在有效期内
          let valid = dayjs().isBetween(expiryBegin, expiryEnd)
          if (!valid) {
            // 身份证过期，显示错误提示
            ElMessage.error({
              message: '身份证已过期',
              duration: 1200,
            })
            return // 过期身份证不再进行后续处理
          }
          console.log('身份证有效期状态:', valid)
        }

        console.log(maskedName, sex, pid, birthday, image)

        // ========== 信息提取完成，调用后端核验今日预约 ==========
        verifyAppointmentAndStartCamera(name, sex, pid, image)
      }
    } else {
      // 读卡失败处理：输出错误信息
      console.log('websocket 协议调用失败，原因：' + jsonObject.ErrInfo)
    }
  }

// 拍照 / 重拍
const takePhotoHandle = () => {
  if (checkinDialog.btnText === '拍照') {
    // 拍照模式
    // 获取视频流元素和画布元素
    const video = document.querySelector('#video')
    const canvas = document.querySelector('#photo')
    const context = (canvas as any).getContext('2d')

    // 将视频当前帧绘制到画布（参数：视频源, x, y, 宽, 高）
    context.drawImage(video, 0, 0, 460, 345)

    // 切换界面：隐藏空状态和视频流，显示照片预览
    checkinDialog.showEmpty = false
    checkinDialog.showVideo = false
    checkinDialog.showPhoto = true

    ElMessage.success({
      message: '拍照成功',
      duration: 1200,
    })

    // 切换按钮为"重拍"状态
    checkinDialog.btnText = '重拍'
    checkinDialog.btnIcon = RefreshRight

    // 将画布导出为 base64 格式并保存到表单（用于提交后端）
    checkinDialog.dataForm.photo_2 = (canvas as any).toDataURL('image/jpeg')
  } else {
    // 重拍模式
    // 切换界面：显示视频流，隐藏照片预览
    checkinDialog.showEmpty = false
    checkinDialog.showVideo = true
    checkinDialog.showPhoto = false

    // 切换按钮为"拍照"状态
    checkinDialog.btnText = '拍照'
    checkinDialog.btnIcon = Camera
  }
}

// 关闭弹窗或点击取消按钮时切断视频流，避免弹窗隐藏后 Video 控件仍占用摄像头
const closeHandle = () => {
  // 1. 停止摄像头（释放硬件资源）
  const video = document.querySelector('#video') as HTMLVideoElement
  if (video) {
    video.pause() // 停止播放
    video.srcObject = null // 释放流引用
    video.load() // 重置元素
  }
  if (checkinDialog.streamTrack) {
    checkinDialog.streamTrack.stop() // 停止视频轨道
    checkinDialog.streamTrack = null // 释放引用，帮助垃圾回收
  }

  // 2. 重置界面显示状态
  checkinDialog.showEmpty = true
  checkinDialog.showVideo = false
  checkinDialog.showPhoto = false

  // 3. 重置按钮状态
  checkinDialog.btnText = '拍照'
  checkinDialog.btnIcon = Camera

  // 4. 清空表单数据
  checkinDialog.dataForm.photo_2 = null
  checkinDialog.dataForm.photo_1 = null
  checkinDialog.dataForm.name = null
  checkinDialog.dataForm.sex = null
  checkinDialog.dataForm.pid = null

  // 5. 关闭弹窗
  checkinDialog.visible = false
}

const finishHandle = async () => {
  try {
    const { value } = await ElMessageBox.prompt('请输入体检单编号，结束该次体检', '提示信息', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPlaceholder: '体检编号',
      type: 'warning',
      inputPattern: /^[0-9a-zA-Z]{32}$/,
      inputErrorMessage: '体检编号不正确',
    })

    const response = await axios.post(
      '/api/mis/appointment/finish',
      {
        appointmentNo: value,
        status: 3,
      },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )



    const result = response.data.data.result;

    if (result) {
      ElMessage.success({
        message: '操作成功',
        duration: 1200,
        onClose: () => loadPageList(),
      })
    } else {
      ElMessage.error({
        message: '操作失败',
        duration: 1200,
      })
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('完成体检失败:', error)
      ElMessage.error('操作失败，请稍后重试')
    }
  }
}

const selectionChangeHandle = (rows: any) => {
  data.selections = rows
}

const selectable = (row: any) => {
  return true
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

const dataFormSubmit = async () => {
  try {
    let response = await axios.put(
      '/api/mis/appointment/checkin',
      {
        idCardNo: checkinDialog.dataForm.pid,
        patientName: checkinDialog.dataForm.name,
        photo_1: checkinDialog.dataForm.photo_1,
        photo_2: checkinDialog.dataForm.photo_2,
      },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )
    if (response.data.data.result) {
      // 签到成功通知
      ElNotification.success({
        title: '通知消息',
        message: '签到成功',
        duration: 1200,
        onClose: () => loadPageList(),
      })

      // 重置弹窗状态（保持弹窗不关闭）
      checkinDialog.showEmpty = true
      checkinDialog.showVideo = false
      checkinDialog.showPhoto = false
      checkinDialog.btnIcon = Camera
      checkinDialog.btnText = '拍照'
      checkinDialog.dataForm.name = null
      checkinDialog.dataForm.sex = null
      checkinDialog.dataForm.pid = null
      checkinDialog.dataForm.photo_1 = null
      checkinDialog.dataForm.photo_2 = null
    } else {
      ElMessage.error({
        message: response.data.msg || '签到失败',
        duration: 1200,
      })
    }
  } catch (error) {
    console.error('签到请求异常：', error)
    ElMessage.error({
      message: '签到失败，请检查网络后重试',
      duration: 1200,
    })
  }
}

interface GuidanceDialog {
  visible: boolean
  name: null | string
  sex: null | string
  age: null | string
  pid: null | string
  tel: null | string
  date: null | string
  company: null | string
  qrCodeBase64: undefined | string
  checkup: Checkup[]
}

interface Checkup {
  place: string
  name: string
}
const guidanceDialog: GuidanceDialog = reactive({
  visible: true,
  name: null,
  sex: null,
  age: null,
  pid: null,
  tel: null,
  date: null,
  company: null,
  qrCodeBase64: undefined,
  checkup: [],
})

const guidanceHandle = async (id: number) => {
  try {
    const response = await axios.get('/api/mis/appointment/guidance-info', {
      params: { id },
      headers: { satoken: localStorage.getItem('token') },
    })

    if (response.data.code === 200) {
      const { result } = response.data.data
      guidanceDialog.name = result.patientName
      guidanceDialog.sex = result.gender
      guidanceDialog.age = result.age
      guidanceDialog.pid = result.idCardNo
      guidanceDialog.tel = result.phone
      guidanceDialog.date = result.appointmentDate
      guidanceDialog.company = result.company
      guidanceDialog.checkup = result.checkup
      guidanceDialog.qrCodeBase64 = result.qrCodeBase64

      guidanceDialog.visible = true
    } else {
      ElMessage.error({
        message: response.data.msg || '获取导引单失败',
        duration: 1200,
      })
    }
  } catch (error) {
    console.error('获取导引单请求异常：', error)
    ElMessage.error({
      message: '获取导引单失败，请检查网络后重试',
      duration: 1200,
    })
  }
}

// 导引单导出：把弹窗里 id="pdfDom" 的那块 DOM 截图后生成 PDF
// （底层用 html2canvas + jsPDF，见 src/utils/pdf.ts）
const getPdf = () => {
  exportPdf('pdfDom')
}
</script>

<style lang="less" scoped>
@import url('customer_checkin.less');
</style>
