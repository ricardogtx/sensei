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

  // Elements with data-poll-url are refreshed in place (live teacher progress) until the server
  // stops marking them as pending; then the page reloads to show the result.
  function startPolling(el) {
    if (!el || el.dataset.polling) return;
    el.dataset.polling = "1";
    var url = el.dataset.pollUrl;
    var timer = setInterval(function () {
      if (!document.body.contains(el)) { clearInterval(timer); return; }
      fetch(url, { credentials: "same-origin", headers: { "HX-Request": "true" } })
        .then(function (r) {
          if (r.redirected || r.status === 401 || r.status === 403) { clearInterval(timer); window.location.reload(); return null; }
          return r.ok ? r.text() : null;
        })
        .then(function (html) {
          if (html === null) return;
          var tmp = document.createElement("div");
          tmp.innerHTML = html; // server-rendered fragment; model text in it is already sanitized
          var fresh = tmp.firstElementChild;
          if (!fresh) return;
          if (!fresh.hasAttribute("data-poll-url")) {
            clearInterval(timer);
            window.location.reload();
            return;
          }
          // Keep the preview scrolled to the end while the teacher writes.
          el.replaceWith(fresh);
          var preview = fresh.querySelector(".preview");
          if (preview) preview.scrollTop = preview.scrollHeight;
          clearInterval(timer);
          startPolling(fresh);
        })
        .catch(function () { /* keep polling */ });
    }, 1500);
  }

  // "3 of 16 answered" counter in the sticky submit bar.
  function answeredCounter(form) {
    var label = form.querySelector("[data-answered-label]");
    var questions = form.querySelectorAll("[data-question]");
    if (!label || !label.dataset.template || !form.action.endsWith("/answers")) return;
    function update() {
      var n = 0;
      questions.forEach(function (q) {
        var filled = Array.prototype.some.call(q.querySelectorAll("input, textarea"), function (i) {
          return i.type === "radio" ? i.checked : i.value.trim() !== "";
        });
        if (filled) n++;
      });
      label.textContent = label.dataset.template.replace("{0}", n).replace("{1}", questions.length);
    }
    form.addEventListener("input", update);
    form.addEventListener("change", update);
    update();
  }

  document.addEventListener("DOMContentLoaded", function () {
    document.querySelectorAll("[data-poll-url]").forEach(startPolling);
    document.querySelectorAll("[data-answer-form]").forEach(answeredCounter);
  });
})();
