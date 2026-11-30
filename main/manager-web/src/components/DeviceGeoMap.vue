<template>
  <div class="device-geo-map" :class="{ 'is-fill': fill }">
    <div v-if="!fill" class="map-head">
      <div class="map-title">
        <span class="title-text">{{ $t('deviceGeo.title') }}</span>
        <span class="total-chip">{{ $t('deviceGeo.total', { count: devices.length }) }}</span>
        <span v-if="unlocatedCount > 0" class="unlocated-chip" :title="$t('deviceGeo.unlocatedTip')">
          {{ $t('deviceGeo.unlocated', { count: unlocatedCount }) }}
        </span>
      </div>
    </div>
    <div class="map-head" :class="{ 'is-board': fill }">
      <div class="map-crumbs">
        <span class="crumb crumb-root" :class="{ active: !hasSel }" @click="goTo(0)">{{ $t('deviceGeo.country') }}</span>
        <template v-for="(crumb, index) in path">
          <i :key="'s' + index" class="el-icon-arrow-right crumb-sep"></i>
          <span :key="'c' + index" class="crumb" :class="{ active: index === path.length - 1 }"
            @click="goTo(index + 1)">{{ crumb.name }}</span>
        </template>
        <el-button v-if="hasSel && !fill" type="text" size="mini" class="reset-btn" @click="goTo(0)">
          {{ $t('deviceGeo.reset') }}
        </el-button>
        <span v-if="fill && unlocatedCount > 0" class="unlocated-inline" :title="$t('deviceGeo.unlocatedTip')">
          {{ $t('deviceGeo.unlocated', { count: unlocatedCount }) }}
        </span>
      </div>
      <div v-if="fill" class="zoom-group">
        <button type="button" class="zoom-btn" @click="zoomBy(1.25)"><i class="el-icon-plus"></i></button>
        <button type="button" class="zoom-btn" @click="zoomBy(0.8)"><i class="el-icon-minus"></i></button>
        <button type="button" class="zoom-btn" @click="resetView"><i class="el-icon-rank"></i></button>
      </div>
    </div>
    <div class="map-body">
      <div class="map-stage">
        <div ref="chart" class="map-canvas" v-loading="mapLoading"></div>
        <div v-if="fill" class="map-legend">
          <span class="legend-label">{{ legendTitle }}</span>
          <div class="legend-track">
            <i :style="{ background: legendGradient }"></i>
            <div class="legend-scale">
              <span>{{ legendMaxText }}</span>
              <span>{{ legendMidText }}</span>
              <span>{{ legendZeroText }}</span>
            </div>
          </div>
        </div>
        <div v-if="fill && overlayRanks.length" class="map-overlay">
          <p class="overlay-title">{{ sideTitle }}</p>
          <button v-for="item in overlayRanks" :key="item.name" type="button" class="overlay-row"
            @click="selectFeature(item.name)">
            <span class="overlay-name" :class="{ current: item.selected }">{{ item.name }}</span>
            <span class="overlay-bar"><i :style="{ width: item.percent + '%' }"></i></span>
            <span class="overlay-count">{{ item.count }}</span>
          </button>
        </div>
      </div>
      <div v-if="!fill" class="map-side">
        <div class="side-title">{{ sideTitle }}</div>
        <ul v-if="rankList.length" class="rank-list">
          <li v-for="item in rankList" :key="item.name" class="rank-item" :class="{ selected: item.selected }"
            @click="selectFeature(item.name)">
            <span class="rank-name" :title="item.name">{{ item.name }}</span>
            <span class="rank-bar"><i :style="{ width: item.percent + '%' }"></i></span>
            <span class="rank-count">{{ item.count }}</span>
          </li>
        </ul>
        <div v-else class="rank-empty">{{ $t('deviceGeo.empty') }}</div>
      </div>
    </div>
    <div v-if="loadError" class="map-error">{{ loadError }}</div>
  </div>
</template>

<script>
import * as echarts from 'echarts/core';
import { MapChart } from 'echarts/charts';
import { TooltipComponent, VisualMapComponent, GeoComponent } from 'echarts/components';
import { CanvasRenderer } from 'echarts/renderers';
import { countByLevel, countFor, countUnlocated, hasSelection, isSameName, matchesSelection, normalizeRegionName } from '@/utils/deviceRegion.mjs';
import { COUNTRY_CODE as COUNTRY, MUNICIPALITY_CODES, loadGeo } from '@/utils/geoLoader';

echarts.use([MapChart, TooltipComponent, VisualMapComponent, GeoComponent, CanvasRenderer]);

// ip2region 给直辖市的是“北京市|北京市”，所以选中直辖市时 city 也要填同名，筛选才能命中。

/**
 * 给定面包屑最后一项，返回“应该展示的地图”：
 * - 空路径：全国，各项是省
 * - 省：省级文件，各项是市（直辖市则是区县）
 * - 市：市级文件，各项是区县
 * - 区县：没有更下级，继续展示其所在市的区县地图
 */
function mapFor(path) {
  const last = path[path.length - 1];
  if (!last) return { code: COUNTRY, level: 'province' };
  if (last.level === 'province') {
    return MUNICIPALITY_CODES.has(last.adcode)
      ? { code: last.adcode, level: 'district' }
      : { code: last.adcode, level: 'city' };
  }
  if (last.level === 'city') {
    // 直辖市的虚拟“市”节点和省共用同一张地图
    return { code: last.adcode, level: 'district' };
  }
  const city = path[path.length - 2];
  return { code: city.adcode, level: 'district' };
}

export default {
  name: 'DeviceGeoMap',
  props: {
    // 全部设备（未经搜索过滤），地图统计不随搜索框变化
    devices: { type: Array, default: () => [] },
    // 当前选中 { province, city, district }，由父组件持有（唯一的选中来源）
    value: { type: Object, default: () => ({}) },
    // 占满父容器高度（独立分析页使用）；默认为固定高度的紧凑模式
    fill: { type: Boolean, default: false },
    // 地图着色：count 设备数 / fault 故障占比 / new 近 7 日新增
    colorMode: { type: String, default: 'count' },
  },
  data() {
    return {
      chart: null,
      mapLoading: false,
      loadError: '',
      viewZoom: 1,
      // 当前展示的地图：{ code, level }
      current: { code: COUNTRY, level: 'province' },
      // 当前地图里各要素的元信息：[{ name, adcode, hasChildren }]
      features: [],
      // 选中路径，每级一项：[{ level, name, adcode }]。只保存 adcode，选中值仍以 value 为准
      path: [],
      loadToken: 0,
      resizeHandler: null,
    };
  },
  computed: {
    hasSel() {
      return hasSelection(this.value);
    },
    // 当前展示的是全国地图（还没选中任何省）
    isNational() {
      return this.current.code === COUNTRY;
    },
    // 全国层级放大到 110%，省/市/区保持 100%。
    // 实测 100% 时全国地图已占画布高度的 96%，120% 会把南北各切掉约 50-60px，所以取 110%
    layoutSize() {
      return this.isNational ? '130%' : '100%';
    },
    // 只有全国层级把地图往左下挪一点，省/市/区仍居中。
    // 实测：左移不会裁切（左右宽裕），下移 2% 会让底部多裁约 13px（南海诸岛一带），可拖动查看
    layoutCenter() {
      return this.isNational ? ['40%', '65%'] : ['50%', '45%'];
    },
    unlocatedCount() {
      return countUnlocated(this.devices);
    },
    // 当前层级的统计，受上级选择限定
    counts() {
      return countByLevel(this.devices, this.current.level, this.parentSelection);
    },
    parentSelection() {
      const sel = {};
      const order = ['province', 'city', 'district'];
      for (const level of order) {
        if (level === this.current.level) break;
        if (this.value[level]) sel[level] = this.value[level];
      }
      return sel;
    },
    sideTitle() {
      const key = { province: 'deviceGeo.byProvince', city: 'deviceGeo.byCity', district: 'deviceGeo.byDistrict' }[
        this.current.level
      ];
      return this.$t(key);
    },
    rankList() {
      const level = this.current.level;
      const list = this.features
        .map((f) => ({
          name: f.name,
          count: countFor(this.counts, f.name, level),
          selected: !!this.value[level] && isSameName(level, f.name, this.value[level]),
        }))
        .filter((f) => f.count > 0)
        .sort((a, b) => b.count - a.count);
      const max = list.length ? list[0].count : 1;
      return list.map((f) => ({ ...f, percent: Math.max(6, Math.round((f.count / max) * 100)) }));
    },
    overlayRanks() {
      return this.rankList.slice(0, 4);
    },
    palette() {
      const map = {
        fault: { light: '#FEE2E2', dark: '#EF4444', area: '#FEF2F2' },
        new: { light: '#D1FAE5', dark: '#10B981', area: '#ECFDF5' },
        count: { light: '#FFE8CC', dark: '#FF7D00', area: '#FFF3E6' },
      };
      return map[this.colorMode] || map.count;
    },
    legendTitle() {
      if (this.colorMode === 'fault') return this.$t('deviceGeo.legendFault');
      if (this.colorMode === 'new') return this.$t('deviceGeo.legendNew');
      return this.$t('deviceGeo.deviceCount');
    },
    legendGradient() {
      return `linear-gradient(to bottom, ${this.palette.dark}, ${this.palette.light})`;
    },
    legendMax() {
      if (!this.features.length) return 1;
      const max = Math.max(0, ...this.features.map((feature) => this.metricOf(this.statsFor(feature.name)) || 0));
      return max || 1;
    },
    legendMaxText() {
      return this.formatMetric(this.legendMax);
    },
    legendMidText() {
      return this.formatMetric(this.legendMax / 2);
    },
    legendZeroText() {
      return this.formatMetric(0);
    },
    // 当前地图各区域的在线 / 离线 / 故障 / 新增，供着色和悬浮提示使用
    regionStats() {
      const level = this.current.level;
      const now = Date.now();
      const week = 7 * 24 * 60 * 60 * 1000;
      const result = new Map();
      for (const device of this.devices || []) {
        if (!matchesSelection(device, this.parentSelection)) continue;
        const raw = device[level];
        const key = this.regionKey(level, raw);
        if (!key) continue;
        let entry = result.get(key);
        if (!entry) {
          entry = { name: String(raw).trim(), count: 0, online: 0, offline: 0, fault: 0, fresh: 0 };
          result.set(key, entry);
        }
        entry.count += 1;
        if (device.status === 'online') entry.online += 1;
        else if (device.status === 'fault') entry.fault += 1;
        else entry.offline += 1;
        if (device.createdAt && now - device.createdAt <= week && now >= device.createdAt) entry.fresh += 1;
      }
      return result;
    },
  },
  watch: {
    devices() {
      this.render();
    },
    colorMode() {
      this.render();
    },
    // 选中被外部清空（例如父组件的“清除筛选”）时，地图回到全国
    value: {
      deep: true,
      handler(sel) {
        if (!hasSelection(sel) && this.path.length) {
          this.path = [];
          this.showMap();
        } else {
          this.render();
        }
      },
    },
  },
  mounted() {
    this.chart = echarts.init(this.$refs.chart);
    this.chart.on('click', (params) => {
      if (params && params.name) this.selectFeature(params.name);
    });
    this.resizeHandler = () => this.chart && this.chart.resize();
    window.addEventListener('resize', this.resizeHandler);
    // 占满模式下容器高度由 flex 布局决定，挂载时可能还没算完，监听容器尺寸变化才不会画错大小
    if (typeof ResizeObserver !== 'undefined') {
      this.resizeObserver = new ResizeObserver(this.resizeHandler);
      this.resizeObserver.observe(this.$refs.chart);
    }
    this.showMap();
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.resizeHandler);
    if (this.resizeObserver) {
      this.resizeObserver.disconnect();
      this.resizeObserver = null;
    }
    if (this.chart) {
      this.chart.dispose();
      this.chart = null;
    }
  },
  methods: {
    selectionFromPath(path) {
      const sel = {};
      path.forEach((crumb) => {
        sel[crumb.level] = crumb.name;
      });
      return sel;
    },

    emitSelection(path) {
      const sel = this.selectionFromPath(path);
      this.$emit('input', sel);
      this.$emit('change', sel);
    },

    /**
     * 按 this.path 载入并展示对应的地图。连点时只采用最后一次请求。
     * 加载失败时保留当前显示的地图并把选中回退到那张地图对应的路径。
     */
    async showMap() {
      const token = ++this.loadToken;
      const target = mapFor(this.path);
      this.mapLoading = true;
      this.loadError = '';
      try {
        const geo = await loadGeo(target.code);
        if (token !== this.loadToken || !this.chart) return;
        echarts.registerMap(`geo-${target.code}`, geo);
        this.current = target;
        this.features = geo.features
          .filter((f) => f.properties && f.properties.name)
          .map((f) => ({
            name: f.properties.name,
            adcode: String(f.properties.adcode || ''),
            // n 是子节点数；区县层级没有更下级
            hasChildren: target.level !== 'district' && Number(f.properties.n || 0) > 0,
          }));
        this.viewZoom = 1;
        this.render();
      } catch (e) {
        if (token !== this.loadToken) return;
        this.loadError = this.$t('deviceGeo.loadFailed', { code: target.code });
        // 回退：去掉最后一级选中，避免列表筛选与地图显示不一致
        if (this.path.length) {
          this.path = this.path.slice(0, -1);
          this.emitSelection(this.path);
        }
      } finally {
        if (token === this.loadToken) this.mapLoading = false;
      }
    },

    // 点击地图或右侧排行里的某个地区
    selectFeature(name) {
      const feature = this.features.find((f) => f.name === name);
      if (!feature) return;
      const level = this.current.level;
      let path;
      if (level === 'province') {
        path = [{ level: 'province', name: feature.name, adcode: feature.adcode }];
        // 直辖市：同时把“市”填成同名，设备的 city 就是“北京市”
        if (MUNICIPALITY_CODES.has(feature.adcode)) {
          path.push({ level: 'city', name: feature.name, adcode: feature.adcode });
        }
      } else if (level === 'city') {
        path = [...this.path.slice(0, 1), { level: 'city', name: feature.name, adcode: feature.adcode }];
      } else {
        // 区县：保留已选的省/市，只替换或追加区县
        const upper = this.path.filter((crumb) => crumb.level !== 'district');
        path = [...upper, { level: 'district', name: feature.name, adcode: feature.adcode }];
      }
      this.path = path;
      this.emitSelection(path);
      this.showMap();
    },

    /**
     * 面包屑：回到第 n 级（0=全国）。
     * 直辖市的“省”与虚拟“市”共用一张地图，点“省”时一并保留两级，否则设备的 city 字段没法匹配。
     */
    goTo(n) {
      let keep = this.path.slice(0, n);
      const last = keep[keep.length - 1];
      if (last && last.level === 'province' && MUNICIPALITY_CODES.has(last.adcode)) {
        keep = [last, { level: 'city', name: last.name, adcode: last.adcode }];
      }
      this.path = keep;
      this.emitSelection(keep);
      this.showMap();
    },

    zoomBy(factor) {
      this.viewZoom = Math.min(6, Math.max(0.8, Math.round(this.viewZoom * factor * 100) / 100));
      if (this.chart) this.chart.setOption({ series: [{ zoom: this.viewZoom }] });
    },

    resetView() {
      this.viewZoom = 1;
      this.render();
    },

    regionKey(level, name) {
      if (name === null || name === undefined) return '';
      const text = String(name).trim();
      if (!text) return '';
      return level === 'district' ? text : normalizeRegionName(text);
    },

    statsFor(name) {
      const empty = { name, count: 0, online: 0, offline: 0, fault: 0, fresh: 0 };
      const entry = this.regionStats.get(this.regionKey(this.current.level, name));
      return entry || empty;
    },

    metricOf(stats) {
      if (!stats) return 0;
      if (this.colorMode === 'fault') {
        if (!stats.count) return 0;
        return Math.round((stats.fault / stats.count) * 1000) / 10;
      }
      if (this.colorMode === 'new') return stats.fresh || 0;
      return stats.count || 0;
    },

    formatMetric(value) {
      const n = Number(value) || 0;
      if (this.colorMode === 'fault') {
        const text = Math.abs(n - Math.round(n)) < 0.05 ? String(Math.round(n)) : n.toFixed(1);
        return `${text}%`;
      }
      return String(Math.round(n));
    },

    formatTooltip(params) {
      if (!params || !params.name) return '';
      const stats = this.statsFor(params.name);
      const rate = stats.count ? ((stats.online / stats.count) * 100).toFixed(1) : '0.0';
      const extra = this.colorMode === 'fault'
        ? `${this.$t('deviceGeo.legendFault')}：<b>${this.formatMetric(this.metricOf(stats))}</b><br/>`
        : this.colorMode === 'new'
          ? `${this.$t('deviceGeo.legendNew')}：<b>${stats.fresh}</b><br/>`
          : '';
      return `<div style="font-weight:600;margin-bottom:6px">${params.name}</div>
        <div style="font-size:12px;line-height:1.8">
          ${extra}
          ${this.$t('deviceGeo.deviceCount')}：<b>${stats.count}</b><br/>
          ${this.$t('deviceGeo.tooltipOnline')}：<span style="color:#10B981">${stats.online}</span><br/>
          ${this.$t('deviceGeo.tooltipOffline')}：<span style="color:#9CA3AF">${stats.offline}</span><br/>
          ${this.$t('deviceGeo.tooltipFault')}：<span style="color:#EF4444">${stats.fault}</span><br/>
          ${this.$t('deviceGeo.tooltipRate')}：<b>${rate}%</b>
        </div>`;
    },

    render() {
      if (!this.chart || !this.features.length) return;
      const level = this.current.level;
      const palette = this.palette;
      const css = getComputedStyle(document.documentElement);
      const cssPrimary = (css.getPropertyValue('--sys-primary') || '#eb6800').trim();
      const primary = this.fill ? palette.dark : cssPrimary;
      const data = this.features.map((f) => {
        const stats = this.statsFor(f.name);
        return {
          name: f.name,
          value: this.metricOf(stats),
          selected: !!this.value[level] && isSameName(level, f.name, this.value[level]),
        };
      });
      const maxValue = Math.max(1, ...data.map((d) => d.value || 0));
      this.chart.setOption(
        {
          backgroundColor: 'transparent',
          tooltip: {
            trigger: 'item',
            appendToBody: true,
            backgroundColor: 'rgba(255, 255, 255, 0.96)',
            borderColor: '#F3E8D7',
            textStyle: { color: '#1F2937', fontSize: 12 },
            padding: [10, 14],
            formatter: (p) => this.formatTooltip(p),
          },
          visualMap: {
            show: !this.fill,
            min: 0,
            max: maxValue,
            left: 12,
            bottom: 12,
            itemWidth: 12,
            itemHeight: 90,
            text: [this.formatMetric(maxValue), this.formatMetric(0)],
            calculable: false,
            inRange: {
              color: this.fill ? [palette.light, palette.dark] : ['#fdf1e6', '#f7c69e', primary],
            },
            textStyle: { color: '#8a93b8', fontSize: 11 },
          },
          series: [
            {
              type: 'map',
              map: `geo-${this.current.code}`,
              // 默认情况下地图只占画布的约 75% 并按 0.75 压扁，占满模式下要让地图铺满画布
              ...(this.fill
                ? { layoutCenter: this.layoutCenter, layoutSize: this.layoutSize, aspectScale: 0.85 }
                : {}),
              // 各层级都允许拖动；只开拖动不开滚轮缩放，避免影响页面滚动。
              // center 每次显式复位，否则上一级拖过的位置会带到下一级地图。zoom 保留用户按钮缩放。
              roam: 'move',
              center: null,
              zoom: this.viewZoom,
              selectedMode: 'single',
              // 全国、省、市、区县各层级都显示名称（实测全部显示时密集区域会有少量重叠，
              // 开启自动隐藏重叠会在全国层级隐藏约 4 个省，因此不开，重叠处可拖动查看）。
              // 白色描边保证压在深色填充和相邻文字上仍然可读
              label: {
                show: true,
                fontSize: 10,
                color: '#1F2937',
                textBorderColor: '#ffffff',
                textBorderWidth: 2,
              },
              itemStyle: {
                areaColor: this.fill ? palette.area : '#f6f7fb',
                borderColor: '#ffffff',
                borderWidth: 1,
              },
              emphasis: this.fill
                ? {
                  label: { color: '#ffffff', textBorderColor: primary },
                  itemStyle: { areaColor: primary },
                }
                : {
                  label: { color: '#2c3354' },
                  itemStyle: { areaColor: '#f3a161' },
                },
              select: {
                // 选中区域的文字是白色，必须把描边改成选中底色，否则继承基础的白色描边会变成白字白边看不见
                label: { color: '#ffffff', textBorderColor: primary },
                itemStyle: { areaColor: primary },
              },
              data,
            },
          ],
        },
        true,
      );
      this.$emit('view-change', {
        level,
        ranks: this.rankList,
      });
    },
  },
};
</script>

<style lang="scss" scoped>
.device-geo-map {
  margin-bottom: 14px;
  padding: 12px 16px;
  border: 1px solid #f3f1f1;
  border-radius: 8px;
  background: #fff;
}

.map-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
  gap: 12px;
  flex-wrap: wrap;
}

.map-title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.title-text {
  font-size: 15px;
  font-weight: 500;
  color: #2c3354;
}

.total-chip,
.unlocated-chip {
  padding: 1px 8px;
  font-size: 12px;
  border-radius: 10px;
}

.total-chip {
  color: var(--sys-primary);
  background: var(--sys-primary-bg-soft, #fdf1e6);
}

.unlocated-chip {
  color: #8a93b8;
  background: #f3f4f9;
  cursor: help;
}

.map-crumbs {
  display: flex;
  align-items: center;
  font-size: 12px;
  color: #8a93b8;
}

.crumb {
  cursor: pointer;

  &:hover {
    color: var(--sys-primary);
  }

  &.active {
    color: #2c3354;
    font-weight: 500;
  }
}

.crumb-sep {
  margin: 0 4px;
  font-size: 10px;
}

.reset-btn {
  margin-left: 10px;
  color: var(--sys-primary);
}

.map-body {
  display: flex;
  gap: 12px;
  min-height: 0;
}

.map-stage {
  position: relative;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.map-canvas {
  flex: 1;
  min-width: 0;
  height: 280px;
}

.map-head.is-board {
  margin-bottom: 8px;

  .crumb {
    font-size: 14px;
    color: #6b7280;
  }

  .crumb-root:not(.active) {
    color: #ff7d00;
    font-weight: 500;
  }

  .crumb.active {
    color: #1f2937;
  }
}

.unlocated-inline {
  margin-left: 10px;
  padding: 1px 8px;
  font-size: 12px;
  color: #9ca3af;
  background: #f3f4f6;
  border-radius: 10px;
  cursor: help;
}

.zoom-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.zoom-btn {
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid #f3e8d7;
  border-radius: 6px;
  background: #fff;
  color: #6b7280;
  cursor: pointer;

  &:hover {
    background: #fff7ed;
    color: #ff7d00;
  }
}

.map-legend {
  position: absolute;
  left: 56px;
  bottom: 16px;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  pointer-events: none;
}

.legend-label {
  font-size: 12px;
  color: #6b7280;
}

.legend-track {
  position: relative;
  width: 12px;
  height: 96px;

  i {
    display: block;
    width: 100%;
    height: 100%;
    border-radius: 2px;
  }
}

.legend-scale {
  position: absolute;
  left: -36px;
  top: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  width: 32px;
  height: 100%;
  font-size: 10px;
  color: #9ca3af;
  text-align: right;
}

.map-overlay {
  position: absolute;
  top: 8px;
  right: 12px;
  z-index: 2;
  width: 188px;
}

.overlay-title {
  margin: 0 0 8px;
  font-size: 12px;
  color: #6b7280;
}

.overlay-row {
  display: flex;
  align-items: center;
  width: 100%;
  margin: 0 0 8px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  text-align: left;
}

.overlay-name {
  width: 64px;
  overflow: hidden;
  font-size: 12px;
  color: #6b7280;
  text-overflow: ellipsis;
  white-space: nowrap;

  &.current {
    color: #ff7d00;
    font-weight: 500;
  }
}

.overlay-bar {
  flex: 1;
  height: 6px;
  margin: 0 8px;
  overflow: hidden;
  background: #ffedd5;
  border-radius: 999px;

  i {
    display: block;
    height: 100%;
    background: #ff7d00;
    border-radius: 999px;
  }
}

.overlay-count {
  width: 24px;
  font-size: 12px;
  color: #1f2937;
  text-align: right;
}

// 占满模式：组件撑满父容器，地图占据标题栏之外的全部高度
.device-geo-map.is-fill {
  display: flex;
  flex: 1;
  flex-direction: column;
  width: 100%;
  height: 100%;
  min-height: 0;
  margin-bottom: 0;
  padding: 0;
  border: none;
  background: transparent;

  .map-body {
    flex: 1;
    min-height: 0;
  }

  .map-stage {
    overflow: hidden;
    background: #fffbf5;
    border-radius: 12px;
  }

  .map-canvas {
    position: absolute;
    inset: 0;
    height: auto;
    min-height: 0;
  }
}

.map-side {
  width: 220px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
}

.side-title {
  margin-bottom: 6px;
  font-size: 12px;
  color: #8a93b8;
}

.rank-list {
  margin: 0;
  padding: 0;
  list-style: none;
  max-height: 250px;
  overflow-y: auto;
}

.rank-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px;
  font-size: 12px;
  color: #2c3354;
  border-radius: 4px;
  cursor: pointer;

  &:hover {
    background: #f6f7fb;
  }

  &.selected {
    background: var(--sys-primary-bg-soft, #fdf1e6);
  }
}

.rank-name {
  width: 64px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-bar {
  flex: 1;
  height: 6px;
  background: #f3f4f9;
  border-radius: 3px;

  i {
    display: block;
    height: 100%;
    border-radius: 3px;
    background: var(--sys-primary);
  }
}

.rank-count {
  width: 28px;
  text-align: right;
  color: #8a93b8;
}

.rank-empty {
  margin-top: 40px;
  text-align: center;
  font-size: 12px;
  color: #b4bad2;
}

.map-error {
  margin-top: 6px;
  font-size: 12px;
  color: #e8554e;
}
</style>
