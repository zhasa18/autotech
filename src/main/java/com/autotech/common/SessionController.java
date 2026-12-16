package com.autotech.common;

import java.security.Principal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells the React app who is signed in. Unauthenticated calls never get here: security
 * answers 401, which the app takes as "show the sign-in screen".
 */
@RestController
class SessionController {

	@GetMapping("/api/session")
	SessionResponse session(Principal principal) {
		return new SessionResponse(principal.getName());
	}

	record SessionResponse(String username) {
	}

}
