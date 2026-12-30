<template>
  <div ref="el" class="llm-chat-chart"></div>
</template>

<script>
import * as echarts from 'echarts'

export default {
  name: 'LlmChatChart',
  props: {
    chart: {
      type: Object,
      required: true,
    },
  },
  data() {
    return {
      chartInstance: null,
    }
  },
  mounted() {
    this.onResize = () => {
      if (this.chartInstance) this.chartInstance.resize()
    }
    window.addEventListener('resize', this.onResize)
    this.renderChart()
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.onResize)
    if (this.chartInstance) {
      this.chartInstance.dispose()
      this.chartInstance = null
    }
  },
  methods: {
    renderChart() {
      const categories = (this.chart && this.chart.categories) || []
      const series = (this.chart && this.chart.series) || []
      if (!this.$refs.el || categories.length === 0 || series.length === 0) return
      this.chartInstance = echarts.init(this.$refs.el)
      this.chartInstance.setOption({
        title: {
          text: this.chart.title || '',
          left: 12,
          top: 8,
          textStyle: { fontSize: 13, fontWeight: 650, color: '#111827' },
        },
        tooltip: { trigger: 'axis' },
        legend: { type: 'scroll', top: 28, left: 12, right: 12, textStyle: { fontSize: 12 } },
        grid: { left: 52, right: 16, top: 64, bottom: 36 },
        xAxis: {
          type: 'category',
          data: categories,
          axisLabel: { hideOverlap: true, color: '#6b7280', fontSize: 11 },
        },
        yAxis: {
          type: 'value',
          name: this.chart.unit || '',
          nameTextStyle: { color: '#6b7280', fontSize: 11 },
          axisLabel: { color: '#6b7280', fontSize: 11 },
          splitLine: { lineStyle: { color: '#f3f4f6' } },
        },
        series: series.map((item) => ({
          name: item.name || '',
          type: 'line',
          smooth: true,
          showSymbol: categories.length <= 14,
          connectNulls: false,
          data: Array.isArray(item.data) ? item.data : [],
        })),
      })
    },
  },
}
</script>

<style scoped>
.llm-chat-chart {
  width: 100%;
  height: 260px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
}
</style>
