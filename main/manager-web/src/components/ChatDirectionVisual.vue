<template>
  <!-- 会话内容分析丨高频方向：AI 分析记录的可视化视图。数据来自大模型输出的 JSON，任何字段都可能为 null -->
  <div class="cdv">
    <div v-if="data.summary" class="cdv-conclusion">
      <h3 class="cdv-conclusion-title">
        <i class="el-icon-discover"></i>
        {{ $t('chatDirection.coreConclusion') }}
      </h3>
      <p class="cdv-conclusion-text">{{ data.summary }}</p>
      <p class="cdv-conclusion-meta">
        {{ $t('chatDirection.sampleNote') }}：
        <template v-if="num(data.totalQuestions) !== null">
          {{ $t('chatDirection.visualTotal') }} {{ num(data.totalQuestions) }} {{ $t('chatDirection.statUnitMessages') }}
        </template>
        <template v-if="regions.length">
          · {{ $t('chatDirection.visualRegionCount') }} {{ regions.length }}
        </template>
        <template v-if="quality.notes"> · {{ quality.notes }}</template>
      </p>
    </div>

    <section class="cdv-section">
      <div class="cdv-section-head">
        <h3>{{ $t('chatDirection.visualSuggestions') }}</h3>
        <div v-if="suggestions.length" class="cdv-pills">
          <button type="button" class="cdv-pill" :class="{ on: priorityFilter === 'all' }" @click="priorityFilter = 'all'">
            {{ $t('chatDirection.priorityAll') }}
          </button>
          <button type="button" class="cdv-pill" :class="{ on: priorityFilter === 'high' }" @click="priorityFilter = 'high'">
            {{ $t('chatDirection.priorityHigh') }}
          </button>
          <button type="button" class="cdv-pill" :class="{ on: priorityFilter === 'mid' }" @click="priorityFilter = 'mid'">
            {{ $t('chatDirection.priorityMid') }}
          </button>
          <button type="button" class="cdv-pill" :class="{ on: priorityFilter === 'low' }" @click="priorityFilter = 'low'">
            {{ $t('chatDirection.priorityLow') }}
          </button>
        </div>
      </div>
      <div v-if="!filteredSuggestions.length" class="cdv-card cdv-empty">{{ $t('chatDirection.visualNoData') }}</div>
      <div v-else class="cdv-suggest-grid">
        <article v-for="(s, i) in filteredSuggestions" :key="i" class="cdv-suggest" :class="'is-' + priorityLevel(s.priority)">
          <div class="cdv-suggest-top">
            <span class="cdv-num" :class="'is-' + priorityLevel(s.priority)">{{ num(s.rank) === null ? i + 1 : num(s.rank) }}</span>
            <h4>{{ text(s.title) }}</h4>
            <span v-if="s.priority" class="cdv-pri" :class="'is-' + priorityLevel(s.priority)">{{ priorityLabel(s.priority) }}</span>
          </div>
          <p class="cdv-suggest-body">{{ text(s.content) }}</p>
          <div v-if="s.targetDirection || s.targetRegion" class="cdv-tags">
            <span v-if="s.targetDirection">{{ $t('chatDirection.visualTargetDirection') }}：{{ s.targetDirection }}</span>
            <span v-if="s.targetRegion">{{ $t('chatDirection.visualTargetRegion') }}：{{ s.targetRegion }}</span>
          </div>
        </article>
      </div>
      <div v-if="data.comprehensiveAdvice" class="cdv-advice">
        <b>{{ $t('chatDirection.visualAdvice') }}：</b>{{ data.comprehensiveAdvice }}
      </div>
    </section>

    <section class="cdv-card cdv-overview">
      <h3>{{ $t('chatDirection.overviewTitle') }}</h3>
      <div class="cdv-metrics">
        <div class="cdv-metric cdv-metric-primary">
          <p class="cdv-metric-label">{{ $t('chatDirection.visualTop') }}</p>
          <p class="cdv-metric-value">{{ text(top.name) }}</p>
          <p class="cdv-metric-sub cdv-metric-accent">
            {{ $t('chatDirection.visualRatio') }} {{ ratioText(ratioOf(top)) }}
            <template v-if="num(top.count) !== null"> · {{ num(top.count) }}{{ $t('chatDirection.times') }}</template>
          </p>
        </div>
        <div class="cdv-metric">
          <p class="cdv-metric-label">{{ $t('chatDirection.visualTotal') }}</p>
          <p class="cdv-metric-value">{{ num(data.totalQuestions) === null ? '-' : num(data.totalQuestions) }}</p>
          <p class="cdv-metric-sub">{{ $t('chatDirection.validSample') }}</p>
        </div>
        <div class="cdv-metric">
          <p class="cdv-metric-label">{{ $t('chatDirection.visualDirectionCount') }}</p>
          <p class="cdv-metric-value">{{ directions.length }}</p>
          <p class="cdv-metric-sub">{{ $t('chatDirection.mergedHint') }}</p>
        </div>
        <div class="cdv-metric">
          <p class="cdv-metric-label">{{ $t('chatDirection.visualRegionCount') }}</p>
          <p class="cdv-metric-value">{{ regions.length }}</p>
          <p class="cdv-metric-sub">{{ $t('chatDirection.crossRegion') }}</p>
        </div>
      </div>
    </section>

    <section class="cdv-card">
      <div class="cdv-section-head">
        <h3>{{ $t('chatDirection.chartTitle') }}</h3>
        <div class="cdv-seg">
          <button type="button" :class="{ on: chartMode === 'bar' }" @click="chartMode = 'bar'">{{ $t('chatDirection.chartBar') }}</button>
          <button type="button" :class="{ on: chartMode === 'pie' }" @click="chartMode = 'pie'">{{ $t('chatDirection.chartPie') }}</button>
          <button type="button" :class="{ on: chartMode === 'region' }" @click="chartMode = 'region'">{{ $t('chatDirection.chartRegion') }}</button>
        </div>
      </div>
      <div v-show="chartHasData" ref="main" class="cdv-chart" :style="{ height: chartHeight + 'px' }"></div>
      <div v-show="!chartHasData" class="cdv-empty">{{ $t('chatDirection.visualNoData') }}</div>
    </section>

    <section v-if="directions.length" class="cdv-card">
      <div class="cdv-section-head">
        <h3>{{ $t('chatDirection.visualDirections') }}</h3>
        <span class="cdv-muted">{{ $t('chatDirection.directionTotal', { n: directions.length }) }}</span>
      </div>
      <div v-for="(d, i) in visibleDirections" :key="i" class="cdv-dir">
        <div class="cdv-dir-head">
          <span class="cdv-rank" :style="{ background: rankColor(i) }">{{ num(d.rank) === null ? i + 1 : num(d.rank) }}</span>
          <span class="cdv-dir-name">{{ text(d.name) }}</span>
          <span v-if="i === 0 || num(d.rank) === 1" class="cdv-badge">{{ $t('chatDirection.topBadge', { n: 1 }) }}</span>
          <span v-if="d.badge" class="cdv-badge cdv-badge-soft">{{ d.badge }}</span>
          <span class="cdv-dir-ratio" :style="{ color: rankColor(i) }">{{ ratioText(ratioOf(d)) }}</span>
        </div>
        <div v-if="ratioOf(d) !== null" class="cdv-bar">
          <div class="cdv-bar-fill" :style="{ width: clamp(ratioOf(d)) + '%', background: rankColor(i) }"></div>
        </div>
        <p v-if="d.description" class="cdv-desc">{{ d.description }}</p>
        <div v-if="list(d.keywords).length" class="cdv-tags">
          <span v-for="(k, j) in list(d.keywords)" :key="j">{{ k }}</span>
        </div>
        <p v-if="list(d.representativeQuestions).length" class="cdv-examples">
          <span class="cdv-examples-label">{{ $t('chatDirection.representative') }}</span>
          <span v-for="(q, j) in list(d.representativeQuestions).slice(0, 3)" :key="j" class="cdv-example">{{ q }}</span>
        </p>
      </div>
      <button v-if="directions.length > directionPreview" type="button" class="cdv-more" @click="directionsExpanded = !directionsExpanded">
        {{ directionsExpanded ? $t('chatDirection.collapseDirections') : $t('chatDirection.expandDirections') }}
      </button>
    </section>

    <section v-if="regions.length" class="cdv-card">
      <div class="cdv-section-head">
        <h3>{{ $t('chatDirection.regionCompare') }}</h3>
      </div>
      <div v-for="(r, i) in regions" :key="i" class="cdv-region">
        <div class="cdv-dir-head">
          <span class="cdv-dir-name">{{ text(r.name) }}</span>
          <span class="cdv-muted">
            <template v-if="num(r.questionCount) !== null">{{ num(r.questionCount) }} {{ $t('chatDirection.statUnitMessages') }}</template>
            <template v-if="r.topDirection"> · {{ $t('chatDirection.visualTop') }} {{ r.topDirection }}</template>
          </span>
        </div>
        <p v-if="r.difference" class="cdv-desc">{{ r.difference }}</p>
        <div v-if="list(r.keywords).length" class="cdv-tags">
          <span v-for="(k, j) in list(r.keywords)" :key="j">{{ k }}</span>
        </div>
      </div>
    </section>

    <div v-if="quality.notes" class="cdv-note">
      <b>{{ $t('chatDirection.visualQuality') }}：</b>{{ quality.notes }}
    </div>
  </div>
</template>

<script>
import * as echarts from 'echarts';

const RANK_COLORS = ['#3B82F6', '#10B981', '#8B5CF6', '#F59E0B', '#06B6D4', '#EF4444', '#64748B'];
const PIE_COLORS = ['#FF7D00', '#3B82F6', '#10B981', '#8B5CF6', '#F59E0B', '#06B6D4', '#EF4444', '#94A3B8'];

function isObj(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
}

function parseColor(raw) {
  const s = (raw || '').trim();
  const hex = s.match(/^#([0-9a-f]{6})$/i);
  if (hex) {
    const n = hex[1];
    return [parseInt(n.slice(0, 2), 16), parseInt(n.slice(2, 4), 16), parseInt(n.slice(4, 6), 16)];
  }
  const rgb = s.match(/rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)/i);
  if (rgb) return [Number(rgb[1]), Number(rgb[2]), Number(rgb[3])];
  return [255, 125, 0];
}

function mixWhite(rgb, ratio) {
  return rgb.map((c) => Math.round(c + (255 - c) * ratio));
}

function cssRgb(rgb) {
  return `rgb(${rgb[0]}, ${rgb[1]}, ${rgb[2]})`;
}

export default {
  name: 'ChatDirectionVisual',
  props: {
    visual: { type: Object, default: null }
  },
  data() {
    return {
      charts: [],
      resizeObserver: null,
      chartMode: 'bar',
      directionsExpanded: false,
      directionPreview: 3,
      priorityFilter: 'all',
      primaryColor: '#FF7D00'
    };
  },
  computed: {
    data() {
      return isObj(this.visual) ? this.visual : {};
    },
    directions() {
      return this.list(this.data.directions).filter(isObj);
    },
    visibleDirections() {
      return this.directionsExpanded ? this.directions : this.directions.slice(0, this.directionPreview);
    },
    regions() {
      return this.list(this.data.regions).filter(isObj);
    },
    suggestions() {
      return this.list(this.data.suggestions).filter(isObj);
    },
    filteredSuggestions() {
      if (this.priorityFilter === 'all') return this.suggestions;
      return this.suggestions.filter((s) => this.priorityLevel(s.priority) === this.priorityFilter);
    },
    quality() {
      return isObj(this.data.dataQuality) ? this.data.dataQuality : {};
    },
    top() {
      if (isObj(this.data.topDirection) && this.data.topDirection.name) return this.data.topDirection;
      return this.directions[0] || {};
    },
    pieData() {
      return this.directions
        .map((d) => ({ name: this.text(d.name), value: this.ratioOf(d) !== null ? this.ratioOf(d) : this.num(d.count) }))
        .filter((d) => d.value !== null && d.value > 0);
    },
    barData() {
      return this.directions
        .map((d) => ({ name: this.text(d.name), value: this.num(d.count) !== null ? this.num(d.count) : this.ratioOf(d) }))
        .filter((d) => d.value !== null);
    },
    regionChart() {
      const regions = this.regions.filter((r) => this.list(r.directions).length);
      const useRatio = regions.some((r) => this.list(r.directions).some((d) => isObj(d) && this.num(d.ratio) !== null));
      const names = [];
      regions.forEach((r) => this.list(r.directions).forEach((d) => {
        if (isObj(d) && d.name && !names.includes(d.name)) names.push(d.name);
      }));
      const series = names.map((name) => ({
        name,
        type: 'bar',
        stack: 'total',
        emphasis: { focus: 'series' },
        data: regions.map((r) => {
          const hit = this.list(r.directions).find((d) => isObj(d) && d.name === name);
          if (!hit) return 0;
          const v = useRatio ? this.num(hit.ratio) : this.num(hit.count);
          return v === null ? 0 : v;
        })
      }));
      return { regions: regions.map((r) => this.text(r.name)), series, useRatio };
    },
    chartHasData() {
      if (this.chartMode === 'pie') return this.pieData.length > 0;
      if (this.chartMode === 'region') return this.regionChart.regions.length > 0 && this.regionChart.series.length > 0;
      return this.barData.length > 0;
    },
    chartHeight() {
      if (this.chartMode === 'region') return Math.max(288, this.regionChart.regions.length * 42 + 72);
      if (this.chartMode === 'bar') return Math.max(288, this.barData.length * 36 + 36);
      return 288;
    }
  },
  watch: {
    visual() {
      this.directionsExpanded = false;
      this.priorityFilter = 'all';
      this.$nextTick(this.render);
    },
    chartMode() {
      this.$nextTick(this.render);
    },
    chartHeight() {
      this.$nextTick(this.resize);
    }
  },
  mounted() {
    const raw = getComputedStyle(document.documentElement).getPropertyValue('--sys-primary');
    this.primaryColor = cssRgb(parseColor(raw));
    this.$nextTick(this.render);
    if (typeof ResizeObserver !== 'undefined') {
      this.resizeObserver = new ResizeObserver(() => this.resize());
      this.resizeObserver.observe(this.$el);
    }
    window.addEventListener('resize', this.resize);
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.resize);
    if (this.resizeObserver) this.resizeObserver.disconnect();
    this.charts.forEach((c) => c.dispose());
    this.charts = [];
  },
  methods: {
    list(v) {
      return Array.isArray(v) ? v.filter((x) => x !== null && x !== undefined && x !== '') : [];
    },
    num(v) {
      if (v === null || v === undefined || v === '') return null;
      const n = typeof v === 'number' ? v : parseFloat(String(v).replace('%', ''));
      return Number.isFinite(n) ? n : null;
    },
    text(v) {
      return v === null || v === undefined || v === '' ? '-' : String(v);
    },
    clamp(v) {
      return Math.max(0, Math.min(100, Math.round(v * 10) / 10));
    },
    ratioOf(d) {
      if (!isObj(d)) return null;
      const ratio = this.num(d.ratio);
      if (ratio !== null) return ratio;
      const count = this.num(d.count);
      const total = this.num(this.data.totalQuestions);
      if (count !== null && total) return Math.round((count / total) * 1000) / 10;
      return null;
    },
    ratioText(v) {
      const n = this.num(v);
      return n === null ? '-' : `${n}%`;
    },
    priorityLevel(p) {
      if (p === '高' || /high/i.test(String(p || ''))) return 'high';
      if (p === '中' || /medium|mid/i.test(String(p || ''))) return 'mid';
      if (p === '低' || /low/i.test(String(p || ''))) return 'low';
      return 'other';
    },
    priorityLabel(p) {
      const level = this.priorityLevel(p);
      if (level === 'high') return this.$t('chatDirection.priorityHighTag');
      if (level === 'mid') return this.$t('chatDirection.priorityMidTag');
      if (level === 'low') return this.$t('chatDirection.priorityLowTag');
      return p || '';
    },
    rankColor(index) {
      if (index === 0) return this.primaryColor;
      return RANK_COLORS[(index - 1) % RANK_COLORS.length];
    },
    chart(ref) {
      const el = this.$refs[ref];
      if (!el) return null;
      let c = echarts.getInstanceByDom(el);
      if (!c) {
        c = echarts.init(el);
        this.charts.push(c);
      }
      return c;
    },
    render() {
      const chart = this.chart('main');
      if (!chart || !this.chartHasData) {
        this.$nextTick(this.resize);
        return;
      }
      const primary = parseColor(this.primaryColor);
      const tooltip = {
        backgroundColor: 'rgba(15, 23, 42, 0.92)',
        borderWidth: 0,
        textStyle: { color: '#fff', fontSize: 12 }
      };
      if (this.chartMode === 'pie') {
        chart.setOption({
          color: [cssRgb(primary)].concat(PIE_COLORS.slice(1)),
          tooltip: Object.assign({ trigger: 'item', formatter: '{b}：{c}（{d}%）' }, tooltip),
          legend: { type: 'scroll', bottom: 0, textStyle: { color: '#64748B' } },
          series: [{
            type: 'pie',
            radius: ['42%', '68%'],
            center: ['50%', '46%'],
            itemStyle: { borderColor: '#fff', borderWidth: 2 },
            label: { color: '#1E293B', formatter: '{b}\n{d}%' },
            data: this.pieData
          }]
        }, true);
      } else if (this.chartMode === 'region') {
        const unit = this.regionChart.useRatio ? '%' : '';
        chart.setOption({
          color: [cssRgb(primary)].concat(PIE_COLORS.slice(1)),
          tooltip: Object.assign({ trigger: 'axis', axisPointer: { type: 'shadow' }, valueFormatter: (v) => `${v}${unit}` }, tooltip),
          legend: { type: 'scroll', top: 0, textStyle: { color: '#64748B' } },
          grid: { left: 8, right: 16, top: 36, bottom: 8, containLabel: true },
          xAxis: {
            type: 'value',
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: { color: '#94A3B8', formatter: `{value}${unit}` },
            splitLine: { lineStyle: { color: '#F1F5F9' } }
          },
          yAxis: {
            type: 'category',
            data: this.regionChart.regions,
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: { color: '#64748B' }
          },
          series: this.regionChart.series.map((s) => Object.assign({}, s, {
            barMaxWidth: 14,
            itemStyle: { borderRadius: [0, 4, 4, 0] }
          }))
        }, true);
      } else {
        const items = this.barData.slice().reverse();
        chart.setOption({
          tooltip: Object.assign({ trigger: 'axis', axisPointer: { type: 'shadow' } }, tooltip),
          grid: { left: 8, right: 36, top: 8, bottom: 8, containLabel: true },
          xAxis: {
            type: 'value',
            minInterval: 1,
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: { color: '#94A3B8', fontSize: 11 },
            splitLine: { lineStyle: { color: '#F1F5F9' } }
          },
          yAxis: {
            type: 'category',
            data: items.map((d) => d.name),
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: { color: '#64748B', width: 120, overflow: 'truncate' }
          },
          series: [{
            type: 'bar',
            barWidth: 14,
            showBackground: true,
            backgroundStyle: { color: '#F1F5F9', borderRadius: [0, 6, 6, 0] },
            itemStyle: {
              borderRadius: [0, 6, 6, 0],
              color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
                { offset: 0, color: cssRgb(mixWhite(primary, 0.45)) },
                { offset: 1, color: cssRgb(primary) }
              ])
            },
            label: { show: true, position: 'right', color: '#1E293B', fontSize: 11, fontWeight: 500 },
            data: items.map((d) => d.value)
          }]
        }, true);
      }
      this.$nextTick(this.resize);
    },
    resize() {
      this.charts.forEach((c) => {
        if (!c.isDisposed()) c.resize();
      });
    }
  }
};
</script>

<style lang="scss" scoped>
.cdv { color: #1e293b; }

.cdv-conclusion {
  background: linear-gradient(90deg, #0f172a, #1e293b);
  border-radius: 16px;
  padding: 22px 24px;
  color: #fff;
  margin-bottom: 18px;
}

.cdv-conclusion-title {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.cdv-conclusion-title i { color: #fdba74; font-size: 14px; }

.cdv-conclusion-text {
  margin: 0;
  color: #e2e8f0;
  font-size: 14px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}

.cdv-conclusion-meta {
  margin: 12px 0 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.6;
}

.cdv-section { margin-bottom: 18px; }

.cdv-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.cdv-section-head h3,
.cdv-card > h3,
.cdv-overview h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #1e293b;
}

.cdv-card {
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 16px;
  box-shadow: 0 4px 20px -4px rgba(0, 0, 0, 0.05), 0 2px 8px -2px rgba(0, 0, 0, 0.03);
  padding: 18px 20px;
  margin-bottom: 18px;
}

.cdv-pills, .cdv-seg { display: flex; align-items: center; gap: 4px; }

.cdv-pill, .cdv-seg button {
  border: none;
  background: transparent;
  color: #64748b;
  border-radius: 999px;
  padding: 4px 12px;
  font-size: 12px;
  cursor: pointer;
}

.cdv-pill.on {
  background: var(--sys-primary, #ff7d00);
  color: #fff;
  font-weight: 600;
}

.cdv-seg {
  background: #f8fafc;
  border-radius: 10px;
  padding: 3px;
}

.cdv-seg button.on {
  background: #fff;
  color: #1e293b;
  font-weight: 600;
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.06);
}

.cdv-suggest-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.cdv-suggest {
  position: relative;
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 16px;
  box-shadow: 0 4px 20px -4px rgba(0, 0, 0, 0.05);
  padding: 16px 16px 14px;
  min-width: 0;
}

.cdv-suggest.is-high { border-color: #ffedd5; }

.cdv-suggest-top {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.cdv-suggest-top h4 {
  flex: 1;
  min-width: 0;
  margin: 4px 0 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.4;
}

.cdv-num {
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #e2e8f0;
  color: #1e293b;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.cdv-num.is-high {
  background: var(--sys-primary, #ff7d00);
  color: #fff;
}

.cdv-pri {
  flex: none;
  border-radius: 999px;
  padding: 2px 8px;
  font-size: 12px;
  color: #fff;
  background: #64748b;
}

.cdv-pri.is-high { background: var(--sys-primary, #ff7d00); }
.cdv-pri.is-mid { background: #3b82f6; }
.cdv-pri.is-low { background: #94a3b8; }

.cdv-suggest-body, .cdv-desc {
  margin: 8px 0 0;
  color: #64748b;
  font-size: 12px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.cdv-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }

.cdv-tags span {
  background: #f1f5f9;
  color: #64748b;
  border-radius: 6px;
  padding: 2px 8px;
  font-size: 12px;
}

.cdv-advice {
  margin-top: 12px;
  padding: 12px 14px;
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.75;
  color: #334155;
  white-space: pre-wrap;
}

.cdv-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 14px;
}

.cdv-metric {
  background: #f8fafc;
  border-radius: 12px;
  padding: 14px 12px;
  text-align: center;
  min-width: 0;
}

.cdv-metric-primary {
  background: rgba(255, 247, 237, 0.8);
  border: 1px solid #ffedd5;
}

.cdv-metric-label { margin: 0 0 6px; color: #64748b; font-size: 12px; }
.cdv-metric-value {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  line-height: 1.3;
  word-break: break-word;
}
.cdv-metric-sub { margin: 6px 0 0; color: #94a3b8; font-size: 12px; }
.cdv-metric-accent { color: var(--sys-primary, #ff7d00); font-weight: 600; }

.cdv-chart { width: 100%; }

.cdv-empty {
  color: #94a3b8;
  font-size: 13px;
  text-align: center;
  padding: 28px 0;
}

.cdv-dir, .cdv-region {
  padding: 14px 0;
  border-bottom: 1px solid #f8fafc;
}

.cdv-dir:first-of-type, .cdv-region:first-of-type { padding-top: 4px; }

.cdv-dir-head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.cdv-rank {
  flex: none;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.cdv-dir-name {
  font-weight: 600;
  min-width: 0;
}

.cdv-dir-ratio {
  margin-left: auto;
  font-weight: 700;
  flex: none;
}

.cdv-badge {
  flex: none;
  background: #fff7ed;
  color: var(--sys-primary, #ff7d00);
  border-radius: 999px;
  padding: 1px 8px;
  font-size: 12px;
  font-weight: 600;
}

.cdv-badge-soft { background: #eff6ff; color: #2563eb; }

.cdv-bar {
  height: 6px;
  border-radius: 999px;
  background: #f1f5f9;
  overflow: hidden;
  margin-top: 8px;
}

.cdv-bar-fill { height: 100%; border-radius: 999px; }

.cdv-examples {
  margin: 8px 0 0;
  color: #64748b;
  font-size: 12px;
  line-height: 1.7;
}

.cdv-examples-label { color: #94a3b8; margin-right: 6px; }
.cdv-example { margin-right: 10px; }

.cdv-more {
  width: 100%;
  height: 36px;
  margin-top: 12px;
  border-radius: 12px;
  border: 1px dashed #e2e8f0;
  background: #fff;
  color: #64748b;
  cursor: pointer;
}

.cdv-more:hover { background: #f8fafc; }

.cdv-muted { color: #94a3b8; font-size: 12px; margin-left: auto; flex: none; }

.cdv-note {
  background: #f1f5f9;
  border-radius: 12px;
  padding: 10px 14px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.7;
}

.cdv-note b { color: #1e293b; font-weight: 600; }

@media (max-width: 1100px) {
  .cdv-suggest-grid, .cdv-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
