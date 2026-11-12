<template>
  <div class="person-container" v-if="isAuth(['ROOT', 'CHECKUP:INSERT', 'CHECKUP:UPDATE'])">
    <div class="left">
      <el-descriptions title="【 体检人信息 】" direction="vertical" :column="5" border>
        <template #extra>
          <div class="operate">
            <el-input
              placeholder="输入 / 扫码体检编号"
              v-model="data.dataForm.uuid"
              ref="uuid"
              class="uuid"
              maxlength="32"
              @keyup.enter="searchHandle"
              clearable
            />
            <el-button type="primary" @click="searchHandle">执行查询</el-button>
          </div>
        </template>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><User /></el-icon>
              姓名
            </div>
          </template>
          {{ data.customer.name }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Male /></el-icon>
              性别
            </div>
          </template>
          {{ data.customer.sex }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Calendar /></el-icon>
              年龄
            </div>
          </template>
          {{ data.customer.age }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Phone /></el-icon>
              电话号码
            </div>
          </template>
          {{ data.customer.tel }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Postcard /></el-icon>
              体检编号
            </div>
          </template>
          {{ data.customer.uuid }}
        </el-descriptions-item>
      </el-descriptions>
    </div>
    <div class="right">
      <el-descriptions title="【 医生信息 】" direction="vertical" :column="5" border>
        <template #extra>
          <el-button type="primary" @click="selectDeptHandle">选择科室</el-button>
        </template>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><User /></el-icon>
              姓名
            </div>
          </template>
          {{ data.doctor.name }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Male /></el-icon>
              性别
            </div>
          </template>
          {{ data.doctor.sex }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Phone /></el-icon>
              电话号码
            </div>
          </template>
          {{ data.doctor.tel }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><OfficeBuilding /></el-icon>
              体检科室
            </div>
          </template>
          {{ data.dataForm.place }}
        </el-descriptions-item>
        <el-descriptions-item align="center">
          <template #label>
            <div class="cell-item">
              <el-icon class="icon"><Calendar /></el-icon>
              当前日期
            </div>
          </template>
          {{ data.doctor.date }}
        </el-descriptions-item>
      </el-descriptions>
    </div>
  </div>
  <div class="checkup-container">
    <table>
      <thead>
        <tr>
          <th width="50">序号</th>
          <th width="100" align="left">体检项</th>
          <th width="300" align="left">检查结果</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="(one, index) in data.dataForm.checkup">
          <td align="center">{{ index + 1 }}</td>
          <td>{{ one.item }}</td>
          <td>
            <div class="value-container">
              <el-select v-model="one.input.select" class="m-2" placeholder="选择模板值">
                <el-option v-for="item in one.value" :label="item" :value="item" />
              </el-select>
              <el-input
                v-model="one.input.value"
                :disabled="one.input.select != '其他'"
                placeholder="输入体检值"
                class="input-value"
                clearable
              />
            </div>
          </td>
        </tr>
      </tbody>
    </table>
    <div class="operate" v-if="data.dataForm.checkup.length > 0">
      <el-button type="danger" size="large" @click="clearCheckupHandle"> 重置数据 </el-button>
      <el-button type="primary" size="large" @click="dataFormSubmit"> 提交体检结果 </el-button>
    </div>
  </div>
  <el-dialog
    title="选择科室"
    v-if="isAuth(['ROOT', 'CHECKUP:INSERT', 'CHECKUP:UPDATE'])"
    :close-on-click-modal="false"
    v-model="dialog.visible"
    width="300px"
  >
    <el-form :model="data.dataForm" ref="dialogForm" :rules="dialog.dataRule" label-width="80px">
      <el-form-item label="科室名称" prop="place">
        <el-select
          v-model="data.dataForm.place"
          placeholder="选择科室"
          clearable
          @change="changePlaceHandle"
        >
          <el-option label="外科" value="外科" />
          <el-option label="内科" value="内科" />
          <el-option label="眼科" value="眼科" />
          <el-option label="耳鼻喉科" value="耳鼻喉科" />
          <el-option label="口腔科" value="口腔科" />
          <el-option label="放射科" value="放射科" />
          <el-option label="妇科" value="妇科" />
          <el-option label="男科" value="男科" />
          <el-option label="一般检查室" value="一般检查室" />
          <el-option label="动脉硬化检测室" value="动脉硬化检测室" />
          <el-option label="心电图室" value="心电图室" />
          <el-option label="采血室" value="采血室" />
          <el-option label="尿常规室" value="尿常规室" />
          <el-option label="超声检查室" value="超声检查室" />
          <el-option label="骨密度检查室" value="骨密度检查室" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" @click="closeDialog">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>
<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import { stringIsEmpty } from '@/utils/validate'
import { Calendar, Male, OfficeBuilding, Phone, Postcard, User } from '@element-plus/icons-vue'
import axios from 'axios'
import { dayjs, ElMessage, ElMessageBox } from 'element-plus'
import { nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'

interface CheckupItem {
  item: string
  value: string[]
  // 单位与参考值来自商品快照，提交时必须原样带回，
  // 否则生成的体检报告（模板1/模板2）里「单位」「参考值」两列会是空的
  unit: string | null
  standard: string | null
  input: {
    select: string | null
    value: string | null
  }
}

// 后端返回的原始体检项，value 是 # 拼接的字符串，template 是报告模板
interface RawCheckupItem {
  item: string
  value: string
  template: string
  unit: string | null
  standard: string | null
}

const data = reactive({
  dataForm: {
    place: '',
    uuid: '',
    checkup: [] as CheckupItem[],
    template: null as string | null,
  },
  customer: {
    name: '<无>',
    sex: '<无>',
    age: '<无>',
    tel: '<无>',
    uuid: '<无>',
    date: null as string | null,
  },
  doctor: {
    name: null as string | null,
    sex: null as string | null,
    tel: null as string | null,
    date: new Date().toLocaleDateString(),
  },
})

const dialog = reactive({
  visible: false,
  dataRule: {
    place: [{ required: true, message: "没有选择科室" }],
  },
});

const dialogForm = ref();
const selectDeptHandle = async () => {
  dialog.visible = true;
  await nextTick();
  dialogForm.value.clearValidate();
};

const changePlaceHandle = () => {
  clearData();
};

// 清空体检人信息和体检项（保留输入框里的体检编号）
const clearCustomerInfo = () => {
  //清空体检人信息
  data.customer.name = "<无>";
  data.customer.sex = "<无>";
  data.customer.tel = "<无>";
  data.customer.age = "<无>";
  data.customer.uuid = "<无>";
  data.customer.date = null;

  //清空体检项
  data.dataForm.checkup = [];
  data.dataForm.template = null;
}

// 需要复用，定义一个单独的方法。
const clearData = () => {
  clearCustomerInfo();
  data.dataForm.uuid = "";
}

const uuid = ref();
const closeDialog = async () => {
  dialog.visible = false;
  await nextTick();
  uuid.value.focus();
};

// 代码写在uuid变量的下面
const handleKeyup = (e: KeyboardEvent) => {
  if (e.key === "F4") {
    e.preventDefault();
    uuid.value.focus();
  }
};

// 加载当前登录医生的个人信息
const loadDoctorProfile = async () => {
  try {
    const response = await axios.get('/api/mis/user/doctor/profile', {
      headers: {
        satoken: localStorage.getItem("token"),
      },
    });

    if (response.data.code !== 200) {
      return ElMessage.error(response.data.msg || "加载医生信息失败");
    }

    const result = response.data.data.result;

    data.doctor.name = result.username;
    data.doctor.sex = result.gender;
    data.doctor.tel = result.mobile;
  } catch (error) {
    console.error("查询医生信息失败", error);
    ElMessage.error("网络异常,请稍后重试");
  }
};

onMounted(() => {
  loadDoctorProfile();
  document.addEventListener("keyup", handleKeyup);
});

onUnmounted(() => {
  document.removeEventListener("keyup", handleKeyup);
});

const searchHandle = async () => {
  if (stringIsEmpty(data.dataForm.place)) {
    return ElMessage.error("请选择科室");
  }
  if (stringIsEmpty(data.dataForm.uuid)) {
    return ElMessage.error("请输入体检编号");
  }
  if (!/^[A-Z0-9]{32}$/.test(data.dataForm.uuid)) {
    return ElMessage.error("请输入正确的UUID体检编号");
  }

  const appointmentNo = data.dataForm.uuid;
  // 先清空上次的体检人信息和体检项，避免查询失败时旧数据被当作新预约的结果提交
  clearCustomerInfo();

  try {
    const response = await axios.get(`/api/mis/appointment/info`, {
      params: { appointmentNo },
      headers: {
        satoken: localStorage.getItem("token"),
      },
    });

    if (response.data.code !== 200) {
      return ElMessage.error(response.data.msg || "加载失败");
    }

    const result = response.data.data.result;

    data.customer.name = result.patientName;
    data.customer.sex = result.gender;
    data.customer.age = result.age;
    data.customer.tel = result.phone;
    data.customer.uuid = result.appointmentNo;
    data.customer.date = result.appointmentDate;

    if (!dayjs(result.appointmentDate).isSame(dayjs(), "day")) {
      try {
        await ElMessageBox.confirm("该体检人非当日预约，是否继续？", "提示", {
          confirmButtonText: "确定",
          cancelButtonText: "取消",
          type: "warning",
        });
      } catch {
        clearData();
        return;
      }
    }

    await loadCheckup(appointmentNo);
  } catch (error) {
    console.error("查询体检人信息失败", error);
    ElMessage.error("网络异常,请稍后重试");
  }
};

// 加载体检项目，后续完成
const loadCheckup = async (appointmentNo: string) => {
  try {
    const response = await axios.post("/api/mis/checkup", null, {
      params: {
        appointmentNo,
        place: data.dataForm.place,
      },
      headers: { satoken: localStorage.getItem("token") },
    });

    if (response.data.code !== 200) {
      return ElMessage.error(response.data.msg || "加载体检项目失败");
    }

    const result = response.data.data.result;
    const checkupList = (result?.checkList || []) as RawCheckupItem[];

    if (checkupList.length === 0) {
      return ElMessage.warning("该科室没有体检项目");
    }

    // 处理体检项目数据，每个元素添加input属性，用于存储体检结果的值
    data.dataForm.checkup = checkupList.map((one) => {
      // 对于同一个科室的所有体检项来说 template 值是相同的，循环中覆盖即可
      data.dataForm.template = one.template;

      let options: string[];
      let select: string | null = null;
      if (one.value == null || one.value.trim() === "" || one.value === "无") {
        // 没有可选模板值，只能手动输入
        options = ["其他"];
        select = "其他";
      } else {
        options = one.value.split("#");
      }

      return {
        item: one.item,
        value: options,
        unit: one.unit ?? null,
        standard: one.standard ?? null,
        input: { select, value: null },
      };
    });

    // 判断是否已有检查结果
    if (result.hasCheckupResults) {
      try {
        await ElMessageBox.confirm(
          "该体检套餐已经存在当前科室的检查结果，是否重新执行检查?",
          "提示信息",
          {
            confirmButtonText: "执行",
            cancelButtonText: "拒绝",
            type: "warning",
          },
        );
      } catch {
        clearData();
      }
    }
  } catch (error) {
    console.error("加载体检项目失败:", error);
    ElMessage.error("加载体检项目失败，请稍后重试");
  }
};
// 重置数据
const clearCheckupHandle = () => {
  for (const one of data.dataForm.checkup) {
    one.input = {
      select: one.value.length === 1 ? "其他" : null,
      value: null,
    };
  }
};

// 提交体检结果
const dataFormSubmit = async () => {
  // 校验所有体检项是否填写
  for (const one of data.dataForm.checkup) {
    if (
      one.input.select == null ||
      (one.input.select === "其他" && stringIsEmpty(one.input.value ?? ""))
    ) {
      return ElMessage.error("体检结果有空的，请填写");
    }
  }

  try {
    // 构建体检结果列表
    const items = data.dataForm.checkup.map((one) => ({
      name: one.item,
      unit: one.unit,
      standard: one.standard,
      value: one.input.select === '其他' ? one.input.value : one.input.select,
    }));

    // 发送请求
    const response = await axios.post(
      "/api/mis/checkup/result",
      {
        doctorName: data.doctor.name,
        // 用后端返回的预约号，确保与已加载的体检项、体检人信息一致
        appointmentNo: data.customer.uuid,
        place: data.dataForm.place,
        template: data.dataForm.template,
        item: items,
      },
      {
        headers: {
          satoken: localStorage.getItem("token"),
        },
      },
    );
    if (response.data.code === 200) {
      ElMessage.success({
        message: response.data.msg || "操作成功",
        duration: 1200,
        onClose: () => clearData(),
      });
    } else {
      ElMessage.error({
        message: response.data.msg || "操作失败",
        duration: 1200,
      });
    }
  } catch (error) {
    console.error("提交体检结果失败:", error);
    ElMessage.error("网络异常，稍后再试");
  }
};

</script>

<style lang="less" scoped>
@import url('doctor_checkup.less');
</style>
