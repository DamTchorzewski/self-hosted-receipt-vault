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
  /** The overview's matrix and the phone: no axes, the value today named "Current valuation" at its point. */
  compact?: boolean;
}>();

const colors = useChartColors();
const option = computed(() => {
  const c = colors.value;
  return {
    animationDuration: 220,
    grid: props.compact
      ? { left: 2, right: 2, top: 44, bottom: 2, containLabel: false }
      : { left: 8, right: 16, top: 32, bottom: 4, containLabel: true },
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
      show: !props.compact,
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
      show: !props.compact,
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
        markPoint: props.compact
          ? {
              symbol: "circle",
              symbolSize: 9,
              silent: true,
              itemStyle: { color: c.primary },
              label: { show: false },
              data: [{ coord: [props.today, props.value] }],
            }
          : undefined,
        markLine: {
          symbol: "none",
          silent: true,
          lineStyle: { color: c.primary, type: props.compact ? "dashed" : "solid", width: 1.5 },
          label: {
            formatter: props.compact
              ? `{t|Current valuation}\n{v|${money(props.value, props.currency, true)}}`
              : `Today ${money(props.value, props.currency, true)}`,
            rich: {
              t: {
                color: c.text,
                fontFamily: "Manrope, sans-serif",
                fontSize: 11,
                fontWeight: 600,
              },
              v: {
                color: c.primary,
                fontFamily: "IBM Plex Mono, monospace",
                fontSize: 12,
                fontWeight: 600,
                lineHeight: 16,
              },
            },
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
    <div :class="compact ? 'h-44' : 'h-64'">
      <VChart :option="option" :init-options="SVG" autoresize aria-hidden="true" />
    </div>
    <div
      v-if="compact && points.length"
      class="mt-1 flex justify-between border-t border-border pt-1.5 text-xs text-muted"
      aria-hidden="true"
    >
      <span>Bought {{ points[0]!.on.slice(0, 4) }}</span>
      <span>{{ points.at(-1)!.on.slice(0, 4) }}</span>
    </div>
    <figcaption class="sr-only">
      Value over time: {{ money(points[0]?.value ?? 0, currency) }} when bought,
      {{ money(value, currency) }} today, {{ money(points.at(-1)?.value ?? 0, currency) }} on
      {{ formatIsoDate(points.at(-1)?.on) }}.
    </figcaption>
  </figure>
</template>
