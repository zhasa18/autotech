package com.autotech.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * Security for the React single-page app. Static files and the app's page routes are
 * public so the browser can load the app and show its own sign-in screen; everything
 * under /api needs a session cookie.
 * <ul>
 * <li>Sign in: POST /api/login with form fields username and password. Answers 204 on
 * success and 401 on bad credentials instead of redirecting.</li>
 * <li>Sign out: POST /api/logout, answers 204.</li>
 * <li>CSRF: the token is sent in the XSRF-TOKEN cookie; the app echoes it back in the
 * X-XSRF-TOKEN header on every POST/PUT.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
			.authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health/**")
				.permitAll()
				.requestMatchers("/api/**")
				.authenticated()
				// Anything else is a static file or a page route that serves index.html.
				.anyRequest()
				.permitAll())
			.formLogin(form -> form.loginProcessingUrl("/api/login")
				.successHandler((request, response, auth) -> response.setStatus(HttpStatus.NO_CONTENT.value()))
				.failureHandler((request, response, ex) -> response.setStatus(HttpStatus.UNAUTHORIZED.value()))
				.permitAll())
			.logout(logout -> logout.logoutUrl("/api/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			// Answer 401 instead of redirecting to a login page: the React app decides
			// what
			// to show.
			.exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
			.csrf(csrf -> csrf.spa())
			.build();
	}

}
