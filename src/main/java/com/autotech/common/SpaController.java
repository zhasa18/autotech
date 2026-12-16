package com.autotech.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the React app's index.html for its page routes, so a refresh or a bookmarked
 * link such as /invoices/42/edit loads the app, which then shows the right page. The
 * paths here must match the routes in src/main/frontend/src/App.tsx.
 */
@Controller
class SpaController {

	@GetMapping({ "/", "/login", "/settings", "/invoices", "/invoices/new", "/invoices/{id:\\d+}",
			"/invoices/{id:\\d+}/edit", "/invoices/{id:\\d+}/print" })
	String index() {
		return "forward:/index.html";
	}

}
