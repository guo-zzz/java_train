"use strict";

/*
 * Click-order page trail. The server-rendered breadcrumb is the no-JS fallback;
 * this script keeps a per-tab trail of the actual navigation order.
 */
(() => {
    const current = location.pathname + location.search;
    const context = document.querySelector('meta[name="app-context"]')?.content || "";
    const homeHref = (context || "") + "/";
    const home = location.pathname === homeHref || location.pathname === "/" || location.pathname === "/home";
    const nav = document.querySelector(".page-trail");
    const trailKey = "campusLoop.clickTrail.v1";
    const byUrlKey = "campusLoop.clickTrailsByUrl.v1";
    const root = { label: "首页", href: homeHref, kind: "page" };
    let trail = [];

    function read(key, fallback) {
        try {
            const value = sessionStorage.getItem(key);
            return value == null ? fallback : JSON.parse(value);
        } catch (_) {
            return fallback;
        }
    }

    function write(key, value) {
        try { sessionStorage.setItem(key, JSON.stringify(value)); } catch (_) { /* private mode / storage disabled */ }
    }

    function normalize(value) {
        try {
            const url = new URL(value, location.origin);
            return url.pathname + url.search;
        } catch (_) {
            return String(value);
        }
    }

    function fallbackTrail() {
        const items = [];
        if (nav) {
            const nodes = Array.from(nav.querySelectorAll("ol > li"))
                .filter(li => !li.hidden && !li.querySelector("[data-trail-subview][hidden]"));
            nodes.forEach((li, index) => {
                const link = li.querySelector("a");
                const label = (li.innerText || li.textContent || "").trim();
                if (!label) return;
                const last = index === nodes.length - 1;
                items.push({
                    label,
                    href: link ? normalize(link.getAttribute("href")) : (last ? current : undefined),
                    kind: link || last ? "page" : "text"
                });
            });
        }
        return items.length ? items : [root];
    }

    function save() {
        const map = read(byUrlKey, {});
        map[current] = trail;
        write(byUrlKey, map);
        write(trailKey, { url: current, trail });
    }

    function render() {
        if (!nav) return;
        const list = nav.querySelector("ol");
        if (!list) return;
        list.replaceChildren();
        trail.forEach((entry, index) => {
            const li = document.createElement("li");
            const last = index === trail.length - 1;
            if (!last && entry.href && entry.kind !== "tab") {
                const link = document.createElement("a");
                link.href = entry.href;
                link.textContent = entry.label;
                li.append(link);
            } else {
                const text = document.createElement("span");
                text.textContent = entry.label;
                if (last) text.setAttribute("aria-current", "page");
                if (entry.kind === "tab") text.className = "page-trail-tab";
                li.append(text);
            }
            list.append(li);
        });
    }

    if (home) {
        trail = [root];
    } else {
        const label = nav?.dataset.trailNode || nav?.querySelector('[aria-current="page"]')?.textContent.trim() || document.title.split("·")[0].trim();
        const node = { label, href: current, kind: "page" };
        const previous = read(trailKey, null);
        const previousTrail = previous && Array.isArray(previous.trail) ? previous.trail : null;
        const navigationType = performance.getEntriesByType?.("navigation")?.[0]?.type || "navigate";
        if (navigationType === "back_forward") {
            const saved = read(byUrlKey, {})[current];
            trail = saved && saved.length ? saved : fallbackTrail();
        } else if (navigationType === "reload") {
            trail = previous && previous.url === current && previousTrail?.length ? previousTrail : fallbackTrail();
        } else if (previousTrail?.length) {
            let existing = -1;
            for (let index = previousTrail.length - 1; index >= 0; index--) {
                const entry = previousTrail[index];
                if (entry.kind !== "tab" && entry.href && normalize(entry.href) === normalize(current)) {
                    existing = index;
                    break;
                }
            }
            trail = existing >= 0 ? previousTrail.slice(0, existing + 1) : previousTrail.concat([node]);
        } else {
            trail = fallbackTrail();
        }
    }
    save();
    render();

    function setLeaf(label) {
        if (!nav) return;
        let baseIndex = -1;
        for (let index = trail.length - 1; index >= 0; index--) {
            const entry = trail[index];
            if (entry.kind !== "tab" && entry.href && normalize(entry.href) === normalize(current)) {
                baseIndex = index;
                break;
            }
        }
        if (baseIndex < 0) return;
        const base = trail[baseIndex];
        if (label && label !== base.label) {
            trail = trail.slice(0, baseIndex + 1).concat([{ label, href: current, kind: "tab" }]);
        } else {
            trail = trail.slice(0, baseIndex + 1);
        }
        save();
        render();
    }

    window.campusTrail = {
        setLeaf,
        getTrail: () => trail.map(entry => ({ ...entry }))
    };
})();
