<script setup lang="ts">
/** A section that has no content yet: its title, what it is for, and an empty state with the section's icon. */
import { computed } from "vue";
import { useRoute } from "vue-router";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import { NAVIGATION } from "@/lib/navigation";

defineProps<{ title: string; lead: string; emptyTitle: string; emptyBody: string }>();
const route = useRoute();
const icon = computed(() => NAVIGATION.find((entry) => entry.name === route.name)?.icon);
</script>

<template>
  <PageHeader :title="title" :lead="lead" />
  <EmptyState :title="emptyTitle" :body="emptyBody" :icon="icon" />
</template>
