/* 云雾雪地滑动开关 · Snow Toggle
   动效三段：按压摊开（挤压+体积守恒）→ 拖动滞后（底部先走、上半截晚半拍）
   → 松手回弹晃两下（阻尼弹簧）。键盘：空格/回车切换，←/→ 设定状态。 */
(function () {
  var LEFT = 18, TRAVEL = 41.5; // 旋钮 left% 起点与行程，与轨道图凹槽对位
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  function init(el) {
    var knob = el.querySelector(".st-knob");
    var on = el.getAttribute("aria-checked") === "true";
    var x = on ? 1 : 0, v = 0, target = x;
    var press = 0, pv = 0, ptarget = 0;
    var dragging = false, moved = 0, startX = 0, last = performance.now();

    function clamp(n, a, b) { return Math.max(a, Math.min(b, n)); }
    function setState(next, fire) {
      on = next; target = on ? 1 : 0;
      el.setAttribute("aria-checked", String(on));
      if (reduced) { x = target; v = 0; }
      if (fire) el.dispatchEvent(new CustomEvent("change", { detail: { checked: on } }));
    }
    function frame(now) {
      var dt = Math.min(0.033, (now - last) / 1000); last = now;
      if (!dragging && !reduced) { v += (-72 * (x - target) - 9.2 * v) * dt; x += v * dt; }
      if (!reduced) { pv += (-190 * (press - ptarget) - 17 * pv) * dt; press += pv * dt; }
      var stretch = clamp(Math.abs(v) * 0.055, 0, 0.16);
      var sx = 1 + 0.30 * press + stretch;
      var sy = 1 - 0.27 * press - stretch * 0.45;
      var skew = clamp(v * 7, -13, 13); // 上半截滞后
      knob.style.left = (LEFT + clamp(x, -0.06, 1.06) * TRAVEL) + "%";
      knob.style.transform =
        "translateY(-50%) skewX(" + skew + "deg) scale(" + sx + "," + sy + ")";
      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);

    el.addEventListener("pointerdown", function (e) {
      dragging = true; moved = 0; startX = e.clientX; ptarget = 1;
      el.setPointerCapture(e.pointerId);
    });
    el.addEventListener("pointermove", function (e) {
      if (!dragging) return;
      moved = Math.max(moved, Math.abs(e.clientX - startX));
      var r = el.getBoundingClientRect();
      var nx = clamp((e.clientX - r.left) / r.width, 0, 1);
      var pos = clamp((nx * 100 - LEFT - 12.5) / TRAVEL, 0, 1);
      v = (pos - x) * 9; x = pos; target = pos;
    });
    function up() {
      if (!dragging) return;
      dragging = false; ptarget = 0;
      setState(moved < 7 ? !on : x > 0.5, true);
    }
    el.addEventListener("pointerup", up);
    el.addEventListener("pointercancel", up);
    el.addEventListener("keydown", function (e) {
      if (e.key === " " || e.key === "Enter") { e.preventDefault(); setState(!on, true); }
      if (e.key === "ArrowRight") setState(true, true);
      if (e.key === "ArrowLeft") setState(false, true);
    });
    el.snowToggle = { set: function (v2) { setState(!!v2, false); },
                      get: function () { return on; } };
  }
  document.querySelectorAll(".snow-toggle").forEach(init);
})();
