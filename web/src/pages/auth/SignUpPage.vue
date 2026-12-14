<script setup lang="ts">
import { computed, ref } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { problemMessage } from "@/api/client";
import { useAuthOptions, useInvitation, useSignUp } from "@/api/account";
import CatalogueCard from "@/components/CatalogueCard.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";
import { ROLE_LABELS } from "@/lib/space";

const route = useRoute();
const router = useRouter();
const options = useAuthOptions();
const signUp = useSignUp();

const invitationToken = computed(() =>
  typeof route.query.invitation === "string" ? route.query.invitation : "",
);
const invitation = useInvitation(() => invitationToken.value);

const displayName = ref("");
const email = ref("");
const password = ref("");
const localError = ref<string | null>(null);

const intro = computed(() => {
  const invite = invitation.data.value;
  if (invitationToken.value && invite) {
    return `${invite.invitedBy} invited you to “${invite.spaceName}” as ${ROLE_LABELS[invite.role].toLowerCase()}.`;
  }
  if (options.data.value?.signup === "FIRST_ACCOUNT") {
    return "The first account administers this instance and gets a space to start with.";
  }
  return "An account and a space of your own to start with.";
});

const closed = computed(() => options.data.value?.signup === "INVITE" && !invitationToken.value);

async function submit() {
  localError.value = null;
  if (password.value.length < 10) {
    localError.value = "The password needs at least 10 characters.";
    return;
  }
  await signUp.mutateAsync({
    displayName: displayName.value,
    email: email.value,
    password: password.value,
    invitation: invitationToken.value || undefined,
  });
  await router.replace("/");
}
</script>

<template>
  <CatalogueCard title="Create an account" number="002" :intro="intro">
    <div v-if="closed" class="grid gap-4 text-[0.9375rem] leading-7 text-ink-soft">
      <p>
        New accounts on this instance need an invitation link. Ask a member to invite you from
        Settings → Members.
      </p>
      <RouterLink
        to="/sign-in"
        class="font-semibold text-carbon underline underline-offset-4 hover:text-carbon-bright"
        >Back to sign-in</RouterLink
      >
    </div>
    <form v-else class="grid gap-5" novalidate @submit.prevent="submit().catch(() => {})">
      <FormError
        :message="localError ?? (signUp.error.value ? problemMessage(signUp.error.value) : null)"
      />
      <TextField v-model="displayName" label="Your name" autocomplete="name" :maxlength="100" />
      <TextField v-model="email" label="E-mail" type="email" autocomplete="email" />
      <TextField
        v-model="password"
        label="Password"
        type="password"
        autocomplete="new-password"
        :minlength="10"
        hint="At least 10 characters. A few unrelated words make a good one."
      />
      <Button type="submit" :busy="signUp.isPending.value" class="mt-1 w-full">
        Create the account
      </Button>
      <p class="text-center text-sm text-ink-soft">
        Have an account?
        <RouterLink
          :to="invitationToken ? `/invite/${invitationToken}` : '/sign-in'"
          class="font-semibold text-carbon underline underline-offset-4 hover:text-carbon-bright"
          >Sign in</RouterLink
        >
      </p>
    </form>
  </CatalogueCard>
</template>
