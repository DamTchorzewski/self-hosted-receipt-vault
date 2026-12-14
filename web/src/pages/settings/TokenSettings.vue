<script setup lang="ts">
import { ref } from "vue";
import { problemMessage } from "@/api/client";
import { useCreateToken, useRevokeToken, useTokens } from "@/api/spaces";
import SettingsSection from "@/components/SettingsSection.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";

const tokens = useTokens();
const create = useCreateToken();
const revoke = useRevokeToken();
const name = ref("");
const secret = ref<string | null>(null);

const date = (iso: string | undefined) =>
  iso ? new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(iso)) : "never";

async function add() {
  const created = await create.mutateAsync({ name: name.value });
  secret.value = created.secret;
  name.value = "";
}
</script>

<template>
  <SettingsSection
    id="tokens"
    title="API tokens"
    lead="For scripts and other apps: send one as Authorization: Bearer. It acts as you."
  >
    <FormError
      :message="
        (create.error.value ?? revoke.error.value)
          ? problemMessage(create.error.value ?? revoke.error.value)
          : null
      "
      class="mb-4"
    />
    <form
      class="grid gap-4 sm:grid-cols-[1fr_auto] sm:items-end"
      @submit.prevent="add().catch(() => {})"
    >
      <TextField
        v-model="name"
        label="Token name"
        hint="What uses it, e.g. “backup script”."
        :maxlength="100"
      />
      <Button type="submit" variant="secondary" :busy="create.isPending.value" class="sm:mb-7"
        >Create a token</Button
      >
    </form>
    <div v-if="secret" class="mt-2 grid gap-2 rounded-control bg-manila-wash p-3" role="status">
      <p class="text-sm font-semibold text-manila-ink">
        Copy the token now: it is not shown again.
      </p>
      <code class="break-all font-mono text-sm">{{ secret }}</code>
    </div>
    <ul v-if="tokens.data.value?.length" class="mt-6 divide-y divide-rule border-y border-rule">
      <li
        v-for="token in tokens.data.value"
        :key="token.id"
        class="flex flex-wrap items-center justify-between gap-3 py-3 text-sm"
      >
        <div>
          <p class="font-semibold">{{ token.name }}</p>
          <p class="figures text-ink-soft">
            <span class="font-mono">{{ token.prefix }}…</span> · last used
            {{ date(token.lastUsedAt) }}
          </p>
        </div>
        <Button
          variant="quiet"
          :aria-label="`Revoke ${token.name}`"
          @click="revoke.mutateAsync(token.id).catch(() => {})"
          >Revoke</Button
        >
      </li>
    </ul>
  </SettingsSection>
</template>
