<script setup lang="ts">
/**
 * The desktop header's avatar menu, as in the concept: who is signed in, the space to show (when there is more than
 * one), settings, the theme and signing out. The phone has the same in its account sheet.
 */
import { Building2, Check, LogOut, Moon, Settings, Sun } from "lucide-vue-next";
import {
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuPortal,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuRoot,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "reka-ui";
import { computed } from "vue";
import { useRouter } from "vue-router";
import type { Me } from "@/api/account";
import { selectSpace, useCurrentSpace } from "@/lib/space";
import { theme, toggleTheme } from "@/lib/theme";

const props = defineProps<{ me: Me; initials: string }>();
const emit = defineEmits<{ signOut: [] }>();
const router = useRouter();
const current = useCurrentSpace(() => props.me);
const spaceId = computed({
  get: () => current.value?.id ?? "",
  set: (id: string) => selectSpace(id),
});
const item =
  "flex min-h-10 cursor-pointer items-center gap-3 rounded-control px-3 text-[0.9375rem] outline-none data-highlighted:bg-surface";
</script>

<template>
  <DropdownMenuRoot :modal="false">
    <DropdownMenuTrigger
      class="grid size-10 shrink-0 place-items-center rounded-full border border-primary/60 bg-primary-wash text-sm font-bold text-primary hover:brightness-110"
      data-testid="account-menu"
    >
      <span aria-hidden="true">{{ initials || "?" }}</span>
      <span class="sr-only">Account of {{ me.displayName }}</span>
    </DropdownMenuTrigger>
    <DropdownMenuPortal>
      <DropdownMenuContent
        align="end"
        :side-offset="8"
        class="z-50 w-72 rounded-panel border border-border-strong bg-raised p-1.5 text-text shadow-lg"
      >
        <DropdownMenuLabel class="px-3 py-2">
          <span class="block truncate font-semibold">{{ me.displayName }}</span>
          <span class="block truncate text-sm text-muted">{{ me.email }}</span>
        </DropdownMenuLabel>
        <template v-if="me.spaces.length > 1">
          <DropdownMenuSeparator class="my-1 h-px bg-border" />
          <DropdownMenuLabel class="px-3 pt-1 pb-0.5 text-xs font-semibold text-muted"
            >Space</DropdownMenuLabel
          >
          <DropdownMenuRadioGroup v-model="spaceId">
            <DropdownMenuRadioItem
              v-for="space in me.spaces"
              :key="space.id"
              :value="space.id"
              :class="item"
            >
              <Building2 class="size-4 text-muted" aria-hidden="true" />
              <span class="flex-1 truncate">{{ space.name }}</span>
              <Check v-if="space.id === spaceId" class="size-4 text-primary" aria-hidden="true" />
            </DropdownMenuRadioItem>
          </DropdownMenuRadioGroup>
        </template>
        <DropdownMenuSeparator class="my-1 h-px bg-border" />
        <DropdownMenuItem :class="item" @select="router.push('/settings')">
          <Settings class="size-4 text-muted" aria-hidden="true" />
          Settings
        </DropdownMenuItem>
        <DropdownMenuItem :class="item" @select.prevent="toggleTheme">
          <Sun v-if="theme === 'dark'" class="size-4 text-muted" aria-hidden="true" />
          <Moon v-else class="size-4 text-muted" aria-hidden="true" />
          {{ theme === "dark" ? "Use the light theme" : "Use the dark theme" }}
        </DropdownMenuItem>
        <DropdownMenuSeparator class="my-1 h-px bg-border" />
        <DropdownMenuItem :class="item" @select="emit('signOut')">
          <LogOut class="size-4 text-muted" aria-hidden="true" />
          Sign out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenuPortal>
  </DropdownMenuRoot>
</template>
