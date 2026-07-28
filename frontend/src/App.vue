<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Bell, CircleCheckFilled, Clock, Connection, DataAnalysis, DocumentChecked, FolderOpened, Grid, List, Plus, Promotion, SetUp, WarningFilled } from '@element-plus/icons-vue'

type TimelineEvent = { status: string; agent: string; message: string; time: string }
type Artifact = { name: string; path: string; updatedAt: string }
type Task = { id: number; parentId: number | null; name: string; agent: string; status: string; risk: string; progress: number; fileCount: number; updatedAt: string; timeline?: TimelineEvent[] }
type Agent = { code: string; name: string; status: string; detail: string }

const api = 'http://localhost:8081/api'
const tasks = ref<Task[]>([])
const agents = ref<Agent[]>([])
const project = ref({ name: '教学辅助系统', progress: 80, releaseStatus: '待人工确认' })
const activePage = ref('dashboard')
const createOpen = ref(false)
const form = ref({ name: '', agent: 'Planner', riskLevel: 'MEDIUM' })
const loading = ref(false)
const agentRunOpen = ref(false)
const agentForm = ref({ taskId: 1, agentType: 'PLANNER', requirement: '' })
const agentRuns = ref<{ id: number; taskId: number; agentType: string; status: string; result?: Record<string, unknown>; error?: string }[]>([])
const selectedTaskId = ref(1)
const taskArtifacts = ref<Artifact[]>([])
const llmStatus = ref<{ mode: string; provider: string; enabled: boolean; endpointConfigured: boolean }>({ mode: 'LLM Disabled', provider: 'local-mock', enabled: false, endpointConfigured: false })
const artifactPreviewOpen = ref(false)
const artifactPreview = ref({ name: '', content: '' })

const stageLabels: Record<string, string> = { TODO: '待开始', PLANNED: '规划完成', CODING_PROPOSED: '编码提案完成', TESTING: '测试中', TEST_PASSED: '测试通过', TEST_FAILED: '测试失败', REVIEWING: '审核中', REVIEW_PASSED: '审核通过', REVIEW_BLOCKED: '审核阻塞', READY_TO_RELEASE: '待人工发布', RELEASED: '已发布' }
const statusClass: Record<string, string> = { TODO: 'info', PLANNED: 'primary', CODING_PROPOSED: 'primary', TESTING: 'warning', TEST_PASSED: 'success', TEST_FAILED: 'danger', REVIEWING: 'warning', REVIEW_PASSED: 'success', REVIEW_BLOCKED: 'danger', READY_TO_RELEASE: 'warning', RELEASED: 'success' }
const grouped = computed(() => [
  { label: 'Todo', keys: ['TODO'], color: '#95a0b5' },
  { label: 'Doing', keys: ['PLANNED', 'CODING_PROPOSED'], color: '#4d7cff' },
  { label: 'Testing', keys: ['TESTING', 'TEST_PASSED', 'TEST_FAILED'], color: '#ec9a3f' },
  { label: 'Review', keys: ['REVIEWING', 'REVIEW_PASSED', 'REVIEW_BLOCKED'], color: '#b574e8' },
  { label: 'Release', keys: ['READY_TO_RELEASE', 'RELEASED'], color: '#37b887' }
].map(column => ({ ...column, items: tasks.value.filter(t => column.keys.includes(t.status)) })))
const selectedTask = computed(() => tasks.value.find(task => task.id === selectedTaskId.value) || tasks.value[0])
const selectedRuns = computed(() => agentRuns.value.filter(run => selectedTask.value && run.taskId === selectedTask.value.id))

async function loadData() {
  loading.value = true
  try {
    const [dashboard, taskResponse] = await Promise.all([fetch(`${api}/dashboard`).then(r => r.json()), fetch(`${api}/tasks`).then(r => r.json())])
    project.value = dashboard.project; agents.value = dashboard.agents; tasks.value = taskResponse
    agentRuns.value = await fetch(`${api}/agents/runs`).then(r => r.ok ? r.json() : [])
    llmStatus.value = await fetch(`${api}/agents/llm/status`).then(r => r.ok ? r.json() : llmStatus.value)
    if (!tasks.value.some(task => task.id === selectedTaskId.value)) selectedTaskId.value = tasks.value[0]?.id || 0
    await loadArtifacts(selectedTaskId.value)
    await nextTick(); drawCharts(dashboard.changes)
  } catch {
    agents.value = [
      { code: 'PLANNER', name: 'Planner Agent', status: 'COMPLETED', detail: '规划已完成' }, { code: 'CODING', name: 'Coding Agent', status: 'RUNNING', detail: '正在实现接口' }, { code: 'TEST', name: 'Test Agent', status: 'IDLE', detail: '等待测试任务' }, { code: 'REVIEW', name: 'Review Agent', status: 'IDLE', detail: '等待审核' }, { code: 'RELEASE', name: 'Release Agent', status: 'LOCKED', detail: '需人工审批' }
    ]
    tasks.value = [{ id: 1, parentId: null, name: '增加学生年级修改功能', agent: 'Planner', status: 'PLANNED', risk: 'HIGH', progress: 80, fileCount: 0, updatedAt: '' }, { id: 2, parentId: 1, name: '编辑页面与 API 调整', agent: 'Coding', status: 'DEVELOPING', risk: 'MEDIUM', progress: 65, fileCount: 3, updatedAt: '' }, { id: 3, parentId: 1, name: 'Controller、Service、Mapper', agent: 'Coding', status: 'DONE', risk: 'LOW', progress: 100, fileCount: 4, updatedAt: '' }, { id: 4, parentId: 1, name: '生成数据库迁移 SQL', agent: 'Coding', status: 'TESTING', risk: 'HIGH', progress: 75, fileCount: 2, updatedAt: '' }, { id: 5, parentId: 1, name: '接口与回归测试', agent: 'Test', status: 'TODO', risk: 'MEDIUM', progress: 0, fileCount: 0, updatedAt: '' }]
    await nextTick(); drawCharts([{ name: 'frontend', value: 5 }, { name: 'backend', value: 4 }, { name: 'database', value: 2 }])
  } finally { loading.value = false }
}

function drawCharts(changes: { name: string; value: number }[]) {
  const change = echarts.init(document.getElementById('change-chart')!)
  change.setOption({ grid: { top: 8, right: 8, bottom: 0, left: 70 }, xAxis: { type: 'value', show: false }, yAxis: { type: 'category', data: changes.map(x => x.name), axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: '#65708a' } }, series: [{ type: 'bar', data: changes.map(x => x.value), barWidth: 15, itemStyle: { color: '#4d7cff', borderRadius: [0, 8, 8, 0] }, label: { show: true, position: 'right', color: '#1c2640' } }] })
  const distribution = echarts.init(document.getElementById('task-chart')!)
  distribution.setOption({ tooltip: { trigger: 'item' }, series: [{ type: 'pie', radius: ['58%', '76%'], label: { show: false }, data: grouped.value.map(x => ({ name: x.label, value: x.items.length, itemStyle: { color: x.color } })) }] })
}

async function createTask() {
  if (!form.value.name) return
  try {
    const response = await fetch(`${api}/tasks`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(form.value) })
    tasks.value.push(await response.json())
  } catch { tasks.value.push({ id: Date.now(), parentId: null, name: form.value.name, agent: form.value.agent, status: 'PENDING_PLANNING', risk: form.value.riskLevel, progress: 0, fileCount: 0, updatedAt: new Date().toISOString() }) }
  form.value.name = ''; createOpen.value = false
}
async function advance(task: Task) {
  const order = ['PENDING_PLANNING', 'PLANNED', 'DEVELOPING', 'TESTING', 'REVIEWING', 'PENDING_RELEASE', 'DONE']
  const next = order[Math.min(order.indexOf(task.status) + 1, order.length - 1)]
  try { await fetch(`${api}/tasks/${task.id}/status`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: next }) }) } catch { /* local preview continues */ }
  task.status = next; if (next === 'DONE') task.progress = 100
}
async function runAgent() {
  if (!agentForm.value.taskId) return
  loading.value = true
  try {
    const response = await fetch(`${api}/agents/execute`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(agentForm.value) })
    if (!response.ok) throw new Error('Agent 执行失败')
    agentRuns.value.unshift(await response.json()); selectedTaskId.value = agentForm.value.taskId; agentRunOpen.value = false
    await loadData()
  } finally { loading.value = false }
}
async function loadArtifacts(taskId: number) { taskArtifacts.value = taskId ? await fetch(`${api}/agents/artifacts/${taskId}`).then(r => r.ok ? r.json() : []) : [] }
async function selectTask(task: Task) { selectedTaskId.value = task.id; agentForm.value.taskId = task.id; await loadArtifacts(task.id) }
async function previewArtifact(name: string) { if (!selectedTask.value) return; const response = await fetch(`${api}/agents/artifacts/${selectedTask.value.id}/${name}`); artifactPreview.value = { name, content: response.ok ? await response.text() : '无法读取该受控产物。' }; artifactPreviewOpen.value = true }
function agentDot(status: string) { return status === 'RUNNING' ? 'running' : status === 'COMPLETED' ? 'done' : status === 'LOCKED' ? 'locked' : 'idle' }
onMounted(loadData)
</script>

<template>
  <el-container class="shell" v-loading="loading">
    <aside class="sidebar">
      <div class="brand"><div class="brand-icon"><Connection /></div><span>Orchestrator</span></div>
      <div class="workspace"><span class="eyebrow">当前项目</span><strong>{{ project.name }}</strong><small>研发协同空间</small></div>
      <nav>
        <button :class="{ active: activePage === 'dashboard' }" @click="activePage = 'dashboard'"><Grid />工作台</button>
        <button :class="{ active: activePage === 'tasks' }" @click="activePage = 'tasks'"><List />任务中心</button>
        <button><SetUp />Agent 管理</button><button><FolderOpened />项目记忆</button><button><Promotion />发布中心</button>
      </nav>
      <div class="sidebar-foot"><span class="secure-dot"></span>生产环境已锁定</div>
    </aside>
    <el-container>
      <el-header class="topbar"><div><span class="crumb">{{ activePage === 'dashboard' ? '工作台' : '任务中心' }}</span><h1>软件研发全流程管理</h1></div><div class="top-actions"><el-tag type="success" effect="light" round>开发环境</el-tag><el-button circle :icon="Bell" /><el-avatar :size="34">管</el-avatar></div></el-header>
      <el-main>
        <section class="hero"><div><span class="eyebrow">项目概览</span><h2>{{ project.name }}</h2><p>从需求到发布，统一协调每一个软件研发环节。</p></div><div class="progress-wrap"><span>总体进度 <b>{{ project.progress }}%</b></span><el-progress :percentage="project.progress" :show-text="false" :stroke-width="11" color="#4d7cff" /></div></section>
        <template v-if="activePage === 'dashboard'">
          <section class="metrics"><article><div class="metric-icon blue"><DocumentChecked /></div><div><span>总任务数</span><b>{{ tasks.length || 12 }}</b><small>本次迭代</small></div></article><article><div class="metric-icon amber"><Clock /></div><div><span>进行中</span><b>{{ tasks.filter(t => ['DEVELOPING','TESTING'].includes(t.status)).length || 2 }}</b><small>Agent 正在执行</small></div></article><article><div class="metric-icon red"><WarningFilled /></div><div><span>高风险项</span><b>{{ tasks.filter(t => t.risk === 'HIGH').length || 1 }}</b><small>需重点关注</small></div></article><article><div class="metric-icon green"><CircleCheckFilled /></div><div><span>已完成</span><b>{{ tasks.filter(t => t.status === 'DONE').length || 8 }}</b><small>本迭代任务</small></div></article></section>
          <section class="layout-grid"><article class="panel agent-panel"><header><div><h3>Agent 协作状态</h3><p>实时执行概况</p></div><el-button text type="primary">查看全部</el-button></header><div class="agents"><div v-for="agent in agents" :key="agent.code" class="agent"><span class="status-dot" :class="agentDot(agent.status)"></span><div class="agent-avatar">{{ agent.name.slice(0, 1) }}</div><div class="agent-name"><b>{{ agent.name }}</b><small>{{ agent.detail }}</small></div><el-tag :type="agent.status === 'RUNNING' ? 'warning' : agent.status === 'COMPLETED' ? 'success' : 'info'" size="small" effect="plain">{{ agent.status === 'RUNNING' ? '执行中' : agent.status === 'COMPLETED' ? '完成' : agent.status === 'LOCKED' ? '已锁定' : '等待' }}</el-tag></div></div></article>
            <article class="panel chart-panel"><header><div><h3>任务分布</h3><p>按流程阶段统计</p></div></header><div class="chart-wrap"><div id="task-chart"></div><div class="legend"><span v-for="column in grouped" :key="column.label"><i :style="{ background: column.color }"></i>{{ column.label }} <b>{{ column.items.length }}</b></span></div></div></article>
            <article class="panel change-panel"><header><div><h3>文件变更地图</h3><p>本次研发变更范围</p></div><el-tag effect="light">11 个文件</el-tag></header><div id="change-chart"></div><div class="change-note"><span>修改量较集中在前后端模块</span><a>查看变更详情 →</a></div></article>
          </section>
          <section class="panel timeline"><header><div><h3>研发甘特图</h3><p>当前任务的规划与执行时间线</p></div><el-button size="small" plain>本周</el-button></header><div class="gantt"><div v-for="task in tasks.slice(0, 5)" :key="task.id" class="gantt-row"><span>{{ task.name }}</span><div class="track"><i :style="{ width: `${Math.max(task.progress, 12)}%`, background: task.status === 'DONE' ? '#37b887' : task.status === 'TESTING' ? '#ec9a3f' : '#4d7cff' }"></i></div><small>{{ stageLabels[task.status] }}</small></div></div></section>
          <section v-if="selectedTask" class="panel execution-detail"><header><div><h3>当前任务执行闭环：{{ selectedTask.name }}</h3><p>状态：{{ stageLabels[selectedTask.status] }}</p></div><el-tag :type="statusClass[selectedTask.status]" effect="dark">{{ stageLabels[selectedTask.status] }}</el-tag></header><div class="detail-grid"><div><h4>状态 Timeline</h4><el-timeline><el-timeline-item v-for="event in selectedTask.timeline || []" :key="event.time + event.status" :timestamp="event.time" :type="statusClass[event.status] === 'danger' ? 'danger' : statusClass[event.status] === 'success' ? 'success' : 'primary'"><b>{{ event.agent }}</b>：{{ event.message }}（{{ stageLabels[event.status] || event.status }}）</el-timeline-item></el-timeline></div><div><h4>Agent 结果摘要</h4><div v-for="run in selectedRuns" :key="run.id" class="summary-row"><el-tag :type="run.status === 'SUCCESS' ? 'success' : 'danger'">{{ run.agentType }}</el-tag><span>{{ run.error || (run.result?.recommendation as string) || '已完成' }}</span></div><div v-if="!selectedRuns.length" class="empty-card">尚未执行 Agent</div><h4>执行产物</h4><div class="artifact-links"><a v-for="artifact in taskArtifacts" :key="artifact.name" :href="`${api}/agents/artifacts/${selectedTask.id}/${artifact.name}`" target="_blank">{{ artifact.name }} ↗</a><span v-if="!taskArtifacts.length">暂无产物</span></div><el-button type="primary" disabled>确认发布（需人工审批）</el-button></div></div></section>
        </template>
        <template v-else>
          <section class="task-toolbar"><div><h2>任务中心</h2><p>管理需求、开发、测试、审核及发布流程。</p><el-tag size="small" :type="llmStatus.enabled ? 'warning' : 'info'">{{ llmStatus.enabled ? 'LLM Enabled' : 'LLM Disabled' }} · {{ llmStatus.provider }}</el-tag></div><div class="toolbar-actions"><el-button plain @click="agentRunOpen = true">运行 Agent</el-button><el-button type="primary" :icon="Plus" @click="createOpen = true">新建任务</el-button></div></section>
          <section class="kanban"><article v-for="column in grouped" :key="column.label" class="kanban-column"><header><span :style="{ background: column.color }"></span><b>{{ column.label }}</b><small>{{ column.items.length }}</small></header><div class="cards"><article v-for="task in column.items" :key="task.id" class="task-card"><div class="card-title"><b>{{ task.name }}</b><el-tag size="small" :type="statusClass[task.status]" effect="light">{{ stageLabels[task.status] }}</el-tag></div><div class="card-meta"><span>{{ task.agent }} Agent</span><span>{{ task.fileCount }} 文件</span></div><div class="card-footer"><el-tag size="small" :type="task.risk === 'HIGH' ? 'danger' : task.risk === 'MEDIUM' ? 'warning' : 'success'" effect="plain">{{ task.risk }} 风险</el-tag><el-button link type="primary" :disabled="task.status === 'DONE'" @click="advance(task)">推进 →</el-button></div></article><div v-if="!column.items.length" class="empty-card">暂无任务</div></div></article></section>
          <section v-if="agentRuns.length" class="panel run-panel"><header><div><h3>Agent 执行记录</h3><p>最近一次受控执行的结果</p></div></header><div v-for="run in agentRuns.slice(0, 3)" :key="run.id" class="run-row"><el-tag :type="run.status === 'SUCCESS' ? 'success' : 'danger'">{{ run.agentType }}</el-tag><span>执行 #{{ run.id }}</span><b>{{ run.status === 'SUCCESS' ? '成功' : '失败' }}</b><small>{{ run.error || (run.result?.recommendation as string) || '已生成执行结果' }}</small></div></section>
          <section v-if="selectedTask" class="panel execution-detail task-detail"><header><div><h3>任务执行详情：{{ selectedTask.name }}</h3><p>{{ stageLabels[selectedTask.status] }} · Planner → Coding → Test → Review → Release Checklist</p></div><el-tag :type="statusClass[selectedTask.status]">{{ stageLabels[selectedTask.status] }}</el-tag></header><div class="detail-grid"><div><h4>状态 Timeline</h4><el-timeline><el-timeline-item v-for="event in selectedTask.timeline || []" :key="event.time + event.status" :timestamp="event.time"><b>{{ event.agent }}</b>：{{ event.message }}</el-timeline-item></el-timeline></div><div><h4>产物文件</h4><div class="artifact-links"><a v-for="artifact in taskArtifacts" :key="artifact.name" :href="`${api}/agents/artifacts/${selectedTask.id}/${artifact.name}`" target="_blank">{{ artifact.name }} ↗</a><span v-if="!taskArtifacts.length">暂无产物</span></div><h4>Release</h4><el-button type="primary" disabled>确认发布（等待人工审批）</el-button></div></div></section>
          <section v-if="selectedTask" class="panel artifact-center"><header><div><h3>产物文件</h3><p>仅可读取受控白名单产物。</p></div></header><div class="artifact-grid"><div v-for="entry in [{name:'plan.md',label:'查看规划'},{name:'coding-proposal.md',label:'查看 Coding Proposal'},{name:'patch-proposal.diff',label:'查看补丁建议'},{name:'apply-instructions.md',label:'查看应用说明'},{name:'test-report.md',label:'查看测试报告'},{name:'review-report.md',label:'查看审核报告'},{name:'release-checklist.md',label:'查看发布清单'}]" :key="entry.name"><el-button :disabled="!taskArtifacts.some(a => a.name === entry.name)" @click="previewArtifact(entry.name)">{{ entry.label }}</el-button><small>{{ taskArtifacts.some(a => a.name === entry.name) ? entry.name : '未生成' }}</small></div></div><div class="apply-disabled"><el-button type="danger" disabled>人工确认 Apply（已禁用）</el-button><span>当前阶段仅支持生成补丁建议，暂不允许自动应用代码。</span></div></section>
        </template>
      </el-main>
    </el-container>
  </el-container>
  <el-dialog v-model="createOpen" title="创建研发任务" width="480px"><el-form label-position="top"><el-form-item label="任务名称"><el-input v-model="form.name" placeholder="例如：增加学生年级修改功能" /></el-form-item><el-form-item label="执行 Agent"><el-select v-model="form.agent" style="width:100%"><el-option label="Planner Agent" value="Planner" /><el-option label="Coding Agent" value="Coding" /><el-option label="Test Agent" value="Test" /></el-select></el-form-item><el-form-item label="风险等级"><el-radio-group v-model="form.riskLevel"><el-radio value="LOW">低</el-radio><el-radio value="MEDIUM">中</el-radio><el-radio value="HIGH">高</el-radio></el-radio-group></el-form-item></el-form><template #footer><el-button @click="createOpen = false">取消</el-button><el-button type="primary" @click="createTask">创建并进入待规划</el-button></template></el-dialog>
  <el-dialog v-model="agentRunOpen" title="运行研发 Agent" width="520px"><el-alert title="外部 LLM 仅生成建议，不会直接修改代码、执行 SQL 或发布服务器。调用失败自动回退至 Local Mock。" type="info" :closable="false" show-icon /><el-form label-position="top" style="margin-top:16px"><el-form-item label="目标任务"><el-select v-model="agentForm.taskId" style="width:100%"><el-option v-for="task in tasks" :key="task.id" :label="task.name" :value="task.id" /></el-select></el-form-item><el-form-item label="Agent"><el-select v-model="agentForm.agentType" style="width:100%"><el-option label="Planner Agent — 生成方案与任务树" value="PLANNER" /><el-option label="Coding Agent — 生成变更提案" value="CODING" /><el-option label="Test Agent — 运行构建与测试" value="TEST" /><el-option label="Review Agent — 输出审核报告" value="REVIEW" /></el-select></el-form-item><el-form-item label="补充需求（Planner 可选）"><el-input v-model="agentForm.requirement" type="textarea" :rows="3" placeholder="输入业务需求或验收要点" /></el-form-item></el-form><template #footer><el-button @click="agentRunOpen = false">取消</el-button><el-button type="primary" @click="runAgent">开始执行</el-button></template></el-dialog>
  <el-dialog v-model="artifactPreviewOpen" :title="artifactPreview.name" width="760px"><el-alert :title="artifactPreview.name === 'patch-proposal.diff' ? '当前内容为 Coding Agent 生成的补丁建议，仅供人工审核，不会自动应用到源码。' : '当前内容为受控人工应用说明，不会执行任何文件修改。'" type="warning" :closable="false" show-icon /><pre class="artifact-preview" :class="{ diff: artifactPreview.name === 'patch-proposal.diff' }"><code v-for="(line, index) in artifactPreview.content.split('\n')" :key="index" :class="line.startsWith('+') ? 'add' : line.startsWith('-') ? 'remove' : line.startsWith('@@') ? 'hunk' : ''">{{ line }}{{ '\n' }}</code></pre></el-dialog>
</template>
