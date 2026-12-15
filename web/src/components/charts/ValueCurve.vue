<script setup lang="ts">
/** The item's value from its purchase to the end of its life, with today marked (DESIGN.md: depreciation curve). */
import VChart from "vue-echarts";
import { computed } from "vue";
import { SVG, tooltipStyle, useChartColors } from "@/lib/charts";
import { formatIsoDate } from "@/lib/extraction";
import { money } from "@/lib/items";

const props = defineProps<{
  points: { on: string; value: number }[];
  today: string;
  value: number;
  currency: string;
}>();

const colors = useChartColors();
const option = computed(() => {
  const c = colors.value;
  return {
    animationDuration: 220,
    grid: { left: 8, right: 16, top: 32, bottom: 4, containLabel: true },
    tooltip: {
      ...tooltipStyle(c),
      trigger: "axis",
      axisPointer: { lineStyle: { color: c.muted } },
      formatter: (params: { value: [string, number] }[]) => {
        const point = params[0]?.value;
        return point
          ? `${formatIsoDate(point[0])}<br><b>${money(point[1], props.currency)}</b>`
          : "";
      },
    },
    xAxis: {
      type: "time",
      axisLine: { lineStyle: { color: c.border } },
      axisTick: { show: false },
      splitLine: { show: false },
      axisLabel: {
        color: c.muted,
        fontFamily: "Manrope, sans-serif",
        fontSize: 12,
        hideOverlap: true,
      },
    },
    yAxis: {
      type: "value",
      min: 0,
      splitLine: { lineStyle: { color: c.border, type: "dashed" } },
      axisLabel: {
        color: c.muted,
        fontFamily: "IBM Plex Mono, monospace",
        fontSize: 11,
        formatter: (v: number) =>
          new Intl.NumberFormat(undefined, { notation: "compact" }).format(v),
      },
    },
    series: [
      {
        type: "line",
        showSymbol: false,
        smooth: false,
        lineStyle: { color: c.steel, width: 2 },
        areaStyle: { color: c.steel, opacity: 0.12 },
        data: props.points.map((p) => [p.on, p.value]),
        markLine: {
          symbol: "none",
          silent: true,
          lineStyle: { color: c.primary, type: "solid", width: 1.5 },
          label: {
            formatter: `Today ${money(props.value, props.currency, true)}`,
            color: c.primary,
            fontFamily: "Manrope, sans-serif",
            fontWeight: 600,
            position: "end",
          },
          data: [{ xAxis: props.today }],
        },
      },
    ],
  };
});
</script>

<template>
  <figure>
    <!-- the height sits on a wrapper: vue-echarts styles its element unlayered, over Tailwind utilities -->
    <div class="h-64">
      <VChart :option="option" :init-options="SVG" autoresize aria-hidden="true" />
    </div>
    <figcaption class="sr-only">
      Value over time: {{ money(points[0]?.value ?? 0, currency) }} when bought,
      {{ money(value, currency) }} today, {{ money(points.at(-1)?.value ?? 0, currency) }} on
      {{ formatIsoDate(points.at(-1)?.on) }}.
    </figcaption>
  </figure>
</template>
