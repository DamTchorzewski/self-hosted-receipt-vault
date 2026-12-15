<script setup lang="ts">
/** Purchase + upgrades + care = what the item has cost, as a waterfall (DESIGN.md), with the figures as a table. */
import VChart from "vue-echarts";
import { computed } from "vue";
import { SVG, tooltipStyle, useChartColors } from "@/lib/charts";
import { money } from "@/lib/items";

const props = defineProps<{
  purchase: number;
  upgrades: number;
  care: number;
  paid: number;
  currency: string;
}>();

const colors = useChartColors();
const steps = computed(() => [
  { label: "Purchase", base: 0, value: props.purchase },
  { label: "Upgrades", base: props.purchase, value: props.upgrades },
  { label: "Care", base: props.purchase + props.upgrades, value: props.care },
  { label: "Paid in all", base: 0, value: props.paid },
]);

const option = computed(() => {
  const c = colors.value;
  const fill = [c.steel, c.series[2], c.series[3], c.primary];
  return {
    animationDuration: 200,
    grid: { left: 8, right: 8, top: 16, bottom: 4, containLabel: true },
    tooltip: {
      ...tooltipStyle(c),
      trigger: "axis",
      axisPointer: { type: "shadow", shadowStyle: { color: "rgba(127,127,127,0.08)" } },
      formatter: (params: { dataIndex: number }[]) => {
        const step = steps.value[params[0]?.dataIndex ?? 0];
        return step ? `${step.label}<br><b>${money(step.value, props.currency)}</b>` : "";
      },
    },
    xAxis: {
      type: "category",
      data: steps.value.map((s) => s.label),
      axisLine: { lineStyle: { color: c.border } },
      axisTick: { show: false },
      axisLabel: { color: c.muted, fontFamily: "Manrope, sans-serif", fontSize: 12, interval: 0 },
    },
    yAxis: {
      type: "value",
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
        type: "bar",
        stack: "waterfall",
        silent: true,
        itemStyle: { color: "transparent" },
        data: steps.value.map((s) => s.base),
      },
      {
        type: "bar",
        stack: "waterfall",
        barMaxWidth: 56,
        data: steps.value.map((s, i) => ({
          value: s.value,
          itemStyle: { color: fill[i], borderRadius: [4, 4, 0, 0] },
        })),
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
    <figcaption class="sr-only">What the item has cost</figcaption>
    <table class="sr-only">
      <tbody>
        <tr v-for="step in steps" :key="step.label">
          <th scope="row">{{ step.label }}</th>
          <td>{{ money(step.value, currency) }}</td>
        </tr>
      </tbody>
    </table>
  </figure>
</template>
