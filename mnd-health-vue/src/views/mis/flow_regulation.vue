<template>
  <div v-if="isAuth(['ROOT', 'FLOW_REGULATION:SELECT'])">
    <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
      <el-form-item>
        <el-select v-model="dataForm.place" style="width: 250px" placeholder="科室名称" clearable>
          <el-option v-for="one in data.placeList" :key="one" :label="one" :value="one" />
        </el-select>
      </el-form-item>
      <el-form-item prop="blueUuid">
        <el-input
          v-model="dataForm.blueUuid"
          placeholder="蓝牙信标UUID"
          maxlength="32"
          class="input"
          clearable
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="searchHandle()">查询</el-button>
        <el-button
          type="primary"
          :disabled="!isAuth(['ROOT', 'FLOW_REGULATION:INSERT'])"
          @click="addHandle()"
        >
          新增
        </el-button>
        <el-button
          type="danger"
          :disabled="!isAuth(['ROOT', 'FLOW_REGULATION:DELETE'])"
          @click="deleteHandle()"
        >
          批量删除
        </el-button>
      </el-form-item>
      <el-form-item class="mold">
        <el-switch
          v-model="dataForm.mode"
          size="large"
          active-text="自动调流"
          inactive-text="手动调流"
          :before-change="changeModeHandle"
        />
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
        header-align="center"
        align="center"
        width="50"
        :selectable="selectable"
      />
      <el-table-column type="index" header-align="center" align="center" width="100" label="序号">
        <template #default="scope">
          <span>{{ (data.pageIndex - 1) * data.pageSize + scope.$index + 1 }}</span>
        </template>
      </el-table-column>
      <el-table-column
        prop="departmentName"
        header-align="center"
        align="center"
        min-width="250"
        label="科室名称"
      />
      <el-table-column
        prop="beaconUuid"
        header-align="center"
        align="center"
        min-width="270"
        label="蓝牙信标UUID"
      />
      <el-table-column
        prop="currentCount"
        header-align="center"
        align="center"
        min-width="120"
        label="实际排队人数"
      />
      <el-table-column
        prop="maxCapacity"
        header-align="center"
        align="center"
        min-width="120"
        label="最大排队人数"
      />
      <el-table-column
        prop="weight"
        header-align="center"
        align="center"
        min-width="120"
        label="调流权重"
      />
      <el-table-column
        prop="priority"
        header-align="center"
        align="center"
        min-width="120"
        label="调流优先级"
      />
      <el-table-column header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button
            type="primary"
            link
            v-if="isAuth(['ROOT', 'FLOW_REGULATION:UPDATE'])"
            @click="updateHandle(scope.row.id)"
          >
            修改
          </el-button>
          <el-button
            type="danger"
            link
            v-if="isAuth(['ROOT', 'FLOW_REGULATION:DELETE'])"
            @click="deleteHandle(scope.row.id)"
          >
            删除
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
      :title="!dialog.dataForm.id ? '新增' : '修改'"
      v-if="isAuth(['ROOT', 'FLOW_REGULATION:INSERT', 'FLOW_REGULATION:UPDATE'])"
      :close-on-click-modal="false"
      v-model="dialog.visible"
      width="450px"
    >
      <el-form
        :model="dialog.dataForm"
        ref="dialogForm"
        :rules="dialog.dataRule"
        label-width="80px"
      >
        <el-form-item label="科室名称" prop="place">
          <el-input
            v-model="dialog.dataForm.place"
            placeholder="输入科室名称"
            maxlength="40"
            clearable
          />
        </el-form-item>
        <el-form-item label="蓝牙信标" prop="blueUuid">
          <el-input
            v-model="dialog.dataForm.blueUuid"
            placeholder="输入蓝牙信标UUID"
            maxlength="32"
            clearable
          />
        </el-form-item>
        <el-form-item label="排队上限">
          <el-input-number
            v-model="dialog.dataForm.maxNum"
            :min="1"
            :max="1000"
            :step="10"
            step-strictly
            :value-on-clear="10"
          />
        </el-form-item>
        <el-form-item label="限流权重">
          <el-slider v-model="dialog.dataForm.weight" :step="1" show-stops :min="1" :max="10" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-slider v-model="dialog.dataForm.priority" :step="1" show-stops :min="1" :max="10" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialog.visible = false">取消</el-button>
          <el-button type="primary" @click="dataFormSubmit">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { nextTick, reactive, ref } from 'vue'

// 表格行的数据结构，字段名与后端 MedDepartmentFlowEntity 保持一致
interface FlowRegulationRow {
  id: number
  departmentName: string
  beaconUuid: string
  currentCount: number
  maxCapacity: number
  weight: number
  priority: number
}

interface DataForm {
  place: null | string
  blueUuid: null | string
  // 开关的值来自后端，类型上兼容三种可能，实际是 Boolean
  mode: string | number | boolean | undefined
}

interface DialogDataForm {
  id: null | number
  place: null | string
  blueUuid: null | string
  maxNum: null | number
  weight: number
  priority: number
}

const form = ref()

const dataForm: DataForm = reactive({
  place: null,
  blueUuid: null,
  mode: undefined,
})

const data = reactive({
  placeList: [] as string[],
  dataList: [] as FlowRegulationRow[],
  pageIndex: 1,
  pageSize: 10,
  totalCount: 0,
  loading: false,
  selections: [] as FlowRegulationRow[],
})

const dataRule = reactive({
  blueUuid: [
    {
      required: false,
      pattern: '^[a-zA-Z0-9]{32}$',
      message: '蓝牙信标UUID格式错误',
    },
  ],
})

// 科室名称校验：新增接口不允许括号（后端 SaveFlowRegulationForm 正则无括号），
// 修改接口允许半角括号。这里按当前是否编辑中动态选择，避免新增时被后端拒绝。
const placePatternValidator = (
  _rule: unknown,
  value: string,
  callback: (error?: Error) => void
) => {
  if (value == null || value === '') {
    return callback()
  }
  const pattern =
    dialog.dataForm.id != null
      ? /^[a-zA-Z0-9\u4e00-\u9fa5()]{2,40}$/
      : /^[a-zA-Z0-9\u4e00-\u9fa5]{2,40}$/
  if (!pattern.test(value)) {
    return callback(
      new Error(
        dialog.dataForm.id != null
          ? '科室名称格式错误（仅限中英文、数字、半角括号，2-40位）'
          : '科室名称格式错误（仅限中英文、数字，2-40位）'
      )
    )
  }
  callback()
}

const dialog = reactive({
  visible: false,
  dataForm: {
    id: null,
    place: null,
    blueUuid: null,
    maxNum: 10,
    weight: 1,
    priority: 1,
  } as DialogDataForm,
  dataRule: {
    place: [
      { required: true, message: '科室名称不能为空' },
      { min: 2, message: '科室名称不能少于2个字符' },
      { validator: placePatternValidator },
    ],
    blueUuid: [
      { required: true, message: '蓝牙信标UUID不能为空' },
      { pattern: '^[a-zA-Z0-9]{32}$', message: '蓝牙信标UUID格式错误' },
    ],
  },
})

// 加载科室名称列表，用于查询条件里的下拉框
const loadDeptList = async () => {
  try {
    const response = await axios.get('/api/mis/flow-regulation/dept-names', {
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code === 200) {
      data.placeList = response.data.data.result || []
    } else {
      ElMessage.error(response.data.msg || '获取科室列表失败')
    }
  } catch (error) {
    console.error('加载科室失败:', error)
    ElMessage.error('网络异常,请稍后重试')
  }
}
loadDeptList()

// 加载调流模式开关（true 自动调流 / false 手动调流）
const loadMode = async () => {
  try {
    const response = await axios.get('/api/mis/flow-regulation', {
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code === 200) {
      dataForm.mode = response.data.data.result
    } else {
      ElMessage.error(response.data.msg || '加载模式失败')
    }
  } catch (error) {
    console.error('加载模式失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}
loadMode()

const loadPageList = async () => {
  data.loading = true
  try {
    const response = await axios.get('/api/mis/flow-regulation/list', {
      params: {
        deptName: dataForm.place,
        beaconUuid: dataForm.blueUuid,
        pageNo: data.pageIndex,
        pageSize: data.pageSize,
      },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code === 200) {
      const pageResult = response.data.data.pageResult
      data.dataList = pageResult.records || []
      data.totalCount = pageResult.total
    } else {
      ElMessage.error(response.data.msg || '加载列表失败')
    }
  } catch (error) {
    console.error('加载流量调控列表失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  } finally {
    data.loading = false
  }
}
loadPageList()

const searchHandle = async () => {
  try {
    await form.value.validate()
  } catch {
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

const selectionChangeHandle = (rows: FlowRegulationRow[]) => {
  data.selections = rows
}

// 复选框始终可选，删除调流记录只是不再推荐该科室，不影响该科室正常体检
const selectable = () => {
  return true
}

const dialogForm = ref()

// 显示新增弹窗：把上一次的编辑数据还原为初始值
const addHandle = async () => {
  dialog.dataForm.id = null
  dialog.dataForm.place = null
  dialog.dataForm.blueUuid = null
  dialog.dataForm.maxNum = 10
  dialog.dataForm.weight = 1
  dialog.dataForm.priority = 1
  dialog.visible = true
  await nextTick()
  dialogForm.value?.resetFields()
}

// 显示修改弹窗：先按 id 查询单条配置，回填到弹窗
const updateHandle = async (id: number) => {
  dialog.dataForm.id = id

  try {
    const response = await axios.get('/api/mis/flow-regulation/config', {
      params: { id },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code !== 200) {
      return ElMessage.error(response.data.msg || '查询配置失败')
    }

    const result = response.data.data.result
    dialog.dataForm.place = result.departmentName
    dialog.dataForm.blueUuid = result.beaconUuid
    dialog.dataForm.maxNum = result.maxCapacity
    dialog.dataForm.weight = result.weight
    dialog.dataForm.priority = result.priority

    dialog.visible = true
    await nextTick()
    dialogForm.value?.clearValidate()
  } catch (error) {
    console.error('查询流量配置失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}

// 新增与修改共用同一个提交函数，靠 id 是否为空决定用 POST 还是 PUT
const dataFormSubmit = async () => {
  try {
    await dialogForm.value.validate()
  } catch {
    return
  }

  try {
    const method = dialog.dataForm.id != null ? 'put' : 'post'
    const response = await axios[method](
      '/api/mis/flow-regulation',
      {
        id: dialog.dataForm.id,
        departmentName: dialog.dataForm.place,
        beaconUuid: dialog.dataForm.blueUuid,
        maxCapacity: dialog.dataForm.maxNum,
        weight: dialog.dataForm.weight,
        priority: dialog.dataForm.priority,
      },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )

    if (response.data.code === 200) {
      ElMessage.success({
        message: response.data.msg || '操作成功',
        duration: 1200,
        onClose: () => {
          dialog.visible = false
          loadPageList()
          loadDeptList()
        },
      })
    } else {
      ElMessage.error({
        message: response.data.msg || '操作失败',
        duration: 1200,
      })
    }
  } catch (error) {
    console.error('提交流量调控配置失败:', error)
    ElMessage.error({
      message: '网络异常，请稍后重试',
      duration: 1200,
    })
  }
}

// 删除：单条删除传 id，批量删除不传参走复选框选中项
const deleteHandle = async (id?: number) => {
  const ids = id ? [id] : data.selections.map((item) => item.id)

  if (ids.length === 0) {
    return ElMessage.warning('请选择要删除的数据')
  }

  try {
    await ElMessageBox.confirm('您确定要删除数据吗？', '提示信息', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    // 用户点了取消
    return
  }

  try {
    const response = await axios.delete('/api/mis/flow-regulation', {
      data: { ids },
      headers: {
        satoken: localStorage.getItem('token'),
      },
    })

    if (response.data.code === 200) {
      ElMessage.success({
        message: response.data.msg || '删除成功',
        duration: 1200,
        onClose: () => {
          loadDeptList()
          loadPageList()
        },
      })
    } else {
      ElMessage.error(response.data.msg || '删除失败')
    }
  } catch (error) {
    console.error('删除调流配置失败:', error)
    ElMessage.error('网络异常，请稍后重试')
  }
}

// 切换调流模式：before-change 返回 true 才真正翻转开关
const changeModeHandle = async (): Promise<boolean> => {
  try {
    const response = await axios.put(
      '/api/mis/flow-regulation/mode',
      {
        // 此时 dataForm.mode 还是旧值，取反即为要切换到的目标模式
        mode: !dataForm.mode,
      },
      {
        headers: {
          satoken: localStorage.getItem('token'),
        },
      }
    )

    if (response.data.data.result) {
      ElMessage.success('切换成功')
      return true
    }
    ElMessage.warning(response.data.msg || '切换失败')
    return false
  } catch (error) {
    console.error('切换调流模式失败:', error)
    ElMessage.error('网络异常，请稍后重试')
    return false
  }
}
</script>

<style lang="less" scoped>
@import url('flow_regulation.less');
</style>
