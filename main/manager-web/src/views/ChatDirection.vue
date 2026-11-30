<template>
  <div class="welcome">
    <HeaderBar />

    <div class="main-wrapper">
      <div class="content-panel">
        <div class="content-area">
          <el-card class="ai-card" shadow="never">
            <div class="page-header">
              <div>
                <h2 class="page-title">{{ $t('chatDirection.title') }}</h2>
                <p class="page-desc">{{ $t('chatDirection.desc') }}</p>
              </div>
              <div class="header-actions">
                <button type="button" class="btn-secondary" :disabled="loading" @click="loadDirection">
                  <i :class="loading ? 'el-icon-loading' : 'el-icon-refresh'"></i>
                  {{ $t('chatDirection.refresh') }}
                </button>
                <button type="button" class="btn-primary" :class="{ 'btn-primary-ghost': history.length }"
                  :disabled="analyzing || previewLoading || !hasData" @click="openPreview">
                  <i :class="analyzing || previewLoading ? 'el-icon-loading' : (history.length ? 'el-icon-refresh' : 'el-icon-magic-stick')"></i>
                  {{ analyzing ? $t('chatDirection.aiRunning') : (history.length ? $t('chatDirection.aiReanalyze') : $t('chatDirection.aiAnalyze')) }}
                </button>
              </div>
            </div>

            <el-alert v-if="loadError" class="dashboard-alert" type="error" show-icon :closable="false"
              :title="loadError" />
            <el-alert v-if="direction.truncated" class="dashboard-alert" type="warning" show-icon :closable="false"
              :title="$t('chatDirection.truncated')" />

            <!-- 筛选：地区 / 智能体 / 设备 / 时间快捷项，任一变化立即重新统计 -->
            <div class="filter-card">
              <div class="filter-left">
                <el-select v-model="filters.province" filterable clearable class="control-province"
                  :placeholder="$t('chatDirection.allProvinces')" @change="handleSearch">
                  <el-option v-for="item in provinceOptions" :key="item" :label="item" :value="item" />
                </el-select>
                <el-select v-model="filters.agentId" filterable clearable class="control-agent"
                  :placeholder="$t('chatDirection.allAgents')" @change="handleSearch">
                  <el-option v-for="item in agentOptions" :key="item.agentId"
                    :label="agentLabel(item)" :value="item.agentId" />
                </el-select>
                <el-select v-model="filters.macAddress" filterable clearable class="control-device"
                  :placeholder="$t('chatDirection.allDevices')" @change="handleSearch">
                  <el-option v-for="item in deviceOptions" :key="item.macAddress"
                    :label="deviceLabel(item)" :value="item.macAddress" />
                </el-select>
                <div class="filter-topn">
                  <span>{{ $t('chatDirection.topN') }}</span>
                  <el-select v-model="topN" class="control-topn" @change="handleSearch">
                    <el-option v-for="n in topNOptions" :key="n" :label="n" :value="n" />
                  </el-select>
                </div>
              </div>
              <div class="filter-mid">
                <button type="button" class="time-pill" :class="{ on: quickDays === 0 }" @click="applyQuickRange(0)">
                  {{ $t('chatDirection.today') }}
                </button>
                <button type="button" class="time-pill" :class="{ on: quickDays === 7 }" @click="applyQuickRange(7)">
                  {{ $t('chatDirection.last7Days') }}
                </button>
                <button type="button" class="time-pill" :class="{ on: quickDays === 30 }" @click="applyQuickRange(30)">
                  {{ $t('chatDirection.last30Days') }}
                </button>
                <button type="button" class="time-pill" :class="{ on: quickDays === -1 }" @click="applyQuickRange(-1)">
                  {{ $t('chatDirection.allTime') }}
                </button>
                <el-date-picker v-model="dateRange" type="datetimerange" class="control-time"
                  value-format="yyyy-MM-dd HH:mm:ss" :default-time="['00:00:00', '23:59:59']"
                  range-separator="~" :start-placeholder="$t('chatDirection.timeRange')"
                  :end-placeholder="$t('chatDirection.timeRange')" @change="onDateChange" />
              </div>
              <button type="button" class="btn-text" @click="handleReset">
                <i class="el-icon-refresh-left"></i>
                {{ $t('chatDirection.reset') }}
              </button>
            </div>

            <template v-if="hasData">
              <div class="stat-cards">
                <div class="stat-card stat-primary">
                  <i class="stat-accent"></i>
                  <div>
                    <p class="stat-label">{{ $t('chatDirection.statMessages') }}</p>
                    <p class="stat-value">{{ direction.messageCount }}</p>
                    <p class="stat-unit">{{ $t('chatDirection.statUnitMessages') }}</p>
                  </div>
                  <span class="stat-icon"><i class="el-icon-chat-dot-round"></i></span>
                </div>
                <div class="stat-card">
                  <i class="stat-accent"></i>
                  <div>
                    <p class="stat-label">{{ $t('chatDirection.statRegions') }}</p>
                    <p class="stat-value">{{ direction.regions.length }}</p>
                    <p class="stat-unit">{{ $t('chatDirection.statUnitRegions') }}</p>
                  </div>
                  <span class="stat-icon"><i class="el-icon-location-outline"></i></span>
                </div>
                <div class="stat-card">
                  <i class="stat-accent"></i>
                  <div>
                    <p class="stat-label">{{ $t('chatDirection.statAgents') }}</p>
                    <p class="stat-value">{{ direction.agents.length }}</p>
                    <p class="stat-unit">{{ $t('chatDirection.statUnitAgents') }}</p>
                  </div>
                  <span class="stat-icon"><i class="el-icon-user"></i></span>
                </div>
                <div class="stat-card">
                  <i class="stat-accent"></i>
                  <div>
                    <p class="stat-label">{{ $t('chatDirection.statDevices') }}</p>
                    <p class="stat-value">{{ direction.devices.length }}</p>
                    <p class="stat-unit">{{ $t('chatDirection.statUnitDevices') }}</p>
                  </div>
                  <span class="stat-icon"><i class="el-icon-monitor"></i></span>
                </div>
              </div>

              <div v-if="!history.length" class="ai-trigger">
                <div class="ai-trigger-icon"><i class="el-icon-share"></i></div>
                <h3>{{ $t('chatDirection.aiTriggerTitle') }}</h3>
                <p>{{ $t('chatDirection.aiTriggerDesc') }}</p>
                <button type="button" class="btn-primary" :disabled="analyzing || previewLoading" @click="openPreview">
                  <i :class="analyzing || previewLoading ? 'el-icon-loading' : 'el-icon-magic-stick'"></i>
                  {{ analyzing ? $t('chatDirection.aiRunning') : $t('chatDirection.aiAnalyze') }}
                </button>
                <p class="ai-trigger-eta">{{ $t('chatDirection.aiTriggerEta') }}</p>
              </div>

              <div class="data-card">
                <div class="data-tabs">
                  <button v-for="tab in dimensionTabs" :key="tab.name" type="button"
                    :class="{ on: activeTab === tab.name }" @click="switchTab(tab.name)">
                    {{ tab.label }}
                  </button>
                  <span class="data-count">
                    {{ $t('chatDirection.tableFoot', { groups: activeGroups.length, messages: activeMessageCount }) }}
                  </span>
                </div>
                <table class="data-table">
                  <thead>
                    <tr>
                      <th class="col-name">{{ $t('chatDirection.colName') }}</th>
                      <th class="col-count">{{ $t('chatDirection.colMessages') }}</th>
                      <th>{{ $t('chatDirection.colQuestions') }}</th>
                      <th class="col-words">{{ $t('chatDirection.colWords') }}</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-if="!pagedGroups.length">
                      <td colspan="4" class="data-empty">{{ $t('chatDirection.noGroup') }}</td>
                    </tr>
                    <tr v-for="row in pagedGroups" :key="row.name">
                      <td>
                        <div class="group-name">
                          <i :class="groupIcon"></i>
                          <span :title="row.name">{{ row.name }}</span>
                        </div>
                      </td>
                      <td class="count-cell">{{ row.messageCount }}</td>
                      <td>
                        <span v-if="!row.questions || !row.questions.length" class="muted">{{ $t('chatDirection.noQuestions') }}</span>
                        <div v-else class="q-list">
                          <div v-for="(q, idx) in row.questions" :key="idx" class="q-item">
                            <span class="q-index">{{ idx + 1 }}</span>
                            <span class="q-text" :title="q.text">{{ q.text }}</span>
                            <span class="q-count">{{ q.count }}{{ $t('chatDirection.times') }}</span>
                          </div>
                        </div>
                      </td>
                      <td>
                        <span v-if="!row.words || !row.words.length" class="muted">—</span>
                        <template v-else>
                          <span v-for="w in row.words" :key="w.word" class="word-chip">{{ w.word }} · {{ w.count }}</span>
                        </template>
                      </td>
                    </tr>
                  </tbody>
                </table>
                <div class="data-foot">
                  <span>{{ $t('chatDirection.pageRange', { from: pageFrom, to: pageTo, total: activeGroups.length }) }}</span>
                  <div class="pager">
                    <button type="button" :disabled="tablePage <= 1" @click="tablePage = tablePage - 1">{{ $t('chatDirection.prevPage') }}</button>
                    <span>{{ tablePage }}</span>
                    <button type="button" :disabled="tablePage >= tablePageCount" @click="tablePage = tablePage + 1">{{ $t('chatDirection.nextPage') }}</button>
                  </div>
                </div>
              </div>
            </template>

            <div class="empty-state" v-else-if="!loading && !loadError">
              <i class="el-icon-chat-line-square empty-icon"></i>
              <p class="empty-title">{{ $t('chatDirection.emptyTitle') }}</p>
              <p class="empty-desc">{{ $t('chatDirection.emptyDesc') }}</p>
            </div>

            <!-- 历史分析仍可查看；文字视图展示原文，可视化视图展示结构化图表 -->
            <div v-if="selectedAnalysis" class="ai-result">
              <div class="ai-result-head">
                <div>
                  <h2 class="ai-result-title">{{ $t('chatDirection.aiResultTitle') }}</h2>
                  <p class="ai-sub">
                    {{ $t('chatDirection.aiTime') }}：{{ selectedAnalysis.createdAt || '-' }}
                    · {{ $t('chatDirection.aiModel') }}：{{ selectedAnalysis.modelName || '-' }}
                    <template v-if="analysisOwner(selectedAnalysis)"> · {{ analysisOwner(selectedAnalysis) }}</template>
                  </p>
                </div>
                <div class="ai-actions">
                  <div v-if="selectedAnalysis.hasVisual" class="view-switch">
                    <button type="button" :class="{ on: viewMode(selectedAnalysis) === 'visual' }"
                      @click="setViewMode(selectedAnalysis, 'visual')">{{ $t('chatDirection.visualView') }}</button>
                    <button type="button" :class="{ on: viewMode(selectedAnalysis) === 'text' }"
                      @click="setViewMode(selectedAnalysis, 'text')">{{ $t('chatDirection.textView') }}</button>
                  </div>
                  <el-select v-model="selectedId" size="small" class="history-select">
                    <el-option v-for="item in history" :key="item.id" :label="historyLabel(item)" :value="item.id" />
                  </el-select>
                  <button v-if="selectedAnalysis.isOwn !== false" type="button" class="btn-secondary"
                    :disabled="!!visualLoadingId || !!visualPreviewLoadingId" @click="openVisualPreview(selectedAnalysis)">
                    <i :class="visualLoadingId === selectedAnalysis.id || visualPreviewLoadingId === selectedAnalysis.id ? 'el-icon-loading' : 'el-icon-data-analysis'"></i>
                    {{ visualButtonText(selectedAnalysis) }}
                  </button>
                  <button type="button" class="btn-text" :disabled="detailLoadingId === selectedAnalysis.id" @click="openDetail(selectedAnalysis)">
                    <i :class="detailLoadingId === selectedAnalysis.id ? 'el-icon-loading' : 'el-icon-document'"></i>
                    {{ $t('chatDirection.rawView') }}
                  </button>
                </div>
              </div>
              <p class="ai-condition">{{ $t('chatDirection.aiCondition') }}：{{ conditionText(selectedAnalysis) }}</p>
              <p v-if="viewMode(selectedAnalysis) === 'visual'" class="ai-visual-meta">
                {{ $t('chatDirection.visualGeneratedAt') }}：{{ selectedAnalysis.visualGeneratedAt || '-' }}
                · {{ $t('chatDirection.aiModel') }}：{{ selectedAnalysis.visualModelName || '-' }}
                · {{ $t('chatDirection.rawDuration') }}：{{ formatDuration(selectedAnalysis.visualDurationMs) }}
              </p>

              <ChatDirectionVisual v-if="viewMode(selectedAnalysis) === 'visual'"
                :key="selectedAnalysis.id + '-' + (selectedAnalysis.visualGeneratedAt || '')"
                :visual="selectedAnalysis.visual" />

              <!-- 文字视图按纯文本排版，不使用 v-html，避免模型输出里的标签被执行 -->
              <div v-else class="text-view">
                <div v-if="textLead" class="text-conclusion">
                  <h3><i class="el-icon-discover"></i>{{ $t('chatDirection.coreConclusion') }}</h3>
                  <p>{{ textLead }}</p>
                </div>
                <div v-if="textBody.length" class="text-article">
                  <div v-for="(block, i) in textBody" :key="i" class="text-block">
                    <h3 v-if="block.type === 'h'">{{ block.text }}</h3>
                    <p v-else-if="block.type === 'p'">{{ block.text }}</p>
                    <ul v-else>
                      <li v-for="(line, j) in block.items" :key="j">{{ line }}</li>
                    </ul>
                  </div>
                </div>
                <div v-if="!textBlocks.length" class="text-article text-empty">{{ $t('chatDirection.textEmpty') }}</div>
              </div>
            </div>
          </el-card>
        </div>
      </div>
    </div>

    <!-- 总结前先预览提示词，确认后才真正调用大模型，避免误点浪费次数 -->
    <el-dialog :title="$t('chatDirection.previewTitle')" :visible.sync="previewVisible" width="760px"
      :close-on-click-modal="!analyzing" :close-on-press-escape="!analyzing" :show-close="!analyzing"
      append-to-body>
      <div v-if="preview" class="preview-body">
        <div class="ai-meta">
          <span class="ai-meta-item">{{ $t('chatDirection.previewParam') }}：<code>{{ preview.paramCode }}</code></span>
          <span class="ai-meta-item">{{ $t('chatDirection.aiModel') }}：{{ preview.modelName || '-' }}</span>
        </div>
        <el-alert v-if="preview.fallback" class="preview-alert" type="warning" show-icon :closable="false"
          :title="$t('chatDirection.previewFallback')" />
        <el-alert v-if="!preview.llmAvailable" class="preview-alert" type="error" show-icon :closable="false"
          :title="$t('chatDirection.previewNoLlm')" />
        <el-tabs v-model="previewTab">
          <el-tab-pane :label="$t('chatDirection.previewTemplate')" name="template">
            <pre class="preview-text">{{ preview.template }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.previewFull')" name="full">
            <pre class="preview-text">{{ preview.fullPrompt }}</pre>
          </el-tab-pane>
        </el-tabs>
        <p class="chart-hint">{{ $t('chatDirection.previewHint') }}</p>
      </div>
      <span slot="footer">
        <el-button :disabled="analyzing" @click="previewVisible = false">{{ $t('chatDirection.previewCancel') }}</el-button>
        <el-button type="primary" icon="el-icon-magic-stick" :loading="analyzing"
          :disabled="!preview || !preview.llmAvailable" @click="analyzeByLlm">
          {{ analyzing ? $t('chatDirection.aiRunning') : $t('chatDirection.previewConfirm') }}
        </el-button>
      </span>
    </el-dialog>

    <!-- 转化为可视化页面 / 重新生成前先预览提示词，确认后才真正调用大模型 -->
    <el-dialog :title="visualPreviewItem && visualPreviewItem.hasVisual ? $t('chatDirection.visualPreviewRegenTitle') : $t('chatDirection.visualPreviewTitle')"
      :visible.sync="visualPreviewVisible" width="760px"
      :close-on-click-modal="!visualLoadingId" :close-on-press-escape="!visualLoadingId" :show-close="!visualLoadingId"
      append-to-body>
      <div v-if="visualPreview" class="preview-body">
        <div class="ai-meta">
          <span class="ai-meta-item">{{ $t('chatDirection.previewParam') }}：<code>{{ visualPreview.paramCode }}</code></span>
          <span class="ai-meta-item">{{ $t('chatDirection.aiModel') }}：{{ visualPreview.modelName || '-' }}</span>
        </div>
        <el-alert v-if="visualPreviewItem && visualPreviewItem.hasVisual" class="preview-alert" type="warning" show-icon
          :closable="false" :title="$t('chatDirection.visualConfirm')" />
        <el-alert v-if="visualPreview.fallback" class="preview-alert" type="warning" show-icon :closable="false"
          :title="$t('chatDirection.previewFallback')" />
        <el-alert v-if="!visualPreview.llmAvailable" class="preview-alert" type="error" show-icon :closable="false"
          :title="$t('chatDirection.previewNoLlm')" />
        <el-tabs v-model="visualPreviewTab">
          <el-tab-pane :label="$t('chatDirection.previewTemplate')" name="template">
            <pre class="preview-text">{{ visualPreview.template }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.previewFull')" name="full">
            <pre class="preview-text">{{ visualPreview.fullPrompt }}</pre>
          </el-tab-pane>
        </el-tabs>
        <p class="chart-hint">{{ $t('chatDirection.visualPreviewHint') }}</p>
      </div>
      <span slot="footer">
        <el-button :disabled="!!visualLoadingId" @click="visualPreviewVisible = false">{{ $t('chatDirection.previewCancel') }}</el-button>
        <el-button type="primary" icon="el-icon-data-analysis" :loading="!!visualLoadingId"
          :disabled="!visualPreview || !visualPreview.llmAvailable" @click="confirmGenerateVisual">
          {{ visualLoadingId ? $t('chatDirection.visualRunning')
            : (visualPreviewItem && visualPreviewItem.hasVisual ? $t('chatDirection.visualConfirmRegenerate') : $t('chatDirection.visualConfirmGenerate')) }}
        </el-button>
      </span>
    </el-dialog>

    <!-- 查看原始记录：展示当次分析实际使用的提示词、用户问题、模型、耗时与统计快照 -->
    <el-dialog :title="$t('chatDirection.rawTitle')" :visible.sync="detailVisible" top="10vh" width="860px" append-to-body>
      <div v-if="detail" class="preview-body">
        <el-alert v-if="detail.legacy" class="preview-alert" type="info" show-icon :closable="false"
          :title="$t('chatDirection.rawLegacy')" />
        <el-descriptions :column="2" size="small" border class="raw-desc">
          <el-descriptions-item :label="$t('chatDirection.aiTime')">{{ detail.createdAt || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.aiModel')">{{ detail.modelName || '-' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.rawDuration')">{{ formatDuration(detail.durationMs) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.rawMessages')">
            {{ detail.messageCount == null ? '-' : detail.messageCount }}
            <el-tag v-if="detail.truncated" size="mini" type="warning">{{ $t('chatDirection.rawTruncated') }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.previewParam')">
            <code>{{ detail.promptParamCode || '-' }}</code>
            <el-tag v-if="detail.promptFallback" size="mini" type="warning">{{ $t('chatDirection.rawFallback') }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.topN')">{{ detail.topN == null ? '-' : detail.topN }}</el-descriptions-item>
          <el-descriptions-item :label="$t('chatDirection.aiCondition')" :span="2">
            {{ detail.filterText || conditionText(detail) }}
          </el-descriptions-item>
        </el-descriptions>
        <el-tabs v-model="detailTab">
          <el-tab-pane :label="$t('chatDirection.rawQuestions')" name="questions">
            <pre class="preview-text">{{ detail.inputContent || '-' }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.previewTemplate')" name="template">
            <pre class="preview-text">{{ detail.promptTemplate || $t('chatDirection.rawNotSaved') }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.previewFull')" name="full">
            <pre class="preview-text">{{ detail.fullPrompt || $t('chatDirection.rawNotSaved') }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.rawResult')" name="result">
            <pre class="preview-text">{{ detail.result || '-' }}</pre>
          </el-tab-pane>
          <el-tab-pane :label="$t('chatDirection.rawSnapshot')" name="snapshot">
            <pre class="preview-text">{{ detail.statSnapshot ? JSON.stringify(detail.statSnapshot, null, 2) : $t('chatDirection.rawNotSaved') }}</pre>
          </el-tab-pane>
        </el-tabs>
      </div>
      <span slot="footer">
        <el-button @click="detailVisible = false">{{ $t('chatDirection.rawClose') }}</el-button>
      </span>
    </el-dialog>

    <el-footer><version-footer /></el-footer>
  </div>
</template>

<script>
import Api from '@/apis/api';
import { ownerDisplayName, hasOwner } from '@/utils/ownerDisplay';
import HeaderBar from '@/components/HeaderBar.vue';
import VersionFooter from '@/components/VersionFooter.vue';
import ChatDirectionVisual from '@/components/ChatDirectionVisual.vue';

const CN_OFFSET_MS = 8 * 60 * 60 * 1000;

const EMPTY_DIRECTION = {
  messageCount: 0,
  truncated: false,
  regions: [],
  agents: [],
  devices: []
};

function pad(value) {
  return String(value).padStart(2, '0');
}

/** 把「中国时间 yyyy-MM-dd HH:mm:ss」字符串按 UTC+8 解析成绝对毫秒 */
function chinaStringToMs(value) {
  if (!value) return null;
  const ms = new Date(String(value).replace(' ', 'T') + '+08:00').getTime();
  return Number.isNaN(ms) ? null : ms;
}

/** 把绝对毫秒格式化成「中国时间 yyyy-MM-dd HH:mm:ss」 */
function msToChinaString(ms) {
  const shifted = new Date(ms + CN_OFFSET_MS);
  return `${shifted.getUTCFullYear()}-${pad(shifted.getUTCMonth() + 1)}-${pad(shifted.getUTCDate())} `
    + `${pad(shifted.getUTCHours())}:${pad(shifted.getUTCMinutes())}:${pad(shifted.getUTCSeconds())}`;
}

/** 中国时间当天 00:00:00 对应的绝对毫秒 */
function chinaStartOfToday() {
  const shifted = new Date(Date.now() + CN_OFFSET_MS);
  return Date.UTC(shifted.getUTCFullYear(), shifted.getUTCMonth(), shifted.getUTCDate()) - CN_OFFSET_MS;
}

export default {
  name: 'ChatDirection',
  components: { HeaderBar, VersionFooter, ChatDirectionVisual },
  data() {
    return {
      filters: { province: '', agentId: '', macAddress: '' },
      dateRange: [],
      quickDays: -1,
      topN: 20,
      topNOptions: [10, 20, 30, 50],
      provinceOptions: [],
      deviceOptions: [],
      agentOptions: [],
      loading: false,
      loadError: '',
      direction: Object.assign({}, EMPTY_DIRECTION),
      activeTab: 'regions',
      tablePage: 1,
      pageSize: 8,
      // 用于丢弃过期响应：筛选快速切换时只采用最后一次请求的结果
      requestSeq: 0,
      // 大模型分析
      analyzing: false,
      // 提示词预览弹窗
      previewVisible: false,
      previewLoading: false,
      previewTab: 'template',
      preview: null,
      // 打开预览时的筛选参数，确认总结时原样提交，保证预览内容即分析内容
      previewParams: null,
      // 查看原始记录弹窗
      detailVisible: false,
      detailLoadingId: '',
      detailTab: 'questions',
      detail: null,
      history: [],
      // 当前查看的分析记录；历史用下拉切换，默认最近一次
      selectedId: '',
      // 正在生成可视化页面的记录 id（同时只允许一条，避免重复消耗大模型次数）
      visualLoadingId: '',
      // 可视化提示词预览弹窗
      visualPreviewVisible: false,
      visualPreviewLoadingId: '',
      visualPreviewTab: 'template',
      visualPreview: null,
      visualPreviewItem: null,
      // 每条记录用户手动选择的视图：id -> 'visual' | 'text'；未选择时有可视化结果就默认可视化
      viewModes: {}
    };
  },
  computed: {
    hasData() {
      return this.direction.regions.length > 0;
    },
    dimensionTabs() {
      return [
        { name: 'regions', label: this.$t('chatDirection.tabRegion') },
        { name: 'agents', label: this.$t('chatDirection.tabAgent') },
        { name: 'devices', label: this.$t('chatDirection.tabDevice') }
      ];
    },
    groupIcon() {
      if (this.activeTab === 'agents') return 'el-icon-user';
      if (this.activeTab === 'devices') return 'el-icon-monitor';
      return 'el-icon-location-outline';
    },
    activeGroups() {
      return this.direction[this.activeTab] || [];
    },
    activeMessageCount() {
      return this.activeGroups.reduce((sum, row) => sum + (Number(row.messageCount) || 0), 0);
    },
    tablePageCount() {
      return Math.max(1, Math.ceil(this.activeGroups.length / this.pageSize));
    },
    pagedGroups() {
      const start = (this.tablePage - 1) * this.pageSize;
      return this.activeGroups.slice(start, start + this.pageSize);
    },
    pageFrom() {
      if (!this.activeGroups.length) return 0;
      return (this.tablePage - 1) * this.pageSize + 1;
    },
    pageTo() {
      return Math.min(this.tablePage * this.pageSize, this.activeGroups.length);
    },
    selectedAnalysis() {
      if (!this.history.length) return null;
      return this.history.find((item) => item.id === this.selectedId) || this.history[0];
    },
    textBlocks() {
      return this.selectedAnalysis ? this.parseTextReport(this.selectedAnalysis.result) : [];
    },
    textLead() {
      const blocks = this.textBlocks;
      if (blocks.length > 1 && blocks[0].type === 'p' && blocks[0].text.length <= 220) return blocks[0].text;
      return '';
    },
    textBody() {
      return this.textLead ? this.textBlocks.slice(1) : this.textBlocks;
    }
  },
  watch: {
    activeTab() {
      this.tablePage = 1;
    }
  },
  created() {
    // 智能体卡片 / 设备管理页可带参数直接进入筛选
    this.filters.macAddress = this.$route.query.macAddress || '';
    this.filters.agentId = this.$route.query.agentId || '';
    this.fetchFilterOptions();
    this.loadDirection();
    this.loadHistory();
  },
  methods: {
    ownerDisplayName,
    hasOwner,

    fetchFilterOptions() {
      Api.chatHistory.getFilterOptions(({ data }) => {
        if (data && data.code === 0 && data.data) {
          this.deviceOptions = data.data.devices || [];
          this.agentOptions = data.data.agents || [];
        }
      }, () => {
        this.$message.error(this.$t('chatDirection.filterFailed'));
      });
      Api.chatHistory.getChatDirectionProvinces(({ data }) => {
        if (data && data.code === 0) {
          this.provinceOptions = data.data || [];
        }
      }, () => {
        this.$message.error(this.$t('chatDirection.filterFailed'));
      });
    },

    showOwnerTags() {
      return this.deviceOptions.some((item) => item.isOwn === false)
        || this.agentOptions.some((item) => item.isOwn === false);
    },

    ownerSuffix(item) {
      if (!this.showOwnerTags() || !this.hasOwner(item)) return '';
      const tag = item.isOwn === false ? this.$t('common.ownerOther') : this.$t('common.ownerMine');
      return `（${tag} · ${this.ownerDisplayName(item)}）`;
    },

    deviceLabel(item) {
      const base = item.alias ? `${item.alias} · ${item.macAddress}` : item.macAddress;
      return `${base}${this.ownerSuffix(item)}`;
    },

    agentLabel(item) {
      const base = item.agentName || item.agentId;
      return `${base}${this.ownerSuffix(item)}`;
    },

    buildParams() {
      const params = {};
      if (this.filters.province) params.province = this.filters.province;
      if (this.filters.agentId) params.agentId = this.filters.agentId;
      if (this.filters.macAddress) params.macAddress = this.filters.macAddress;
      if (this.dateRange && this.dateRange.length === 2) {
        const start = chinaStringToMs(this.dateRange[0]);
        const end = chinaStringToMs(this.dateRange[1]);
        if (start !== null) params.startTime = start;
        if (end !== null) params.endTime = end;
      }
      return params;
    },

    loadDirection() {
      this.loading = true;
      this.loadError = '';
      const seq = ++this.requestSeq;
      const params = Object.assign({ topN: this.topN }, this.buildParams());
      Api.chatHistory.getChatDirection(params, ({ data }) => {
        if (seq !== this.requestSeq) return;
        this.loading = false;
        if (data && data.code === 0 && data.data) {
          this.direction = Object.assign({}, EMPTY_DIRECTION, data.data);
          this.clampTablePage();
        } else {
          this.direction = Object.assign({}, EMPTY_DIRECTION);
          this.loadError = (data && data.msg) || this.$t('chatDirection.loadFailed');
        }
      }, () => {
        if (seq !== this.requestSeq) return;
        this.loading = false;
        this.direction = Object.assign({}, EMPTY_DIRECTION);
        this.loadError = this.$t('chatDirection.loadFailed');
      });
    },

    handleSearch() {
      this.tablePage = 1;
      this.loadDirection();
    },

    onDateChange(value) {
      this.quickDays = value && value.length === 2 ? null : -1;
      this.handleSearch();
    },

    handleReset() {
      this.filters = { province: '', agentId: '', macAddress: '' };
      this.dateRange = [];
      this.quickDays = -1;
      this.topN = 20;
      this.tablePage = 1;
      this.loadDirection();
    },

    switchTab(name) {
      this.activeTab = name;
    },

    clampTablePage() {
      if (this.tablePage > this.tablePageCount) this.tablePage = this.tablePageCount;
    },

    applyQuickRange(days) {
      this.quickDays = days;
      if (days < 0) {
        this.dateRange = [];
      } else {
        const end = Date.now();
        const start = days === 0 ? chinaStartOfToday() : end - days * 24 * 60 * 60 * 1000;
        this.dateRange = [msToChinaString(start), msToChinaString(end)];
      }
      this.tablePage = 1;
      this.loadDirection();
    },

    // ---------------- 大模型分析 ----------------

    /** 进入页面时加载历史分析记录，默认展示最近一次 */
    loadHistory() {
      Api.chatHistory.getChatDirectionHistory({ limit: 20 }, ({ data }) => {
        if (data && data.code === 0) {
          this.history = data.data || [];
          if (!this.history.some((item) => item.id === this.selectedId)) {
            this.selectedId = this.history.length ? this.history[0].id : '';
          }
        }
      }, () => {
        this.$message.error(this.$t('chatDirection.aiHistoryFailed'));
      });
    },

    /** 点击「通过AI大模型总结」：先拉取提示词预览（不调用大模型），弹窗确认后才真正总结 */
    openPreview() {
      if (!this.hasData) {
        this.$message.warning(this.$t('chatDirection.aiNeedData'));
        return;
      }
      const body = Object.assign({ topN: this.topN }, this.buildParams());
      this.previewLoading = true;
      Api.chatHistory.previewChatDirectionPrompt(body, ({ data }) => {
        this.previewLoading = false;
        if (data && data.code === 0 && data.data) {
          this.preview = data.data;
          this.previewParams = body;
          this.previewTab = 'template';
          this.previewVisible = true;
        } else {
          this.$message.error((data && data.msg) || this.$t('chatDirection.previewFailed'));
        }
      }, (err) => {
        this.previewLoading = false;
        const msg = err && err.data && err.data.msg;
        this.$message.error(msg || this.$t('chatDirection.previewFailed'));
      });
    },

    /** 弹窗中点击「确认总结」才会调用大模型 */
    analyzeByLlm() {
      if (!this.previewParams || this.analyzing) {
        return;
      }
      this.analyzing = true;
      const body = Object.assign({}, this.previewParams);
      Api.chatHistory.analyzeChatDirection(body, ({ data }) => {
        this.analyzing = false;
        if (data && data.code === 0 && data.data) {
          this.previewVisible = false;
          this.$message.success(this.$t('chatDirection.aiSuccess'));
          // 新记录插到最前并选中，历史列表保留之前的记录
          this.history = [data.data].concat(this.history.filter((h) => h.id !== data.data.id));
          this.selectedId = data.data.id;
          this.setViewMode(data.data, 'text');
        } else {
          this.$message.error((data && data.msg) || this.$t('chatDirection.aiFailed'));
        }
      }, (err) => {
        this.analyzing = false;
        const msg = err && err.data && err.data.msg;
        this.$message.error(msg || this.$t('chatDirection.aiFailed'));
      });
    },

    /** 按 id 拉取一次分析的原始记录（大字段只在这里查询，列表接口不返回） */
    openDetail(item) {
      if (!item || !item.id || this.detailLoadingId) return;
      this.detailLoadingId = item.id;
      Api.chatHistory.getChatDirectionAnalysisDetail(item.id, ({ data }) => {
        this.detailLoadingId = '';
        if (data && data.code === 0 && data.data) {
          this.detail = data.data;
          this.detailTab = 'questions';
          this.detailVisible = true;
        } else {
          this.$message.error((data && data.msg) || this.$t('chatDirection.rawFailed'));
        }
      }, (err) => {
        this.detailLoadingId = '';
        const msg = err && err.data && err.data.msg;
        this.$message.error(msg || this.$t('chatDirection.rawFailed'));
      });
    },

    /** 当前展示的视图：没有可视化结果时只能是文字视图，有则默认可视化 */
    viewMode(item) {
      if (!item || !item.hasVisual) return 'text';
      return this.viewModes[item.id] || 'visual';
    },

    setViewMode(item, mode) {
      this.$set(this.viewModes, item.id, mode);
    },

    /** 点击「转化为可视化页面 / 重新生成可视化」：先拉取提示词预览（不调用大模型），弹窗确认后才生成 */
    openVisualPreview(item) {
      if (!item || !item.id || this.visualLoadingId || this.visualPreviewLoadingId) return;
      this.visualPreviewLoadingId = item.id;
      Api.chatHistory.previewChatDirectionVisualPrompt(item.id, ({ data }) => {
        this.visualPreviewLoadingId = '';
        if (data && data.code === 0 && data.data) {
          this.visualPreview = data.data;
          this.visualPreviewItem = item;
          this.visualPreviewTab = 'template';
          this.visualPreviewVisible = true;
        } else {
          this.$message.error((data && data.msg) || this.$t('chatDirection.previewFailed'));
        }
      }, (err) => {
        this.visualPreviewLoadingId = '';
        const msg = err && err.data && err.data.msg;
        this.$message.error(msg || this.$t('chatDirection.previewFailed'));
      });
    },

    /** 弹窗中点击确认后才调用大模型生成（重新生成时覆盖之前的结果） */
    confirmGenerateVisual() {
      const item = this.visualPreviewItem;
      if (!item || !item.id || this.visualLoadingId) return;
      this.generateVisual(item);
    },

    /** 转化为可视化页面 / 重新生成（覆盖之前的结果），会消耗一次大模型调用；只由预览弹窗确认后触发 */
    generateVisual(item) {
      if (!item || !item.id || this.visualLoadingId) return;
      const run = () => {
        this.visualLoadingId = item.id;
        Api.chatHistory.generateChatDirectionVisual(item.id, ({ data }) => {
          this.visualLoadingId = '';
          if (data && data.code === 0 && data.data) {
            const idx = this.history.findIndex((h) => h.id === item.id);
            if (idx >= 0) this.$set(this.history, idx, data.data);
            this.setViewMode(data.data, 'visual');
            this.visualPreviewVisible = false;
            this.selectedId = data.data.id;
            this.$message.success(this.$t('chatDirection.visualSuccess'));
          } else {
            this.$message.error((data && data.msg) || this.$t('chatDirection.visualFailed'));
          }
        }, (err) => {
          this.visualLoadingId = '';
          const msg = err && err.data && err.data.msg;
          this.$message.error(msg || this.$t('chatDirection.visualFailed'));
        });
      };
      // 预览弹窗本身就是二次确认（重新生成时弹窗内有覆盖提醒），这里不再叠加 $confirm
      run();
    },

    formatDuration(ms) {
      if (ms === null || ms === undefined) return '-';
      return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
    },

    isLatest(item) {
      return this.history.length > 0 && this.history[0].id === item.id;
    },

    historyLabel(item) {
      const time = item.createdAt || '-';
      return this.isLatest(item) ? `${time} · ${this.$t('chatDirection.aiLatest')}` : time;
    },

    visualButtonText(item) {
      if (this.visualLoadingId === item.id) return this.$t('chatDirection.visualRunning');
      return item.hasVisual ? this.$t('chatDirection.visualRegenerate') : this.$t('chatDirection.visualGenerate');
    },

    /** 把大模型纯文本拆成标题、段落和列表，供文字视图排版。不解析 HTML。 */
    parseTextReport(text) {
      if (!text) return [];
      const lines = String(text).replace(/\r\n/g, '\n').split('\n');
      const blocks = [];
      let para = [];
      let list = [];
      const flushPara = () => {
        if (!para.length) return;
        blocks.push({ type: 'p', text: para.join('\n') });
        para = [];
      };
      const flushList = () => {
        if (!list.length) return;
        blocks.push({ type: 'ul', items: list });
        list = [];
      };
      const headingOf = (line) => {
        const t = line.trim().replace(/\*\*/g, '');
        if (/^#{1,3}\s+\S/.test(t)) return t.replace(/^#+\s*/, '');
        if (/^【[^】]{1,40}】$/.test(t)) return t.slice(1, -1);
        if (/^[一二三四五六七八九十]+[、.．]\s*\S{1,40}$/.test(t)) return t;
        if (/^.{2,24}[：:]$/.test(t) && !/[，,。]/.test(t.slice(0, -1))) return t.replace(/[：:]$/, '');
        return '';
      };
      lines.forEach((line) => {
        const heading = headingOf(line);
        if (heading) {
          flushPara();
          flushList();
          blocks.push({ type: 'h', text: heading });
          return;
        }
        if (!line.trim()) {
          flushPara();
          flushList();
          return;
        }
        if (/^(\s*[-*•·]|\s*\d+[)）.)、])\s+/.test(line)) {
          flushPara();
          list.push(line.replace(/^(\s*[-*•·]|\s*\d+[)）.)、])\s+/, '').replace(/\*\*/g, ''));
          return;
        }
        flushList();
        para.push(line.trim().replace(/\*\*(.+?)\*\*/g, '$1'));
      });
      flushPara();
      flushList();
      return blocks;
    },

    /** 把一条分析记录当时的筛选条件拼成一句话展示 */
    conditionText(item) {
      const all = this.$t('chatDirection.aiAll');
      const unlimited = this.$t('chatDirection.aiUnlimited');
      const time = (item.startTime || item.endTime)
        ? `${item.startTime || unlimited} ~ ${item.endTime || unlimited}`
        : unlimited;
      return `${this.$t('chatDirection.province')}：${item.province || all}；`
        + `${this.$t('chatDirection.agent')}：${item.agentName || all}；`
        + `${this.$t('chatDirection.device')}：${item.macAddress || all}；`
        + `${this.$t('chatDirection.timeRange')}：${time}`;
    },

    /** 只在查看他人的分析记录时标注归属，与其它列表的归属展示保持一致 */
    analysisOwner(item) {
      if (item.isOwn !== false || !this.hasOwner(item)) return '';
      return `${this.$t('common.ownerOther')} · ${this.ownerDisplayName(item)}`;
    }
  }
};
</script>

<style lang="scss" scoped>
.welcome {
  min-width: 900px;
  min-height: 506px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f8fafc;
  overflow: hidden;
  color: #1e293b;
}

.main-wrapper {
  height: calc(100vh - 63px - 35px);
  padding: 20px 22px 0;
  box-sizing: border-box;
  flex: 1;
  min-height: 0;
}

.content-panel {
  display: flex;
  height: 100%;
  border: none;
  background: transparent;
  overflow: hidden;
}

.content-area {
  flex: 1;
  min-width: 600px;
  overflow: auto;
  background: #f8fafc;
}

.ai-card {
  background: transparent;
  border: none;
  box-shadow: none;
  overflow: visible;
}

.ai-card ::v-deep .el-card__body {
  padding: 8px 8px 28px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.page-title {
  font-weight: 700;
  font-size: 24px;
  margin: 0;
  color: #1e293b;
}

.page-desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: #64748b;
}

.header-actions {
  display: flex;
  gap: 10px;
  flex: none;
}

.control-province { width: 150px; }
.control-agent { width: 180px; }
.control-device { width: 230px; }
.control-time { width: 340px; }
.control-topn { width: 90px; }

.dashboard-alert {
  margin: 0 0 16px;
}

.stat-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 18px;
}

.stat-card {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 16px;
  box-shadow: 0 4px 20px -4px rgba(0, 0, 0, 0.05), 0 2px 8px -2px rgba(0, 0, 0, 0.03);
  padding: 18px 18px 16px 22px;
}

.stat-accent {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 6px;
  background: #e2e8f0;
}

.stat-card.stat-primary .stat-accent {
  background: var(--sys-primary, #ff7d00);
}

.stat-label {
  margin: 0 0 6px;
  font-size: 13px;
  color: #64748b;
}

.stat-value {
  margin: 0;
  font-size: 32px;
  font-weight: 700;
  color: #1e293b;
  line-height: 1;
}

.stat-unit {
  margin: 8px 0 0;
  font-size: 12px;
  color: #94a3b8;
}

.stat-icon {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #f8fafc;
  color: #64748b;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  flex: none;
}

.stat-primary .stat-icon {
  background: #fff7ed;
  color: var(--sys-primary, #ff7d00);
}

.chart-hint {
  font-size: 13px;
  color: #8a93b8;
  margin: 0 0 14px;
  line-height: 1.7;
}

.ai-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 16px;
  font-size: 13px;
  color: #606266;
}

.ai-condition {
  margin: 8px 0 12px;
  font-size: 13px;
  color: #8a93b8;
  line-height: 1.7;
}

.ai-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}

.ai-visual-meta {
  font-size: 12px;
  color: #8a93b8;
  margin-bottom: 8px;
}

.raw-desc {
  margin: 10px 0 6px;
}

.preview-alert {
  margin: 10px 0 4px;
}

.preview-text {
  margin: 0;
  max-height: 380px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.75;
  color: #2c3354;
  background: #faf9f8;
  border-radius: 8px;
  padding: 12px 14px;
}

.preview-body .chart-hint {
  margin: 10px 0 0;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 64px 16px;
  color: #8a93b8;
}

.empty-icon {
  font-size: 52px;
  color: var(--sys-primary-lighter, #f7c69e);
  margin-bottom: 16px;
}

.empty-title {
  font-size: 16px;
  font-weight: 500;
  color: #2c3354;
  margin: 0 0 8px;
}

.empty-desc {
  font-size: 13px;
  margin: 0;
  text-align: center;
}

.btn-primary,
.btn-secondary,
.btn-text,
.time-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border-radius: 12px;
  font-size: 13px;
  cursor: pointer;
  transition: box-shadow 0.15s ease, background 0.15s ease;
}

.btn-primary {
  height: 40px;
  padding: 0 18px;
  border: none;
  color: #fff;
  background: linear-gradient(90deg, var(--sys-primary, #ff7d00), #fb923c);
}

.btn-primary:hover:not(:disabled) {
  box-shadow: 0 8px 18px -8px var(--sys-primary, #ff7d00);
}

.btn-primary-ghost {
  background: #fff;
  color: var(--sys-primary, #ff7d00);
  border: 1px solid var(--sys-primary, #ff7d00);
}

.btn-secondary {
  height: 40px;
  padding: 0 14px;
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #1e293b;
}

.btn-secondary:hover:not(:disabled) { background: #f8fafc; }

.btn-text {
  height: 40px;
  padding: 0 10px;
  border: none;
  background: transparent;
  color: #64748b;
}

.btn-text:hover:not(:disabled) { color: var(--sys-primary, #ff7d00); }

.btn-primary:disabled,
.btn-secondary:disabled,
.btn-text:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.filter-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 16px;
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 16px;
  box-shadow: 0 4px 20px -4px rgba(0, 0, 0, 0.05);
  padding: 14px 16px;
  margin-bottom: 18px;
}

.filter-left,
.filter-mid,
.filter-topn {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.filter-topn {
  gap: 6px;
  color: #64748b;
  font-size: 13px;
}

.filter-card ::v-deep .el-input__inner {
  height: 40px;
  line-height: 40px;
  border-radius: 12px;
  border-color: #e2e8f0;
  color: #1e293b;
}

.filter-card ::v-deep .el-range-editor.el-input__inner {
  padding: 0 8px;
}

.time-pill {
  height: 32px;
  padding: 0 14px;
  border: none;
  background: transparent;
  color: #64748b;
  border-radius: 999px;
}

.time-pill.on {
  background: var(--sys-primary, #ff7d00);
  color: #fff;
  font-weight: 600;
}

.ai-trigger {
  text-align: center;
  background: linear-gradient(90deg, #fff7ed, #fffbeb);
  border: 1px solid #ffedd5;
  border-radius: 16px;
  padding: 32px 20px;
  margin-bottom: 18px;
}

.ai-trigger-icon {
  width: 56px;
  height: 56px;
  margin: 0 auto 14px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 4px rgba(15, 23, 42, 0.06);
  color: var(--sys-primary, #ff7d00);
  font-size: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ai-trigger h3 {
  margin: 0 0 8px;
  font-size: 18px;
  font-weight: 600;
}

.ai-trigger p {
  max-width: 560px;
  margin: 0 auto 16px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.7;
}

.ai-trigger-eta {
  margin: 12px 0 0 !important;
  color: #94a3b8 !important;
  font-size: 12px !important;
}

.data-card,
.text-article,
.empty-state {
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 16px;
  box-shadow: 0 4px 20px -4px rgba(0, 0, 0, 0.05), 0 2px 8px -2px rgba(0, 0, 0, 0.03);
}

.data-card { margin-bottom: 18px; overflow: hidden; }

.data-tabs {
  display: flex;
  align-items: center;
  gap: 22px;
  height: 48px;
  padding: 0 22px;
  border-bottom: 1px solid #f1f5f9;
  background: rgba(248, 250, 252, 0.7);
}

.data-tabs button {
  height: 48px;
  padding: 0;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #64748b;
  font-size: 14px;
  cursor: pointer;
}

.data-tabs button.on {
  color: var(--sys-primary, #ff7d00);
  border-bottom-color: var(--sys-primary, #ff7d00);
  font-weight: 600;
}

.data-count { margin-left: auto; color: #94a3b8; font-size: 12px; }

.data-table { width: 100%; border-collapse: collapse; font-size: 13px; }

.data-table th {
  height: 42px;
  text-align: left;
  font-weight: 500;
  color: #64748b;
  font-size: 12px;
  background: rgba(248, 250, 252, 0.45);
}

.data-table td { padding: 12px 0; border-bottom: 1px solid #f8fafc; vertical-align: top; }
.data-table tr:hover td { background: rgba(248, 250, 252, 0.7); }
.data-table th:first-child, .data-table td:first-child { padding-left: 22px; }
.data-table th:last-child, .data-table td:last-child { padding-right: 22px; }
.col-name { width: 18%; }
.col-count { width: 12%; }
.col-words { width: 18%; }

.group-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: #1e293b;
}

.group-name i { color: #94a3b8; }
.group-name span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 180px;
}

.count-cell { font-size: 18px; font-weight: 700; color: #1e293b; }
.data-empty, .muted { color: #94a3b8; }

.q-list { max-height: 108px; overflow: auto; }
.q-item { display: flex; align-items: center; gap: 8px; line-height: 1.8; }
.q-index { width: 16px; color: #94a3b8; flex: none; }
.q-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.q-count {
  flex: none;
  background: #fff7ed;
  color: var(--sys-primary, #ff7d00);
  border-radius: 4px;
  padding: 0 6px;
  font-size: 10px;
  font-weight: 600;
  line-height: 18px;
}

.word-chip {
  display: inline-block;
  margin: 2px 6px 2px 0;
  padding: 1px 6px;
  border-radius: 6px;
  background: #f1f5f9;
  color: #64748b;
  font-size: 12px;
}

.data-foot {
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
  border-top: 1px solid #f1f5f9;
  color: #94a3b8;
  font-size: 12px;
}

.pager { display: flex; align-items: center; gap: 8px; }
.pager button {
  border: none;
  background: transparent;
  color: #64748b;
  cursor: pointer;
  font-size: 12px;
}
.pager button:disabled { color: #cbd5e1; cursor: not-allowed; }
.pager span {
  width: 24px;
  height: 24px;
  border-radius: 6px;
  background: var(--sys-primary, #ff7d00);
  color: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.ai-result { margin-top: 6px; }

.ai-result-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 8px;
}

.ai-result-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
}

.ai-sub, .ai-visual-meta, .ai-condition {
  margin: 4px 0 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.7;
}

.view-switch {
  display: flex;
  height: 32px;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  overflow: hidden;
}

.view-switch button {
  border: none;
  background: #fff;
  color: #64748b;
  padding: 0 12px;
  font-size: 12px;
  cursor: pointer;
}

.view-switch button.on {
  background: var(--sys-primary, #ff7d00);
  color: #fff;
  font-weight: 600;
}

.history-select { width: 230px; }

.text-conclusion {
  background: linear-gradient(90deg, #0f172a, #1e293b);
  border-radius: 16px;
  padding: 22px 24px;
  color: #fff;
  margin-bottom: 18px;
}

.text-conclusion h3 {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.text-conclusion i { color: #fdba74; }

.text-conclusion p {
  margin: 0;
  color: #e2e8f0;
  font-size: 14px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}

.text-article { padding: 8px 22px 18px; }
.text-block h3 {
  margin: 16px 0 8px;
  padding-left: 10px;
  border-left: 3px solid var(--sys-primary, #ff7d00);
  font-size: 15px;
  font-weight: 600;
}
.text-block p, .text-block li {
  color: #334155;
  font-size: 14px;
  line-height: 1.85;
  white-space: pre-wrap;
  word-break: break-word;
}
.text-block p { margin: 0 0 10px; }
.text-block ul { margin: 0 0 12px; padding-left: 18px; }
.text-empty { padding: 28px; text-align: center; color: #94a3b8; }

.empty-state { margin-bottom: 18px; }

@media (max-width: 1100px) {
  .stat-cards { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
