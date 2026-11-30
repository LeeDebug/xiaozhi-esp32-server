<template>
  <div class="welcome">
    <HeaderBar />

    <div class="board-scroll">
      <div class="board">
        <div class="page-head">
          <div class="title-wrap">
            <h1>{{ $t('deviceAnalytics.title') }}</h1>
            <el-tooltip :content="$t('deviceAnalytics.help')" placement="bottom-start">
              <i class="el-icon-question title-help"></i>
            </el-tooltip>
          </div>
          <div class="head-actions">
            <button type="button" class="btn-text" :disabled="loading" @click="loadDevices">
              <i :class="loading ? 'el-icon-loading' : 'el-icon-refresh'"></i>
              {{ $t('deviceAnalytics.refresh') }}
            </button>
            <button type="button" class="btn-text" @click="captureMap">
              <i class="el-icon-camera"></i>
              {{ $t('deviceAnalytics.screenshot') }}
            </button>
            <el-dropdown trigger="click" @command="exportDevices">
              <button type="button" class="btn-secondary">
                <i class="el-icon-download"></i>
                {{ $t('deviceAnalytics.export') }}
                <i class="el-icon-arrow-down"></i>
              </button>
              <el-dropdown-menu slot="dropdown">
                <el-dropdown-item command="csv">{{ $t('deviceAnalytics.exportCsv') }}</el-dropdown-item>
              </el-dropdown-menu>
            </el-dropdown>
          </div>
        </div>

        <div v-if="loadError" class="load-error">
          <span>{{ loadError }}</span>
          <button type="button" class="btn-text" @click="loadDevices">{{ $t('deviceAnalytics.retry') }}</button>
        </div>

        <div class="stat-grid">
          <button type="button" class="stat-card" :class="{ active: statusFilter === 'all' }" @click="setStatus('all')">
            <div class="stat-top">
              <span>{{ $t('deviceAnalytics.total') }}</span>
              <i class="el-icon-s-grid stat-icon icon-primary"></i>
            </div>
            <p class="stat-value">{{ statText(summary.total) }}</p>
            <p class="stat-sub" :class="deltaClass">
              <i :class="deltaIcon"></i>
              {{ deltaText }}
            </p>
          </button>
          <button type="button" class="stat-card" :class="{ active: statusFilter === 'online' }" @click="setStatus('online')">
            <div class="stat-top">
              <span>{{ $t('deviceAnalytics.online') }}</span>
              <i class="el-icon-connection stat-icon icon-success"></i>
            </div>
            <p class="stat-value value-success">{{ statText(summary.online) }}</p>
            <p class="stat-sub muted">{{ $t('deviceAnalytics.onlineHint') }}</p>
          </button>
          <button type="button" class="stat-card" :class="{ active: statusFilter === 'offline' }" @click="setStatus('offline')">
            <div class="stat-top">
              <span>{{ $t('deviceAnalytics.offline') }}</span>
              <i class="el-icon-remove-outline stat-icon icon-muted"></i>
            </div>
            <p class="stat-value value-muted">{{ statText(summary.offline) }}</p>
            <p class="stat-sub muted">{{ $t('deviceAnalytics.offlineHint') }}</p>
          </button>
          <button type="button" class="stat-card" :class="{ active: statusFilter === 'fault' }" @click="setStatus('fault')">
            <div class="stat-top">
              <span>{{ $t('deviceAnalytics.fault') }}</span>
              <i class="el-icon-warning-outline stat-icon icon-danger"></i>
            </div>
            <p class="stat-value value-danger">{{ statText(summary.fault) }}</p>
            <p class="stat-sub muted">{{ $t('deviceAnalytics.faultHint') }}</p>
          </button>
          <div class="stat-card">
            <div class="stat-top">
              <span>{{ $t('deviceAnalytics.onlineRate') }}</span>
              <i class="el-icon-odometer stat-icon icon-primary"></i>
            </div>
            <p class="stat-value" :class="rateLow ? 'value-danger' : 'value-success'">{{ rateText }}</p>
            <p class="stat-sub" :class="rateLow ? 'danger' : 'success'">
              <i :class="rateLow ? 'el-icon-warning-outline' : 'el-icon-circle-check'"></i>
              {{ rateHint }}
            </p>
          </div>
        </div>

        <div class="filter-bar">
          <div class="filter-fields">
            <label class="field">
              <span>{{ $t('deviceAnalytics.status') }}</span>
              <select v-model="statusFilter" class="form-select">
                <option value="all">{{ $t('deviceAnalytics.allStatus') }}</option>
                <option value="online">{{ $t('deviceAnalytics.statusOnline') }}</option>
                <option value="offline">{{ $t('deviceAnalytics.statusOffline') }}</option>
                <option value="fault">{{ $t('deviceAnalytics.statusFault') }}</option>
              </select>
            </label>
            <label class="field">
              <span>{{ $t('deviceAnalytics.model') }}</span>
              <select v-model="modelFilter" class="form-select wide">
                <option value="">{{ $t('deviceAnalytics.allModels') }}</option>
                <option v-for="item in modelOptions" :key="item" :value="item">{{ item }}</option>
              </select>
            </label>
            <label class="field">
              <span>{{ $t('deviceAnalytics.version') }}</span>
              <select v-model="versionFilter" class="form-select wide">
                <option value="">{{ $t('deviceAnalytics.allVersions') }}</option>
                <option v-for="item in versionOptions" :key="item" :value="item">{{ item }}</option>
              </select>
            </label>
            <label class="field">
              <span>{{ $t('deviceAnalytics.deployTime') }}</span>
              <el-date-picker v-model="deployRange" type="daterange" value-format="yyyy-MM-dd" size="small"
                class="date-range" :start-placeholder="$t('deviceAnalytics.startDate')"
                :end-placeholder="$t('deviceAnalytics.endDate')" :picker-options="{ disabledDate: disableFuture }" />
            </label>
            <label class="field">
              <span>{{ $t('deviceAnalytics.dataDate') }}</span>
              <el-date-picker v-model="asOfDate" type="date" value-format="yyyy-MM-dd" size="small"
                class="date-single" :clearable="false" :picker-options="{ disabledDate: disableFuture }" />
            </label>
            <label class="field">
              <span>{{ $t('deviceAnalytics.viewMode') }}</span>
              <select v-model="viewMode" class="form-select wider">
                <option value="count">{{ $t('deviceAnalytics.modeCount') }}</option>
                <option value="fault">{{ $t('deviceAnalytics.modeFault') }}</option>
                <option value="new">{{ $t('deviceAnalytics.modeNew') }}</option>
              </select>
            </label>
          </div>
          <button type="button" class="btn-text reset-btn" @click="resetFilters">
            <i class="el-icon-refresh-left"></i>
            {{ $t('deviceAnalytics.reset') }}
          </button>
        </div>

        <div class="content-grid" v-loading="loading">
          <div class="map-card">
            <DeviceGeoMap ref="geoMap" v-model="regionSelection" :devices="mapDevices" :color-mode="viewMode" fill
              @view-change="onViewChange" />
          </div>
          <div class="side-card">
            <div class="tabs">
              <button type="button" class="tab" :class="{ active: sideTab === 'rank' }" @click="sideTab = 'rank'">
                {{ $t('deviceAnalytics.rankTab') }}
              </button>
              <button type="button" class="tab" :class="{ active: sideTab === 'detail' }" @click="sideTab = 'detail'">
                {{ $t('deviceAnalytics.detailTab') }}
              </button>
            </div>
            <div v-if="sideTab === 'rank'" key="rank" class="tab-body rank-body">
              <div v-if="mapRanks.length" class="rank-list">
                <div v-for="(item, index) in mapRanks" :key="item.name" class="rank-block">
                  <button type="button" class="rank-row" @click="drill(item.name)">
                    <span class="rank-badge" :style="badgeStyle(index)">{{ index + 1 }}</span>
                    <span class="rank-name" :class="{ hot: index === 0 || item.selected }">{{ item.name }}</span>
                    <span class="rank-count">{{ $t('deviceAnalytics.unit', { count: item.count }) }}</span>
                    <i class="el-icon-arrow-right rank-arrow"></i>
                  </button>
                  <div class="rank-bar">
                    <i :style="{ width: item.percent + '%', background: barColor(index) }"></i>
                  </div>
                </div>
              </div>
              <div v-else class="empty-tip">{{ $t('deviceAnalytics.emptyRank') }}</div>
            </div>
            <div v-else key="detail" class="tab-body detail-body">
              <div class="detail-scroll">
              <table class="detail-table">
                <thead>
                  <tr>
                    <th>{{ $t('deviceAnalytics.colId') }}</th>
                    <th>{{ $t('deviceAnalytics.colModel') }}</th>
                    <th>{{ $t('deviceAnalytics.colStatus') }}</th>
                    <th>{{ $t('deviceAnalytics.colLast') }}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="device in pagedDetails" :key="device.device_id">
                    <td class="id-cell" :title="device.macAddress || device.device_id">{{ deviceLabel(device) }}</td>
                    <td>{{ device.board || $t('deviceAnalytics.unknownModel') }}</td>
                    <td><span class="status-tag" :class="statusClass(device.status)">{{ statusText(device.status) }}</span></td>
                    <td class="time-cell">{{ relativeTime(device.lastConnectedAt) }}</td>
                  </tr>
                  <tr v-if="!pagedDetails.length">
                    <td colspan="4" class="empty-cell">{{ $t('deviceAnalytics.emptyDetail') }}</td>
                  </tr>
                </tbody>
              </table>
              </div>
              <div class="pager">
                <button type="button" :disabled="detailPage <= 1" @click="detailPage -= 1">{{ $t('deviceAnalytics.prev') }}</button>
                <button v-for="page in visiblePages" :key="page" type="button" :class="{ current: page === detailPage }"
                  @click="detailPage = page">{{ page }}</button>
                <button type="button" :disabled="detailPage >= pageCount" @click="detailPage += 1">{{ $t('deviceAnalytics.next') }}</button>
              </div>
            </div>
          </div>
        </div>

        <div class="data-note">
          <span class="note-label">{{ $t('deviceAnalytics.noteLabel') }}</span>
          {{ $t('deviceAnalytics.note', { time: updatedAt || '--', unlocated: unlocatedCount }) }}
        </div>

        <div class="page-footer">
          <version-footer />
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import Api from '@/apis/api';
import HeaderBar from '@/components/HeaderBar.vue';
import VersionFooter from '@/components/VersionFooter.vue';
import DeviceGeoMap from '@/components/DeviceGeoMap.vue';
import { countUnlocated, matchesSelection } from '@/utils/deviceRegion.mjs';

const WEEK_MS = 7 * 24 * 60 * 60 * 1000;
const ONLINE_MS = 30 * 60 * 1000;
const FAULT_MS = 24 * 60 * 60 * 1000;
const PAGE_SIZE = 8;
const RANK_COLORS = ['#FF7D00', '#FDBA74', '#FED7AA', '#E5E7EB'];

function toMillis(value) {
  if (value == null || value === '') return 0;
  if (value instanceof Date) return value.getTime();
  if (typeof value === 'string' && Number.isNaN(Number(value))) {
    const parsed = Date.parse(value);
    return Number.isNaN(parsed) ? 0 : parsed;
  }
  const n = Number(value);
  if (!Number.isFinite(n) || n <= 0) return 0;
  return n < 1e12 ? n * 1000 : n;
}

function deriveStatus(ts, now) {
  if (!ts) return 'offline';
  const age = now - ts;
  if (age <= ONLINE_MS) return 'online';
  if (age > FAULT_MS) return 'fault';
  return 'offline';
}

function pad(n) {
  return String(n).padStart(2, '0');
}

function todayString(date = new Date()) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function formatDateTime(date) {
  return `${todayString(date)} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

function dayStart(text) {
  return new Date(`${text}T00:00:00`).getTime();
}

function dayEnd(text) {
  return new Date(`${text}T23:59:59`).getTime();
}

function csvCell(value) {
  const text = value == null ? '' : String(value);
  if (/[",\n]/.test(text)) return `"${text.replace(/"/g, '""')}"`;
  return text;
}

export default {
  name: 'DeviceAnalyticsDashboard',
  components: { HeaderBar, VersionFooter, DeviceGeoMap },
  data() {
    return {
      loading: false,
      loadError: '',
      deviceList: [],
      updatedAt: '',
      regionSelection: {},
      statusFilter: 'all',
      modelFilter: '',
      versionFilter: '',
      deployRange: [],
      asOfDate: todayString(),
      viewMode: 'count',
      sideTab: 'rank',
      mapLevel: 'province',
      mapRanks: [],
      detailPage: 1,
      pageSize: PAGE_SIZE,
    };
  },
  computed: {
    preparedDevices() {
      const now = Date.now();
      return this.deviceList.map((device) => ({
        ...device,
        status: deriveStatus(device.lastConnectedAt, now),
      }));
    },
    baseDevices() {
      return this.preparedDevices.filter((device) => this.passFilters(device, false));
    },
    mapDevices() {
      return this.preparedDevices.filter((device) => this.passFilters(device, true));
    },
    detailDevices() {
      return this.mapDevices.filter((device) => matchesSelection(device, this.regionSelection));
    },
    summary() {
      const stats = { total: 0, online: 0, offline: 0, fault: 0 };
      this.baseDevices.forEach((device) => {
        stats.total += 1;
        if (stats[device.status] !== undefined) stats[device.status] += 1;
      });
      return stats;
    },
    periodDelta() {
      const now = Date.now();
      let recent = 0;
      let previous = 0;
      this.baseDevices.forEach((device) => {
        if (!device.createdAt) return;
        const age = now - device.createdAt;
        if (age < 0) return;
        if (age <= WEEK_MS) recent += 1;
        else if (age <= WEEK_MS * 2) previous += 1;
      });
      return recent - previous;
    },
    deltaText() {
      const count = Math.abs(this.periodDelta);
      if (this.periodDelta > 0) return this.$t('deviceAnalytics.deltaUp', { count });
      if (this.periodDelta < 0) return this.$t('deviceAnalytics.deltaDown', { count });
      return this.$t('deviceAnalytics.deltaFlat');
    },
    deltaClass() {
      if (this.periodDelta > 0) return 'success';
      if (this.periodDelta < 0) return 'danger';
      return 'muted';
    },
    deltaIcon() {
      if (this.periodDelta > 0) return 'el-icon-top';
      if (this.periodDelta < 0) return 'el-icon-bottom';
      return 'el-icon-minus';
    },
    rateText() {
      if (!this.summary.total) return '0%';
      return `${((this.summary.online / this.summary.total) * 100).toFixed(1)}%`;
    },
    rateLow() {
      return this.summary.total > 0 && this.summary.online / this.summary.total < 0.9;
    },
    rateHint() {
      if (!this.summary.total) return this.$t('deviceAnalytics.rateEmpty');
      return this.rateLow ? this.$t('deviceAnalytics.rateWarn') : this.$t('deviceAnalytics.rateOk');
    },
    modelOptions() {
      return this.uniqueSorted(this.deviceList.map((device) => device.board));
    },
    versionOptions() {
      return this.uniqueSorted(this.deviceList.map((device) => device.appVersion));
    },
    unlocatedCount() {
      return countUnlocated(this.baseDevices);
    },
    pageCount() {
      return Math.max(1, Math.ceil(this.detailDevices.length / this.pageSize));
    },
    visiblePages() {
      const total = this.pageCount;
      const current = this.detailPage;
      let start = Math.max(1, current - 2);
      let end = Math.min(total, start + 4);
      start = Math.max(1, end - 4);
      const pages = [];
      for (let page = start; page <= end; page += 1) pages.push(page);
      return pages;
    },
    pagedDetails() {
      const start = (this.detailPage - 1) * this.pageSize;
      return this.detailDevices.slice(start, start + this.pageSize);
    },
    detailQueryKey() {
      return [
        this.statusFilter,
        this.modelFilter,
        this.versionFilter,
        (this.deployRange || []).join(','),
        this.asOfDate,
        JSON.stringify(this.regionSelection || {}),
      ].join('|');
    },
  },
  watch: {
    detailQueryKey() {
      this.detailPage = 1;
    },
    pageCount(count) {
      if (this.detailPage > count) this.detailPage = count;
    },
  },
  mounted() {
    this.loadDevices();
  },
  methods: {
    uniqueSorted(list) {
      return Array.from(new Set(list.filter(Boolean))).sort((a, b) => String(a).localeCompare(String(b), 'zh'));
    },
    disableFuture(date) {
      const end = new Date();
      end.setHours(23, 59, 59, 999);
      return date.getTime() > end.getTime();
    },
    passFilters(device, useStatus) {
      if (useStatus && this.statusFilter !== 'all' && device.status !== this.statusFilter) return false;
      if (this.modelFilter && device.board !== this.modelFilter) return false;
      if (this.versionFilter && device.appVersion !== this.versionFilter) return false;
      if (!this.inDeployRange(device)) return false;
      if (!this.beforeAsOf(device)) return false;
      return true;
    },
    inDeployRange(device) {
      if (!this.deployRange || this.deployRange.length !== 2) return true;
      const [start, end] = this.deployRange;
      if (!start || !end) return true;
      if (!device.createdAt) return false;
      return device.createdAt >= dayStart(start) && device.createdAt <= dayEnd(end);
    },
    beforeAsOf(device) {
      if (!this.asOfDate || this.asOfDate >= todayString()) return true;
      if (!device.createdAt) return true;
      return device.createdAt <= dayEnd(this.asOfDate);
    },
    statText(value) {
      if (this.loading && !this.deviceList.length) return '—';
      return value;
    },
    setStatus(status) {
      this.statusFilter = status;
    },
    resetFilters() {
      this.statusFilter = 'all';
      this.modelFilter = '';
      this.versionFilter = '';
      this.deployRange = [];
      this.asOfDate = todayString();
      this.viewMode = 'count';
      this.regionSelection = {};
    },
    onViewChange(view) {
      this.mapLevel = (view && view.level) || 'province';
      this.mapRanks = (view && view.ranks) || [];
    },
    drill(name) {
      if (this.$refs.geoMap) this.$refs.geoMap.selectFeature(name);
    },
    badgeStyle(index) {
      return {
        background: RANK_COLORS[Math.min(index, RANK_COLORS.length - 1)],
        color: index >= 3 ? '#6b7280' : '#fff',
      };
    },
    barColor(index) {
      return RANK_COLORS[Math.min(index, RANK_COLORS.length - 1)];
    },
    deviceLabel(device) {
      return device.alias || device.macAddress || device.device_id || '--';
    },
    statusText(status) {
      const key = {
        online: 'deviceAnalytics.statusOnline',
        offline: 'deviceAnalytics.statusOffline',
        fault: 'deviceAnalytics.statusFault',
      }[status];
      return key ? this.$t(key) : this.$t('deviceAnalytics.statusOffline');
    },
    statusClass(status) {
      return {
        online: 'tag-online',
        fault: 'tag-fault',
        offline: 'tag-offline',
      }[status] || 'tag-offline';
    },
    relativeTime(ts) {
      if (!ts) return this.$t('deviceAnalytics.never');
      const diff = Date.now() - ts;
      if (diff < 60 * 1000) return this.$t('deviceAnalytics.justNow');
      if (diff < 60 * 60 * 1000) {
        return this.$t('deviceAnalytics.minutesAgo', { count: Math.max(1, Math.floor(diff / 60000)) });
      }
      if (diff < 24 * 60 * 60 * 1000) {
        return this.$t('deviceAnalytics.hoursAgo', { count: Math.floor(diff / 3600000) });
      }
      return this.$t('deviceAnalytics.daysAgo', { count: Math.floor(diff / 86400000) });
    },
    loadDevices() {
      this.loading = true;
      this.loadError = '';
      Api.device.getAllVisibleDevices(
        ({ data }) => {
          this.loading = false;
          if (data && data.code === 0) {
            this.deviceList = (data.data || []).map((device) => ({
              device_id: device.id,
              alias: device.alias || '',
              macAddress: device.macAddress || '',
              board: device.board || '',
              appVersion: device.appVersion || '',
              province: device.province || '',
              city: device.city || '',
              district: device.district || '',
              regionSource: device.regionSource || '',
              lastConnectedAt: toMillis(device.lastConnectedAtTimestamp),
              createdAt: toMillis(device.createDateTimestamp) || toMillis(device.createDate),
            }));
            this.updatedAt = formatDateTime(new Date());
          } else {
            this.loadError = (data && data.msg) || this.$t('deviceAnalytics.loadFailed');
          }
        },
        (err) => {
          this.loading = false;
          this.loadError = (err && err.msg) || this.$t('deviceAnalytics.loadFailed');
        },
      );
    },
    captureMap() {
      const map = this.$refs.geoMap;
      if (!map || !map.chart) {
        this.$message.warning(this.$t('deviceAnalytics.screenshotFailed'));
        return;
      }
      try {
        const url = map.chart.getDataURL({ type: 'png', pixelRatio: 2, backgroundColor: '#FFFBF5' });
        const link = document.createElement('a');
        link.href = url;
        link.download = `${this.$t('deviceAnalytics.title')}-${this.asOfDate || 'map'}.png`;
        link.click();
        this.$message.success(this.$t('deviceAnalytics.screenshotSaved'));
      } catch (e) {
        this.$message.warning(this.$t('deviceAnalytics.screenshotFailed'));
      }
    },
    exportDevices() {
      const rows = this.detailDevices;
      if (!rows.length) {
        this.$message.warning(this.$t('deviceAnalytics.exportEmpty'));
        return;
      }
      const headers = [
        this.$t('deviceAnalytics.colId'),
        this.$t('deviceAnalytics.colAlias'),
        'MAC',
        this.$t('deviceAnalytics.colModel'),
        this.$t('deviceAnalytics.version'),
        this.$t('deviceAnalytics.colStatus'),
        this.$t('deviceGeo.province'),
        this.$t('deviceGeo.city'),
        this.$t('deviceGeo.district'),
        this.$t('deviceAnalytics.colLast'),
      ];
      const lines = [headers.map(csvCell).join(',')];
      rows.forEach((device) => {
        lines.push([
          device.device_id || '',
          device.alias || '',
          device.macAddress || '',
          device.board || '',
          device.appVersion || '',
          this.statusText(device.status),
          device.province || '',
          device.city || '',
          device.district || '',
          device.lastConnectedAt ? formatDateTime(new Date(device.lastConnectedAt)) : '',
        ].map(csvCell).join(','));
      });
      const blob = new Blob([`\uFEFF${lines.join('\n')}`], { type: 'text/csv;charset=utf-8' });
      const link = document.createElement('a');
      link.href = URL.createObjectURL(blob);
      link.download = `${this.$t('deviceAnalytics.title')}-${this.asOfDate || todayString()}.csv`;
      link.click();
      URL.revokeObjectURL(link.href);
      this.$message.success(this.$t('deviceAnalytics.exportSaved'));
    },
  },
};
</script>

<style lang="scss" scoped>
.welcome {
  min-width: 1080px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: #fff9f0;
  overflow: hidden;
  color: #1f2937;
}

.board-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.board {
  max-width: 1680px;
  min-height: 100%;
  margin: 0 auto;
  padding: 20px 24px 12px;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;

  h1 {
    margin: 0;
    font-size: 26px;
    font-weight: 700;
    line-height: 1.2;
  }
}

.title-help {
  color: #9ca3af;
  font-size: 14px;
  cursor: help;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.btn-text,
.btn-secondary {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 12px;
  border-radius: 12px;
  font-size: 14px;
  cursor: pointer;
  background: transparent;
}

.btn-text {
  border: none;
  color: #6b7280;

  &:hover:not(:disabled) {
    color: #ff7d00;
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.6;
  }
}

.btn-secondary {
  border: 1px solid #f3e8d7;
  background: #fff;
  color: #1f2937;

  &:hover {
    background: #fff7ed;
  }
}

.load-error {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  padding: 8px 14px;
  border-radius: 12px;
  background: #fef2f2;
  color: #ef4444;
  font-size: 13px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  width: 100%;
  min-width: 0;
  box-sizing: border-box;
  padding: 18px 18px 16px;
  border: 1px solid #fff7ed;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 2px 12px -4px rgba(255, 125, 0, 0.08);
  text-align: left;
  cursor: default;
  transition: box-shadow 0.2s ease, border-color 0.2s ease;

  &:hover {
    box-shadow: 0 8px 18px -8px rgba(255, 125, 0, 0.28);
  }
}

button.stat-card {
  cursor: pointer;
  font: inherit;
  color: inherit;
}

.stat-card.active {
  border-color: #ffd7b0;
  box-shadow: 0 8px 20px -8px rgba(255, 125, 0, 0.35);
}

.stat-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 8px;
  color: #6b7280;
  font-size: 14px;
}

.stat-icon {
  font-size: 18px;
}

.icon-primary { color: #ff7d00; }
.icon-success { color: #10b981; }
.icon-muted { color: #9ca3af; }
.icon-danger { color: #ef4444; }

.stat-value {
  margin: 0 0 8px;
  font-size: 32px;
  font-weight: 700;
  line-height: 1;
  color: #1f2937;
}

.value-success { color: #10b981; }
.value-muted { color: #6b7280; }
.value-danger { color: #ef4444; }

.stat-sub {
  display: flex;
  align-items: center;
  gap: 4px;
  margin: 0;
  font-size: 12px;

  &.success { color: #10b981; }
  &.danger { color: #ef4444; }
  &.muted { color: #9ca3af; }
}

.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  padding: 14px 16px;
  border: 1px solid #fff7ed;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 2px 12px -4px rgba(255, 125, 0, 0.08);
}

.filter-fields {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px 14px;
}

.field {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #6b7280;
  font-size: 12px;
}

.form-select {
  height: 36px;
  width: 112px;
  padding: 0 10px;
  border: 1px solid #f3e8d7;
  border-radius: 12px;
  background: #fff;
  color: #1f2937;
  font-size: 13px;
  outline: none;

  &:focus {
    border-color: #ff7d00;
    box-shadow: 0 0 0 3px rgba(255, 125, 0, 0.12);
  }

  &.wide { width: 128px; }
  &.wider { width: 148px; }
}

.date-range { width: 240px; }
.date-single { width: 146px; }

.filter-bar ::v-deep .el-input__inner,
.filter-bar ::v-deep .el-range-editor.el-input__inner {
  height: 36px;
  border-color: #f3e8d7;
  border-radius: 12px;
  color: #1f2937;
}

.filter-bar ::v-deep .el-range-editor .el-range-input {
  color: #1f2937;
}

.filter-bar ::v-deep .el-input__inner:focus,
.filter-bar ::v-deep .el-range-editor.is-active {
  border-color: #ff7d00;
}

.reset-btn {
  flex-shrink: 0;
}

.content-grid {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(300px, 3fr);
  gap: 16px;
  margin-bottom: 16px;
}

.map-card,
.side-card {
  height: 560px;
  border: 1px solid #fff7ed;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 2px 12px -4px rgba(255, 125, 0, 0.08);
}

.map-card {
  min-width: 0;
  padding: 16px 18px 14px;
  box-sizing: border-box;
  display: flex;
}

.side-card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
}

.tabs {
  display: flex;
  align-items: center;
  gap: 24px;
  height: 48px;
  padding: 0 20px;
  border-bottom: 1px solid #fff7ed;
  font-size: 14px;
}

.tab {
  height: 48px;
  padding: 0;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #6b7280;
  cursor: pointer;

  &:hover { color: #1f2937; }

  &.active {
    color: #ff7d00;
    border-bottom-color: #ff7d00;
    font-weight: 500;
  }
}

.tab-body {
  flex: 1;
  min-height: 0;
  animation: boardFade 0.35s ease;
}

.rank-body {
  overflow: auto;
  padding: 12px 16px 16px;
}

.rank-block { margin-bottom: 4px; }

.rank-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: calc(100% + 8px);
  margin: 0 -4px;
  padding: 8px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  text-align: left;

  &:hover {
    background: #fff7ed;

    .rank-arrow { opacity: 1; }
  }
}

.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}

.rank-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: #1f2937;
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;

  &.hot {
    color: #ff7d00;
    font-weight: 500;
  }
}

.rank-count {
  color: #1f2937;
  font-size: 14px;
  font-weight: 600;
}

.rank-arrow {
  color: #9ca3af;
  font-size: 12px;
  opacity: 0;
}

.rank-bar {
  height: 6px;
  margin: 0 8px 10px 38px;
  overflow: hidden;
  background: #ffedd5;
  border-radius: 999px;

  i {
    display: block;
    height: 100%;
    border-radius: 999px;
  }
}

.detail-body {
  display: flex;
  flex-direction: column;
}

.detail-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.detail-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;

  th {
    position: sticky;
    top: 0;
    height: 36px;
    padding: 0 8px;
    background: #fff8f1;
    color: #6b7280;
    font-weight: 500;
    text-align: left;
  }

  th:first-child,
  td:first-child { padding-left: 16px; }

  td {
    height: 40px;
    padding: 0 8px;
    border-bottom: 1px solid #fff7ed;
    color: #1f2937;
  }

  tbody tr:hover td { background: rgba(255, 247, 237, 0.45); }
}

.id-cell {
  color: #ff7d00;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.time-cell { color: #6b7280; }

.empty-cell,
.empty-tip {
  padding: 28px 12px;
  color: #9ca3af;
  text-align: center;
}

.status-tag {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.tag-online { background: #ecfdf5; color: #10b981; }
.tag-offline { background: #f3f4f6; color: #6b7280; }
.tag-fault { background: #fef2f2; color: #ef4444; }

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 40px;
  border-top: 1px solid #fff7ed;
  color: #9ca3af;
  font-size: 12px;

  button {
    min-width: 22px;
    height: 22px;
    padding: 0 6px;
    border: none;
    border-radius: 4px;
    background: transparent;
    color: #9ca3af;
    cursor: pointer;

    &:hover:not(:disabled) { color: #6b7280; }
    &:disabled { cursor: not-allowed; opacity: 0.45; }

    &.current {
      background: #ff7d00;
      color: #fff;
    }
  }
}

.data-note {
  margin-bottom: 8px;
  padding: 12px 18px;
  border-radius: 12px;
  background: rgba(255, 237, 213, 0.45);
  color: #6b7280;
  font-size: 12px;
  line-height: 1.7;
}

.note-label {
  color: #1f2937;
  font-weight: 500;
}

.page-footer {
  margin-top: auto;
  padding-top: 8px;
}

.page-footer ::v-deep .copyright,
.page-footer ::v-deep .beian-text {
  color: #9ca3af;
  font-size: 12px;
}

@keyframes boardFade {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: none; }
}
</style>
