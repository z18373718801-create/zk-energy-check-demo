<template>
  <div class="page customer-detail-page">
    <div class="page-header">
      <div>
        <div class="breadcrumb-line">
          <el-button link type="primary" @click="router.push('/basic/customers')">客户管理</el-button>
          <span>/</span>
          <span>{{ customer.name || '客户详情' }}</span>
        </div>
        <h1 class="page-title">{{ customer.name || '客户详情' }}</h1>
        <div class="page-subtitle">
          {{ customer.type || '--' }}｜{{ customer.region || '--' }}｜{{ customer.contact || '--' }} {{ customer.phone || '' }}
        </div>
      </div>
      <div class="page-actions">
        <el-button @click="loadDetail">刷新</el-button>
        <el-button type="primary" @click="openCustomerDialog">编辑客户</el-button>
      </div>
    </div>

    <div class="metric-grid dense">
      <MetricCard label="建筑数量" :value="buildings.length" unit="栋" trend="当前客户" icon="OfficeBuilding" color="#0b64d8" />
      <MetricCard label="企业数量" :value="enterprises.length" unit="家" trend="当前客户" icon="School" color="#12b8c8" />
      <MetricCard label="设备数量" :value="devices.length" unit="台" trend="当前客户" icon="Monitor" color="#6366f1" />
      <MetricCard label="测点数量" :value="measurePoints.length" unit="个" trend="当前客户" icon="TrendCharts" color="#20b486" />
    </div>

    <div class="detail-grid">
      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">客户信息</h3>
          <el-tag>{{ customer.stage || '未设置阶段' }}</el-tag>
        </div>
        <div class="info-grid">
          <div><span>客户类型</span><strong>{{ customer.type || '--' }}</strong></div>
          <div><span>所在地区</span><strong>{{ customer.region || '--' }}</strong></div>
          <div><span>联系人</span><strong>{{ customer.contact || '--' }}</strong></div>
          <div><span>联系电话</span><strong>{{ customer.phone || '--' }}</strong></div>
          <div><span>合作模式</span><strong>{{ customer.mode || '--' }}</strong></div>
        </div>
      </div>

      <div class="panel panel-body">
        <div class="section-head">
          <h3 class="panel-title">当前对象</h3>
          <el-tag v-if="selectedObject">{{ selectedObject.typeLabel }}</el-tag>
        </div>
        <el-select v-model="selectedObjectKey" placeholder="选择建筑或企业" filterable @change="handleObjectChange">
          <el-option-group label="建筑">
            <el-option v-for="item in buildings" :key="`building:${item.id}`" :label="item.name" :value="`building:${item.id}`" />
          </el-option-group>
          <el-option-group label="企业">
            <el-option v-for="item in enterprises" :key="`enterprise:${item.id}`" :label="item.name" :value="`enterprise:${item.id}`" />
          </el-option-group>
        </el-select>
        <div class="object-status" v-if="selectedObject">
          <el-tag :type="objectDevices.length ? 'success' : 'warning'">{{ objectDevices.length ? '已有设备' : '待补设备' }}</el-tag>
          <el-tag :type="objectPoints.length ? 'success' : 'warning'">{{ objectPoints.length ? '已有测点' : '待补测点' }}</el-tag>
        </div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="detail-tabs">
      <el-tab-pane label="建筑档案" name="buildings">
        <div class="panel panel-body table-card">
          <div class="section-head">
            <h3 class="panel-title">建筑列表</h3>
            <el-button type="primary" @click="openBuildingDialog()">新增建筑</el-button>
          </div>
          <el-table :data="buildings" stripe border>
            <el-table-column prop="name" label="建筑名称" min-width="180" />
            <el-table-column prop="type" label="建筑类型" width="130" />
            <el-table-column prop="area" label="面积(m2)" width="120" />
            <el-table-column prop="users" label="使用人数" width="110" />
            <el-table-column label="建档状态" width="180">
              <template #default="{ row }">
                <el-tag :type="hasDevice('building', row.id) ? 'success' : 'warning'">{{ hasDevice('building', row.id) ? '已有设备' : '待补设备' }}</el-tag>
                <el-tag class="status-tag" :type="hasPoint('building', row.id) ? 'success' : 'warning'">{{ hasPoint('building', row.id) ? '已有测点' : '待补测点' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" fixed="right" width="220">
              <template #default="{ row }">
                <el-button link type="primary" @click="selectObject('building', row.id)">选择</el-button>
                <el-button link type="primary" @click="openBuildingDialog(row)">编辑</el-button>
                <el-button link type="danger" @click="deleteRow('buildings', row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="企业档案" name="enterprises">
        <div class="panel panel-body table-card">
          <div class="section-head">
            <h3 class="panel-title">企业列表</h3>
            <el-button type="primary" @click="openEnterpriseDialog()">新增企业</el-button>
          </div>
          <el-table :data="enterprises" stripe border>
            <el-table-column prop="name" label="企业名称" min-width="220" />
            <el-table-column prop="industry" label="行业" width="120" />
            <el-table-column prop="product" label="主要产品" min-width="160" />
            <el-table-column prop="outputValue" label="年产值(万元)" width="130" />
            <el-table-column label="建档状态" width="180">
              <template #default="{ row }">
                <el-tag :type="hasDevice('enterprise', row.id) ? 'success' : 'warning'">{{ hasDevice('enterprise', row.id) ? '已有设备' : '待补设备' }}</el-tag>
                <el-tag class="status-tag" :type="hasPoint('enterprise', row.id) ? 'success' : 'warning'">{{ hasPoint('enterprise', row.id) ? '已有测点' : '待补测点' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" fixed="right" width="220">
              <template #default="{ row }">
                <el-button link type="primary" @click="selectObject('enterprise', row.id)">选择</el-button>
                <el-button link type="primary" @click="openEnterpriseDialog(row)">编辑</el-button>
                <el-button link type="danger" @click="deleteRow('enterprises', row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="设备与测点" name="devices">
        <div class="panel panel-body table-card">
          <div class="section-head">
            <h3 class="panel-title">当前对象设备</h3>
            <el-button type="primary" :disabled="!selectedObject" @click="openDeviceDialog()">新增设备</el-button>
          </div>
          <el-empty v-if="!selectedObject" description="请先选择一个建筑或企业" />
          <el-table v-else :data="objectDevices" stripe border>
            <el-table-column prop="name" label="设备名称" min-width="200" />
            <el-table-column prop="code" label="设备编号" min-width="160" />
            <el-table-column prop="type" label="设备类型" width="130" />
            <el-table-column prop="location" label="安装位置" min-width="160" />
            <el-table-column prop="status" label="在线状态" width="110" />
            <el-table-column label="操作" fixed="right" width="190">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPointDialog(undefined, row.id)">新增测点</el-button>
                <el-button link type="primary" @click="openDeviceDialog(row)">编辑</el-button>
                <el-button link type="danger" @click="deleteRow('devices', row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="panel panel-body table-card">
          <div class="section-head">
            <h3 class="panel-title">当前对象测点</h3>
            <el-button type="primary" :disabled="!objectDevices.length" @click="openPointDialog()">新增测点</el-button>
          </div>
          <el-table :data="objectPoints" stripe border>
            <el-table-column prop="name" label="测点名称" min-width="220" />
            <el-table-column prop="code" label="测点编码" min-width="160" />
            <el-table-column prop="deviceName" label="所属设备" min-width="180" />
            <el-table-column prop="energyType" label="能源类型" width="120" />
            <el-table-column prop="unit" label="单位" width="100" />
            <el-table-column label="操作" fixed="right" width="150">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPointDialog(row)">编辑</el-button>
                <el-button link type="danger" @click="deleteRow('measure-points', row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="customerDialogVisible" title="编辑客户" width="640px">
      <el-form label-width="110px">
        <el-form-item label="客户名称"><el-input v-model="customerForm.name" /></el-form-item>
        <el-form-item label="客户类型"><el-select v-model="customerForm.type"><el-option v-for="item in customerTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="所在地区"><el-input v-model="customerForm.region" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="customerForm.contact" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="customerForm.phone" /></el-form-item>
        <el-form-item label="服务阶段"><el-select v-model="customerForm.stage"><el-option v-for="item in serviceStageOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="合作模式"><el-select v-model="customerForm.mode"><el-option v-for="item in cooperationModeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
      </el-form>
      <template #footer><el-button @click="customerDialogVisible = false">取消</el-button><el-button type="primary" @click="saveCustomer">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="buildingDialogVisible" :title="buildingForm.id ? '编辑建筑' : '新增建筑'" width="680px">
      <el-form label-width="120px">
        <el-form-item label="建筑名称"><el-input v-model="buildingForm.name" /></el-form-item>
        <el-form-item label="建筑类型"><el-select v-model="buildingForm.type"><el-option v-for="item in buildingTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="建筑面积"><el-input v-model="buildingForm.area" /></el-form-item>
        <el-form-item label="楼层数"><el-input v-model="buildingForm.floors" /></el-form-item>
        <el-form-item label="使用人数"><el-input v-model="buildingForm.users" /></el-form-item>
        <el-form-item label="开放时间"><el-input v-model="buildingForm.openTime" /></el-form-item>
        <el-form-item label="空调类型"><el-select v-model="buildingForm.acType"><el-option v-for="item in acTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="照明类型"><el-select v-model="buildingForm.lightingType"><el-option v-for="item in lightingTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="分项计量"><el-switch v-model="buildingForm.metering" :active-value="1" :inactive-value="0" /></el-form-item>
        <el-form-item label="水表"><el-switch v-model="buildingForm.waterMeter" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="buildingDialogVisible = false">取消</el-button><el-button type="primary" @click="saveBuilding">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="enterpriseDialogVisible" :title="enterpriseForm.id ? '编辑企业' : '新增企业'" width="680px">
      <el-form label-width="120px">
        <el-form-item label="企业名称"><el-input v-model="enterpriseForm.name" /></el-form-item>
        <el-form-item label="所属行业"><el-select v-model="enterpriseForm.industry"><el-option v-for="item in industryOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="主要产品"><el-input v-model="enterpriseForm.product" /></el-form-item>
        <el-form-item label="年产值"><el-input v-model="enterpriseForm.outputValue" /></el-form-item>
        <el-form-item label="年产量"><el-input v-model="enterpriseForm.outputAmount" /></el-form-item>
        <el-form-item label="面积"><el-input v-model="enterpriseForm.area" /></el-form-item>
        <el-form-item label="员工人数"><el-input v-model="enterpriseForm.employees" /></el-form-item>
        <el-form-item label="能源类型"><el-select v-model="enterpriseForm.energyTypes" multiple><el-option v-for="item in energyTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="重点设备"><el-input v-model="enterpriseForm.keyDevices" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="enterpriseDialogVisible = false">取消</el-button><el-button type="primary" @click="saveEnterprise">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="deviceDialogVisible" :title="deviceForm.id ? '编辑设备' : '新增设备'" width="660px">
      <el-form label-width="120px">
        <el-form-item label="设备名称"><el-input v-model="deviceForm.name" /></el-form-item>
        <el-form-item label="设备编号"><el-input v-model="deviceForm.code" /></el-form-item>
        <el-form-item label="设备类型"><el-select v-model="deviceForm.type"><el-option v-for="item in deviceTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="安装位置"><el-input v-model="deviceForm.location" /></el-form-item>
        <el-form-item label="通讯方式"><el-select v-model="deviceForm.communication"><el-option v-for="item in communicationOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="在线状态"><el-select v-model="deviceForm.status"><el-option v-for="item in onlineStatusOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
      </el-form>
      <template #footer><el-button @click="deviceDialogVisible = false">取消</el-button><el-button type="primary" @click="saveDevice">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="pointDialogVisible" :title="pointForm.id ? '编辑测点' : '新增测点'" width="660px">
      <el-form label-width="120px">
        <el-form-item label="所属设备"><el-select v-model="pointForm.deviceId"><el-option v-for="item in objectDevices" :key="item.id" :label="item.name" :value="item.id" /></el-select></el-form-item>
        <el-form-item label="测点名称"><el-input v-model="pointForm.name" /></el-form-item>
        <el-form-item label="测点编码"><el-input v-model="pointForm.code" /></el-form-item>
        <el-form-item label="数据类型"><el-select v-model="pointForm.dataType"><el-option v-for="item in dataTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="单位"><el-input v-model="pointForm.unit" /></el-form-item>
        <el-form-item label="能源类型"><el-select v-model="pointForm.energyType"><el-option v-for="item in energyTypeOptions" :key="item.value" v-bind="item" /></el-select></el-form-item>
        <el-form-item label="参与分析"><el-switch v-model="pointForm.analysis" :active-value="1" :inactive-value="0" /></el-form-item>
        <el-form-item label="参与体检"><el-switch v-model="pointForm.check" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="pointDialogVisible = false">取消</el-button><el-button type="primary" @click="savePoint">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import MetricCard from '@/components/MetricCard.vue'
import { api } from '@/services/api'

type Option = { label: string; value: string }
type ObjectType = 'building' | 'enterprise'
type ManagedObject = Record<string, any> & { id: any; objectType: ObjectType; typeLabel: string }

const route = useRoute()
const router = useRouter()
const customerId = computed(() => Number(route.params.id))
const customer = ref<Record<string, any>>({})
const buildings = ref<Record<string, any>[]>([])
const enterprises = ref<Record<string, any>[]>([])
const devices = ref<Record<string, any>[]>([])
const measurePoints = ref<Record<string, any>[]>([])
const activeTab = ref('buildings')
const selectedObjectKey = ref('')

const customerDialogVisible = ref(false)
const buildingDialogVisible = ref(false)
const enterpriseDialogVisible = ref(false)
const deviceDialogVisible = ref(false)
const pointDialogVisible = ref(false)

const customerForm = reactive<Record<string, any>>({})
const buildingForm = reactive<Record<string, any>>({})
const enterpriseForm = reactive<Record<string, any>>({})
const deviceForm = reactive<Record<string, any>>({})
const pointForm = reactive<Record<string, any>>({})

const customerTypeOptions = options({ school: '学校', hospital: '医院', park: '园区', enterprise: '企业', government: '机关', commercial: '商业建筑' })
const serviceStageOptions = options({ first_visit: '初访', checking: '体检', proposal: '方案', implementation: '实施', hosting: '托管' })
const cooperationModeOptions = options({ check: '体检', retrofit: '改造', emc: 'EMC', hosting: '托管', service: '技术服务' })
const buildingTypeOptions = options({ school_teaching: '学校教学楼', public: '公共建筑', hospital: '医院', office: '办公', commercial: '商业', venue: '场馆' })
const acTypeOptions = options({ split: '分体空调', vrf: '多联机', central: '中央空调' })
const lightingTypeOptions = options({ normal: '普通照明', smart: '智能照明', mixed: '混合' })
const industryOptions = options({ machinery: '机械制造', electronics: '电子', food: '食品', textile: '纺织', chemical: '化工', other: '其他' })
const energyTypeOptions = options({ electricity: '电', water: '水', gas: '气', heat: '热', cold: '冷', steam: '蒸汽', compressed_air: '压缩空气' })
const deviceTypeOptions = options({ electric_meter: '智能电表', water_meter: '智能水表', gas_meter: '气表', ac_loop: '空调回路', lighting_loop: '照明回路', air_compressor: '空压机', pump: '水泵', gateway: '网关设备', environment_sensor: '环境传感器' })
const communicationOptions = options({ excel: 'Excel', api: 'API', mqtt: 'MQTT' })
const onlineStatusOptions = options({ online: '在线', offline: '离线', unknown: '未知' })
const dataTypeOptions = options({ numeric: '数值', status: '状态' })

function options(source: Record<string, string>): Option[] {
  return Object.entries(source).map(([value, label]) => ({ value, label }))
}

const codeOf = (value: any, opts: Option[], fallback = '') => {
  const text = String(value ?? '')
  return opts.find((item) => item.value === text || item.label === text)?.value || fallback || text
}

const numberValue = (value: any) => {
  const numeric = Number(value)
  return Number.isFinite(numeric) ? numeric : null
}

const selectedObject = computed<ManagedObject | null>(() => {
  const [type, id] = selectedObjectKey.value.split(':') as [ObjectType, string]
  const rows = type === 'enterprise' ? enterprises.value : buildings.value
  const row = rows.find((item) => String(item.id) === id)
  return row ? { ...row, id: row.id, objectType: type, typeLabel: type === 'enterprise' ? '企业' : '建筑' } : null
})

const objectDevices = computed(() => {
  if (!selectedObject.value) return []
  return devices.value.filter((item) => sameObject(item, selectedObject.value!.objectType, selectedObject.value!.id))
})

const objectPoints = computed(() => {
  const deviceIds = new Set(objectDevices.value.map((item) => String(item.id)))
  return measurePoints.value.filter((item) => deviceIds.has(String(item.deviceId)))
})

const sameObject = (device: Record<string, any>, type: ObjectType, id: any) => {
  const deviceType = String(device.objectType)
  const normalized = deviceType === '企业' || deviceType === 'enterprise' ? 'enterprise' : 'building'
  return normalized === type && String(device.objectId) === String(id)
}

const hasDevice = (type: ObjectType, id: any) => devices.value.some((item) => sameObject(item, type, id))
const hasPoint = (type: ObjectType, id: any) => {
  const relatedDeviceIds = new Set(devices.value.filter((item) => sameObject(item, type, id)).map((item) => String(item.id)))
  return measurePoints.value.some((item) => relatedDeviceIds.has(String(item.deviceId)))
}

const selectObject = (type: ObjectType, id: any) => {
  selectedObjectKey.value = `${type}:${id}`
  activeTab.value = 'devices'
  router.replace({ path: route.path, query: { objectType: type, objectId: id } })
}

const handleObjectChange = (value: string) => {
  const [type, id] = value.split(':') as [ObjectType, string]
  if (type && id) selectObject(type, id)
}

const applyRouteSelection = () => {
  const type = route.query.objectType === 'enterprise' ? 'enterprise' : route.query.objectType === 'building' ? 'building' : ''
  const id = route.query.objectId
  if (type && id) {
    selectedObjectKey.value = `${type}:${id}`
    activeTab.value = type === 'enterprise' ? 'enterprises' : 'buildings'
    return
  }
  if (!selectedObjectKey.value) {
    if (buildings.value[0]) selectedObjectKey.value = `building:${buildings.value[0].id}`
    else if (enterprises.value[0]) selectedObjectKey.value = `enterprise:${enterprises.value[0].id}`
  }
}

const loadDetail = async () => {
  const detail: any = await api.getCustomerDetail(customerId.value)
  customer.value = detail.customer || {}
  buildings.value = detail.buildings || []
  enterprises.value = detail.enterprises || []
  devices.value = detail.devices || []
  measurePoints.value = detail.measurePoints || []
  applyRouteSelection()
}

const setForm = (target: Record<string, any>, source: Record<string, any>) => {
  Object.keys(target).forEach((key) => delete target[key])
  Object.assign(target, source)
}

const openCustomerDialog = () => {
  setForm(customerForm, {
    name: customer.value.name,
    type: codeOf(customer.value.type, customerTypeOptions, 'enterprise'),
    region: customer.value.region,
    contact: customer.value.contact,
    phone: customer.value.phone,
    stage: codeOf(customer.value.stage, serviceStageOptions, 'checking'),
    mode: codeOf(customer.value.mode, cooperationModeOptions, 'check')
  })
  customerDialogVisible.value = true
}

const openBuildingDialog = (row: Record<string, any> = {}) => {
  setForm(buildingForm, {
    id: row.id,
    name: row.name || '',
    type: codeOf(row.type, buildingTypeOptions, 'office'),
    area: row.area || '',
    floors: row.floors || '',
    users: row.users || '',
    openTime: row.openTime || '',
    acType: codeOf(row.acType, acTypeOptions, 'vrf'),
    lightingType: codeOf(row.lightingType, lightingTypeOptions, 'smart'),
    metering: Number(row.metering ?? 1),
    waterMeter: Number(row.waterMeter ?? 1)
  })
  buildingDialogVisible.value = true
}

const openEnterpriseDialog = (row: Record<string, any> = {}) => {
  setForm(enterpriseForm, {
    id: row.id,
    name: row.name || '',
    industry: codeOf(row.industry, industryOptions, 'other'),
    product: row.product || '',
    outputValue: row.outputValue || '',
    outputAmount: row.outputAmount || '',
    area: row.area || '',
    employees: row.employees || '',
    energyTypes: Array.isArray(row.energyTypes) ? row.energyTypes.map((item: any) => codeOf(item, energyTypeOptions)).filter(Boolean) : ['electricity', 'water'],
    keyDevices: row.keyDevices || ''
  })
  enterpriseDialogVisible.value = true
}

const openDeviceDialog = (row: Record<string, any> = {}) => {
  if (!selectedObject.value) {
    ElMessage.warning('请先选择建筑或企业')
    return
  }
  setForm(deviceForm, {
    id: row.id,
    name: row.name || '',
    code: row.code || `DEV-${Date.now()}`,
    type: codeOf(row.type, deviceTypeOptions, 'electric_meter'),
    location: row.location || '',
    communication: codeOf(row.communication, communicationOptions, 'api'),
    status: codeOf(row.status, onlineStatusOptions, 'online')
  })
  deviceDialogVisible.value = true
}

const openPointDialog = (row: Record<string, any> = {}, deviceId?: number) => {
  if (!objectDevices.value.length) {
    ElMessage.warning('请先为当前对象新增设备')
    return
  }
  setForm(pointForm, {
    id: row.id,
    deviceId: row.deviceId || deviceId || objectDevices.value[0].id,
    name: row.name || '',
    code: row.code || `MP-${Date.now()}`,
    dataType: codeOf(row.dataType, dataTypeOptions, 'numeric'),
    unit: row.unit || 'kWh',
    energyType: codeOf(row.energyType, energyTypeOptions, 'electricity'),
    analysis: Number(row.analysis ?? 1),
    check: Number(row.check ?? 1)
  })
  pointDialogVisible.value = true
}

const saveCustomer = async () => {
  await api.updateResource('customers', customerId.value, customerForm)
  customerDialogVisible.value = false
  ElMessage.success('客户信息已保存')
  await loadDetail()
}

const saveBuilding = async () => {
  const payload = { ...buildingForm, customerId: customerId.value, area: numberValue(buildingForm.area), floors: numberValue(buildingForm.floors), users: numberValue(buildingForm.users) }
  const saved: any = buildingForm.id ? await api.updateResource('buildings', Number(buildingForm.id), payload) : await api.createResource('buildings', payload)
  buildingDialogVisible.value = false
  ElMessage.success('建筑已保存')
  await loadDetail()
  if (saved?.id) selectObject('building', saved.id)
}

const saveEnterprise = async () => {
  const payload = { ...enterpriseForm, customerId: customerId.value, outputValue: numberValue(enterpriseForm.outputValue), outputAmount: numberValue(enterpriseForm.outputAmount), area: numberValue(enterpriseForm.area), employees: numberValue(enterpriseForm.employees) }
  const saved: any = enterpriseForm.id ? await api.updateResource('enterprises', Number(enterpriseForm.id), payload) : await api.createResource('enterprises', payload)
  enterpriseDialogVisible.value = false
  ElMessage.success('企业已保存')
  await loadDetail()
  if (saved?.id) selectObject('enterprise', saved.id)
}

const saveDevice = async () => {
  if (!selectedObject.value) return
  const payload: Record<string, any> = {
    ...deviceForm,
    objectType: selectedObject.value.objectType,
    objectId: selectedObject.value.id,
    buildingId: selectedObject.value.objectType === 'building' ? selectedObject.value.id : null,
    enterpriseId: selectedObject.value.objectType === 'enterprise' ? selectedObject.value.id : null
  }
  if (payload.id) await api.updateResource('devices', Number(payload.id), payload)
  else await api.createResource('devices', payload)
  deviceDialogVisible.value = false
  ElMessage.success('设备已保存')
  await loadDetail()
}

const savePoint = async () => {
  const payload: Record<string, any> = { ...pointForm, deviceId: numberValue(pointForm.deviceId) }
  if (!payload.deviceId) {
    ElMessage.warning('请选择所属设备')
    return
  }
  if (payload.id) await api.updateResource('measure-points', Number(payload.id), payload)
  else await api.createResource('measure-points', payload)
  pointDialogVisible.value = false
  ElMessage.success('测点已保存')
  await loadDetail()
}

const deleteRow = async (resource: string, id: number) => {
  await ElMessageBox.confirm('确认删除该记录？系统会执行软删除。', '删除确认', { type: 'warning' })
  await api.deleteResource(resource, id)
  ElMessage.success('已删除')
  await loadDetail()
}

watch(() => route.params.id, loadDetail)
watch(() => route.query, applyRouteSelection)
onMounted(loadDetail)
</script>

<style scoped>
.customer-detail-page {
  display: grid;
  gap: 16px;
}

.breadcrumb-line {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #7b8ba5;
  margin-bottom: 6px;
}

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(320px, 0.8fr);
  gap: 16px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.info-grid div {
  display: grid;
  gap: 5px;
}

.info-grid span,
.panel-subtitle {
  color: #7b8ba5;
}

.info-grid strong {
  color: #17325f;
}

.object-status {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.detail-tabs {
  display: grid;
  gap: 16px;
}

.detail-tabs :deep(.el-tabs__content) {
  overflow: visible;
}

.table-card + .table-card {
  margin-top: 16px;
}

.status-tag {
  margin-left: 6px;
}

@media (max-width: 980px) {
  .detail-grid,
  .info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
