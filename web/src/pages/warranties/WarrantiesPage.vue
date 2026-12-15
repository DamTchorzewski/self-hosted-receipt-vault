<script setup lang="ts">
/**
 * Warranties and dates (DESIGN.md): a countdown list with progress bars and days left, grouped by where each stands,
 * and a month calendar of the days things end or are due. Adding and changing happen in place.
 */
import {
  CalendarCheck,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  List,
  Pencil,
  Plus,
  ShieldCheck,
  Trash2,
} from "lucide-vue-next";
import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { problemMessage } from "@/api/client";
import {
  useCoverages,
  useDeleteCoverage,
  useMarkDone,
  type Coverage,
  type CoverageKind,
  type CoverageState,
} from "@/api/warranties";
import ConfirmDialog from "@/components/ConfirmDialog.vue";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import CoverageForm from "@/components/warranties/CoverageForm.vue";
import CoverageRow from "@/components/warranties/CoverageRow.vue";
import { useCurrentSpace } from "@/lib/space";
import {
  COVERAGE_KIND_LABELS,
  COVERAGE_KIND_OPTIONS,
  COVERAGE_STATE_LABELS,
  isoDay,
  monthGrid,
} from "@/lib/warranties";

const route = useRoute();
const router = useRouter();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");

const kind = ref<CoverageKind | "">("");
const view = computed<"list" | "calendar">(() =>
  route.query.view === "calendar" ? "calendar" : "list",
);
const setView = (next: "list" | "calendar") =>
  router.replace({ query: { ...route.query, view: next === "list" ? undefined : next } });

const filter = computed(() => ({ kind: kind.value || undefined }));
const coverages = useCoverages(spaceId, filter);
const all = computed(() => coverages.data.value?.coverages ?? []);

const ORDER: CoverageState[] = ["ENDING", "ACTIVE", "UPCOMING", "EXPIRED"];
const groups = computed(() =>
  ORDER.map((state) => ({ state, coverages: all.value.filter((c) => c.state === state) })).filter(
    (g) => g.coverages.length,
  ),
);

// --- editing ---

const editing = ref<Coverage | null>(null);
const adding = ref(false);
const done = useMarkDone(spaceId);
const remove = useDeleteCoverage(spaceId);
const deleting = ref<Coverage | null>(null);
let toDelete: Coverage | null = null;
const actionError = ref("");

function startAdding(): void {
  editing.value = null;
  adding.value = true;
}
function startEditing(coverage: Coverage): void {
  adding.value = false;
  editing.value = coverage;
}
function closeForm(): void {
  adding.value = false;
  editing.value = null;
}
function askToDelete(coverage: Coverage): void {
  toDelete = coverage;
  deleting.value = coverage;
}
async function run(action: () => Promise<unknown>): Promise<void> {
  actionError.value = "";
  try {
    await action();
  } catch (e) {
    actionError.value = problemMessage(e);
  }
}

// --- calendar ---

const now = new Date();
const shown = ref({ year: now.getFullYear(), month: now.getMonth() });
const todayIso = isoDay(now);
const monthName = computed(() =>
  new Intl.DateTimeFormat(undefined, { month: "long", year: "numeric" }).format(
    new Date(shown.value.year, shown.value.month, 1),
  ),
);
const weeks = computed(() => monthGrid(shown.value.year, shown.value.month));
const weekdays = computed(() => {
  const format = new Intl.DateTimeFormat(undefined, { weekday: "short" });
  return [0, 1, 2, 3, 4, 5, 6].map((i) => format.format(new Date(2026, 0, 5 + i)));
});
const endingOn = computed(() => {
  const map = new Map<string, Coverage[]>();
  for (const c of all.value) map.set(c.endsOn, [...(map.get(c.endsOn) ?? []), c]);
  return map;
});
const selectedDay = ref<string | null>(null);
const inMonth = computed(() => {
  const prefix = `${shown.value.year}-${String(shown.value.month + 1).padStart(2, "0")}`;
  return all.value.filter((c) => c.endsOn.startsWith(prefix));
});
const listed = computed(() =>
  selectedDay.value ? (endingOn.value.get(selectedDay.value) ?? []) : inMonth.value,
);
function move(by: number): void {
  const d = new Date(shown.value.year, shown.value.month + by, 1);
  shown.value = { year: d.getFullYear(), month: d.getMonth() };
  selectedDay.value = null;
}
const dayLabel = (iso: string) =>
  new Intl.DateTimeFormat(undefined, { dateStyle: "full" }).format(new Date(`${iso}T12:00:00`));
const MARK = {
  ENDING: "bg-warning",
  ACTIVE: "bg-success",
  UPCOMING: "bg-steel",
  EXPIRED: "bg-danger",
} as const;
</script>

<template>
  <PageHeader
    title="Warranties"
    lead="Warranty, statutory warranty, insurance, inspection and service dates, and how long each has left."
  >
    <template #actions>
      <Button v-if="canEdit && !adding" @click="startAdding">
        <Plus class="size-[1.125rem]" aria-hidden="true" />
        Add a date
      </Button>
    </template>
  </PageHeader>

  <CoverageForm
    v-if="adding && spaceId"
    class="mb-6"
    :space-id="spaceId"
    @saved="closeForm"
    @cancel="closeForm"
  />

  <div class="mb-5 flex flex-wrap items-end justify-between gap-3">
    <SelectField
      v-model="kind"
      label="Kind"
      hide-label
      :options="[{ value: '', label: 'All kinds' }, ...COVERAGE_KIND_OPTIONS]"
    />
    <div
      class="inline-flex rounded-control border border-border p-0.5"
      role="group"
      aria-label="View"
    >
      <button
        type="button"
        class="inline-flex h-9 items-center gap-1.5 rounded-[0.375rem] px-3 text-sm font-semibold"
        :class="view === 'list' ? 'bg-raised text-text' : 'text-muted hover:text-text'"
        :aria-pressed="view === 'list'"
        @click="setView('list')"
      >
        <List class="size-4" aria-hidden="true" /> Countdown
      </button>
      <button
        type="button"
        class="inline-flex h-9 items-center gap-1.5 rounded-[0.375rem] px-3 text-sm font-semibold"
        :class="view === 'calendar' ? 'bg-raised text-text' : 'text-muted hover:text-text'"
        :aria-pressed="view === 'calendar'"
        @click="setView('calendar')"
      >
        <CalendarDays class="size-4" aria-hidden="true" /> Calendar
      </button>
    </div>
  </div>

  <FormError :message="actionError || null" class="mb-4" />

  <EmptyState
    v-if="coverages.isSuccess.value && !all.length && !adding"
    :title="kind ? `No ${COVERAGE_KIND_LABELS[kind].toLowerCase()} dates` : 'No dates to watch'"
    body="When a confirmed receipt carries a warranty period, its warranty appears here. Add insurance, inspections and service by hand; you are reminded before they pass."
    :icon="ShieldCheck"
  >
    <Button v-if="canEdit" @click="startAdding">
      <Plus class="size-[1.125rem]" aria-hidden="true" /> Add a date
    </Button>
  </EmptyState>

  <!-- the countdown -->
  <div v-else-if="view === 'list'" class="grid gap-8">
    <section v-for="group in groups" :key="group.state" :aria-labelledby="`group-${group.state}`">
      <h2 :id="`group-${group.state}`" class="mb-3 text-lg font-bold">
        {{ COVERAGE_STATE_LABELS[group.state] }}
        <span class="figures text-base font-medium text-muted">{{ group.coverages.length }}</span>
      </h2>
      <ul class="divide-y divide-border rounded-panel border border-border bg-surface">
        <li v-for="coverage in group.coverages" :key="coverage.id" class="p-4">
          <CoverageForm
            v-if="editing?.id === coverage.id && spaceId"
            :space-id="spaceId"
            :coverage="coverage"
            @saved="closeForm"
            @cancel="closeForm"
          />
          <CoverageRow v-else :coverage="coverage" show-item>
            <div v-if="canEdit" class="flex justify-end gap-1">
              <button
                v-if="coverage.repeatMonths"
                type="button"
                class="inline-flex h-9 items-center gap-1.5 rounded-control px-2 text-sm font-semibold text-primary hover:bg-raised"
                @click="run(() => done.mutateAsync(coverage.id))"
              >
                <CalendarCheck class="size-4" aria-hidden="true" /> Done
              </button>
              <button
                type="button"
                class="grid size-9 place-items-center rounded-control text-muted hover:bg-raised hover:text-text"
                :aria-label="`Change ${coverage.title}`"
                @click="startEditing(coverage)"
              >
                <Pencil class="size-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                class="grid size-9 place-items-center rounded-control text-muted hover:bg-raised hover:text-danger"
                :aria-label="`Delete ${coverage.title}`"
                @click="askToDelete(coverage)"
              >
                <Trash2 class="size-4" aria-hidden="true" />
              </button>
            </div>
          </CoverageRow>
        </li>
      </ul>
    </section>
  </div>

  <!-- the calendar -->
  <div v-else class="grid gap-6 xl:grid-cols-[minmax(0,1fr)_22rem]">
    <section
      class="rounded-panel border border-border bg-surface p-4 sm:p-5"
      aria-labelledby="month-title"
    >
      <div class="mb-4 flex items-center justify-between gap-3">
        <h2 id="month-title" class="text-lg font-bold capitalize">{{ monthName }}</h2>
        <div class="flex gap-1">
          <button
            type="button"
            class="grid size-9 place-items-center rounded-control border border-border hover:bg-raised"
            aria-label="Previous month"
            @click="move(-1)"
          >
            <ChevronLeft class="size-4" aria-hidden="true" />
          </button>
          <button
            type="button"
            class="grid size-9 place-items-center rounded-control border border-border hover:bg-raised"
            aria-label="Next month"
            @click="move(1)"
          >
            <ChevronRight class="size-4" aria-hidden="true" />
          </button>
        </div>
      </div>
      <table class="w-full table-fixed border-collapse" :aria-label="`Dates in ${monthName}`">
        <thead>
          <tr>
            <th
              v-for="day in weekdays"
              :key="day"
              scope="col"
              class="pb-2 text-center text-xs font-semibold uppercase tracking-[0.06em] text-muted"
            >
              {{ day }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(week, w) in weeks" :key="w">
            <td v-for="day in week" :key="day.iso" class="p-0.5">
              <button
                type="button"
                class="flex h-14 w-full flex-col items-center justify-start gap-1 rounded-control pt-1.5 text-sm transition-colors sm:h-16"
                :class="[
                  day.inMonth ? 'text-text' : 'text-muted',
                  selectedDay === day.iso
                    ? 'bg-primary-wash ring-1 ring-primary'
                    : 'hover:bg-raised',
                ]"
                :aria-pressed="selectedDay === day.iso"
                :aria-label="`${dayLabel(day.iso)}${endingOn.get(day.iso)?.length ? `: ${endingOn.get(day.iso)?.length} ending or due` : ''}`"
                @click="selectedDay = selectedDay === day.iso ? null : day.iso"
              >
                <span
                  class="figures grid size-7 place-items-center rounded-full"
                  :class="day.iso === todayIso ? 'bg-primary font-bold text-on-primary' : ''"
                  >{{ Number(day.iso.slice(8)) }}</span
                >
                <span v-if="endingOn.get(day.iso)?.length" class="flex gap-0.5" aria-hidden="true">
                  <span
                    v-for="c in endingOn.get(day.iso)?.slice(0, 3)"
                    :key="c.id"
                    class="size-1.5 rounded-full"
                    :class="MARK[c.state]"
                  />
                </span>
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </section>
    <section aria-labelledby="day-title">
      <h2 id="day-title" class="mb-3 text-lg font-bold">
        {{ selectedDay ? dayLabel(selectedDay) : `Ending or due in ${monthName}` }}
      </h2>
      <ul
        v-if="listed.length"
        class="divide-y divide-border rounded-panel border border-border bg-surface"
      >
        <li v-for="coverage in listed" :key="coverage.id" class="p-4">
          <CoverageRow :coverage="coverage" show-item />
        </li>
      </ul>
      <p v-else class="rounded-panel border border-dashed border-border p-5 text-sm text-muted">
        Nothing ends or is due {{ selectedDay ? "on this day" : "this month" }}.
      </p>
    </section>
  </div>

  <ConfirmDialog
    :open="deleting !== null"
    :title="`Delete ${deleting?.title ?? ''}?`"
    description="The date and its reminders go; its item and document stay."
    action="Delete"
    @update:open="(open) => !open && (deleting = null)"
    @confirm="toDelete && run(() => remove.mutateAsync(toDelete!.id))"
  />
</template>
