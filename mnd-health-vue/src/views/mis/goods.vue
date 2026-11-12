<template>
    <div v-if="isAuth(['ROOT', 'GOODS:SELECT'])">
        <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
            <el-form-item prop="packageName">
                <el-input v-model="dataForm.packageName" placeholder="套餐名称" maxlength="50" class="input" clearable />
            </el-form-item>
            <el-form-item prop="packageCode">
                <el-input v-model="dataForm.packageCode" placeholder="套餐编号" maxlength="20" class="input" clearable />
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.packageType" class="input" placeholder="类别" clearable>
                    <el-option label="父母体检" value="父母体检" />
                    <el-option label="入职体检" value="入职体检" />
                    <el-option label="职场白领" value="职场白领" />
                    <el-option label="个人高端" value="个人高端" />
                    <el-option label="中青年体检" value="中青年体检" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.categoryId" class="input" placeholder="展示区" clearable>
                    <el-option label="活动专区" value="1" />
                    <el-option label="热卖套餐" value="2" />
                    <el-option label="新品推荐" value="3" />
                    <el-option label="孝敬父母" value="4" />
                    <el-option label="白领精英" value="5" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <el-button type="primary" @click="searchHandle()">查询</el-button>
                <el-button type="primary" :disabled="!isAuth(['ROOT', 'GOODS:INSERT'])"
                    @click="addHandle()">新增</el-button>
                <el-button type="danger" :disabled="!isAuth(['ROOT', 'GOODS:DELETE'])"
                    @click="deleteHandle()">批量删除</el-button>
            </el-form-item>
            <el-form-item class="mold">
                <el-radio-group v-model="dataForm.statusLabel" @change="searchHandle()">
                    <el-radio-button label="全部"></el-radio-button>
                    <el-radio-button label="已上架"></el-radio-button>
                    <el-radio-button label="已下架"></el-radio-button>
                </el-radio-group>
            </el-form-item>
        </el-form>
        <el-table :data="data.dataList" :header-cell-style="{ background: '#f5f7fa' }" border v-loading="data.loading"
            @selection-change="selectionChangeHandle">
            <el-table-column type="selection" header-align="center" align="center" width="50"
                :selectable="selectable" />
            <el-table-column type="index" header-align="center" align="center" width="60" label="序号">
                <template #default="scope">
                    <span>{{
                        (data.pageIndex - 1) * data.pageSize + scope.$index + 1
                    }}</span>
                </template>
            </el-table-column>
            <el-table-column prop="packageName" header-align="center" align="center" min-width="250" label="套餐名称" />
            <el-table-column prop="packageCode" header-align="left" align="left" min-width="130" label="套餐编号" />

            <el-table-column header-align="center" align="center" min-width="80" label="现价">
                <template #default="scope">
                    <span>￥{{ scope.row.currentPrice }}</span>
                </template>
            </el-table-column>

            <el-table-column header-align="center" align="center" min-width="100" label="原价">
                <template #default="scope">
                    <span>￥{{ scope.row.originalPrice }}</span>
                </template>
            </el-table-column>
            <el-table-column prop="ruleName" header-align="center" align="center" min-width="100" label="促销方案" />
            <el-table-column prop="salesVolume" header-align="center" align="center" min-width="100" label="销量" />
            <el-table-column prop="packageType" header-align="center" align="center" min-width="100" label="类型" />
            <el-table-column header-align="center" align="center" min-width="100" label="体检内容">
                <template #default="scope">
                    <span :class="scope.row.hasDocument ? 'link-blue' : 'link-red'"
                        @click="documentHandle(scope.row.id, scope.row.hasDocument)">
                        {{ scope.row.hasDocument ? "有文档" : "无文档" }}
                    </span>
                </template>
            </el-table-column>
            <el-table-column prop="status" header-align="center" align="center" min-width="80" label="状态">
                <template #default="scope">
                    <el-switch v-model="scope.row.status" inline-prompt style="
                            --el-switch-on-color: #13ce66;
                            --el-switch-off-color: #ff4949;
                        " active-text="上架" inactive-text="下架" :active-value="1" :inactive-value="0"
                        :disabled="!scope.row.hasDocument"
                        @change="changeSwitchHandle(scope.row.id, scope.row.status)" />
                </template>
            </el-table-column>
            <el-table-column header-align="center" align="center" width="150" label="操作">
                <template #default="scope">
                    <el-button type="text" :disabled="!scope.row.status" @click="viewHandle(scope.row.id)">
                        预览
                    </el-button>
                    <el-button type="text" v-if="isAuth(['ROOT', 'GOODS:UPDATE'])" :disabled="scope.row.status"
                        @click="updateHandle(scope.row.id)">
                        修改
                    </el-button>
                    <el-button type="text" v-if="isAuth(['ROOT', 'GOODS:DELETE'])"
                        :disabled="scope.row.salesVolume > 0 || scope.row.status" @click="deleteHandle(scope.row.id)">
                        删除
                    </el-button>
                </template>
            </el-table-column>
        </el-table>
        <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle"
            :current-page="data.pageIndex" :page-sizes="[10, 20, 50]" :page-size="data.pageSize"
            :total="data.totalCount" layout="total, sizes, prev, pager, next, jumper">
        </el-pagination>
    </div>

    <el-dialog :title="!goodsDialog.dataForm.id ? '新增' : '修改'" v-if="isAuth(['ROOT', 'GOODS:INSERT', 'GOODS:UPDATE'])"
        :close-on-click-modal="false" v-model="goodsDialog.visible" width="750px">
        <el-form :model="goodsDialog.dataForm" ref="dialogForm" :rules="goodsDialog.dataRule" label-width="80px">
            <el-form-item label="套餐名称" prop="packageName">
                <el-input v-model="goodsDialog.dataForm.packageName" maxlength="50" clearable />
            </el-form-item>
            <el-form-item label="套餐编号" prop="packageCode">
                <el-input v-model="goodsDialog.dataForm.packageCode" maxlength="20" clearable />
            </el-form-item>
            <el-form-item label="简介信息" prop="description">
                <el-input type="textarea" v-model="goodsDialog.dataForm.description" :rows="4" maxlength="200"
                    clearable />
            </el-form-item>
            <el-form-item label="套餐原价" prop="originalPrice">
                <el-input v-model="goodsDialog.dataForm.originalPrice" placeholder="输入原价" class="price" maxlength="20"
                    clearable>
                    <template #append> 元 </template>
                </el-input>
                <span class="desc">提示：价格精确到分（小数点后两位）</span>
            </el-form-item>
            <el-form-item label="套餐现价" prop="currentPrice">
                <el-input v-model="goodsDialog.dataForm.currentPrice" placeholder="输入现价" class="price" maxlength="20"
                    clearable>
                    <template #append> 元 </template>
                </el-input>
                <span class="desc">提示：价格精确到分（小数点后两位）</span>
            </el-form-item>
            <el-form-item label="折扣列表">
                <el-select v-model="goodsDialog.dataForm.promotionId" placeholder="选择折扣信息" clearable>
                    <el-option :label="one.ruleName" :value="one.ruleId" v-for="one in goodsDialog.ruleList"
                        :key="one.ruleId" />
                </el-select>
            </el-form-item>
            <el-form-item label="封面图片" prop="coverImage">
                <el-upload class="image-uploader" :action="goodsDialog.upload.action"
                    :headers="goodsDialog.upload.headers" :data="goodsDialog.upload.data" :show-file-list="false"
                    accept=".jpg,.jpeg" :on-success="imageUploadSuccess" :before-upload="imageBeforeUpload"
                    :on-error="imageUploadError">
                    <img v-if="goodsDialog.imageUrl" :src="goodsDialog.imageUrl" class="image" />
                    <el-icon v-else class="image-uploader-icon">
                        <Plus />
                    </el-icon>
                </el-upload>
            </el-form-item>
            <el-form-item label="套餐类别" prop="packageType">
                <el-select v-model="goodsDialog.dataForm.packageType" placeholder="检查类别" clearable>
                    <el-option label="父母体检" value="父母体检" />
                    <el-option label="入职体检" value="入职体检" />
                    <el-option label="职场白领" value="职场白领" />
                    <el-option label="个人高端" value="个人高端" />
                    <el-option label="中青年体检" value="中青年体检" />
                </el-select>
            </el-form-item>
            <el-form-item label="特征标签">
                <div class="tag-row">
                    <el-input class="tag-input" v-model="goodsDialog.newTag" clearable @keyup.enter="enterTag" />
                    <span class="desc">提示：输入标签后按回车键</span>
                </div>
                <div class="tags">
                    <el-tag v-for="one in goodsDialog.dataForm.tags" :key="one" closable :disable-transitions="false"
                        @close="closeTag(one)">
                        {{ one }}
                    </el-tag>
                </div>
            </el-form-item>
            <el-form-item label="展示区" prop="categoryId">
                <el-select v-model="goodsDialog.dataForm.categoryId" placeholder="选择展示区" clearable>
                    <el-option label="活动专区" value="1" />
                    <el-option label="热卖套餐" value="2" />
                    <el-option label="新品推荐" value="3" />
                    <el-option label="孝敬父母" value="4" />
                    <el-option label="白领精英" value="5" />
                </el-select>
            </el-form-item>
            <el-form-item label="体检内容">
                <el-row :gutter="10" class="item-row" v-for="(one, $index) in goodsDialog.item" :key="$index">
                    <el-col :span="6">
                        <el-select v-model="one.type" placeholder="检查类别" clearable>
                            <el-option label="科室检查" value="科室检查" />
                            <el-option label="实验室检查" value="实验室检查" />
                            <el-option label="医技检查" value="医技检查" />
                            <el-option label="其他检查" value="其他检查" />
                        </el-select>
                    </el-col>
                    <el-col :span="6">
                        <el-input v-model="one.title" placeholder="体检项目" maxlength="50" clearable />
                    </el-col>
                    <el-col :span="11">
                        <el-input v-model="one.content" placeholder="体检内容" maxlength="500" clearable />
                    </el-col>
                    <el-col :span="1">
                        <el-button type="primary" :icon="Delete" @click="deleteItem($index)" />
                    </el-col>
                </el-row>
            </el-form-item>
        </el-form>
        <template #footer>
            <span class="dialog-footer">
                <el-button type="danger" @click="addItem">添加项目</el-button>
                <el-button @click="goodsDialog.visible = false">取消</el-button>
                <el-button type="primary" @click="dataFormSubmit">确定</el-button>
            </span>
        </template>
    </el-dialog>
    <el-dialog title="提示信息" v-if="isAuth(['ROOT', 'GOODS:INSERT', 'GOODS:UPDATE'])" v-model="documentDialog.visible"
        width="350px">
        <div class="message-content">
            <el-icon :size="18" class="icon">
                <WarningFilled />
            </el-icon>
            <p>
                请您选择【上传】或者【下载】体检内容文档？如果未上传体检内容文档，则体检套餐将无法上架。
            </p>
        </div>
        <!-- 
    1. 上传功能：
       - 使用el-upload组件实现Excel文件上传
       - 上传地址：uploadAction【需要定义一个单独的计算属性】
       - 请求头：documentDialog.upload.headers（通常包含认证信息）
       - 只接受.xlsx格式文件
       - 上传前校验：documentBeforeUpload（校验文件格式、大小等）
       - 上传成功回调：documentUploadSuccess（处理上传结果）
       - 上传失败回调：documentUploadError（错误处理）
       - 显示为带Upload图标的成功样式按钮
  
    2. 下载功能：
       - 使用el-button实现文件下载
       - 带Download图标的主样式按钮
       - 禁用条件：!documentDialog.data.hasDocument（未通过审核时禁用下载）
       - 点击事件：documentDownloadHandle（触发下载操作）
  -->
        <template #footer>
            <span class="document-dialog-footer">
                <el-upload :action="uploadAction" :show-file-list="false" :headers="documentDialog.upload.headers"
                    accept=".xlsx" :before-upload="documentBeforeUpload" :on-success="documentUploadSuccess"
                    :on-error="documentUploadError">
                    <el-button type="success" :icon="Upload" class="uploadBtn">上传</el-button>
                </el-upload>
                <el-button type="primary" :icon="Download" class="downloadBtn"
                    :disabled="!documentDialog.data.hasDocument" @click="documentDownloadHandle">
                    下载
                </el-button>
            </span>
        </template>
    </el-dialog>
</template>

<script lang="ts" setup>
import { isAuth } from "@/utils/auth";
import { minioUrl } from "@/utils/minio";
import { Delete, Download, Plus, Upload, WarningFilled } from "@element-plus/icons-vue";
import axios from "axios";
import { ElMessage, ElMessageBox } from "element-plus";
import type { UploadRawFile } from "element-plus";
import { computed, nextTick, reactive, ref } from "vue";
import router from "../../router/index";

const form = ref();
const dialogForm = ref();


const documentDialog = reactive({
    visible: false,
    upload: {
        headers: {
            satoken: localStorage.getItem("token"),
        },
    },
    data: {
        id: null as number | null,
        hasDocument: null as boolean | null,
    },
});

const uploadAction = computed(() => {
    return `/api/mis/goods/${documentDialog.data.id}/examItems`;
});

// 体检内容文档上传：只接受 .xlsx，且不超过 20MB
const documentBeforeUpload = (file: UploadRawFile) => {
    const fileSize = file.size / 1024 / 1024;
    if (fileSize > 20) {
        ElMessage.error("文件不能超过20MB");
        return false;
    }
    return true;
};

// 上传成功：后端返回 code = 200 表示体检内容文档已保存到 MinIO
const documentUploadSuccess = (response: any) => {
    if (response.code === 200) {
        documentDialog.visible = false;
        ElMessage.success({
            message: "文件上传成功",
            duration: 1200,
            onClose: () => loadPageList(),
        });
    } else {
        ElMessage.error(response.msg || "上传失败");
    }
};

const documentUploadError = (error: any) => {
    console.error("文件上传失败:", error);
    ElMessage.error("文件上传失败，请稍后重试");
};
const documentDownloadHandle = async () => {
    try {
        const res = await axios.get(
            `/api/mis/goods/${documentDialog.data.id}/examItems`,
            {
                responseType: "blob",
                headers: {satoken: localStorage.getItem("token")},
            },
        );

        const contentType = String(res.headers["Content-Type"]);
        if (contentType.indexOf("application/json") !== -1) {
            const text = await res.data.text();
            ElMessage.error(JSON.parse(text).msg || "下载失败");
            return;
        }

        const url = URL.createObjectURL(new Blob([res.data]));
        const a = document.createElement("a");
        a.href = url;
        a.download = `${documentDialog.data.id}.xlsx`;
        a.click();
        URL.revokeObjectURL(url);
        documentDialog.visible = false;
    } catch (e) {
        ElMessage.error("下载失败");
    }
};


const goodsDialog: any = reactive({
    visible: false,
    newTag: null,
    imageUrl: null,
    ruleList: [],
    item: [
        {
            type: null,
            title: null,
            content: null,
        },
    ],
    dataForm: {
        id: null,
        packageName: null,
        packageCode: null,
        description: null,
        originalPrice: null,
        currentPrice: null,
        promotionId: null,
        coverImage: null,
        packageType: null,
        tags: [],
        categoryId: null,
    },
    upload: {
        action: "/api/mis/goods/images",
        headers: {
            satoken: localStorage.getItem("token"),
        },
        data: {
            id: null,
        },
    },
    dataRule: {
        packageName: [
            { required: true, message: "名称不能为空" },
            { min: 2, message: "名称不能少于2个字符" },
            { pattern: "^[a-zA-Z0-9\u4e00-\u9fa5]{2,50}$", message: "名称格式错误" },
        ],
        packageCode: [
            { required: true, message: "编号不能为空" },
            { min: 6, message: "编号不能少于6个字符" },
            { pattern: "^[a-zA-Z0-9]{6,20}$", message: "编号格式错误" },
        ],
        description: [{ required: true, message: "简介信息不能为空" }],
        originalPrice: [
            { required: true, message: "价格不能为空" },
            {
                pattern: "(^[1-9]([0-9]+)?(\\.[0-9]{1,2})?$)|(^(0){1}$)|(^[0-9]\\.[0-9]([0-9])?$)",
                message: "价格不正确",
            },
        ],
        currentPrice: [
            { required: true, message: "价格不能为空" },
            {
                pattern: "(^[1-9]([0-9]+)?(\\.[0-9]{1,2})?$)|(^(0){1}$)|(^[0-9]\\.[0-9]([0-9])?$)",
                message: "价格不正确",
            },
        ],
        coverImage: [{ required: true, message: "没有上传封面图片" }],
        packageType: [{ required: true, message: "没有选择套餐类别" }],
    },
});

const dataForm = reactive({
    packageName: null,
    packageCode: null,
    packageType: null,
    categoryId: null,
    statusLabel: "全部",
    status: null,
});

const dataRule = reactive({
    packageName: [
        {
            pattern: "^[a-zA-Z0-9\u4e00-\u9fa5]{1,50}$",
            message: "关键字内容不正确",
        },
    ],
    packageCode: [
        { min: 6, message: "编号不能少于6个字符" },
        { pattern: "^[a-zA-Z0-9]{6,20}$", message: "编号格式错误" },
    ],
});

const data = reactive({
    loading: false,
    dataList: [],
    pageIndex: 1,
    pageSize: 10,
    totalCount: 0,
    selections: [] as any[],
});

const loadPageList = async () => {
    data.loading = true;
    try {
        let status: boolean | null = null;
        if (dataForm.statusLabel === "已上架") {
            status = true;
        } else if (dataForm.statusLabel === "已下架") {
            status = false;
        }
        const response = await axios.get("/api/mis/goods/list", {
            params: {
                pageNo: data.pageIndex,
                pageSize: data.pageSize,
                packageName: dataForm.packageName,
                packageCode: dataForm.packageCode,
                packageType: dataForm.packageType,
                categoryId: dataForm.categoryId,
                status,
            },
            headers: {
                satoken: localStorage.getItem("token"),
            },
        });
        const result = response.data;
        if (result.code === 200) {
            const pageResult = result.data.pageResult;
            data.dataList = pageResult.records;
            data.totalCount = pageResult.total;
        } else {
            ElMessage.error(result.msg || "加载套餐列表失败");
        }
    } catch (error) {
        ElMessage.error("网络异常，稍后再试");
    } finally {
        data.loading = false;
    }
};

loadPageList();

const loadRuleList = async () => {
    try {
        const response = await axios.get("/api/mis/rule/list", {
            headers: {
                satoken: localStorage.getItem("token"),
            },
        });
        const result = response.data;
        if (result.code === 200) {
            goodsDialog.ruleList = result.data.ruleList || [];
        } else {
            ElMessage.error(result.msg || "加载折扣列表失败");
        }
    } catch (error) {
        ElMessage.error("网络异常，稍后再试");
    }
};

loadRuleList();

const searchHandle = async () => {
    try {
        await form.value.validate();
    } catch {
        return;
    }
    data.pageIndex = 1;
    loadPageList();
};

const resetDialog = () => {
    goodsDialog.imageUrl = null;
    goodsDialog.newTag = null;
    goodsDialog.dataForm.tags = [];
    goodsDialog.item = [
        {
            type: null,
            title: null,
            content: null,
        },
    ];
    goodsDialog.upload.data.id = null;
};

const addHandle = async () => {
    dialogForm.value?.resetFields();

    goodsDialog.dataForm.id = null;
    goodsDialog.dataForm.promotionId = null;
    goodsDialog.dataForm.coverImage = null;
    goodsDialog.newTag = null;
    goodsDialog.dataForm.tags = [];
    goodsDialog.imageUrl = null;
    goodsDialog.item = [{}];    

    await loadRuleList();

    goodsDialog.visible = true;
};

const updateHandle = async (id: number) => {
  // 1. 先显示弹窗（让用户立即看到响应）
  goodsDialog.visible = true;

  // 2. 等待 DOM 渲染完成，获取表单实例
  await nextTick();
  // 重置表单校验状态，清除旧数据的错误提示
  dialogForm.value?.resetFields();

  // 3. 清空旧数据，避免残留上一次的数据
  goodsDialog.dataForm.id = id;
  goodsDialog.dataForm.coverImage = null;
  goodsDialog.dataForm.tags = [];
  goodsDialog.dataForm.promotionId = null;
  goodsDialog.imageUrl = null;
  goodsDialog.item = [{}]; // 至少保留一行空项目，方便用户填写
  goodsDialog.newTag = null;

  // 4. 并行加载数据（折扣列表和套餐详情同时请求，节省时间）
  try {
    await Promise.all([loadRuleList(), loadGoodsDetail(id)]);
  } catch (e) {
    console.error("加载失败", e);
  }
};

const loadGoodsDetail = async (id: number) => {
  try {
    // 发送 GET 请求获取套餐详情
    const response = await axios.get(`/api/mis/goods/${id}`, {
      headers: { satoken: localStorage.getItem("token") },
    });

    const result = response.data.data.goods;

    // === 回填基础信息 ===
    goodsDialog.dataForm.packageCode = result.packageCode;
    goodsDialog.dataForm.packageName = result.packageName;
    goodsDialog.dataForm.description = result.description;
    goodsDialog.dataForm.coverImage = result.coverImage;
    goodsDialog.dataForm.originalPrice = result.originalPrice;
    goodsDialog.dataForm.currentPrice = result.currentPrice;
    goodsDialog.dataForm.packageType = result.packageType;
    goodsDialog.dataForm.tags = result.tags || []; // 后端可能返回 null，兜底为空数组
    goodsDialog.dataForm.categoryId = result.categoryId
      ? String(result.categoryId)
      : null;
    goodsDialog.dataForm.promotionId = result.ruleId || null;

    // 图片预览地址（MinIO 服务地址 + 图片相对路径）
    goodsDialog.imageUrl = `${minioUrl}/${result.coverImage}`;

    // === 收集体检项目，按类型分组 ===
    // key: 后端字段名, value: 前端显示的分类名称
    const typeMap = {
      departmentExam: "科室检查",
      labExam: "实验室检查",
      medicalExam: "医技检查",
      otherExam: "其他检查",
    };

    const items: any[] = [];
    for (const [key, label] of Object.entries(typeMap)) {
      const exams = result[key];
      if (Array.isArray(exams) && exams.length > 0) {
        for (const one of exams) {
          items.push({
            type: label,
            title: one.title,
            content: one.content,
          });
        }
      }
    }
    // 有数据则显示，无数据则保留一行空行方便添加
    goodsDialog.item = items.length ? items : [{}];
  } catch (e) {
    console.error("加载套餐详情失败", e);
    ElMessage.error("加载套餐详情失败");
  }
};

const imageBeforeUpload = (file: any) => {
    const isJpg =
        file.type === "image/jpeg" || file.name.endsWith(".jpg") || file.name.endsWith(".jpeg");
    if (!isJpg) {
        ElMessage.error("封面图片只能是JPG格式");
        return false;
    }
    const isLt2M = file.size / 1024 / 1024 < 2;
    if (!isLt2M) {
        ElMessage.error("封面图片不能超过2MB");
        return false;
    }
    return true;
};

const imageUploadSuccess = (response: any) => {
    if (response.code === 200) {
        const data = response.data;
        const url = typeof data === "string" ? data : data && (data.url || data.imageUrl || data.path);
        if (!url) {
            ElMessage.error("上传成功但未返回图片地址");
            return;
        }
        goodsDialog.imageUrl = url;
        goodsDialog.dataForm.coverImage = url;
    } else {
        ElMessage.error(response.msg || "图片上传失败");
    }
};

const imageUploadError = () => {
    ElMessage.error("图片上传失败");
};

const enterTag = () => {
    const newTag = goodsDialog.newTag?.trim();
    if (!newTag) return;
    
    if (goodsDialog.dataForm.tags.includes(newTag)) {
        ElMessage.warning("不能添加重复标签");
        return;
    }

    goodsDialog.dataForm.tags.push(newTag); 
    goodsDialog.newTag = null;
};

const closeTag = (tag: string) => {
    goodsDialog.dataForm.tags = goodsDialog.dataForm.tags.filter(
        (one: string) => one !== tag
    );
};

const deleteItem = (index: string | number) => {
  if (goodsDialog.item.length === 1) {
    ElMessage.warning("不能全部删除");
  } else {
    goodsDialog.item.splice(index, 1);
  }
};

const addItem = () => {
  goodsDialog.item.push({});
};


interface ExamItem {
  title: string;
  content: string;
}

const dataFormSubmit = async () => {
  // 表单校验
  try {
    await dialogForm.value.validate();
  } catch {
    return;
  }

  // 收集体检项目
  let departmentExam: ExamItem[] = [];
  let labExam: ExamItem[] = [];
  let medicalExam: ExamItem[] = [];
  let otherExam: ExamItem[] = [];

  for (const item of goodsDialog.item) {
    const { type, title, content } = item;
    if (!type) {
      ElMessage.error("体检类别不能为空");
      return;
    }
    if (!title?.trim()) {
      ElMessage.error("体检项目不能为空");
      return;
    }
    if (!content?.trim()) {
      ElMessage.error("体检内容不能为空");
      return;
    }

    const examItem = { title: title.trim(), content: content.trim() };
    if (type === "科室检查") departmentExam.push(examItem);
    else if (type === "实验室检查") labExam.push(examItem);
    else if (type === "医技检查") medicalExam.push(examItem);
    else if (type === "其他检查") otherExam.push(examItem);
  }

  // 构造提交数据
  const { dataForm } = goodsDialog;
  const sendData = {
    id: dataForm.id,
    packageCode: dataForm.packageCode,
    packageName: dataForm.packageName,
    description: dataForm.description,
    coverImage: dataForm.coverImage,
    originalPrice: dataForm.originalPrice,
    currentPrice: dataForm.currentPrice,
    packageType: dataForm.packageType,
    tags: dataForm.tags,
    categoryId: dataForm.categoryId,
    promotionId: dataForm.promotionId,
    departmentExam: departmentExam.length ? departmentExam : null,
    labExam: labExam.length ? labExam : null,
    medicalExam: medicalExam.length ? medicalExam : null,
    otherExam: otherExam.length ? otherExam : null,
  };

  // 发送请求
  try {
    const method = !!dataForm.id ? "put" : "post";
    const response = await axios[method]("/api/mis/goods", sendData, {
      headers: { satoken: localStorage.getItem("token") },
    });

    if (response.data.code === 200) {
      ElMessage.success("操作成功");
      goodsDialog.visible = false;
      loadPageList();
    } else {
      ElMessage.error(response.data.msg || "操作失败");
    }
  } catch (e) {
    console.error("提交失败", e);
    ElMessage.error("操作失败");
  }
};

const selectionChangeHandle = (values: any[]) => {
    data.selections = values;
};

const selectable = (row: any) => {
    return !(row.salesVolume > 0 || row.status);
};

const sizeChangeHandle = (pageSize: number) => {
    data.pageIndex = 1;
    data.pageSize = pageSize;
    loadPageList();
};

const currentChangeHandle = (pageIndex: number) => {
    data.pageIndex = pageIndex;
    loadPageList();
};

const changeSwitchHandle = async (id: number, status: number) => {
    try {
        const response = await axios.put(
            `/api/mis/goods/${id}/status/${status}`,
            null,
            {
                headers: {
                    satoken: localStorage.getItem("token"),
                },
            }
        );
        const result = response.data;
        if (result.code === 200) {
            ElMessage({
                message: "操作成功",
                type: "success",
                duration: 1200,
            });
        } else {
            ElMessage.error(result.msg || "操作失败");
        }
    } catch (error) {
        ElMessage.error("网络异常，稍后再试");
    }
};

const viewHandle = (id: number) => {
    router.push({
        name: "FrontGoods",
        params: {
            id: id,
        },
    });
};

const documentHandle = (id: number, hasDocument: boolean) => {
    documentDialog.data.id = id;
    documentDialog.data.hasDocument = hasDocument;
    documentDialog.visible = true;
};

const deleteHandle = async (id?: number) => {
  const ids = id ? [id] : data.selections.map((row: any) => row.id);

  if (ids.length === 0) {
    ElMessage.warning("请选择要删除的记录");
    return;
  }

  try {
    await ElMessageBox.confirm("您确定要删除吗？", "提示", {
      confirmButtonText: "确定",
      cancelButtonText: "取消",
      type: "warning",
    });

    const response = await axios.delete("/api/mis/goods/batch", {
      headers: { satoken: localStorage.getItem("token") },
      data: { ids },
    });

    if (response.data.code === 200) {
      ElMessage.success({
        message: "删除成功",
        duration: 1200,
        onClose: () => loadPageList(),
      });
    } else {
      ElMessage.warning("删除失败");
    }
  } catch (e) {
    // 用户取消或其他错误，静默处理
  }
};
</script>

<style lang="less" scoped>
@import url("goods.less");
</style>
