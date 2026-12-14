<script setup lang="ts">
import { computed } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { problemMessage } from "@/api/client";
import { useAcceptInvitation, useInvitation, useMe } from "@/api/account";
import CatalogueCard from "@/components/CatalogueCard.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import { ROLE_HINTS, ROLE_LABELS, selectSpace } from "@/lib/space";

const route = useRoute();
const router = useRouter();
const token = computed(() => String(route.params.token));
const invitation = useInvitation(() => token.value);
const me = useMe();
const accept = useAcceptInvitation();

const expires = computed(() =>
  invitation.data.value
    ? new Intl.DateTimeFormat(undefined, { dateStyle: "long" }).format(
        new Date(invitation.data.value.expiresAt),
      )
    : "",
);

async function join() {
  const space = await accept.mutateAsync(token.value);
  selectSpace(space.id);
  await router.replace("/");
}
</script>

<template>
  <CatalogueCard
    v-if="invitation.data.value"
    title="An invitation"
    number="003"
    :intro="`${invitation.data.value.invitedBy} invited you to the space “${invitation.data.value.spaceName}”.`"
  >
    <dl class="grid grid-cols-[auto_1fr] gap-x-6 gap-y-2 text-[0.9375rem]">
      <dt class="text-ink-soft">Role</dt>
      <dd>
        <span class="font-semibold">{{ ROLE_LABELS[invitation.data.value.role] }}</span>
        <span class="text-ink-soft"> – {{ ROLE_HINTS[invitation.data.value.role] }}</span>
      </dd>
      <dt class="text-ink-soft">Valid until</dt>
      <dd class="figures">{{ expires }}</dd>
    </dl>
    <div class="mt-6 grid gap-3">
      <FormError :message="accept.error.value ? problemMessage(accept.error.value) : null" />
      <template v-if="me.data.value">
        <Button :busy="accept.isPending.value" class="w-full" @click="join().catch(() => {})">
          Join as {{ me.data.value.displayName }}
        </Button>
      </template>
      <template v-else-if="me.isFetched.value">
        <RouterLink
          :to="`/sign-up?invitation=${token}`"
          class="inline-flex min-h-10 items-center justify-center rounded-control bg-carbon px-4 text-[0.9375rem] font-semibold text-paper hover:bg-carbon-bright dark:text-board"
          >Create an account</RouterLink
        >
        <RouterLink
          :to="{ path: '/sign-in', query: { next: `/invite/${token}` } }"
          class="inline-flex min-h-10 items-center justify-center rounded-control px-4 text-[0.9375rem] font-semibold text-ink shadow-[inset_0_0_0_1px_var(--color-board-edge)] hover:bg-board/60"
          >I have an account</RouterLink
        >
      </template>
    </div>
  </CatalogueCard>
  <CatalogueCard
    v-else-if="invitation.isFetched.value"
    title="This link does not work"
    number="003"
    intro="It was used already, has expired, or was withdrawn. Ask the person who invited you for a new one."
  >
    <RouterLink
      to="/sign-in"
      class="font-semibold text-carbon underline underline-offset-4 hover:text-carbon-bright"
      >Go to sign-in</RouterLink
    >
  </CatalogueCard>
</template>
