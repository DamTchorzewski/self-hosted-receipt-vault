// Applies the saved or system theme before the first paint (no flash). A file, not an inline script, so the
// Content-Security-Policy can stay at script-src 'self'.
(function () {
  var saved = localStorage.getItem("ownledger.theme");
  var dark = saved ? saved === "dark" : window.matchMedia("(prefers-color-scheme: dark)").matches;
  document.documentElement.classList.toggle("dark", dark);
})();
