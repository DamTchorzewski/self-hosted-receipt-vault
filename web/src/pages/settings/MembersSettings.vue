<script setup lang="ts">
import { computed, ref } from "vue";
import { problemMessage } from "@/api/client";
import type { Me, Role, SpaceView } from "@/api/account";
import {
  useChangeRole,
  useInvitations,
  useInvite,
  useMembers,
  useRemoveMember,
  useWithdrawInvitation,
} from "@/api/spaces";
import SettingsSection from "@/components/SettingsSection.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import { ROLE_HINTS, ROLE_LABELS } from "@/lib/space";

const props = defineProps<{ space: SpaceView; owner: boolean; me: Me }>();
const spaceId = computed(() => props.space.id);
const members = useMembers(spaceId);
const invitations = useInvitations(spaceId, () => props.owner);
const invite = useInvite();
const changeRole = useChangeRole();
const removeMember = useRemoveMember();
const withdraw = useWithdrawInvitation();

const ROLES: Role[] = ["VIEWER", "EDITOR", "OWNER"];
const roleOptions = ROLES.map((role) => ({ value: role, label: ROLE_LABELS[role] }));
const inviteRole = ref<Role>("EDITOR");
const link = ref<string | null>(null);
const copied = ref(false);

const date = (iso: string) =>
  new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(iso));

async function createLink() {
  copied.value = false;
  const created = await invite.mutateAsync({ spaceId: props.space.id, role: inviteRole.value });
  link.value = `${window.location.origin}/invite/${created.token}`;
}

async function copy() {
  if (!link.value) return;
  await navigator.clipboard.writeText(link.value);
  copied.value = true;
}

const error = () =>
  [invite, changeRole, removeMember, withdraw].map((m) => m.error.value).find((e) => e) ?? null;
</script>

<template>
  <SettingsSection
    id="members"
    title="Members"
    :lead="owner ? 'Who sees this space, and what each of them may do.' : 'Who sees this space.'"
  >
    <FormError :message="error() ? problemMessage(error()) : null" class="mb-4" />
    <ul class="divide-y divide-rule border-y border-rule">
      <li
        v-for="member in members.data.value ?? []"
        :key="member.userId"
        class="flex flex-wrap items-center justify-between gap-3 py-3"
      >
        <div class="min-w-0">
          <p class="truncate font-semibold">
            {{ member.displayName }}
            <span v-if="member.userId === me.id" class="font-normal text-ink-soft">(you)</span>
          </p>
          <p class="truncate text-sm text-ink-soft">{{ member.email }}</p>
        </div>
        <div v-if="owner && member.userId !== me.id" class="flex items-center gap-2">
          <SelectField
            :model-value="member.role"
            :label="`Role of ${member.displayName}`"
            hide-label
            :options="roleOptions"
            @update:model-value="
              (role: Role) =>
                changeRole
                  .mutateAsync({ spaceId: space.id, userId: member.userId, role })
                  .catch(() => {})
            "
          />
          <Button
            variant="quiet"
            :aria-label="`Remove ${member.displayName}`"
            @click="
              removeMember.mutateAsync({ spaceId: space.id, userId: member.userId }).catch(() => {})
            "
            >Remove</Button
          >
        </div>
        <span v-else class="text-sm font-semibold text-ink-soft">{{
          ROLE_LABELS[member.role]
        }}</span>
      </li>
    </ul>

    <template v-if="owner">
      <h3 class="mt-8 text-[0.9375rem] font-semibold">Invite someone</h3>
      <p class="mt-1 text-sm text-ink-soft">
        A link for one person, valid for 7 days. Send it any way you like; it is shown only once.
      </p>
      <form
        class="mt-4 flex flex-wrap items-end gap-3"
        @submit.prevent="createLink().catch(() => {})"
      >
        <SelectField v-model="inviteRole" label="Role" :options="roleOptions" />
        <Button type="submit" :busy="invite.isPending.value">Create a link</Button>
      </form>
      <p class="mt-2 text-sm text-ink-soft">
        {{ ROLE_LABELS[inviteRole] }} {{ ROLE_HINTS[inviteRole] }}.
      </p>
      <div v-if="link" class="mt-4 grid gap-2 rounded-control bg-carbon-wash p-3">
        <label for="invite-link" class="text-sm font-semibold">Invitation link</label>
        <div class="flex gap-2">
          <input
            id="invite-link"
            :value="link"
            readonly
            class="min-h-10 min-w-0 flex-1 rounded-control border border-board-edge bg-paper px-2 font-mono text-sm"
            @focus="($event.target as HTMLInputElement).select()"
          />
          <Button variant="secondary" @click="copy().catch(() => {})">{{
            copied ? "Copied" : "Copy"
          }}</Button>
        </div>
      </div>

      <ul v-if="invitations.data.value?.length" class="mt-6 grid gap-2">
        <li
          v-for="open in invitations.data.value"
          :key="open.id"
          class="flex flex-wrap items-center justify-between gap-2 text-sm"
        >
          <span
            >Open link · {{ ROLE_LABELS[open.role] }} ·
            <span class="figures">until {{ date(open.expiresAt) }}</span></span
          >
          <Button
            variant="quiet"
            @click="
              withdraw.mutateAsync({ spaceId: space.id, invitationId: open.id }).catch(() => {})
            "
            >Withdraw</Button
          >
        </li>
      </ul>
    </template>
  </SettingsSection>
</template>
