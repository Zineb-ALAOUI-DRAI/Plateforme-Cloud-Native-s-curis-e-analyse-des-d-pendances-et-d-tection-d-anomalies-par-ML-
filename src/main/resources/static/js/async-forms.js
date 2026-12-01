(() => {
  const displayResult = (target, response, text) => {
    if (!target) return;
    let formatted = text;
    try { formatted = JSON.stringify(JSON.parse(text), null, 2); } catch (_) { /* texte normal */ }
    target.textContent = `HTTP ${response.status}\n${formatted}`;
    target.hidden = false;
  };

  document.querySelectorAll("form[data-async-form]").forEach((form) => {
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      const output = document.querySelector(form.dataset.result);
      const data = new FormData(form);
      const method = (form.method || "POST").toUpperCase();
      let url = form.action;
      const options = { method, credentials: "same-origin", headers: {} };

      if (method === "GET") {
        const query = new URLSearchParams(data);
        url += (url.includes("?") ? "&" : "?") + query.toString();
      } else if (form.dataset.body === "json") {
        options.body = data.get("payload") || "{}";
        options.headers["Content-Type"] = "application/json";
      } else if (form.dataset.body === "raw") {
        options.body = data.get("payload") || "";
        options.headers["Content-Type"] = form.dataset.contentType || "text/plain";
      } else {
        options.body = data;
      }

      try {
        if (output) {
          output.hidden = false;
          output.textContent = "Traitement en cours…";
        }
        const response = await fetch(url, options);
        displayResult(output, response, await response.text());
      } catch (error) {
        if (output) {
          output.hidden = false;
          output.textContent = `Erreur réseau : ${error.message}`;
        }
      }
    });
  });
})();
