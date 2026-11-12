<template>
  <div v-if="isAuth(['ROOT', 'CHECKUP_REPORT:SELECT'])">
    <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
      <el-form-item prop="patientName">
        <el-input
          v-model="dataForm.patientName"
          placeholder="姓名"
          maxlength="20"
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
      <el-form-item prop="expressNo">
        <el-input
          v-model="dataForm.expressNo"
          placeholder="快递单号"
          maxlength="24"
          class="input"
          clearable
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="searchHandle()">查询</el-button>
      </el-form-item>
      <el-form-item>
        <el-upload
          :action="upload.action"
          name="file"
          accept=".xlsx"
          :headers="upload.headers"
          :show-file-list="false"
          :before-upload="excelBeforeUpload"
          :on-success="excelUploadSuccess"
          :on-error="excelUploadError"
        >
          <el-button type="primary">导入运单</el-button>
        </el-upload>
      </el-form-item>
      <el-form-item class="mold">
        <el-radio-group v-model="dataForm.statusLabel" @change="searchHandle()">
          <el-radio-button label="全部"></el-radio-button>
          <el-radio-button label="未生成"></el-radio-button>
          <el-radio-button label="已生成"></el-radio-button>
          <el-radio-button label="已邮寄"></el-radio-button>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <el-table
      :data="data.dataList"
      :header-cell-style="{ background: '#f5f7fa' }"
      border
      v-loading="data.loading"
    >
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
      <el-table-column header-align="center" align="center" label="姓名" min-width="150" fixed>
        <template #default="scope">
          <span
            class="customer-name"
            @dblclick="copyAddressHandle(scope.row.patientName, scope.row.phone, scope.row.address)"
            >{{ scope.row.patientName }}</span
          >
        </template>
      </el-table-column>
      <el-table-column
        prop="gender"
        header-align="center"
        align="center"
        label="性别"
        width="130"
      />
      <el-table-column prop="age" header-align="center" align="center" label="年龄" width="130" />
      <el-table-column
        prop="hidePhone"
        header-align="center"
        align="center"
        label="电话"
        width="180"
      />
      <el-table-column
        prop="status"
        header-align="center"
        align="center"
        label="报告状态"
        width="140"
      />
      <el-table-column
        prop="expressNo"
        header-align="center"
        align="center"
        label="快递单号"
        width="280"
      />
      <el-table-column
        prop="expressDate"
        header-align="center"
        align="center"
        label="寄出日期"
        width="170"
      />
      <el-table-column fixed="right" header-align="center" align="center" width="250" label="操作">
        <template #default="scope">
          <el-button
            type="text"
            :disabled="scope.row.disabled"
            @click="createReportHandle(scope.row.id)"
          >
            生成报告
          </el-button>
          <el-button
            type="text"
            :disabled="scope.row.status != '已生成'"
            @click="downloadReportHandle(scope.row.patientName, scope.row.fileUrl)"
          >
            下载报告
          </el-button>
          <el-button
            type="text"
            :disabled="scope.row.status != '已生成'"
            @click="identifyWaybillHandle(scope.row.id, scope.row.patientName, scope.row.phone)"
          >
            录入运单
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
      title="录入运单"
      v-if="isAuth(['ROOT', 'CHECKUP_REPORT:UPDATE'])"
      :close-on-click-modal="false"
      v-model="dialog.visible"
      width="420px"
    >
      <el-alert
        title="请上传快递运单照片，系统将自动识别运单中的信息，然后请您核对无误后，提交运单信息"
        type="success"
        :closable="false"
      />
      <el-upload
        :action="dialog.upload.action"
        name="file"
        accept=".jpg,.jpeg"
        :headers="dialog.upload.headers"
        :data="dialog.upload.data"
        :show-file-list="false"
        :before-upload="waybillBeforeUpload"
        :on-success="waybillUploadSuccess"
        :on-error="waybillUploadError"
      >
        <el-button type="primary">上传运单</el-button>
      </el-upload>
      <el-divider border-style="dashed">认真核对下方运单信息</el-divider>
      <table class="waybill-table">
        <tr>
          <th>收件人姓名：</th>
          <td>{{ dialog.data.recName }}</td>
        </tr>
        <tr>
          <th>收件人电话：</th>
          <td>{{ dialog.data.recPhone }}</td>
        </tr>
        <tr>
          <th>运单号码：</th>
          <td>{{ dialog.data.expressNo }}</td>
        </tr>
      </table>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialog.visible = false">取消</el-button>
          <el-button
            type="primary"
            :disabled="
              !dialog.data.expressNo ||
              dialog.data.patientName !== dialog.data.recName ||
              dialog.data.recPhone.slice(-4) !== dialog.data.phoneEnd
            "
            @click="dataFormSubmit"
          >
            提交运单
          </el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import axios from 'axios'
import { dayjs, ElMessage, ElNotification } from 'element-plus'
import isSameOrBefore from 'dayjs/plugin/isSameOrBefore'
import { reactive, ref } from 'vue'

dayjs.extend(isSameOrBefore)

// 报告列表的行数据，字段与后端分页 SQL 的返回列一致
interface ReportRow {
  id: number
  patientName: string
  gender: string
  age: number
  phone: string
  hidePhone: string
  address: string
  appointmentDate: string
  status: string | number
  fileUrl: string
  expressNo: string
  expressDate: string
  // 由前端计算：预约日期距今不足 10 天时禁用「生成报告」
  disabled?: boolean
}

interface DataForm {
  patientName: null | string
  phone: null | string
  expressNo: null | string
  statusLabel: string
  status: null | number | undefined
}

const form = ref()

const dataForm: DataForm = reactive({
  patientName: null,
  phone: null,
  expressNo: null,
  statusLabel: '全部',
  status: null,
})

const data = reactive({
  dataList: [] as ReportRow[],
  pageIndex: 1,
  pageSize: 10,
  totalCount: 0,
  loading: false,
})

const dataRule = reactive({
  patientName: [
    {
      required: false,
      pattern: '^[\u4e00-\u9fa5]{1,10}$',
      message: '姓名格式错误',
    },
  ],
  phone: [{ required: false, pattern: '^1[1-9]\\d{9}$', message: '电话格式错误' }],
  expressNo: [
    {
      required: false,
      pattern: '^[0-9a-zA-Z]{10,24}$',
      message: '快递单号格式错误',
    },
  ],
})

// 运单 Excel 批量导入的上传配置
// ⚠️ 后端目前没有实现 POST /api/mis/checkup/reports 这个接口
// （见《后端API接口文档》3.10.6「运单 Excel 批量导入（🔴 后端缺失）」，
//   笔记里只给出了前端的 el-upload 配置，没有对应的 Controller）。
// 这里按笔记原文保留 action，等后端补齐后无需改前端即可直接用；
// 现在点击「导入运单」会走到 excelUploadError 并提示失败。
const upload = reactive({
  action: '/api/mis/checkup/reports',
  headers: {
    satoken: localStorage.getItem('token'),
  },
})

// 录入运单弹窗：upload 是运单照片上传配置，data 是识别后回填、供人工核对的数据
const dialog = reactive({
  visible: false,
  upload: {
    // 后端 POST /api/mis/report/waybill 只取 file 字段，id 仅作为业务标识一并带上
    action: '/api/mis/report/waybill',
    headers: {
      satoken: localStorage.getItem('token'),
    },
    data: {
      id: null as null | number,
    },
  },
  data: {
    id: null as null | number,
    recName: '' as string,
    recPhone: '',
    expressNo: '',
    patientName: '' as string,
    // 体检人手机号的后 4 位，用来和 OCR 识别出的收件人电话做核对
    phoneEnd: '' as string,
  },
})

const loadPageList = async () => {
  data.loading = true
  try {
    // 状态筛选：全部 → null（不传条件），未生成 1 / 已生成 2 / 已邮寄 3
    const statusMap: Record<string, null | number> = {
      全部: null,
      未生成: 1,
      已生成: 2,
      已邮寄: 3,
    }
    dataForm.status = statusMap[dataForm.statusLabel] ?? null

    const response = await axios.get('/api/mis/report/list', {
      headers: {
        satoken: localStorage.getItem('token'),
      },
      params: {
        patientName: dataForm.patientName,
        phone: dataForm.phone,
        expressNo: dataForm.expressNo,
        status: dataForm.status,
        pageNo: data.pageIndex,
        pageSize: data.pageSize,
      },
    })

    if (response.data.code === 200) {
      const pageResult = response.data.data.pageResult
      const records = (pageResult.records || []) as ReportRow[]
      // 状态码表：1 未生成 / 2 已生成 / 3 已邮寄（后端返回数字，表格里显示中文）
      const statusDisplay: Record<string, string> = {
        '1': '未生成',
        '2': '已生成',
        '3': '已邮寄',
      }

      for (const one of records) {
        one.status = statusDisplay[String(one.status)] ?? ''
        // 预约日期距今不足 10 天时不允许生成报告
        one.disabled = dayjs().subtract(10, 'day').isSameOrBefore(dayjs(one.appointmentDate))
      }

      data.dataList = records
      data.totalCount = pageResult.total ?? 0
    } else {
      ElMessage.error(response.data.msg || '查询失败')
    }
  } catch (error) {
    console.error('加载体检报告列表失败:', error)
    ElMessage.error('加载数据失败，请稍后重试')
  } finally {
    data.loading = false
  }
}
loadPageList()

const searchHandle = async () => {
  try {
    await form.value.validate()
  } catch {
    // 校验不通过时停留在当前页，不清空已有数据
    return
  }
  data.pageIndex = 1
  loadPageList()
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

// 手动生成体检报告：后端生成 Word 并上传 MinIO，耗时较长，先给一个通知
const createReportHandle = async (id: number) => {
  try {
    ElNotification({
      title: '提示信息',
      message: '体检报告正在生成中，请稍后',
      duration: 1000,
    })

    const response = await axios.post(
      '/api/mis/report',
      { id },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )

    if (response.data.data.result) {
      ElMessage.success({
        message: '体检报告创建成功',
        duration: 1200,
        onClose: () => loadPageList(),
      })
    } else {
      ElMessage.error(response.data.msg || '体检报告创建失败')
    }
  } catch (error) {
    console.error('生成体检报告失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}

// 下载体检报告：后端返回二进制 docx 流，出错时返回的却是 JSON，要先区分再落盘
const downloadReportHandle = async (patientName: string, fileUrl: string) => {
  try {
    const response = await axios.get('/api/mis/report/download', {
      params: { name: patientName, fileUrl },
      headers: {
        satoken: localStorage.getItem('token'),
      },
      responseType: 'blob',
    })

    // Blob 的 type 可能是 application/json，也可能带 charset，用 includes 兼容
    const contentType = String(response.data.type || '')
    if (contentType.includes('application/json')) {
      const text = await response.data.text()
      const json = JSON.parse(text)
      ElMessage.error(json.msg || '下载失败')
      return
    }

    const url = URL.createObjectURL(new Blob([response.data]))
    const link = document.createElement('a')
    link.href = url
    link.download = `${patientName}的体检报告.docx`
    document.body.appendChild(link)
    link.click()
    link.remove()
    // 释放内存
    URL.revokeObjectURL(url)
  } catch (error) {
    console.error('下载体检报告失败:', error)
    ElMessage.error('下载失败，请稍后重试')
  }
}

// 双击姓名复制「姓名,电话,地址」，方便去顺丰等快递网站批量下单
const copyAddressHandle = async (patientName: string, phone: string, address: string) => {
  try {
    const info = `${patientName},${phone},${address}`
    await navigator.clipboard.writeText(info)
    ElMessage.success('已复制')
  } catch (error) {
    console.error('复制失败:', error)
    ElMessage.error('复制失败，请手动复制')
  }
}

// 打开「录入运单」弹窗：先清空上一次的识别结果，避免串数据
const identifyWaybillHandle = (id: number, patientName: string, phone: string) => {
  dialog.data.id = id
  dialog.upload.data.id = id
  dialog.data.recName = ''
  dialog.data.recPhone = ''
  dialog.data.expressNo = ''
  dialog.data.patientName = patientName
  // 保存手机号后 4 位，用于核对 OCR 识别出的收件人电话
  dialog.data.phoneEnd = phone.substring(7, 11)
  dialog.visible = true
}

const waybillBeforeUpload = (file: File) => {
  const maxSize = 5 // 5MB
  const fileSizeMB = file.size / 1024 / 1024

  if (fileSizeMB > maxSize) {
    ElMessage.error(`图片不能超过${maxSize}MB大小`)
    return false
  }

  ElMessage.info('识别中请稍后')
  return true
}

const waybillUploadSuccess = (response: any) => {
  if (response.code !== 200) {
    ElMessage.error(response.msg || '识别失败')
    return
  }

  const result = response.data?.result
  if (!result) {
    ElMessage.error('识别结果为空')
    return
  }

  // OCR 取不到值时后端返回空串，这里统一兜底成空串
  const recName = (result.recName ?? '') as string
  const recPhone = (result.recPhone ?? '') as string
  const expressNo = (result.expressNo ?? '') as string

  dialog.data.recName = recName
  dialog.data.recPhone = recPhone
  dialog.data.expressNo = expressNo

  // 核对识别出的收件人是否就是体检人本人
  const phoneSuffix = recPhone.slice(-4)
  const isMatch = recName === dialog.data.patientName && phoneSuffix === dialog.data.phoneEnd

  if (!isMatch) {
    ElMessage.warning('收件人姓名或电话与体检人不符，请确认')
  } else {
    ElMessage.success('运单识别成功')
  }
}

const waybillUploadError = (error: Error) => {
  console.error('运单图片上传失败:', error)
  ElMessage.error('图片上传失败，请重试')
}

// 保存运单信息：后端会把报告状态置为 3 = 已邮寄
const dataFormSubmit = async () => {
  const expressNo = dialog.data.expressNo.trim()

  if (!expressNo) {
    ElMessage.warning('请先识别或输入快递单号')
    return
  }

  try {
    const response = await axios.put(
      '/api/mis/report/waybill/save',
      {
        id: dialog.data.id,
        expressNo,
        expressDate: dayjs().format('YYYY-MM-DD'),
      },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )

    if (response.data.code === 200) {
      ElMessage.success({
        message: '运单提交成功',
        duration: 1200,
        onClose: () => {
          dialog.visible = false
          loadPageList()
        },
      })
    } else {
      ElMessage.error(response.data.msg || '运单提交失败')
    }
  } catch (error) {
    console.error('提交运单失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}

// 导入运单 Excel：只接受 .xlsx，且不超过 5MB
// 注意 action 指向的 POST /api/mis/checkup/reports 后端尚未实现（API 文档 3.10.6）
const excelBeforeUpload = (file: File) => {
  const fileName = file.name.toLowerCase()
  if (!fileName.endsWith('.xlsx')) {
    ElMessage.error('只能上传 .xlsx 格式的运单文件')
    return false
  }

  const maxSize = 5 // 5MB
  const fileSizeMB = file.size / 1024 / 1024
  if (fileSizeMB > maxSize) {
    ElMessage.error(`运单文件不能超过${maxSize}MB大小`)
    return false
  }

  return true
}

const excelUploadSuccess = (response: any) => {
  if (response?.code === 200) {
    ElMessage.success({
      message: response.msg || '运单导入成功',
      duration: 1200,
      onClose: () => loadPageList(),
    })
  } else {
    ElMessage.error(response?.msg || '运单导入失败')
  }
}

const excelUploadError = (error: Error) => {
  console.error('运单 Excel 导入失败:', error)
  ElMessage.error('运单导入失败，请稍后重试')
}
</script>

<style lang="less" scoped>
@import url('checkup_report.less');
</style>
