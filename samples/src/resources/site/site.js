(function () {
	"use strict";
	var data = JSON.parse(document.getElementById("site-data").textContent);
	var themeNames = data.themes;
	var theme = document.documentElement.getAttribute("data-theme");
	if (themeNames.indexOf(theme) < 0) {
		theme = themeNames[0];
	}
	var cards = [];

	function element(tag, className, text) {
		var node = document.createElement(tag);
		if (className) { node.className = className; }
		if (text !== undefined) { node.textContent = text; }
		return node;
	}

	function show(card) {
		var shot = card.entry.images[theme];
		var image = card.image;
		if (!shot) {
			image.removeAttribute("src");
			image.alt = "";
			card.badge.hidden = true;
			return;
		}
		image.src = shot.gif || shot.png;
		image.width = shot.width;
		image.height = shot.height;
		image.alt = card.entry.title + " in the " + theme + " theme";
		card.badge.hidden = !shot.gif;
	}

	function build() {
		var host = document.getElementById("cards");
		var side = document.getElementById("families");
		data.families.forEach(function (family) {
			var entries = data.entries.filter(function (entry) { return entry.family === family.id; });
			var section = element("section", "family");
			section.id = family.id;
			section.appendChild(element("h2", "", family.title));
			var grid = element("div", "grid");
			entries.forEach(function (entry) {
				var card = element("article", "card");
				card.id = entry.id;
				var title = element("h3");
				var link = element("a", "", entry.title);
				link.href = "#" + entry.id;
				title.appendChild(link);
				card.appendChild(title);
				card.appendChild(element("p", "", entry.description));
				var shot = element("div", "shot");
				var image = element("img");
				image.loading = "lazy";
				shot.appendChild(image);
				card.appendChild(shot);
				var badge = element("span", "badge", "animated");
				card.appendChild(badge);
				var details = element("details");
				details.appendChild(element("summary", "", "Code"));
				var pre = element("pre", "code");
				pre.innerHTML = entry.codeHtml;
				details.appendChild(pre);
				var copy = element("button", "copy", "Copy");
				copy.type = "button";
				copy.addEventListener("click", function () {
					if (navigator.clipboard) {
						navigator.clipboard.writeText(entry.code).then(function () {
							copy.textContent = "Copied";
							setTimeout(function () { copy.textContent = "Copy"; }, 1500);
						});
					}
				});
				details.appendChild(copy);
				card.appendChild(details);
				grid.appendChild(card);
				var record = { entry: entry, node: card, image: image, badge: badge, section: section,
					text: (entry.id + " " + entry.title + " " + entry.description).toLowerCase() };
				cards.push(record);
				show(record);
			});
			section.appendChild(grid);
			host.appendChild(section);
			var item = element("a");
			item.href = "#" + family.id;
			item.appendChild(element("span", "", family.title));
			item.appendChild(element("small", "", String(entries.length)));
			side.appendChild(item);
		});
	}

	function setTheme(name) {
		theme = name;
		document.documentElement.setAttribute("data-theme", name);
		try { localStorage.setItem("ewol-site-theme", name); } catch (e) { }
		document.querySelectorAll("[data-theme-button]").forEach(function (button) {
			button.setAttribute("aria-pressed", String(button.getAttribute("data-theme-button") === name));
		});
		cards.forEach(show);
	}

	function filter() {
		var wanted = document.getElementById("search").value.trim().toLowerCase();
		var shown = 0;
		var sections = {};
		cards.forEach(function (card) {
			var match = !wanted || card.text.indexOf(wanted) >= 0;
			card.node.hidden = !match;
			sections[card.entry.family] = (sections[card.entry.family] || 0) + (match ? 1 : 0);
			shown += match ? 1 : 0;
		});
		document.querySelectorAll(".family").forEach(function (section) {
			section.hidden = !sections[section.id];
		});
		document.getElementById("none").hidden = shown > 0;
	}

	build();
	document.getElementById("version").textContent = data.version;
	document.getElementById("generated").textContent = data.generated;
	document.querySelectorAll("[data-theme-button]").forEach(function (button) {
		button.addEventListener("click", function () { setTheme(button.getAttribute("data-theme-button")); });
	});
	var search = document.getElementById("search");
	search.addEventListener("input", filter);
	// ?q=TEXT fills the search at load (a link to a search, and a way to test it)
	var asked = new URLSearchParams(location.search).get("q");
	if (asked) {
		search.value = asked;
		filter();
	}
	setTheme(theme);
	if (location.hash) {
		var target = document.getElementById(location.hash.substring(1));
		if (target) { target.scrollIntoView(); }
	}
})();
