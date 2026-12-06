/* Nook site: small, dependency-free motion. Everything is visible without this script. */
(function () {
  var root = document.documentElement;
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* nav gets a glass background once the page scrolls */
  var nav = document.getElementById("nav");
  /* phone tilts back at the top and flattens as you scroll (container-scroll style) */
  var phone = document.querySelector(".phone");
  function onScroll() {
    var y = window.scrollY;
    if (nav) nav.classList.toggle("is-scrolled", y > 8);
    if (phone && !reduce) {
      var t = Math.min(1, y / 420);
      phone.style.setProperty("--rot", (16 * (1 - t)).toFixed(2) + "deg");
      phone.style.setProperty("--s", (0.94 + 0.06 * t).toFixed(3));
    }
  }
  onScroll();
  addEventListener("scroll", onScroll, { passive: true });

  /* gallery arrows */
  var shots = document.querySelector(".shots");
  if (shots) {
    var wrap = shots.parentElement;
    var mk = function (dir, d) {
      var b = document.createElement("button");
      b.type = "button"; b.className = "shots__btn shots__btn--" + dir; b.setAttribute("aria-label", dir === "prev" ? "Previous screenshots" : "Next screenshots");
      b.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="' + (dir === "prev" ? "m15 18-6-6 6-6" : "m9 18 6-6-6-6") + '"/></svg>';
      b.addEventListener("click", function () { shots.scrollBy({ left: d * Math.min(shots.clientWidth * 0.8, 560), behavior: reduce ? "auto" : "smooth" }); });
      wrap.appendChild(b); return b;
    };
    var prev = mk("prev", -1), next = mk("next", 1);
    var sync = function () { prev.disabled = shots.scrollLeft < 8; next.disabled = shots.scrollLeft + shots.clientWidth >= shots.scrollWidth - 8; };
    shots.addEventListener("scroll", sync, { passive: true }); addEventListener("resize", sync); sync();
  }

  if (reduce || !("IntersectionObserver" in window)) return;

  /* entrance rise */
  var sel = ".section__head, .card, .row, .dl__card, .note, .code, .faq__list, .stats__grid, .shots";
  var io = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) {
      if (e.isIntersecting) {
        var t = e.target; t.classList.add("in"); io.unobserve(t);
        setTimeout(function () { t.classList.remove("rise", "in"); t.style.transitionDelay = ""; }, 1400);
      }
    });
  }, { threshold: 0.12, rootMargin: "0px 0px -6% 0px" });
  document.querySelectorAll(sel).forEach(function (el) {
    var sibs = el.parentElement ? Array.prototype.indexOf.call(el.parentElement.children, el) : 0;
    el.style.transitionDelay = (el.classList.contains("card") || el.classList.contains("dl__card") ? (sibs % 3) * 90 : 0) + "ms";
    el.classList.add("rise");
    io.observe(el);
  });

  /* number ticker: only values marked data-count */
  document.querySelectorAll("[data-count]").forEach(function (el) {
    var end = +el.getAttribute("data-count"), done = false;
    el.textContent = "0";
    new IntersectionObserver(function (es, o) {
      if (!es[0].isIntersecting || done) return;
      done = true; o.disconnect();
      var t0 = performance.now(), dur = 1100;
      (function tick(now) {
        var p = Math.min(1, (now - t0) / dur), eased = 1 - Math.pow(1 - p, 4);
        el.textContent = Math.round(end * eased);
        if (p < 1) requestAnimationFrame(tick);
      })(t0);
    }, { threshold: 0.6 }).observe(el);
  });

  /* glowing card borders follow the pointer */
  document.querySelectorAll(".card").forEach(function (c) {
    c.addEventListener("pointermove", function (e) {
      var r = c.getBoundingClientRect();
      c.style.setProperty("--mx", e.clientX - r.left + "px");
      c.style.setProperty("--my", e.clientY - r.top + "px");
    });
  });

  /* FAQ: animate open and closed, one open at a time */
  var faq = Array.prototype.slice.call(document.querySelectorAll(".faq details"));
  function animate(d, open) {
    var s = d.querySelector("summary"), head = s.offsetHeight;
    if (d._a) { d._a.onfinish = d._a.oncancel = null; d._a.cancel(); }
    d._target = open;
    d.style.overflow = "hidden";
    if (open) d.open = true;
    var full = d.scrollHeight;
    d._a = d.animate(
      { height: open ? [head + "px", full + "px"] : [d.offsetHeight + "px", head + "px"] },
      { duration: 380, easing: "cubic-bezier(0.16, 1, 0.3, 1)" }
    );
    d._a.onfinish = d._a.oncancel = function () { d.open = open; d.style.overflow = ""; d._a = null; d._target = undefined; };
  }
  faq.forEach(function (d) {
    d.querySelector("summary").addEventListener("click", function (e) {
      e.preventDefault();
      var willOpen = !(d._target !== undefined ? d._target : d.open);
      if (willOpen) faq.forEach(function (o) { if (o !== d && o.open) animate(o, false); });
      animate(d, willOpen);
    });
  });
})();
