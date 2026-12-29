package com.autotech.common;

import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies {@link LoginAttemptLimiter} to the sign-in request: refuses blocked clients
 * with 429 before their password is looked at, and wraps the form login handlers to
 * record the outcome. Not a bean, so that it only runs inside the security filter chain.
 * <p>
 * Clients are told apart by the address of the connection; IPv6 addresses by their /64,
 * because one device can use any address in it. X-Forwarded-For is ignored: anyone can
 * send it, and there is no proxy in front of the app.
 * <p>
 * The submitted username is never logged: it can be a password typed into the wrong box.
 */
class LoginAttemptFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(LoginAttemptFilter.class);

	private final RequestMatcher loginRequest;

	private final LoginAttemptLimiter limiter;

	private final JacksonJsonHttpMessageConverter jsonConverter = new JacksonJsonHttpMessageConverter();

	LoginAttemptFilter(String loginPath, LoginAttemptLimiter limiter) {
		this.loginRequest = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, loginPath);
		this.limiter = limiter;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!this.loginRequest.matches(request)) {
			chain.doFilter(request, response);
			return;
		}
		var client = clientKey(request.getRemoteAddr());
		var decision = this.limiter.tryAcquire(client);
		if (decision.allowed()) {
			chain.doFilter(request, response);
			return;
		}
		// Warn once per block, so that a client that keeps trying cannot flood the log.
		log.atLevel(decision.firstRefusal() ? Level.WARN : Level.DEBUG).log("Blocked sign-in attempt from {}", client);
		refuse(response, decision.blockedFor());
	}

	AuthenticationSuccessHandler successHandler(AuthenticationSuccessHandler delegate) {
		return (request, response, authentication) -> {
			this.limiter.reset(clientKey(request.getRemoteAddr()));
			delegate.onAuthenticationSuccess(request, response, authentication);
		};
	}

	AuthenticationFailureHandler failureHandler(AuthenticationFailureHandler delegate) {
		return (request, response, exception) -> {
			var client = clientKey(request.getRemoteAddr());
			if (exception instanceof BadCredentialsException) {
				log.info("Failed sign-in from {}", client);
			}
			else {
				this.limiter.release(client);
			}
			delegate.onAuthenticationFailure(request, response, exception);
		};
	}

	private void refuse(HttpServletResponse response, Duration blockedFor) throws IOException {
		// Round up, so that waiting as long as told is always enough.
		var seconds = blockedFor.plusSeconds(1).minusNanos(1).toSeconds();
		var minutes = Math.ceilDiv(seconds, 60);
		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
				"Try again in " + minutes + ((minutes == 1) ? " minute." : " minutes."));
		problem.setTitle("Too many sign-in attempts");
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
		this.jsonConverter.write(problem, MediaType.APPLICATION_PROBLEM_JSON, new ServletServerHttpResponse(response));
	}

	/**
	 * The client an address belongs to: an IPv4 address itself, or the /64 of an IPv6
	 * address. Never looks anything up in DNS.
	 */
	static String clientKey(String remoteAddress) {
		// Only text with a colon is parsed: InetAddress reads that as an IPv6 address or
		// rejects it, whereas other text could be taken for a host name and looked up.
		if (remoteAddress.indexOf(':') < 0) {
			return remoteAddress;
		}
		try {
			var zone = remoteAddress.indexOf('%');
			var address = InetAddress.getByName((zone < 0) ? remoteAddress : remoteAddress.substring(0, zone));
			// An IPv4-mapped address such as ::ffff:192.0.2.1 is parsed as IPv4.
			if (address instanceof Inet6Address) {
				var prefix = Arrays.copyOf(Arrays.copyOf(address.getAddress(), 8), 16);
				return InetAddress.getByAddress(prefix).getHostAddress() + "/64";
			}
			return address.getHostAddress();
		}
		catch (UnknownHostException ex) {
			return remoteAddress;
		}
	}

}
