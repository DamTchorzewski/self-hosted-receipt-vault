<script setup lang="ts">
import { computed } from "vue";
import { useMe } from "@/api/account";
import PageHeader from "@/components/PageHeader.vue";
import { useCurrentSpace } from "@/lib/space";
import AccountSettings from "./AccountSettings.vue";
import MembersSettings from "./MembersSettings.vue";
import SpaceSettings from "./SpaceSettings.vue";
import TokenSettings from "./TokenSettings.vue";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const owner = computed(() => space.value?.role === "OWNER");
</script>

<template>
  <PageHeader
    title="Settings"
    lead="Your account, your spaces and who can see them, and tokens for scripts."
  />
  <div v-if="me.data.value" class="grid gap-5">
    <AccountSettings :me="me.data.value" />
    <SpaceSettings v-if="space" :space="space" :owner="owner" />
    <MembersSettings v-if="space" :space="space" :owner="owner" :me="me.data.value" />
    <TokenSettings />
  </div>
</template>
