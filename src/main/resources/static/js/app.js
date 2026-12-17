// sensei front-end glue. No inline scripts anywhere (strict CSP).
(function () {
  "use strict";

  // Send the CSRF token on every htmx request.
  document.addEventListener("htmx:configRequest", function (evt) {
    var token = document.querySelector('meta[name="_csrf"]');
    var header = document.querySelector('meta[name="_csrf_header"]');
    if (token && header) {
      evt.detail.headers[header.content] = token.content;
    }
  });

  // Elements with data-poll-url refresh themselves until the server stops marking them as pending.
  function startPolling(root) {
    (root || document).querySelectorAll("[data-poll-url]").forEach(function (el) {
      if (el.dataset.polling) return;
      el.dataset.polling = "1";
      var timer = setInterval(function () {
        if (!document.body.contains(el)) { clearInterval(timer); return; }
        fetch(el.dataset.pollUrl, { credentials: "same-origin", headers: { "HX-Request": "true" } })
          .then(function (r) { return r.ok ? r.text() : null; })
          .then(function (html) {
            if (html === null) return;
            var tmp = document.createElement("div");
            tmp.innerHTML = html;
            var fresh = tmp.firstElementChild;
            if (!fresh) return;
            if (!fresh.hasAttribute("data-poll-url")) {
              clearInterval(timer);
              window.location.reload();
            }
          })
          .catch(function () { /* keep polling */ });
      }, 3000);
    });
  }

  document.addEventListener("DOMContentLoaded", function () { startPolling(); });
  document.addEventListener("htmx:afterSwap", function (e) { startPolling(e.target); });
})();
