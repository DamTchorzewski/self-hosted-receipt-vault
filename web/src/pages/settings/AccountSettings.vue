<script setup lang="ts">
import { ref } from "vue";
import { problemMessage } from "@/api/client";
import { useChangePassword, useRename, type Me } from "@/api/account";
import SettingsSection from "@/components/SettingsSection.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";

const props = defineProps<{ me: Me }>();
const rename = useRename();
const changePassword = useChangePassword();

const displayName = ref(props.me.displayName);
const current = ref("");
const replacement = ref("");
const saved = ref<"name" | "password" | null>(null);

async function saveName() {
  saved.value = null;
  await rename.mutateAsync(displayName.value);
  saved.value = "name";
}

async function savePassword() {
  saved.value = null;
  await changePassword.mutateAsync({
    current: props.me.hasPassword ? current.value : undefined,
    password: replacement.value,
  });
  current.value = "";
  replacement.value = "";
  saved.value = "password";
}
</script>

<template>
  <SettingsSection id="account" title="Account" :lead="`Signed in as ${me.email}.`">
    <form
      class="grid gap-4 sm:grid-cols-[1fr_auto] sm:items-end"
      @submit.prevent="saveName().catch(() => {})"
    >
      <TextField v-model="displayName" label="Your name" autocomplete="name" :maxlength="100" />
      <Button type="submit" variant="secondary" :busy="rename.isPending.value"
        >Save the name</Button
      >
      <FormError
        class="sm:col-span-2"
        :message="rename.error.value ? problemMessage(rename.error.value) : null"
      />
    </form>

    <form class="mt-8 grid gap-4" @submit.prevent="savePassword().catch(() => {})">
      <h3 class="text-[0.9375rem] font-semibold">
        {{ me.hasPassword ? "Change the password" : "Set a password" }}
      </h3>
      <p v-if="!me.hasPassword" class="-mt-2 text-sm text-ink-soft">
        You sign in with single sign-on. A password lets you sign in without it too.
      </p>
      <TextField
        v-if="me.hasPassword"
        v-model="current"
        label="Current password"
        type="password"
        autocomplete="current-password"
      />
      <TextField
        v-model="replacement"
        label="New password"
        type="password"
        autocomplete="new-password"
        :minlength="10"
        hint="At least 10 characters."
      />
      <FormError
        :message="changePassword.error.value ? problemMessage(changePassword.error.value) : null"
      />
      <div class="flex items-center gap-4">
        <Button type="submit" variant="secondary" :busy="changePassword.isPending.value"
          >Save the password</Button
        >
      </div>
    </form>
    <p v-if="saved" role="status" class="mt-4 text-sm font-semibold text-ledger-green">
      {{ saved === "name" ? "The name is saved." : "The password is changed." }}
    </p>
  </SettingsSection>
</template>
