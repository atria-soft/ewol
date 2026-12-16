(function () {
	"use strict";
	var data = JSON.parse(document.getElementById("site-data").textContent);
	var page = document.body.getAttribute("data-page");
	var themeNames = data.themes || ["light", "dark"];
	var theme = document.documentElement.getAttribute("data-theme");
	if (themeNames.indexOf(theme) < 0) {
		theme = themeNames[0];
	}
	// what the search filters: { node, section, text, refresh }
	var items = [];
	// the count of each section in the side menu, by the id of the section: it follows the search
	var counts = {};

	function element(tag, className, text) {
		var node = document.createElement(tag);
		if (className) { node.className = className; }
		if (text !== undefined) { node.textContent = text; }
		return node;
	}

	function copyButton(source) {
		var copy = element("button", "copy", "Copy");
		copy.type = "button";
		copy.addEventListener("click", function () {
			var text = source();
			// the clipboard of the browser needs a secure page (https, localhost): elsewhere (file://) the old copy
			var written = navigator.clipboard && window.isSecureContext
				? navigator.clipboard.writeText(text) : Promise.reject(new Error("no clipboard"));
			written.catch(function () {
				return copyByHand(text) ? undefined : Promise.reject(new Error("not copied"));
			}).then(function () { said(copy, "Copied"); }, function () { said(copy, "Select and copy"); });
		});
		return copy;
	}

	function copyByHand(text) {
		var area = element("textarea");
		area.value = text;
		area.setAttribute("readonly", "");
		area.style.position = "fixed";
		area.style.opacity = "0";
		document.body.appendChild(area);
		area.select();
		var done = false;
		try { done = document.execCommand("copy"); } catch (e) { }
		document.body.removeChild(area);
		return done;
	}

	function said(button, text) {
		button.textContent = text;
		setTimeout(function () { button.textContent = "Copy"; }, 1500);
	}

	function show(item) {
		var shot = item.entry.images[theme];
		var image = item.image;
		if (!shot) {
			image.removeAttribute("src");
			image.alt = "";
			item.badge.hidden = true;
			return;
		}
		image.src = shot.gif || shot.png;
		image.width = shot.width;
		image.height = shot.height;
		image.alt = item.entry.title + " in the " + theme + " theme";
		item.badge.hidden = !shot.gif;
	}

	function buildComponents() {
		var host = document.getElementById("cards");
		var side = document.getElementById("side");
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
				details.appendChild(copyButton(function () { return entry.code; }));
				card.appendChild(details);
				grid.appendChild(card);
				var record = { entry: entry, node: card, image: image, badge: badge, section: family.id,
					text: (entry.id + " " + entry.title + " " + entry.description).toLowerCase(), refresh: show };
				items.push(record);
				show(record);
			});
			section.appendChild(grid);
			host.appendChild(section);
			var item = element("a");
			item.href = "#" + family.id;
			item.appendChild(element("span", "", family.title));
			var count = element("small", "", String(entries.length));
			item.appendChild(count);
			side.appendChild(item);
			counts[family.id] = count;
		});
	}

	function buildExamples() {
		var host = document.getElementById("examples");
		var side = document.getElementById("side");
		var sections = {};
		data.examples.forEach(function (example) {
			var section = sections[example.sectionId];
			if (!section) {
				var node = element("section", "family");
				node.id = "s-" + example.sectionId;
				var heading = element("h2");
				var guideLink = element("a", "", example.section);
				guideLink.href = example.url.replace(/#.*$/, "") + "#" + example.sectionId;
				heading.appendChild(guideLink);
				node.appendChild(heading);
				host.appendChild(node);
				var entry = element("a");
				entry.href = "#" + node.id;
				entry.appendChild(element("span", "", example.section));
				var count = element("small", "", "0");
				entry.appendChild(count);
				side.appendChild(entry);
				section = sections[example.sectionId] = { node: node, count: count, total: 0 };
				counts[node.id] = count;
			}
			section.total += 1;
			section.count.textContent = String(section.total);
			var card = element("article", "example");
			card.id = example.id;
			var head = element("header");
			var title = element("h3");
			// the title is the heading of the guide; when it is the section itself the file names the example
			var same = example.title === example.section;
			var anchor = element("a", "", same ? example.id : example.title);
			anchor.href = "#" + example.id;
			title.appendChild(anchor);
			head.appendChild(title);
			if (!same) { head.appendChild(element("code", "file", example.file)); }
			var guide = element("a", "guide", "Read it in the guide");
			guide.href = example.url;
			head.appendChild(guide);
			var pre = element("pre", "code");
			pre.innerHTML = example.codeHtml;
			head.appendChild(copyButton(function () { return pre.textContent; }));
			card.appendChild(head);
			card.appendChild(pre);
			section.node.appendChild(card);
			items.push({ node: card, section: "s-" + example.sectionId,
				text: (example.title + " " + example.section + " " + example.file + " " + example.text).toLowerCase() });
		});
	}

	// save: a choice of the reader (a click), not the theme of the load (a ?theme= of a shared link is not kept)
	function setTheme(name, save) {
		theme = name;
		document.documentElement.setAttribute("data-theme", name);
		if (save) {
			try { localStorage.setItem("ewol-site-theme", name); } catch (e) { }
		}
		document.querySelectorAll("[data-theme-button]").forEach(function (button) {
			button.setAttribute("aria-pressed", String(button.getAttribute("data-theme-button") === name));
		});
		items.forEach(function (item) { if (item.refresh) { item.refresh(item); } });
	}

	function filter() {
		var wanted = document.getElementById("search").value.trim().toLowerCase();
		var shown = 0;
		var sections = {};
		items.forEach(function (item) {
			var match = !wanted || item.text.indexOf(wanted) >= 0;
			item.node.hidden = !match;
			sections[item.section] = (sections[item.section] || 0) + (match ? 1 : 0);
			shown += match ? 1 : 0;
		});
		document.querySelectorAll(".family").forEach(function (section) {
			section.hidden = !sections[section.id];
		});
		// the side menu follows: a section with nothing left is not offered, the others count what is left
		document.querySelectorAll("#side a").forEach(function (link) {
			link.hidden = !sections[link.getAttribute("href").substring(1)];
		});
		Object.keys(counts).forEach(function (id) {
			counts[id].textContent = String(sections[id] || 0);
		});
		document.getElementById("none").hidden = shown > 0;
	}

	if (page === "components") {
		buildComponents();
	} else if (page === "examples") {
		buildExamples();
	}
	// a block of a page of sections marked data-copy (a test, the lines of a CLAUDE.md): a Copy button on its corner
	document.querySelectorAll("pre.code[data-copy]").forEach(function (pre) {
		var box = element("div", "copyable");
		pre.parentNode.insertBefore(box, pre);
		box.appendChild(pre);
		box.appendChild(copyButton(function () { return pre.textContent; }));
	});
	document.querySelectorAll("[data-theme-button]").forEach(function (button) {
		button.addEventListener("click", function () { setTheme(button.getAttribute("data-theme-button"), true); });
	});
	var search = document.getElementById("search");
	if (search) {
		search.addEventListener("input", filter);
		// ?q=TEXT fills the search at load (a link to a search, and a way to test it)
		var asked = new URLSearchParams(location.search).get("q");
		if (asked) {
			search.value = asked;
			filter();
		}
	}
	setTheme(theme, false);
	if (location.hash) {
		var target = document.getElementById(location.hash.substring(1));
		// a card the ?q= search hid: no scroll to it
		if (target && !target.closest("[hidden]")) { target.scrollIntoView(); }
	}
})();
