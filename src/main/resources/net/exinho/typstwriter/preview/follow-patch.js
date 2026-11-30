// Makes Tinymist's preview page follow the editor while it is moving. Injected after the page
// loaded; safe to run more than once.
(function () {
  if (window.__typstwriterFollowPatch) return;
  window.__typstwriterFollowPatch = true;
  var root = document.documentElement;

  // Jumps (scroll sync, references) scroll with behavior "smooth". The browser restarts that
  // animation with every new jump, so during scroll sync the preview hardly moves until the editor
  // stops. Instead, glide towards the latest target frame by frame: a new jump only moves the
  // target, the motion itself continues without restarting.
  var TIME_CONSTANT_MS = 70; // about 95 % of the way after three time constants
  var originalScrollTo = Element.prototype.scrollTo;
  var element = null;
  var target = null; // { left, top }
  var position = null; // exact position of the animation (scrollTop is rounded by the browser)
  var frame = 0;
  var lastFrameTime = 0;

  function clamp(value, max) {
    return Math.max(0, Math.min(value, max));
  }

  function stop() {
    if (frame) cancelAnimationFrame(frame);
    frame = 0;
    target = null;
  }

  function step(time) {
    frame = 0;
    if (!element || !target) return;
    var elapsed = lastFrameTime ? Math.min(time - lastFrameTime, 100) : 16;
    lastFrameTime = time;
    var factor = 1 - Math.exp(-elapsed / TIME_CONSTANT_MS);
    position.left += (target.left - position.left) * factor;
    position.top += (target.top - position.top) * factor;
    var done = Math.abs(target.left - position.left) < 0.5 && Math.abs(target.top - position.top) < 0.5;
    if (done) position = { left: target.left, top: target.top };
    originalScrollTo.call(element, { left: position.left, top: position.top, behavior: 'instant' });
    if (done) {
      target = null;
    } else {
      frame = requestAnimationFrame(step);
    }
  }

  function glideTo(el, options) {
    var maxLeft = el.scrollWidth - el.clientWidth;
    var maxTop = el.scrollHeight - el.clientHeight;
    var next = {
      left: clamp(typeof options.left === 'number' ? options.left : el.scrollLeft, maxLeft),
      top: clamp(typeof options.top === 'number' ? options.top : el.scrollTop, maxTop),
    };
    // Start from where the element really is, unless an animation of the same element is running.
    if (element !== el || !target) {
      element = el;
      position = { left: el.scrollLeft, top: el.scrollTop };
      lastFrameTime = 0;
    }
    target = next;
    if (!frame) frame = requestAnimationFrame(step);
  }

  var lastJump = 0;
  var followingTimer = 0;
  Element.prototype.scrollTo = function () {
    var options = arguments[0];
    if (arguments.length === 1 && options && typeof options === 'object' && options.behavior === 'smooth') {
      // Jumps in quick succession: hide the ripple that marks each jump target.
      var now = performance.now();
      if (now - lastJump < 300) {
        root.classList.add('typstwriter-following');
        clearTimeout(followingTimer);
        followingTimer = setTimeout(function () { root.classList.remove('typstwriter-following'); }, 400);
      }
      lastJump = now;
      glideTo(this, options);
      return;
    }
    // Any other scroll (also our own instant steps) goes through unchanged; keep the original
    // arguments, since scrollTo(options, undefined) would be read as scrollTo(x, y).
    return originalScrollTo.apply(this, arguments);
  };

  // The user scrolls the preview themselves: let go instead of fighting them.
  ['wheel', 'touchstart', 'mousedown', 'keydown'].forEach(function (type) {
    document.addEventListener(type, stop, { capture: true, passive: true });
  });

  var style = document.createElement('style');
  style.textContent = '.typstwriter-following .typst-jump-ripple { display: none !important; }';
  (document.head || root).appendChild(style);
})();
