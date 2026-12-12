/* Nook site: small, dependency-free motion. Everything is visible without this script. */
(function () {
  var root = document.documentElement;
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* nav gets a glass background once the page scrolls */
  var nav = document.getElementById("nav");
  function onScroll() {
    if (nav) nav.classList.toggle("is-scrolled", window.scrollY > 8);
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

/* The dot field and accent dots (home and download pages), and the home page's scroll story. */
(function () {
  var canvas = document.getElementById("dots");
  if (!canvas) return;
  var root = document.documentElement;
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var all = function (s) { return Array.prototype.slice.call(document.querySelectorAll(s)); };

  /* the phone shows the screen that goes with the step being read */
  var steps = all(".step"), shots = all(".device .screen");
  function show(step) {
    steps.forEach(function (s) { s.classList.toggle("now", s === step); });
    shots.forEach(function (screen, i) { screen.classList.toggle("on", i === +step.dataset.shot); });
  }
  if ("IntersectionObserver" in window) {
    root.classList.add("js");
    // On a narrow screen the phone covers the top half, so the reading line sits lower.
    var line = matchMedia("(max-width: 900px)").matches ? "-70% 0px -29% 0px" : "-50% 0px -49% 0px";
    var so = new IntersectionObserver(function (es) {
      es.forEach(function (e) { if (e.isIntersecting) show(e.target); });
    }, { rootMargin: line });
    steps.forEach(function (s) { so.observe(s); });
  }

  /* accent dots, the app's six */
  var box = document.getElementById("accents");
  [["Lime", "#d4ff3f"], ["Cyan", "#3fe8ff"], ["Orange", "#ff9f2e"], ["Pink", "#ff6fd0"], ["Violet", "#b99cff"], ["White", "#f4f4ee"]].forEach(function (c, i) {
    var b = document.createElement("button");
    b.type = "button"; b.style.background = c[1];
    b.setAttribute("aria-label", c[0] + " accent"); b.setAttribute("aria-pressed", i === 0);
    b.addEventListener("click", function () {
      root.style.setProperty("--accent", c[1]);
      all("#accents button").forEach(function (o) { o.setAttribute("aria-pressed", o === b); });
      if (reduce) draw(0);
    });
    box.appendChild(b);
  });

  /* disguise demo */
  var names = [["N", "Nook"], ["÷", "Calculator"], ["≡", "Notes"], ["◷", "Clock"], ["➤", "Compass"]], n = 0;
  if (!reduce) setInterval(function () {
    n = (n + 1) % names.length;
    all(".dg-i").forEach(function (e) { e.textContent = names[n][0]; e.style.transform = "rotate(" + n * 360 + "deg)"; });
    all(".dg-n").forEach(function (e) { e.textContent = names[n][1]; });
  }, 1600);

  /* dot field that drifts and moves away from the pointer */
  var g = canvas.getContext("2d"), w, h, mx = -999, my = -999;
  function draw(t) {
    g.clearRect(0, 0, w, h);
    var accent = getComputedStyle(root).getPropertyValue("--accent");
    for (var x = 18; x < w; x += 34) {
      for (var y = 18; y < h; y += 34) {
        var d = Math.hypot(x - mx, y - my), p = Math.max(0, 1 - d / 170);
        var wave = (Math.sin(x / 130 + y / 170 + t / 900 - scrollY / 160) + 1) / 2;
        g.globalAlpha = 0.07 + wave * 0.14 + p * 0.8;
        g.fillStyle = p > 0.05 || wave > 0.93 ? accent : "#777";
        g.beginPath();
        g.arc(x + (x - mx) / (d || 1) * p * 14, y + (y - my) / (d || 1) * p * 14, 1.1 + wave + p * 3, 0, 7);
        g.fill();
      }
    }
  }
  function size() { w = canvas.width = innerWidth; h = canvas.height = innerHeight; if (reduce) draw(0); }
  size();
  addEventListener("resize", size);
  if (!reduce) {
    addEventListener("pointermove", function (e) { mx = e.clientX; my = e.clientY; });
    (function loop(t) { draw(t || 0); requestAnimationFrame(loop); })();
  }
})();
