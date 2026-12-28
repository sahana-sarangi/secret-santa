// Frontend for the Secret Santa app. Plain JavaScript: it talks to the Java backend with
// XMLHttpRequest and updates the page by changing the DOM.

var me = null;          // the name of the signed-in person, or null
var group = null;       // the latest response from GET /group
var currentTab = "group";
var prefKind = "prefer"; // which side of the "I'd like to / I'd rather not" toggle is chosen

// The big heading and the line under it, for each screen.
var TITLES = {
  join: ["Join the exchange", "Enter your name to join, or to sign back in if you've already joined."],
  group: ["Your group", "Everyone joining the 2026 Gift Exchange"],
  groupDrawn: ["Your group", "Names have been drawn, everyone can see their match on the My Match tab."],
  wishlist: ["Your wishlist", "Share a few ideas to help your Secret Santa pick a gift"],
  prefs: ["Your preferences", "Tell the draw who you'd like to give to, or who you'd rather not give to"],
  match: ["Your match", "Your match will appear here after names are drawn"],
  matchDrawn: ["Your match", "Names have been. Here's who you're giving a gift to!"]
};

// ------------------------------------------------------------------ talking to the server

// Sends a request and calls onSuccess(data) with the parsed JSON if it worked. If it
// didn't, shows the server's error message instead.
function request(method, path, params, onSuccess) {
  var encoded = [];
  for (var key in params) {
    encoded.push(encodeURIComponent(key) + "=" + encodeURIComponent(params[key]));
  }
  var query = encoded.join("&");
  var xhr = new XMLHttpRequest();
  if (method === "GET") {
    xhr.open("GET", query ? path + "?" + query : path);
  } else {
    xhr.open("POST", path);
    xhr.setRequestHeader("Content-Type", "application/x-www-form-urlencoded");
  }
  xhr.onload = function () {
    var data = null;
    try {
      data = JSON.parse(xhr.responseText);
    } catch (e) {
      showMessage("The server sent something unexpected.", true);
      return;
    }
    if (xhr.status === 200) {
      onSuccess(data);
    } else {
      showMessage(data.error || "Something went wrong.", true);
    }
  };
  xhr.onerror = function () {
    showMessage("Couldn't reach the server. Is it running?", true);
  };
  xhr.send(method === "GET" ? null : query);
}

// ------------------------------------------------------------------ small DOM helpers

function $(id) {
  return document.getElementById(id);
}

function clear(node) {
  while (node.firstChild) {
    node.removeChild(node.firstChild);
  }
}

// Makes an element with the given text. Using textContent (not innerHTML) means names and gift
// ideas are always shown as plain text.
function el(tag, text, className) {
  var node = document.createElement(tag);
  if (text !== undefined && text !== null) {
    node.textContent = text;
  }
  if (className) {
    node.className = className;
  }
  return node;
}

function linkButton(text, onClick) {
  var button = el("button", text, "row-link");
  button.type = "button";
  button.onclick = onClick;
  return button;
}

// Shows a message near the bottom of the window. It fades away after a few seconds.
function showMessage(text, isError) {
  var box = $("message");
  box.textContent = text;
  box.className = isError ? "message error" : "message";
  box.style.display = "block";
  clearTimeout(messageTimer);
  messageTimer = setTimeout(hideMessage, isError ? 10000 : 7000);
}

var messageTimer = null;

function hideMessage() {
  $("message").style.display = "none";
}

function setTitle(key) {
  $("title").textContent = TITLES[key][0];
  $("subtitle").textContent = TITLES[key][1];
}

function contains(list, item) {
  for (var i = 0; i < list.length; i++) {
    if (list[i] === item) {
      return true;
    }
  }
  return false;
}

function myPreferences() {
  var result = [];
  for (var i = 0; i < group.preferences.length; i++) {
    if (group.preferences[i].giver === me) {
      result.push(group.preferences[i]);
    }
  }
  return result;
}

// ------------------------------------------------------------------ joining and signing out

$("join-form").onsubmit = function () {
  var name = $("join-name").value.trim();
  if (name === "") {
    showMessage("Enter your name first.", true);
    return false;
  }
  hideMessage();
  request("GET", "/group", {}, function (data) {
    if (contains(data.people, name)) {
      signIn(name, "Welcome, " + name + "!");
    } else if (data.drawn) {
      showMessage("Names have already been drawn, so new people can't join. "
          + "Ask someone in the group to reset the draw.", true);
    } else {
      request("POST", "/addPerson", { name: name }, function () {
        signIn(name, "You've joined the group.");
      });
    }
  });
  return false; // don't let the browser submit the form and reload the page
};

function signIn(name, message) {
  me = name;
  try {
    sessionStorage.setItem("santaName", name);
  } catch (e) {
    // Storage isn't available; the user will just need to sign in again after a reload.
  }
  $("me-name").textContent = name;
  $("who").style.display = "flex";
  $("tabs").style.display = "flex";
  $("join-screen").style.display = "none";
  showTab("group");
  if (message) {
    showMessage(message, false);
  }
}

function signOut(message) {
  me = null;
  try {
    sessionStorage.removeItem("santaName");
  } catch (e) {
    // Nothing to remove.
  }
  $("who").style.display = "none";
  $("tabs").style.display = "none";
  var names = ["group", "wishlist", "prefs", "match"];
  for (var i = 0; i < names.length; i++) {
    $("tab-" + names[i]).style.display = "none";
  }
  $("join-screen").style.display = "flex";
  $("join-name").value = "";
  setTitle("join");
  if (message) {
    showMessage(message, false);
  } else {
    hideMessage();
  }
}

$("sign-out").onclick = function () {
  signOut();
  return false;
};

// ------------------------------------------------------------------ tabs

var tabButtons = document.querySelectorAll(".tab");
for (var t = 0; t < tabButtons.length; t++) {
  tabButtons[t].onclick = function () {
    hideMessage();
    showTab(this.getAttribute("data-tab"));
  };
}

// Shows one tab, hides the others, and loads fresh data for it from the server.
function showTab(name) {
  currentTab = name;
  var names = ["group", "wishlist", "prefs", "match"];
  for (var i = 0; i < names.length; i++) {
    $("tab-" + names[i]).style.display = names[i] === name ? "flex" : "none";
  }
  for (var j = 0; j < tabButtons.length; j++) {
    var active = tabButtons[j].getAttribute("data-tab") === name;
    tabButtons[j].className = active ? "tab on" : "tab";
  }
  refresh();
}

// Gets the latest group state, then redraws the current tab.
function refresh() {
  request("GET", "/group", {}, function (data) {
    group = data;
    if (!contains(group.people, me)) {
      signOut(me + " isn't in the group anymore. Join again to continue.");
      return;
    }
    if (currentTab === "group") {
      renderGroup();
    } else if (currentTab === "wishlist") {
      loadWishlist();
    } else if (currentTab === "prefs") {
      renderPrefs();
    } else {
      renderMatch();
    }
  });
}

// ------------------------------------------------------------------ Group tab

function renderGroup() {
  setTitle(group.drawn ? "groupDrawn" : "group");
  var n = group.people.length;
  $("people-count").textContent = n === 1 ? "1 person" : n + " people";

  var list = $("people-list");
  clear(list);
  for (var i = 0; i < n; i++) {
    var person = group.people[i];
    var row = el("div", null, person === me ? "person me" : "person");
    var left = el("div");
    left.appendChild(el("b", person));
    var detail = person === me ? "You" : "Joined";
    left.appendChild(el("small", detail));
    row.appendChild(left);
    if (person === me) {
      row.appendChild(el("span", "YOU", "badge"));
    }
    list.appendChild(row);
  }

  $("join-hint").style.display = group.drawn ? "none" : "block";
  $("group-locked").style.display = group.drawn ? "block" : "none";
  $("leave-button").style.display = group.drawn ? "none" : "block";

  $("draw-button").style.display = group.drawn ? "none" : "block";
  $("reset-button").style.display = group.drawn ? "block" : "none";
  $("draw-button").disabled = n < 2;
  $("bar-title").textContent = n === 1 ? "1 participant" : n + " participants";
  if (group.drawn) {
    $("bar-text").textContent = "Reset the draw to make changes.";
  } else if (n < 2) {
    $("bar-text").textContent = "One more person needs to join.";
  } else {
    $("bar-text").textContent = "Anyone in the group can draw names.";
  }
}

$("draw-button").onclick = function () {
  request("POST", "/draw", {}, function (data) {
    var text = "Names are drawn! Open My Match to see who you're giving to.";
    if (data.total > 0) {
      text += " The draw satisfied " + data.satisfied + " of " + data.total
          + (data.total === 1 ? " preference." : " preferences.");
    }
    showMessage(text, false);
    refresh();
  });
};

$("reset-button").onclick = function () {
  request("POST", "/reset", {}, function () {
    showMessage("The draw was reset. The group and preferences can change again.", false);
    refresh();
  });
};

$("leave-button").onclick = function () {
  request("POST", "/removePerson", { name: me }, function () {
    signOut("You've left the group.");
  });
};

// ------------------------------------------------------------------ Wishlist tab

function loadWishlist() {
  setTitle("wishlist");
  request("GET", "/wishlist", { name: me }, function (data) {
    renderWishlist(data.items);
  });
}

function renderWishlist(items) {
  $("wish-count").textContent = items.length === 1 ? "1 item" : items.length + " items";
  var list = $("wish-list");
  clear(list);
  if (items.length === 0) {
    var empty = el("div", null, "empty");
    var img = el("img");
    img.src = "img/gift.png";
    img.alt = "";
    empty.appendChild(img);
    empty.appendChild(el("b", "Your wishlist is empty"));
    empty.appendChild(el("p", "Add gift ideas"));
    list.appendChild(empty);
  }
  for (var i = 0; i < items.length; i++) {
    var row = el("div", null, "item");
    var left = el("span", null, "l");
    left.appendChild(el("span", String(i + 1), "dot"));
    left.appendChild(el("span", items[i]));
    row.appendChild(left);
    row.appendChild(linkButton("Remove", makeRemoveWish(i)));
    list.appendChild(row);
  }
}

function makeRemoveWish(index) {
  return function () {
    request("POST", "/removeWish", { name: me, index: index }, function (data) {
      renderWishlist(data.items);
    });
  };
}

$("wish-form").onsubmit = function () {
  var item = $("wish-item").value.trim();
  if (item === "") {
    showMessage("Type a gift idea first.", true);
    return false;
  }
  hideMessage();
  request("POST", "/addWish", { name: me, item: item }, function (data) {
    $("wish-item").value = "";
    renderWishlist(data.items);
  });
  return false;
};

// ------------------------------------------------------------------ Preferences tab

var kindButtons = document.querySelectorAll("#pref-kind button");
for (var k = 0; k < kindButtons.length; k++) {
  kindButtons[k].onclick = function () {
    prefKind = this.getAttribute("data-kind");
    for (var i = 0; i < kindButtons.length; i++) {
      kindButtons[i].className = kindButtons[i] === this ? "on" : "";
    }
  };
}

function renderPrefs() {
  setTitle("prefs");
  $("prefs-locked").style.display = group.drawn ? "block" : "none";
  $("pref-form").style.display = group.drawn ? "none" : "block";

  var select = $("pref-receiver");
  clear(select);
  for (var i = 0; i < group.people.length; i++) {
    if (group.people[i] !== me) {
      var option = el("option", group.people[i]);
      option.value = group.people[i];
      select.appendChild(option);
    }
  }

  var list = $("pref-list");
  clear(list);
  var mine = myPreferences();
  if (mine.length === 0) {
    list.appendChild(el("p", "You haven't added any preferences yet.", "meta"));
  }
  for (var j = 0; j < mine.length; j++) {
    var pref = mine[j];
    var prefers = pref.kind === "prefer";
    var row = el("div", null, "item");
    var left = el("span", null, "l");
    left.appendChild(el("span", prefers ? "PREFER" : "AVOID", "tag " + pref.kind));
    left.appendChild(el("span", (prefers ? "You'd like to give to " : "You'd rather not give to ")
        + pref.receiver));
    row.appendChild(left);
    if (!group.drawn) {
      row.appendChild(linkButton("Remove", makeRemovePref(pref.receiver)));
    }
    list.appendChild(row);
  }
}

// Returns a click handler that removes my preference about receiver. (A separate function
// gives each button its own copy of receiver.)
function makeRemovePref(receiver) {
  return function () {
    request("POST", "/removePreference", { giver: me, receiver: receiver }, function (data) {
      group = data;
      renderPrefs();
    });
  };
}

$("pref-form").onsubmit = function () {
  var receiver = $("pref-receiver").value;
  if (!receiver) {
    showMessage("Nobody else is in the group yet.", true);
    return false;
  }
  hideMessage();
  request("POST", "/addPreference", { giver: me, receiver: receiver, kind: prefKind },
      function (data) {
        group = data;
        renderPrefs();
      });
  return false;
};

// ------------------------------------------------------------------ My Match tab

function renderMatch() {
  setTitle(group.drawn ? "matchDrawn" : "match");
  var box = $("match-content");
  clear(box);
  if (!group.drawn) {
    var empty = el("div", null, "empty");
    empty.appendChild(el("span", "NOT DRAWN YET", "badge"));
    empty.appendChild(el("b", "Your match is on the way"));
    empty.appendChild(el("p", "Once the group is ready and names are drawn, your match and "
        + "their wishlist will appear here."));
    var button = el("button", "Build your wishlist", "btn");
    button.type = "button";
    button.onclick = function () {
      showTab("wishlist");
    };
    empty.appendChild(button);
    box.appendChild(empty);
    return;
  }
  request("GET", "/recipient", { name: me }, function (data) {
    clear(box);
    var reveal = el("div", null, "reveal");
    reveal.appendChild(el("span", "NAMES DRAWN", "badge"));
    reveal.appendChild(el("p", "You're giving a gift to", "meta"));
    reveal.appendChild(el("div", data.receiver, "big"));
    if (data.wishlist.length === 0) {
      reveal.appendChild(el("p", data.receiver + " hasn't added any ideas yet. Check back soon!",
          "meta"));
    } else {
      reveal.appendChild(el("p", "Here's what " + data.receiver + " would love:", "meta"));
      for (var i = 0; i < data.wishlist.length; i++) {
        var row = el("div", null, "item");
        var left = el("span", null, "l");
        left.appendChild(el("span", String(i + 1), "dot"));
        left.appendChild(el("span", data.wishlist[i]));
        row.appendChild(left);
        reveal.appendChild(row);
      }
    }
    box.appendChild(reveal);
  });
}

// ------------------------------------------------------------------ festive garland

// Scatters small trees, peppermints, and presents loosely along the edges of the window. The
// sizes, angles, and gaps vary, but they come from a fixed seed, so the garland looks the same
// every time the page loads.
function buildGarland() {
  var layer = $("garland");
  clear(layer);
  var images = ["img/tree.png", "img/candy.png", "img/gift.png"];
  var seed = 7;
  function random() {
    seed = (seed * 16807) % 2147483647;
    return (seed - 1) / 2147483646;
  }
  function place(x, y, size, which) {
    var img = el("img");
    img.src = images[which];
    img.alt = "";
    img.style.left = Math.round(x) + "px";
    img.style.top = Math.round(y) + "px";
    img.style.height = Math.round(size) + "px";
    img.style.opacity = (0.55 + random() * 0.35).toFixed(2);
    img.style.transform = "rotate(" + Math.round(random() * 40 - 20) + "deg)";
    layer.appendChild(img);
  }
  var width = window.innerWidth;
  var height = window.innerHeight;
  var count = 0;
  // Along the top and bottom edges.
  for (var x = 6; x < width - 20; x += 44 + random() * 56) {
    if (random() < 0.8) {
      place(x, 3 + random() * 4, 14 + random() * 8, count++ % 3);
    }
    if (random() < 0.8) {
      var size2 = 14 + random() * 8;
      place(x + 20 * random(), height - size2 - 3 - random() * 4, size2, count++ % 3);
    }
  }
  // Down the left and right sides, only when there's room beside the page.
  if (width > 1360) {
    for (var y = 60; y < height - 60; y += 54 + random() * 60) {
      if (random() < 0.75) {
        place(4 + random() * 14, y, 16 + random() * 12, count++ % 3);
      }
      if (random() < 0.75) {
        place(width - 36 - random() * 14, y + 20 * random(), 16 + random() * 12, count++ % 3);
      }
    }
  }
}

var garlandTimer = null;
window.onresize = function () {
  clearTimeout(garlandTimer);
  garlandTimer = setTimeout(buildGarland, 150);
};

// ------------------------------------------------------------------ start up

buildGarland();

signOut(null); // start on the join screen
// If this browser tab was already signed in, sign in again after a page reload.
(function () {
  var saved = null;
  try {
    saved = sessionStorage.getItem("santaName");
  } catch (e) {
    saved = null;
  }
  if (saved) {
    signIn(saved, null);
  }
})();
