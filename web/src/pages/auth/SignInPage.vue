<script setup lang="ts">
import { computed, ref } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { problemMessage } from "@/api/client";
import { useAuthOptions, useSignIn } from "@/api/account";
import CatalogueCard from "@/components/CatalogueCard.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";
import { safeNext } from "@/lib/redirect";

const route = useRoute();
const router = useRouter();
const options = useAuthOptions();
const signIn = useSignIn();

const email = ref("");
const password = ref("");

const OIDC_ERRORS: Record<string, string> = {
  "oidc-no-email": "The sign-on provider did not share your e-mail address.",
  "oidc-email-unverified":
    "An account with your e-mail exists here; the provider must confirm the address before it is linked.",
  oidc: "Single sign-on did not finish. Try again, or sign in with your password.",
};

const error = computed(() => {
  if (signIn.error.value) return problemMessage(signIn.error.value);
  const code = route.query.error;
  return typeof code === "string" ? (OIDC_ERRORS[code] ?? OIDC_ERRORS.oidc) : null;
});

async function submit() {
  await signIn.mutateAsync({ email: email.value, password: password.value });
  await router.replace(safeNext(route.query.next));
}
</script>

<template>
  <CatalogueCard
    title="Sign in"
    number="001"
    intro="Your receipts, warranties and the things you own, kept on your own server."
  >
    <form class="grid gap-5" novalidate @submit.prevent="submit().catch(() => {})">
      <FormError :message="error" />
      <TextField v-model="email" label="E-mail" type="email" autocomplete="username" />
      <TextField
        v-model="password"
        label="Password"
        type="password"
        autocomplete="current-password"
      />
      <Button type="submit" :busy="signIn.isPending.value" class="mt-1 w-full">Sign in</Button>
      <template v-if="options.data.value?.oidc">
        <div class="flex items-center gap-3 text-xs uppercase tracking-widest text-ink-faint">
          <span class="h-px flex-1 bg-rule" />or<span class="h-px flex-1 bg-rule" />
        </div>
        <a
          :href="options.data.value.oidc.url"
          class="inline-flex min-h-10 items-center justify-center rounded-control px-4 text-[0.9375rem] font-semibold text-ink shadow-[inset_0_0_0_1px_var(--color-board-edge)] hover:bg-board/60"
          >{{ options.data.value.oidc.label }}</a
        >
      </template>
      <p
        v-if="options.data.value && options.data.value.signup !== 'INVITE'"
        class="text-center text-sm text-ink-soft"
      >
        {{ options.data.value.signup === "FIRST_ACCOUNT" ? "A new instance." : "New here?" }}
        <RouterLink
          to="/sign-up"
          class="font-semibold text-carbon underline underline-offset-4 hover:text-carbon-bright"
          >Create
          {{ options.data.value.signup === "FIRST_ACCOUNT" ? "the first" : "an" }}
          account</RouterLink
        >
      </p>
    </form>
  </CatalogueCard>
</template>
