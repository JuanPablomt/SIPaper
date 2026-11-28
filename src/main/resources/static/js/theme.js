(function () {
	var stored = localStorage.getItem("papersi-theme");
	if (stored) {
		document.documentElement.setAttribute("data-theme", stored);
	}

	window.toggleTheme = function () {
		var current = document.documentElement.getAttribute("data-theme") === "dark" ? "dark" : "light";
		var next = current === "dark" ? "light" : "dark";
		document.documentElement.setAttribute("data-theme", next);
		localStorage.setItem("papersi-theme", next);
	};
})();
