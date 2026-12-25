(() => {
  const menuBtn = document.querySelector("[data-menu-toggle]");
  const navList = document.querySelector("[data-nav-links]");

  if (menuBtn && navList) {
    const closeMenu = () => {
      navList.classList.remove("is-open");
      menuBtn.setAttribute("aria-expanded", "false");
    };

    menuBtn.addEventListener("click", () => {
      const expanded = menuBtn.getAttribute("aria-expanded") === "true";
      navList.classList.toggle("is-open", !expanded);
      menuBtn.setAttribute("aria-expanded", String(!expanded));
    });

    navList.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", closeMenu);
    });

    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && navList.classList.contains("is-open")) {
        closeMenu();
        menuBtn.focus();
      }
    });
  }

  const liveRegion = document.getElementById("copy-status");
  const commandButtons = document.querySelectorAll("[data-copy-cmd]");

  const copyText = async (text) => {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text);
      return;
    }
    const area = document.createElement("textarea");
    area.value = text;
    area.setAttribute("readonly", "");
    area.style.position = "fixed";
    area.style.opacity = "0";
    document.body.appendChild(area);
    area.select();
    document.execCommand("copy");
    document.body.removeChild(area);
  };

  commandButtons.forEach((btn) => {
    btn.addEventListener("click", async () => {
      const cmd = btn.getAttribute("data-copy-cmd");
      const badge = btn.querySelector("[data-copy-badge]");
      if (!cmd || !badge) return;

      try {
        await copyText(cmd);
        btn.classList.add("is-copied");
        badge.textContent = "Copiado!";
        if (liveRegion) {
          liveRegion.textContent = "Comando " + cmd + " copiado para a área de transferência.";
        }
        window.setTimeout(() => {
          btn.classList.remove("is-copied");
          badge.textContent = "Copiar";
        }, 1800);
      } catch (_err) {
        badge.textContent = "Erro";
      }
    });
  });
})();
