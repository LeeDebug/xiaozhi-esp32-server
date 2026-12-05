<template>
  <div class="welcome">
    <HeaderBar />
    <div class="main-wrapper">
      <div class="content-panel">
        <div class="content-area">
          <el-card class="ai-card" shadow="never">
            <div class="page-header">
              <h2 class="page-title">{{ $t('header.dataPreview') }}</h2>
              <span class="page-desc">{{ $t('aiDataAnalysis.dataPreview.desc') }}</span>
              <div class="header-actions">
                <CustomButton icon="el-icon-magic-stick" size="medium" :loading="seeding" @click="handleSeed">
                  {{ $t('aiDataAnalysis.dataPreview.generateDemo') }}
                </CustomButton>
                <CustomButton icon="el-icon-refresh" size="medium" :loading="loading" @click="reload">
                  {{ $t('aiDataAnalysis.dataPreview.refresh') }}
                </CustomButton>
              </div>
            </div>
            <div class="divider"></div>

            <div class="filter-bar">
              <el-radio-group v-model="viewMode" size="small" @change="switchView">
                <el-radio-button label="snapshot">{{ $t('aiDataAnalysis.dataPreview.viewSnapshot') }}</el-radio-button>
                <el-radio-button label="metric">{{ $t('aiDataAnalysis.dataPreview.viewMetric') }}</el-radio-button>
              </el-radio-group>
              <div class="filter-item">
                <span class="filter-label">{{ $t('aiDataAnalysis.dataPreview.device') }}</span>
                <el-select
                  v-model="deviceFilter"
                  filterable
                  clearable
                  class="filter-select"
                  :placeholder="$t('aiDataAnalysis.dataPreview.allDevices')"
                  @change="handleFilterChange"
                >
                  <el-option v-for="item in deviceOptions" :key="item.macAddress"
                    :label="deviceLabel(item)" :value="item.macAddress" />
                </el-select>
              </div>
              <div class="filter-item">
                <span class="filter-label">{{ $t('aiDataAnalysis.dataPreview.timeRange') }}</span>
                <el-date-picker
                  v-model="dateRange"
                  type="datetimerange"
                  class="filter-time"
                  value-format="yyyy-MM-dd HH:mm:ss"
                  :default-time="['00:00:00', '23:59:59']"
                  range-separator="~"
                  :start-placeholder="$t('aiDataAnalysis.dataPreview.timeRange')"
                  :end-placeholder="$t('aiDataAnalysis.dataPreview.timeRange')"
                  @change="handleFilterChange"
                />
              </div>
              <div class="filter-item">
                <span class="filter-label">{{ $t('aiDataAnalysis.dataPreview.group') }}</span>
                <el-select
                  v-model="groupFilter"
                  filterable
                  clearable
                  class="filter-select"
                  :placeholder="$t('aiDataAnalysis.dataPreview.allGroups')"
                  @change="handleGroupChange"
                >
                  <el-option v-for="name in groupOptions" :key="name" :label="name" :value="name" />
                </el-select>
              </div>
              <div class="filter-item" v-if="viewMode === 'metric'">
                <span class="filter-label">{{ $t('aiDataAnalysis.dataPreview.metric') }}</span>
                <el-select
                  v-model="metricFilter"
                  filterable
                  clearable
                  class="filter-select filter-select-wide"
                  :placeholder="$t('aiDataAnalysis.dataPreview.allMetrics')"
                  @change="handleFilterChange"
                >
                  <el-option v-for="m in filteredMetricOptions" :key="m.value" :label="m.label" :value="m.value" />
                </el-select>
              </div>
              <div class="filter-item">
                <span class="filter-label">{{ $t('aiDataAnalysis.dataPreview.keyword') }}</span>
                <el-input
                  v-model="keyword"
                  clearable
                  class="filter-keyword"
                  :placeholder="$t('aiDataAnalysis.dataPreview.keywordPlaceholder')"
                  @keyup.enter.native="handleFilterChange"
                  @clear="handleFilterChange"
                />
              </div>
              <div class="filter-item" v-if="viewMode === 'metric'">
                <el-switch v-model="hideZero" :active-text="$t('aiDataAnalysis.dataPreview.hideZero')" @change="handleFilterChange" />
              </div>
              <CustomButton icon="el-icon-search" type="confirm" @click="handleFilterChange">
                {{ $t('aiDataAnalysis.dataPreview.search') }}
              </CustomButton>
            </div>

            <div class="quick-bar">
              <el-button type="text" size="mini" @click="applyQuickRange(1)">{{ $t('aiDataAnalysis.dataPreview.last24Hours') }}</el-button>
              <el-button type="text" size="mini" @click="applyQuickRange(7)">{{ $t('aiDataAnalysis.dataPreview.last7Days') }}</el-button>
              <el-button type="text" size="mini" @click="applyQuickRange(30)">{{ $t('aiDataAnalysis.dataPreview.last30Days') }}</el-button>
              <el-button type="text" size="mini" @click="applyQuickRange(-1)">{{ $t('aiDataAnalysis.dataPreview.allTime') }}</el-button>
              <span class="time-hint">{{ $t('aiDataAnalysis.dataPreview.timeHint') }}</span>
            </div>

            <div class="table-container">
              <el-table
                v-if="viewMode === 'snapshot'"
                :data="snapshots"
                size="small"
                class="ai-table snapshot-table"
                border
                height="100%"
                v-loading="loading"
                @row-click="openSnapshot"
              >
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.time')" min-width="170">
                  <template slot-scope="scope">{{ scope.row.time }}</template>
                </el-table-column>
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.deviceName')" min-width="240" show-overflow-tooltip>
                  <template slot-scope="scope">{{ deviceText(scope.row) }}</template>
                </el-table-column>
                <el-table-column prop="fieldCount" :label="$t('aiDataAnalysis.dataPreview.fieldCount')" width="100" />
                <el-table-column prop="nonZeroCount" :label="$t('aiDataAnalysis.dataPreview.nonZeroCount')" width="110" />
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.view')" width="90" fixed="right">
                  <template slot-scope="scope">
                    <el-button type="text" size="mini" @click.stop="openSnapshot(scope.row)">
                      {{ $t('aiDataAnalysis.dataPreview.view') }}
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>

              <el-table v-else :data="pagedData" size="small" class="ai-table" border height="100%" v-loading="loading">
                <el-table-column prop="time" :label="$t('aiDataAnalysis.dataPreview.time')" min-width="170" />
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.deviceName')" min-width="220" show-overflow-tooltip>
                  <template slot-scope="scope">{{ deviceText(scope.row) }}</template>
                </el-table-column>
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.metric')" min-width="180" show-overflow-tooltip>
                  <template slot-scope="scope">
                    <el-tooltip v-if="metricTip(scope.row)" :content="metricTip(scope.row)" placement="top">
                      <span>{{ scope.row.metric }}</span>
                    </el-tooltip>
                    <span v-else>{{ scope.row.metric }}</span>
                  </template>
                </el-table-column>
                <el-table-column :label="$t('aiDataAnalysis.dataPreview.value')" min-width="120">
                  <template slot-scope="scope">
                    <span>{{ scope.row.value }}</span>
                    <el-tag v-if="scope.row.status !== 'normal'" type="danger" size="mini" class="status-tag">
                      {{ $t('aiDataAnalysis.dataPreview.statusAbnormal') }}
                    </el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </div>

            <div class="empty-hint" v-if="!loading && tableEmpty">
              {{ $t('aiDataAnalysis.dataPreview.emptyHint') }}
            </div>

            <div class="pager">
              <span class="total-hint">{{ totalText }}</span>
              <el-pagination
                background
                layout="prev, pager, next"
                :total="total"
                :page-size="pageSize"
                :current-page.sync="currentPage"
                @current-change="handlePageChange"
              />
            </div>
          </el-card>
        </div>
      </div>
    </div>

    <el-drawer
      :visible.sync="drawerVisible"
      direction="rtl"
      size="720px"
      custom-class="snapshot-drawer"
      :title="drawerTitle"
    >
      <div class="drawer-body" v-loading="drawerLoading">
        <div class="drawer-filters">
          <el-select
            v-model="drawerGroup"
            filterable
            clearable
            class="filter-select"
            :placeholder="$t('aiDataAnalysis.dataPreview.allGroups')"
          >
            <el-option v-for="group in drawerGroupOptions" :key="group.key" :label="group.label" :value="group.key" />
          </el-select>
          <el-input
            v-model="drawerKeyword"
            clearable
            class="filter-keyword"
            :placeholder="$t('aiDataAnalysis.dataPreview.keywordPlaceholder')"
          />
          <el-switch v-model="drawerHideZero" :active-text="$t('aiDataAnalysis.dataPreview.hideZero')" />
        </div>
        <p class="shown-hint" v-if="detail">
          {{ $t('aiDataAnalysis.dataPreview.shownFields', { shown: shownFieldCount, total: detail.fieldCount || 0 }) }}
        </p>
        <el-collapse v-if="filteredGroups.length" v-model="activeGroups">
          <el-collapse-item v-for="group in filteredGroups" :key="group.key" :name="group.key" :title="collapseTitle(group)">
            <div class="field-grid">
              <div v-for="field in group.fields" :key="field.metricKey" class="field-card" :class="{ zero: field.zero }">
                <el-tooltip v-if="metricTip(field)" :content="metricTip(field)" placement="top">
                  <span class="field-name">{{ field.metric }}</span>
                </el-tooltip>
                <span v-else class="field-name">{{ field.metric }}</span>
                <span class="field-value">{{ field.value }}</span>
              </div>
            </div>
          </el-collapse-item>
        </el-collapse>
        <div class="empty-hint" v-else-if="!drawerLoading">
          {{ $t('aiDataAnalysis.dataPreview.emptyHint') }}
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script>
import HeaderBar from '@/components/HeaderBar.vue'
import CustomButton from '@/components/CustomButton.vue'
import Api from '@/apis/api'
import dataAnalysis from '@/apis/module/dataAnalysis.js'
import { ownerDisplayName, hasOwner } from '@/utils/ownerDisplay'
import { REPORT_METRICS, getMetric, metricSeqText } from '@/constants/reportMetrics.js'

const CN_OFFSET_MS = 8 * 60 * 60 * 1000

function pad(value) {
  return String(value).padStart(2, '0')
}

function msToChinaString(ms) {
  const shifted = new Date(ms + CN_OFFSET_MS)
  return `${shifted.getUTCFullYear()}-${pad(shifted.getUTCMonth() + 1)}-${pad(shifted.getUTCDate())} `
    + `${pad(shifted.getUTCHours())}:${pad(shifted.getUTCMinutes())}:${pad(shifted.getUTCSeconds())}`
}

function last24hRange() {
  const end = Date.now()
  return [msToChinaString(end - 24 * 60 * 60 * 1000), msToChinaString(end)]
}

const FALLBACK_METRICS = REPORT_METRICS.map((m) => ({
  value: m.key,
  label: `#${metricSeqText(m)} ${m.label}`,
  group: m.group,
  valueRange: m.range,
}))

export default {
  name: 'DataPreview',
  components: { HeaderBar, CustomButton },
  data() {
    return {
      loading: false,
      seeding: false,
      viewMode: 'snapshot',
      deviceFilter: '',
      deviceOptions: [],
      groupFilter: '',
      metricFilter: '',
      keyword: '',
      hideZero: false,
      dateRange: last24hRange(),
      metricOptions: FALLBACK_METRICS,
      snapshots: [],
      pagedData: [],
      pageSize: 10,
      currentPage: 1,
      total: 0,
      drawerVisible: false,
      drawerLoading: false,
      detail: null,
      drawerGroup: '',
      drawerKeyword: '',
      drawerHideZero: true,
      activeGroups: [],
    }
  },
  computed: {
    groupOptions() {
      const seen = new Set()
      const groups = []
      this.metricOptions.forEach((item) => {
        if (!item.group || seen.has(item.group)) return
        seen.add(item.group)
        groups.push(item.group)
      })
      return groups
    },
    filteredMetricOptions() {
      if (!this.groupFilter) return this.metricOptions
      return this.metricOptions.filter((item) => item.group === this.groupFilter)
    },
    tableEmpty() {
      return this.viewMode === 'snapshot' ? this.snapshots.length === 0 : this.pagedData.length === 0
    },
    totalText() {
      if (this.viewMode === 'snapshot') {
        return this.$t('aiDataAnalysis.dataPreview.snapshotTotal', { total: this.total })
      }
      return this.$t('aiDataAnalysis.dataPreview.total', { total: this.total })
    },
    drawerTitle() {
      if (!this.detail) return this.$t('aiDataAnalysis.dataPreview.detailTitle')
      const device = this.deviceText(this.detail)
      return device ? `${device} · ${this.detail.time || ''}` : this.$t('aiDataAnalysis.dataPreview.detailTitle')
    },
    drawerGroupOptions() {
      return ((this.detail && this.detail.groups) || []).map((group) => ({
        key: this.groupKey(group.name),
        label: this.groupLabel(group.name),
      }))
    },
    filteredGroups() {
      const groups = (this.detail && this.detail.groups) || []
      const keyword = (this.drawerKeyword || '').trim().toLowerCase()
      return groups.map((group) => {
        const fields = (group.fields || []).filter((field) => {
          if (this.drawerHideZero && field.zero) return false
          if (!keyword) return true
          const name = (field.metric || '').toLowerCase()
          const key = (field.metricKey || '').toLowerCase()
          return name.includes(keyword) || key.includes(keyword)
        })
        return {
          key: this.groupKey(group.name),
          label: this.groupLabel(group.name),
          fields,
        }
      }).filter((group) => {
        if (!group.fields.length) return false
        if (this.drawerGroup && group.key !== this.drawerGroup) return false
        return true
      })
    },
    shownFieldCount() {
      return this.filteredGroups.reduce((sum, group) => sum + group.fields.length, 0)
    },
  },
  watch: {
    filteredGroups(groups) {
      this.activeGroups = groups.map((group) => group.key)
    },
  },
  created() {
    this.loadDevices()
    this.loadMetrics()
    this.loadSnapshots()
  },
  methods: {
    groupKey(name) {
      return name ? name : '__other__'
    },
    groupLabel(name) {
      return name ? name : this.$t('aiDataAnalysis.dataPreview.otherGroup')
    },
    collapseTitle(group) {
      return `${group.label}（${group.fields.length}）`
    },
    loadDevices() {
      Api.chatHistory.getFilterOptions(({ data }) => {
        if (data && data.code === 0 && data.data) {
          this.deviceOptions = (data.data.devices || []).filter((item) => item.macAddress)
        }
      }, () => {
        this.$message.error(this.$t('chatRecords.filterFailed'))
      })
    },
    deviceLabel(item) {
      const base = item.alias ? `${item.alias} · ${item.macAddress}` : item.macAddress
      if (!hasOwner(item)) return base
      const tag = item.isOwn === false ? this.$t('common.ownerOther') : this.$t('common.ownerMine')
      return `${base}（${tag} · ${ownerDisplayName(item)}）`
    },
    deviceText(row) {
      const matched = (this.deviceOptions || []).find((item) => item.macAddress && item.macAddress === row.macAddress)
      const alias = row.deviceName || (matched && matched.alias) || ''
      const mac = row.macAddress || ''
      if (alias && mac && alias !== mac) return `${alias} · ${mac}`
      return alias || mac || row.deviceId || ''
    },
    metricTip(row) {
      const parts = []
      if (row.metricKey) parts.push(row.metricKey)
      if (row.valueRange) parts.push(row.valueRange)
      return parts.join('｜')
    },
    queryBase() {
      const range = this.dateRange || []
      return {
        macAddress: this.deviceFilter || '',
        keyword: (this.keyword || '').trim(),
        group: this.groupFilter || '',
        startTime: range[0] || '',
        endTime: range[1] || '',
        page: this.currentPage,
        limit: this.pageSize,
      }
    },
    handleFilterChange() {
      this.currentPage = 1
      this.reload()
    },
    handleGroupChange() {
      if (this.metricFilter && !this.filteredMetricOptions.some((item) => item.value === this.metricFilter)) {
        this.metricFilter = ''
      }
      this.handleFilterChange()
    },
    switchView() {
      this.currentPage = 1
      this.pageSize = this.viewMode === 'snapshot' ? 10 : 20
      this.reload()
    },
    applyQuickRange(days) {
      if (days < 0) {
        this.dateRange = []
      } else {
        const end = Date.now()
        this.dateRange = [msToChinaString(end - days * 24 * 60 * 60 * 1000), msToChinaString(end)]
      }
      this.handleFilterChange()
    },
    reload() {
      if (this.viewMode === 'snapshot') this.loadSnapshots()
      else this.loadData()
    },
    loadMetrics() {
      dataAnalysis.metrics((res) => {
        const body = res && res.data
        if (body && body.code === 0 && body.data && body.data.length) {
          this.metricOptions = body.data.map((m) => ({
            value: m.key,
            label: m.seq ? `#${metricSeqText({ seq: m.seq, bit: m.bit })} ${m.name}` : m.name,
            valueRange: m.valueRange,
            group: m.group || '',
          }))
        }
      })
    },
    loadSnapshots() {
      this.loading = true
      dataAnalysis.snapshots(this.queryBase(), (res) => {
        this.loading = false
        const body = res && res.data
        if (body && body.code === 0 && body.data) {
          this.snapshots = body.data.list || []
          this.total = body.data.total || 0
        } else {
          this.$message.error((body && body.msg) || this.$t('aiDataAnalysis.dataPreview.loadError'))
        }
      })
    },
    loadData() {
      this.loading = true
      dataAnalysis.preview(Object.assign({}, this.queryBase(), {
        metric: this.metricFilter,
        hideZero: this.hideZero ? '1' : '',
      }), (res) => {
        this.loading = false
        const body = res && res.data
        if (body && body.code === 0 && body.data) {
          this.pagedData = (body.data.list || []).map((row) => {
            const meta = getMetric(row.metricKey)
            const text = row.valueText != null && row.valueText !== '' ? row.valueText : null
            return Object.assign({}, row, {
              valueRange: row.valueRange || (meta ? meta.range : ''),
              value: text != null ? text : row.value,
            })
          })
          this.total = body.data.total || 0
        } else {
          this.$message.error((body && body.msg) || this.$t('aiDataAnalysis.dataPreview.loadError'))
        }
      })
    },
    handlePageChange(page) {
      this.currentPage = page
      this.reload()
    },
    openSnapshot(row) {
      if (!row || !row.deviceId || !row.reportTimeMs) {
        this.$message.error(this.$t('aiDataAnalysis.dataPreview.loadError'))
        return
      }
      this.drawerVisible = true
      this.drawerLoading = true
      this.detail = null
      this.drawerGroup = this.groupFilter ? this.groupKey(this.groupFilter) : ''
      this.drawerKeyword = this.keyword
      this.drawerHideZero = true
      dataAnalysis.snapshot({ deviceId: row.deviceId, reportTimeMs: row.reportTimeMs }, (res) => {
        this.drawerLoading = false
        const body = res && res.data
        if (body && body.code === 0 && body.data) {
          this.detail = body.data
        } else {
          this.$message.error((body && body.msg) || this.$t('aiDataAnalysis.dataPreview.loadError'))
        }
      })
    },
    handleSeed() {
      this.seeding = true
      dataAnalysis.seed((res) => {
        this.seeding = false
        const body = res && res.data
        if (body && body.code === 0) {
          if (body.data === -1) {
            this.$message.info(this.$t('aiDataAnalysis.dataPreview.demoExists'))
          } else if (body.data === -2) {
            this.$message.warning(this.$t('aiDataAnalysis.dataPreview.demoNoDevice'))
          } else {
            this.$message.success(this.$t('aiDataAnalysis.dataPreview.demoSuccess'))
          }
          this.viewMode = 'snapshot'
          this.currentPage = 1
          this.pageSize = 10
          this.deviceFilter = ''
          this.metricFilter = ''
          this.groupFilter = ''
          this.keyword = ''
          this.hideZero = false
          this.dateRange = last24hRange()
          this.loadDevices()
          this.loadMetrics()
          this.loadSnapshots()
        } else {
          this.$message.error((body && body.msg) || this.$t('aiDataAnalysis.dataPreview.loadError'))
        }
      })
    },
  },
}
</script>

<style lang="scss" scoped>
@import '@/styles/global.scss';

.welcome {
  min-width: 900px;
  min-height: 506px;
  height: 100vh;
  display: flex;
  position: relative;
  flex-direction: column;
  background: var(--sys-surface);
  overflow: hidden;
}

.main-wrapper {
  height: calc(100vh - 63px - 35px);
  margin: 20px 22px 0;
  border-radius: 15px;
  position: relative;
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.content-panel {
  flex: 1;
  display: flex;
  overflow: hidden;
  height: 100%;
  border-radius: 15px;
  background: transparent;
  border: 1px solid #fff;
}

.content-area {
  flex: 1;
  height: 100%;
  min-width: 600px;
  min-height: 0;
  overflow: auto;
  background-color: white;
  display: flex;
  flex-direction: column;
}

.ai-card {
  background: white;
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  border: none;
  box-shadow: none;
  overflow: hidden;
}

.ai-card ::v-deep .el-card__body {
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.page-header {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.page-title {
  font-weight: 500;
  font-size: 24px;
  margin: 0;
}

.page-desc {
  font-size: 13px;
  color: #8a93b8;
}

.header-actions {
  margin-left: auto;
  display: flex;
  gap: 8px;
}

.divider {
  height: 1px;
  background: #f3f1f1;
  margin: 16px 0;
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.filter-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-label {
  font-size: 13px;
  color: #606266;
  white-space: nowrap;
}

.filter-select {
  width: 180px;
}

.filter-select-wide {
  width: 240px;
}

.filter-time {
  width: 360px;
}

.filter-keyword {
  width: 200px;
}

.quick-bar {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.time-hint {
  margin-left: 8px;
  font-size: 12px;
  color: #8a93b8;
}

.table-container {
  flex: 1;
  min-height: 0;
}

.ai-table {
  width: 100%;

  ::v-deep .el-table__body-wrapper {
    overflow-y: auto;

    &::-webkit-scrollbar {
      width: 6px;
    }
    &::-webkit-scrollbar-thumb {
      background: var(--sys-scrollbar-thumb);
      border-radius: 3px;
    }
    &::-webkit-scrollbar-track {
      background: var(--sys-scrollbar-track);
      border-radius: 3px;
    }
  }
}

.snapshot-table ::v-deep .el-table__row {
  cursor: pointer;
}

.status-tag {
  margin-left: 6px;
}

.empty-hint {
  margin: 24px 0;
  text-align: center;
  color: #8a93b8;
  font-size: 13px;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 16px;
  flex-shrink: 0;
  flex-wrap: wrap;
  gap: 8px;
}

.total-hint {
  font-size: 13px;
  color: #8a93b8;
}

.drawer-body {
  padding: 0 20px 24px;
}

.drawer-filters {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.shown-hint {
  margin: 0 0 12px;
  font-size: 12px;
  color: #8a93b8;
}

.field-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.field-card {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 10px;
  border: 1px solid #f0f2f5;
  border-radius: 6px;
  background: #fafbff;
}

.field-card.zero .field-value {
  color: #c0c4cc;
}

.field-name {
  font-size: 13px;
  color: #606266;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.field-value {
  font-size: 13px;
  font-weight: 500;
  color: #303133;
  flex-shrink: 0;
}
</style>
