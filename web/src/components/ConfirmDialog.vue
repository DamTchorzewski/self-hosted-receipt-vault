<script setup lang="ts">
/** Asks before something that cannot be undone; the action's name is on the button. */
import {
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogOverlay,
  AlertDialogPortal,
  AlertDialogRoot,
  AlertDialogTitle,
} from "reka-ui";

const open = defineModel<boolean>("open", { required: true });
defineProps<{ title: string; description: string; action: string }>();
const emit = defineEmits<{ confirm: [] }>();
</script>

<template>
  <AlertDialogRoot v-model:open="open">
    <AlertDialogPortal>
      <AlertDialogOverlay class="fixed inset-0 z-50 bg-black/55" />
      <AlertDialogContent
        class="fixed left-1/2 top-1/2 z-50 w-[min(28rem,calc(100vw-2rem))] -translate-x-1/2 -translate-y-1/2 rounded-panel border border-border bg-surface p-6 text-text"
      >
        <AlertDialogTitle class="text-lg font-bold">{{ title }}</AlertDialogTitle>
        <AlertDialogDescription class="mt-2 text-[0.9375rem] text-muted">{{
          description
        }}</AlertDialogDescription>
        <div class="mt-6 flex justify-end gap-3">
          <AlertDialogCancel
            class="inline-flex min-h-10 items-center rounded-control border border-border-strong bg-surface px-4 text-[0.9375rem] font-semibold hover:bg-raised"
            >Keep it</AlertDialogCancel
          >
          <AlertDialogAction
            class="inline-flex min-h-10 items-center rounded-control border border-danger bg-surface px-4 text-[0.9375rem] font-semibold text-danger hover:bg-danger-wash"
            @click="emit('confirm')"
            >{{ action }}</AlertDialogAction
          >
        </div>
      </AlertDialogContent>
    </AlertDialogPortal>
  </AlertDialogRoot>
</template>
