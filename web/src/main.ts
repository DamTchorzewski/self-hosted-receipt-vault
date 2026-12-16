import { VueQueryPlugin, QueryClient } from "@tanstack/vue-query";
import { createApp } from "vue";
import App from "./App.vue";
import { installAuthGuard, router } from "./router";
import "./styles/main.css";

const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: 1, refetchOnWindowFocus: false } },
});

installAuthGuard(queryClient);

createApp(App).use(router).use(VueQueryPlugin, { queryClient }).mount("#app");
