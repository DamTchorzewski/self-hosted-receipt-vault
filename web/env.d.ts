/// <reference types="vite/client" />

import "vue-router";

declare module "vue-router" {
  interface RouteMeta {
    /** The document title. */
    title?: string;
    /** Reachable without signing in. */
    public?: boolean;
    /** Only for someone not signed in (sign-in, sign-up); a signed-in user goes to the inbox. */
    guestOnly?: boolean;
  }
}
