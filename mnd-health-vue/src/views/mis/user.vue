<template>
    <div v-if="isAuth(['ROOT', 'USER:SELECT'])">
		<!-- 没有el-form同样可以显示页面，为什么用它？主要是用它来完成表单验证功能 -->
		<!-- :inline=" true" 表示控件排成一行 -->
        <!-- :model="dataForm" 表单数据绑定 -->
        <!-- :rules="dataRule" 关联验证规则 -->
        <!-- ref="form" 这个给表单起个名，以后获取表单通过名字来获取 -->
        <el-form :inline="true" :model="dataForm" :rules="dataRule" ref="form">
            <!-- prop="name" 对应的就是 dataRule 中的 name 属性，这样就关联上验证了 -->
            <el-form-item prop="name">
                <!-- class="input" 是自己设置的样式，用来设置表单控件宽度，因为默认情况下，表单控件太宽了 -->
                <el-input v-model="dataForm.name" placeholder="姓名" maxlength="10" class="input" clearable />
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.sex" class="input" placeholder="性别" clearable>
                    <el-option label="男" value="男" />
                    <el-option label="女" value="女" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.role" class="input" placeholder="角色" clearable>
                    <!-- 这个位置将来模型层有数据了，自然就显示了 -->
                    <el-option v-for="one in dataForm.roleList" :key="one.roleId" :label="one.roleName"
                        :value="one.roleId" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.deptId" class="input" placeholder="部门" clearable>
                    <!-- 这个位置也是这样，将来发送ajax请求之后就有数据了 -->
                    <el-option v-for="one in dataForm.deptList" :key="one.deptId" :label="one.deptName"
                        :value="one.deptId" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <el-select v-model="dataForm.status" class="input" placeholder="状态" clearable>
                    <el-option label="在职" value="1" />
                    <el-option label="离职" value="2" />
                </el-select>
            </el-form-item>
            <el-form-item>
                <!-- 这些事件对应的函数还没有写，后面写 -->
                <el-button type="primary" @click="searchHandle()">查询</el-button>
                <!-- 当前用户至少有 ROOT或者USER:INSERT中的任何一个权限，这个按钮才能使用 -->
                <el-button type="primary" :disabled="!isAuth(['ROOT', 'USER:INSERT'])" @click="addHandle()">
                    新增
                </el-button>
                <!-- 当前用户至少有 ROOT或者USER:DELETE中的任何一个权限，这个按钮才能使用 -->
                <el-button type="danger" :disabled="!isAuth(['ROOT', 'USER:DELETE'])" @click="deleteHandle()">
                    批量删除
                </el-button>
            </el-form-item>
        </el-form>
        <!-- :data="data.dataList" 为表格提供数据，现代开发不需要写v-for，
 直接底层自动从数组中取出数据遍历生成表格行，data.dataList存储的是
 当前页数据，不是数据库中全部数据 -->
        <!-- :header-cell-style 设置表头背景色 -->
        <!-- border 表示表格的每个单元格都有边框 -->
        <!-- v-loading="data.loading" 决定是否显示加载动画 -->
        <!-- @selection-change="selectionChangeHandle" 勾选复选框时的回调 -->
        <el-table :data="data.dataList" :header-cell-style="{ background: '#f5f7fa' }" border v-loading="data.loading"
            @selection-change="selectionChangeHandle">
            <!-- type="selection" 规定这一列是复选框列 -->
            <!-- header-align="center" 表示表头内容居中 -->
            <!-- align="center" 表示列中数据居中 -->
            <el-table-column type="selection" header-align="center" align="center" width="50"
                :selectable="handleSelectable" />

            <!-- 这一列是序号，不是主键值。 -->
            <!-- type="index" 告诉EP组件，这一列不用绑定数据，是生成行号的 -->
            <el-table-column type="index" header-align="center" align="center" width="60" label="序号">
                <!-- 
        scope 是一个回调参数，它包含了当前这行表格数据的所有信息。
        可以把它理解成一个数据快递包，ElTable 会自动把这一行的数据
        “打包”好，通过 scope 传递给你。 
        scope.$index: 当前行在【当前页面】的索引（从0开始）
        scope.row: 当前行的完整数据对象 
        scope.column: 当前列的信息
        scope.store: 表格的状态管理
    -->
                <template #default="scope">
                    <!-- 这是序号的算法 -->
                    <span>{{ (data.pageIndex - 1) * data.pageSize + scope.$index + 1 }}</span>
                </template>
            </el-table-column>
            <!-- prop="name" 这个 name是后端java对象的属性名 -->
            <el-table-column prop="realName" header-align="center" align="center" min-width="100" label="姓名" />
            <el-table-column prop="gender" header-align="center" align="center" min-width="60" label="性别" />
            <el-table-column prop="mobile" header-align="center" align="center" min-width="130" label="电话" />
            <!-- :show-overflow-tooltip="true" 设置为true表示采用缩略显示 -->
            <el-table-column prop="email" header-align="center" align="center" min-width="240" label="邮箱"
                :show-overflow-tooltip="true" />
            <el-table-column prop="hireDate" header-align="center" align="center" min-width="130" label="入职日期" />
            <el-table-column prop="roles" header-align="center" align="center" min-width="150" label="角色"
                :show-overflow-tooltip="true" />
            <el-table-column prop="deptName" header-align="center" align="center" min-width="120" label="部门" />
            <el-table-column prop="userStatus" header-align="center" align="center" min-width="100" label="状态" />
            <el-table-column header-align="center" align="center" width="150" label="操作">
                <template #default="scope">
                    <!-- type="text" 表示按钮没有边框，看起来像文字。 -->
                    <el-button type="text" v-if="isAuth(['ROOT', 'USER:UPDATE'])"
                        @click="updateHandle(scope.row.userId)">
                        修改
                    </el-button>
                    <el-button type="text" v-if="isAuth(['ROOT', 'USER:UPDATE'])"
                        :disabled="scope.row.userStatus == '离职' || scope.row.isSuperAdmin"
                        @click="dismissHandle(scope.row.userId)">
                        离职
                    </el-button>
                    <el-button type="text" :disabled="scope.row.isSuperAdmin" v-if="isAuth(['ROOT', 'USER:DELETE'])"
                        @click="deleteHandle(scope.row.userId)">
                        删除
                    </el-button>
                </template>
            </el-table-column>
        </el-table>
        <!-- EP组件库的分页组件 -->
        <!-- :current-page 当前页码 -->
        <!-- :page-size 每页显示多少条记录 -->
        <!-- :total 总记录条数 -->
        <!-- :page-sizes  它定义了一个下拉选择框，让用户可以快速切换每页显示的数据条数-->
        <!-- layout 分页最下面一行显示什么内容，顺序是怎样的 -->
        <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle"
            :current-page="data.pageIndex" :page-sizes="[10, 20, 50]" :page-size="data.pageSize"
            :total="data.totalCount" layout="total, sizes, prev, pager, next, jumper"></el-pagination>
    </div>
    <!-- :title 是动态的，是新增还是修改，看id是不是null，是null就是新增 -->
    <!-- :close-on-click-modal="false" 设置点击模态窗口之外的阴影是否隐藏模态窗口，false不隐藏 -->
    <!-- v-model="dialog.visible" 控制模态窗口隐藏/显示 -->
    <el-dialog v-if="isAuth(['ROOT', 'USER:INSERT', 'USER:UPDATE'])" :title="!dialog.dataForm.id ? '新增' : '修改'"
        :close-on-click-modal="false" v-model="dialog.visible" width="450px">
        <!-- :model="dialog.dataForm" 表单上绑定的数据 -->
        <!-- ref="dialogForm" 给表单起个名字 -->
        <!-- :rules="dialog.dataRule" 给表单关联校验规则 -->
        <el-form :model="dialog.dataForm" ref="dialogForm" :rules="dialog.dataRule" label-width="80px">
            <!-- prop="username"是将username的校验规则绑定到表单项上 -->
            <el-form-item label="用户名" prop="username">
                <el-input v-model="dialog.dataForm.username" maxlength="20" clearable />
            </el-form-item>
            <!-- v-if="!dialog.update" 用来决定密码框显示还是隐藏 -->
            <el-form-item label="密码" prop="password" v-if="!dialog.update">
                <el-input type="password" v-model="dialog.dataForm.password" maxlength="20" clearable />
            </el-form-item>

            <el-form-item label="姓名" prop="realName">
                <el-input v-model="dialog.dataForm.realName" maxlength="10" clearable />
            </el-form-item>
            <el-form-item label="性别" prop="gender">
                <el-select v-model="dialog.dataForm.gender" clearable>
                    <el-option label="男" value="男"></el-option>
                    <el-option label="女" value="女"></el-option>
                </el-select>
            </el-form-item>
            <el-form-item label="电话" prop="mobile">
                <el-input v-model="dialog.dataForm.mobile" maxlength="11" clearable />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
                <el-input v-model="dialog.dataForm.email" maxlength="200" clearable />
            </el-form-item>
            <el-form-item label="入职日期" prop="hireDate">
                <!-- type="date" 表示日期的格式只需要年月日 -->
                <!-- :editable="false" 表示用户不可输入，只能鼠标操作 -->
                <!-- value-format="YYYY-MM-DD" 表示js代码读取日期时的日期格式 -->
                <el-date-picker v-model="dialog.dataForm.hireDate" type="date" placeholder="选择日期" :editable="false"
                    format="YYYY-MM-DD" value-format="YYYY-MM-DD" />
            </el-form-item>
            <el-form-item label="角色" prop="role">
                <!-- multiple 表示可以多选 -->
                <el-select v-model="dialog.dataForm.role" placeholder="选择角色" class="dialog-input" multiple clearable>
                    <el-option v-for="one in dataForm.roleList" :key="one.roleId" :label="one.roleName"
                        :value="one.roleId" :disabled="one.roleName == '超级管理员'"></el-option>
                </el-select>
            </el-form-item>
            <el-form-item label="部门">
                <el-select v-model="dialog.dataForm.deptId" placeholder="选择部门" class="dialog-input" clearable>
                    <el-option v-for="one in dataForm.deptList" :key="one.deptId" :label="one.deptName"
                        :value="one.deptId" />
                </el-select>
            </el-form-item>
        </el-form>

        <!-- 页脚区 -->
        <template #footer>
            <span class="dialog-footer">
                <!-- 直接将 dialog.visible 设置为false 就隐藏了。 -->
                <el-button @click="dialog.visible = false">取消</el-button>
                <el-button type="primary" @click="dataFormSubmit()">确定</el-button>
            </span>
        </template>
    </el-dialog>
</template>

<script lang="ts" setup>
import { isAuth } from '@/utils/auth'
import axios from 'axios'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox } from 'element-plus'
import { nextTick, reactive, ref } from 'vue'

// 这个dialogForm变量代表弹窗内 el-form 组件实例本身（与模板中 ref="dialogForm" 对应）。
const form = ref()
const dialogForm = ref()

type Dept = {
    deptId: number
    deptName: string
}

type Role = {
    roleId: number
    roleName: string
}

type DataForm = {
    name: string | null
    sex: string | null
    role: string | null
    deptId: string | null
    deptList: Dept[]
    status: string | null
    roleList: Role[]
}

const dataForm: DataForm = reactive({
    name: null,
    sex: null,
    role: null,
    deptId: null,
    deptList: [],
    status: null,
    roleList: [],
});

const handleSelectable = (row: any) => !row.isSuperAdmin;

const loadPageList = async () => {
    data.loading = true;

    try {
        const response = await axios.get('/api/mis/user/list', {
            params: {
                pageNo: data.pageIndex,
                pageSize: data.pageSize,
                realName: dataForm.name,
                gender: dataForm.sex,
                roleId: dataForm.role,
                deptId: dataForm.deptId,
                userStatus: dataForm.status,
            },
            headers: {
                satoken: localStorage.getItem('token'),
            },
        });
        const result = response.data;
        if (result.code === 200) {
            const pageResult = result.data.pageResult;
            const records = pageResult.records;
            for (let item of records) {
                if (item.userStatus == 1) {
                    item.userStatus = '在职';
                } else if (item.userStatus == 2) {
                    item.userStatus = '离职';
                }
            }
            data.dataList = records;
            data.totalCount = pageResult.total;

        } else {
            ElMessage.error(result.msg || "加载用户列表失败");
        }
        data.loading = false;
    } catch (error) {
        data.loading = false;
        ElMessage.error("网络异常，稍后再试");
    }
};

loadPageList();

const searchHandle = async () => {
    const vaild = await form.value.validate();
    if (vaild) {
        data.pageIndex = 1;
        loadPageList();
    }
}




const loadRoleList = async () => {
    try {
        const response = await axios.get('/api/mis/role');
        const result = response.data;
        if (result.code === 200) {
            dataForm.roleList = result.data.roleList || [];
        } else {
            ElMessage.error(result.msg || "加载角色列表失败");
        }
    } catch (error) {
        ElMessage.error("网络异常，稍后再试");
    }
}

loadRoleList();

const loadDeptList = async () => {
    try {
        const response = await axios.get('/api/mis/dept');
        const result = response.data;
        if (result.code === 200) {
            dataForm.deptList = result.data.deptList || [];
        } else {
            ElMessage.error(result.msg || "加载部门列表失败");
        }
    } catch (error) {
        ElMessage.error("网络异常，稍后再试");
    }
}

loadDeptList();

const dataRule = reactive({
    // 在这里编写具体的校验规则：
    // 1.是否为必填项
    // 2.是否满足指定的正则表达式
    // 3.具体提示什么错误信息
    name: [
        {
            // 用来指定该项是否为必填项
            required: false,
            // 用来指定正则表达式的
            pattern: '^[\u4e00-\u9fa5]{1,10}$',
            // 用来指定报错的具体信息的
            message: '姓名格式错误',
        },
    ],
})

const data = reactive({
    // 为表格准备的数据
    dataList: [],
    // 页码
    pageIndex: 1,
    // 每页显示多少条记录
    pageSize: 10,
    // 总记录条数
    totalCount: 0,
    // 控制是否显示加载动画：true表示显示加载动画，false表示不显示加载动画
    loading: false,
    // 被选中的记录
    selections: [] as any[],
})

const dialog = reactive({
    // 控制模态窗口显示/隐藏
    visible: false,
    // 区分是修改还是新增的标记
    update: false,
    // 给表单绑定数据
    dataForm: {
        // 新增时不需要id，修改时需要id
        id: null,
        username: null,
        // 新增员工时需要密码框，修改时不需要密码框，因为密码只能员工自己修改
        password: null,
        realName: null,
        gender: null,
        mobile: null,
        email: null,
        // 入职日期希望有默认值，使用了dayjs库
        hireDate: dayjs(new Date()).format('YYYY-MM-DD'),
        // 对应选中的角色
        role: null,
        // 对应选中的部门
        deptId: null,
        // 默认值1表示在职
        userStatus: 1,
    },
    dataRule: {
        // 校验规则
        username: [
            { required: true, message: '用户名不能为空' },
            { pattern: '^[a-zA-Z0-9]{1,20}$', message: '用户名格式错误' },
        ],
        password: [
            { required: true, message: '密码不能为空' },
            { pattern: '^[a-zA-Z0-9]{6,20}$', message: '密码格式错误' },
        ],
        realName: [
            { required: true, message: '姓名不能为空' },
            { pattern: '^[\u4e00-\u9fa5]{2,10}$', message: '姓名格式错误' },
        ],
        gender: [{ required: true, message: '性别不能为空' }],
        mobile: [
            { required: true, message: '电话不能为空' },
            { pattern: '^1[1-9]\\d{9}$', message: '电话格式错误' },
        ],
        email: [
            { required: true, message: '邮箱不能为空' },
            {
                pattern: '^([a-zA-Z]|[0-9])(\\w|\\-)+@[a-zA-Z0-9]+\\.([a-zA-Z]{2,4})$',
                message: '邮箱格式错误',
            },
        ],
        hireDate: [{ required: true, message: '入职日期不能为空' }],
        role: [{ required: true, message: '角色不能为空' }],
        userStatus: [{ required: true, message: '状态不能为空' }],
    },
})

// 点击弹窗“确定”按钮：先进行表单校验，校验通过后才提交
const dataFormSubmit = async () => {
    try {
        await dialogForm.value.validate();
    } catch {
        return;
    }

    const sendData = {
        userId: dialog.dataForm.id,
        username: dialog.dataForm.username,
        password: dialog.dataForm.password,
        realName: dialog.dataForm.realName,
        gender: dialog.dataForm.gender,
        mobile: dialog.dataForm.mobile,
        email: dialog.dataForm.email,
        hireDate: dialog.dataForm.hireDate,
        roleIds: dialog.dataForm.role,
        deptId: dialog.dataForm.deptId,
    };

    const config = {
        headers: {
            satoken: localStorage.getItem('token'),
        },
    };

    try {
        const response = !!dialog.dataForm.id
            ? await axios.put('/api/mis/user', sendData, config)
            : await axios.post('/api/mis/user', sendData, config);

        const result = response.data;
        if (result.code === 200) {
            ElMessage({
                message: '操作成功',
                type: 'success',
                duration: 1200,
                onClose: () => {
                    dialog.visible = false;
                    loadPageList();
                },
            });
        } else {
            ElMessage.error(result.msg || '操作失败');
        }
    } catch (error) {
        ElMessage.error('网络异常，稍后再试');
    }
};

function selectionChangeHandle(values: any[]) {
    data.selections = values;
};

const updateHandle = async (userId: any) => {
    if (dialogForm.value) {
        // 显示弹窗
        dialogForm.value.resetFields();
    }
    try {
        const response = await axios.get(`/api/mis/user/${userId}`, {
            headers: {
                satoken: localStorage.getItem('token'),
            },
        });

        if (response.data.code === 200) {
            const result = response.data.data.user;
            dialog.dataForm.id = userId;
            dialog.dataForm.username = result.username;
            dialog.dataForm.realName = result.realName;
            dialog.dataForm.gender = result.gender;
            dialog.dataForm.mobile = result.mobile;
            dialog.dataForm.email = result.email;
            dialog.dataForm.hireDate = result.hireDate;
            dialog.dataForm.role = JSON.parse(result.roleIds);
            dialog.dataForm.deptId = result.deptId;
            dialog.update = true;
            dialog.visible = true;
        } else {
            ElMessage.error(response.data.msg || '根据用户id查询失败');
        }
    } catch (e) {
        ElMessage.error('网络异常，稍后再试');
    }
};

const dismissHandle = async (userId: number) => {
    try {

        await ElMessageBox.confirm('确定给该用户办理离职吗?', '提示', {
            confirmButtonText: '确定',
            cancelButtonText: '取消',
            type: 'warning',
        });


        const response = await axios.put(`/api/mis/user/${userId}`, null, {
            headers: {
                satoken: localStorage.getItem('token'),                
            }            
        });
        const result = response.data;
        if (result.code === 200) {
            ElMessage({
                message: '操作成功',
                type: 'success',
                duration: 1200,
                onClose: () => {
                    loadPageList();
                },
            });
        } else {
            ElMessage.error(result.msg || '操作失败');
        }
    } catch {
        
    }
}

// 分页大小改变时触发
const sizeChangeHandle = (pageSize: number) => {
    data.pageIndex = 1;
    data.pageSize = pageSize;
    loadPageList();
}
// 当前页码改变时触发
const currentChangeHandle = (pageIndex: number) => {
    data.pageIndex = pageIndex;
    loadPageList();
}

const addHandle = async () => {
    dialog.update = false;
    dialog.visible = true;
    dialog.dataForm.id = null;

    //等待弹窗显示完毕
    await nextTick();
    //重置表单
    dialogForm.value.resetFields();

    dialog.dataForm.deptId = null;
}

const deleteHandle = async (userId? : any) => {

    const userIds = userId ? [userId] : data.selections.map(item => item.userId);

    if (userIds.length == 0) {
        ElMessage.error('请选择要删除的用户');
        return;
    }

    try {
        await ElMessageBox.confirm('确定要删除选中的用户吗?', '提示', {
            confirmButtonText: '确定',
            cancelButtonText: '取消',
            type: 'warning',
        });

        const response = await axios.delete('/api/mis/user/batch', {
            data: { userIds },
            headers: {
                satoken: localStorage.getItem('token'),
            },
        });

        if (response.data.code === 200) {
            ElMessage({
                message: '操作成功',
                type: 'success',
                duration: 1200,
                onClose: () => {
                    loadPageList();
                },
            });
        } else {
            ElMessage.error(response.data.msg || '操作失败');
        }

    } catch (error) {
        ElMessage.error('网络异常，稍后再试');
    }
}
</script>

<style lang="less" scoped>
.dialog-input {
    width: 100% !important;
}
</style>
