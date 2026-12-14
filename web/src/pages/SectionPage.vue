<script setup lang="ts">
/** A section that has no content yet: its title, what it is for, and an empty state. */
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";

defineProps<{ title: string; lead: string; emptyTitle: string; emptyBody: string }>();
</script>

<template>
  <PageHeader :title="title" :lead="lead" />
  <EmptyState :title="emptyTitle" :body="emptyBody" />
</template>
