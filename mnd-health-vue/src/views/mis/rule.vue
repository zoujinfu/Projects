<template>
    <div v-if="isAuth(['ROOT', 'RULE:SELECT'])">
        <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
            <el-form-item prop="ruleName">
                <el-input v-model="dataForm.ruleName" placeholder="规则名称" maxlength="20" class="input" clearable />
            </el-form-item>
            <el-form-item>
                <el-button type="primary" @click="searchHandle()">查询</el-button>
                <el-button type="primary" :disabled="!isAuth(['ROOT', 'RULE:INSERT'])" @click="addHandle()">
                    新增
                </el-button>
            </el-form-item>
        </el-form>
        <el-table :data="data.dataList" :header-cell-style="{ background: '#f5f7fa' }" border v-loading="data.loading">
            <el-table-column type="index" header-align="center" align="center" width="60" label="序号">
                <template #default="scope">
                    <span>{{ (data.pageIndex - 1) * data.pageSize + scope.$index + 1 }}</span>
                </template>
            </el-table-column>
            <el-table-column prop="ruleName" header-align="left" align="left" min-width="150" label="规则名称" />
            <el-table-column prop="remark" header-align="left" align="left" min-width="350" label="备注信息" />
            <el-table-column prop="count" header-align="center" align="center" min-width="80" label="关联套餐数量" />
            <el-table-column header-align="center" align="center" width="150" label="操作">
                <template #default="scope">
                    <el-button type="text" v-if="isAuth(['ROOT', 'RULE:UPDATE'])"
                        @click="updateHandle(scope.row.ruleId)">
                        修改
                    </el-button>
                    <el-button type="text" :disabled="scope.row.count > 0" v-if="isAuth(['ROOT', 'RULE:DELETE'])"
                        @click="deleteHandle(scope.row.ruleId)">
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

    <el-dialog :title="!dialog.dataForm.ruleId ? '新增' : '修改'" v-if="isAuth(['ROOT', 'RULE:INSERT', 'RULE:UPDATE'])"
        :close-on-click-modal="false" v-model="dialog.visible" custom-class="dialog" width="500px">
        <el-form :model="dialog.dataForm" ref="dialogForm" :rules="dialog.dataRule" label-width="80px">
            <el-form-item label="规则名称" prop="ruleName">
                <el-input v-model="dialog.dataForm.ruleName" maxlength="20" clearable />
            </el-form-item>
            <el-form-item label="规则内容" prop="ruleContent">
                <el-input v-model="dialog.dataForm.ruleContent" type="textarea" :rows="10" clearable />
            </el-form-item>
            <el-form-item label="备注信息">
                <el-input v-model="dialog.dataForm.remark" type="textarea" :rows="3" clearable />
            </el-form-item>
        </el-form>

        <template #footer>
            <span class="dialog-footer">
                <el-button @click="dialog.visible = false">取消</el-button>
                <el-button type="primary" @click="dataFormSubmit">确定</el-button>
            </span>
        </template>
    </el-dialog>
</template>

<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { nextTick, reactive, ref } from 'vue'

const form = ref()

const dataForm = reactive({
    ruleName: null,
})


const dataRule = reactive({
    ruleName: [
        {
            required: false,
            pattern: '^[a-zA-Z0-9\u4e00-\u9fa5]{1,20}$',
            message: '规则名称不正确',
        },
    ],
})

const data = reactive({
    dataList: [],
    pageIndex: 1,
    pageSize: 10,
    totalCount: 0,
    loading: false,
})

async function loadPageList() {
    try {
        data.loading = true;

        const response = await axios.get('/api/mis/rule/page', {
            params: {
                ruleName: dataForm.ruleName,
                pageNo: data.pageIndex,
                pageSize: data.pageSize,
            },
            headers: {
                satoken: localStorage.getItem('token') || '',
            },
        })

        if (response.data.code === 200) {
            const pageResult = response.data.data.pageResult
            data.dataList = pageResult.records
            data.totalCount = pageResult.total
        } else {
            ElMessage.error(response.data.msg || '加载失败')
        }
    } catch (error) {
        console.error('请求异常:', error)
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

const dialog = reactive({
    visible: false,
    dataForm: {
        ruleId: null,
        ruleName: null,
        remark: null,
        ruleContent: null,
    },
    dataRule: {
        ruleName: [
            { required: true, message: "规则名称不能为空" },
            {
                pattern: "^[a-zA-Z0-9\u4e00-\u9fa5]{1,20}$",
                message: "规则名称不正确",
            },
        ],
        ruleContent: [
            { required: true, trigger: "blur", message: "规则内容不能为空" },
        ],
    },
});

const dialogForm = ref();


const dataFormSubmit = async () => {
    try {
        await dialogForm.value.validate();

        const method = dialog.dataForm.ruleId == null ? 'post' : 'put';
        const response = await axios[method]('/api/mis/rule',
            {
                ruleId: dialog.dataForm.ruleId,
                ruleName: dialog.dataForm.ruleName,
                remark: dialog.dataForm.remark,
                ruleContent: dialog.dataForm.ruleContent,
            },
            {
                headers: {
                    satoken: localStorage.getItem('token')
                },
            }
        );

        if (response.data.code === 200) {
            dialog.visible = false;
            ElMessage.success({
                message: response.data.msg || '操作成功',
                duration: 1200,
                onClose: () => {
                    loadPageList();
                }
            });
        } else {
            ElMessage.error(response.data.msg || '操作失败，请重试');
        }
    } catch (error) {
        console.error("提交失败:", error);
        ElMessage.error("操作失败，请稍后重试");
    }
};
const addHandle = async () => {
    dialog.dataForm.ruleId = null;
    dialog.dataForm.remark = null;
    dialog.visible = true;
    await nextTick();
    dialogForm.value.resetFields();
};

const updateHandle = async (ruleId: number) => {
    try {
        const response = await axios.get("/api/mis/rule", {
            params: { ruleId },
            headers: { satoken: localStorage.getItem("token") },
        });
        if (response.data.code === 200) {
            Object.assign(dialog.dataForm, response.data.data.result);
            dialog.visible = true;
            // 重点，弹窗展示出来之后，清除可能残留的校验信息
            await nextTick();
            // 只清除校验信息，不会重置数据，这是和resetFields()最大的区别
            dialogForm.value?.clearValidate();
        } else {
            ElMessage.error(response.data.msg || "加载失败");
        }
    } catch (error) {
        console.error("查询失败:", error);
        ElMessage.error("获取规则详情失败，请重试");
    }
};



const deleteHandle = async (ruleId: number) => {
    try {
        await ElMessageBox.confirm("您确定要删除该促销规则吗？", "提示", {
            confirmButtonText: "确定",
            cancelButtonText: "取消",
        });

        const response = await axios.delete("/api/mis/rule", {
            params: { ruleId },
            headers: { satoken: localStorage.getItem("token") },
        });

        if (response.data.code === 200) {
            ElMessage.success({
                message: response.data.msg || "删除成功",
                duration: 1200,
                onClose: () => loadPageList(),
            });
        } else {
            ElMessage.error(response.data.msg || "删除失败，请重试");
        }
    } catch (error) {
        if (error !== "cancel") {
            console.error("删除失败:", error);
            ElMessage.error("删除失败，请稍后重试");
        }
    }
};
const sizeChangeHandle = (pageSize: number) => {
    data.pageIndex = 1
    data.pageSize = pageSize
    loadPageList()
}
const currentChangeHandle = (pageNo: number) => {
    data.pageIndex = pageNo
    loadPageList()
}
</script>
