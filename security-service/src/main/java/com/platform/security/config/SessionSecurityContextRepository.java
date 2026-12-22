package com.platform.security.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * The session security context repository of the platform: the context is only saved when it
 * carries an authentication, and session creation is always allowed so the sign-in flow can store
 * the context in a freshly created session.
 */
@Component
public class SessionSecurityContextRepository extends HttpSessionSecurityContextRepository {

  /**
   * Saves the context into the session only when it carries an authentication, allowing session
   * creation so a fresh sign-in gets its own session.
   *
   * @param context the context to save; ignored when null or without an authentication
   * @param request the current HTTP request
   * @param response the current HTTP response
   */
  @Override
  public void saveContext(
      SecurityContext context, HttpServletRequest request, HttpServletResponse response) {

    boolean savable = context != null && context.getAuthentication() != null;
    if (!savable) {
      return;
    }

    super.setAllowSessionCreation(true);
    super.saveContext(context, request, response);
  }

  /**
   * Loads the context from the request, allowing session creation so a request without a session
   * still receives an empty context.
   *
   * @param requestResponseHolder the request and response pair locating the session
   * @return the context stored in the session, or an empty context
   */
  @Override
  public SecurityContext loadContext(HttpRequestResponseHolder requestResponseHolder) {

    super.setAllowSessionCreation(true);
    SecurityContext context = super.loadContext(requestResponseHolder);
    return context;
  }
}
