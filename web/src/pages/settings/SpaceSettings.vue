<script setup lang="ts">
import { ref, watch } from "vue";
import { problemMessage } from "@/api/client";
import type { SpaceView } from "@/api/account";
import { useCreateSpace, useDeleteSpace, useLeaveSpace, useUpdateSpace } from "@/api/spaces";
import SettingsSection from "@/components/SettingsSection.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";
import { ROLE_LABELS, selectSpace } from "@/lib/space";

const props = defineProps<{ space: SpaceView; owner: boolean }>();
const update = useUpdateSpace();
const create = useCreateSpace();
const remove = useDeleteSpace();
const leave = useLeaveSpace();

const name = ref(props.space.name);
const currency = ref(props.space.currency);
watch(
  () => props.space,
  (space) => {
    name.value = space.name;
    currency.value = space.currency;
  },
);
const newName = ref("");
const confirmDelete = ref("");

async function save() {
  await update.mutateAsync({
    spaceId: props.space.id,
    name: name.value,
    currency: currency.value.toUpperCase(),
  });
}

async function add() {
  const space = await create.mutateAsync({ name: newName.value, currency: props.space.currency });
  newName.value = "";
  selectSpace(space.id);
}

const error = () =>
  [update, create, remove, leave].map((m) => m.error.value).find((e) => e) ?? null;
</script>

<template>
  <SettingsSection
    id="space"
    title="Space"
    :lead="`Everything you file goes into “${space.name}”. You are its ${ROLE_LABELS[space.role].toLowerCase()}.`"
  >
    <FormError :message="error() ? problemMessage(error()) : null" class="mb-4" />
    <form
      v-if="owner"
      class="grid gap-4 sm:grid-cols-[1fr_7rem_auto] sm:items-end"
      @submit.prevent="save().catch(() => {})"
    >
      <TextField v-model="name" label="Name" :maxlength="100" />
      <TextField v-model="currency" label="Currency" :maxlength="3" hint="ISO code" />
      <Button type="submit" variant="secondary" :busy="update.isPending.value" class="sm:mb-7"
        >Save</Button
      >
    </form>

    <form
      class="mt-6 grid gap-4 sm:grid-cols-[1fr_auto] sm:items-end"
      @submit.prevent="add().catch(() => {})"
    >
      <TextField
        v-model="newName"
        label="New space"
        hint="A separate space for the company, a flat, a parent's things."
        :maxlength="100"
      />
      <Button type="submit" variant="secondary" :busy="create.isPending.value" class="sm:mb-7"
        >Create</Button
      >
    </form>

    <div class="mt-6 rounded-control border border-dashed border-stamp/60 p-4">
      <template v-if="owner">
        <p class="text-sm text-ink-soft">
          Deleting a space deletes every document and item in it, for every member. Type its name to
          confirm.
        </p>
        <div class="mt-3 grid gap-3 sm:grid-cols-[1fr_auto] sm:items-end">
          <TextField v-model="confirmDelete" :label="`Name of the space (${space.name})`" />
          <Button
            variant="danger"
            :disabled="confirmDelete !== space.name"
            :busy="remove.isPending.value"
            @click="remove.mutateAsync(space.id).catch(() => {})"
            >Delete the space</Button
          >
        </div>
      </template>
      <template v-else>
        <p class="text-sm text-ink-soft">Leave the space; an owner can invite you again.</p>
        <Button
          variant="danger"
          class="mt-3"
          :busy="leave.isPending.value"
          @click="leave.mutateAsync(space.id).catch(() => {})"
          >Leave “{{ space.name }}”</Button
        >
      </template>
    </div>
  </SettingsSection>
</template>
