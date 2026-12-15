<script setup lang="ts">
import { useRoute } from "vue-router";
import EntryCard from "@/components/EntryCard.vue";
import Button from "@/components/ui/Button.vue";
import { safeNext } from "@/lib/redirect";

const route = useRoute();
function retry() {
  window.location.assign(safeNext(route.query.next));
}
</script>

<template>
  <EntryCard
    title="The server does not answer"
    intro="OwnLedger's API did not respond. If you run it yourself, check that the app container is up (docker compose ps) and try again."
  >
    <Button class="w-full" @click="retry">Try again</Button>
  </EntryCard>
</template>
