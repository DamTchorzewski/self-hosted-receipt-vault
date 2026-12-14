import { computed, ref } from "vue";
import type { Me, SpaceView } from "@/api/account";

const STORAGE_KEY = "ownledger.space";

/** The id of the space the user is looking at; remembered per browser. */
export const selectedSpaceId = ref<string | null>(localStorage.getItem(STORAGE_KEY));

export function selectSpace(id: string): void {
  selectedSpaceId.value = id;
  localStorage.setItem(STORAGE_KEY, id);
}

/** The selected space if the user is still its member, else their first space (or none). */
export function currentSpace(me: Me | null | undefined): SpaceView | undefined {
  if (!me) return undefined;
  return me.spaces.find((space) => space.id === selectedSpaceId.value) ?? me.spaces[0];
}

export function useCurrentSpace(me: () => Me | null | undefined) {
  return computed(() => currentSpace(me()));
}

export const ROLE_LABELS = { OWNER: "Owner", EDITOR: "Editor", VIEWER: "Viewer" } as const;

export const ROLE_HINTS = {
  OWNER: "manages the space and its members",
  EDITOR: "adds and changes documents and items",
  VIEWER: "reads everything, changes nothing",
} as const;
