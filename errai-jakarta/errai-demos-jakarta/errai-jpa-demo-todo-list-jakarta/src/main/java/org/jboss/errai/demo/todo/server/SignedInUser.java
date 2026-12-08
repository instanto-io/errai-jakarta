package org.jboss.errai.demo.todo.server;

import java.io.Serializable;

import jakarta.enterprise.context.SessionScoped;

/**
 * Who is signed in to this HTTP session, by login name, or nobody.
 */
@SessionScoped
public class SignedInUser implements Serializable {

  private static final long serialVersionUID = 1L;

  private String loginName;

  public String getLoginName() {
    return loginName;
  }

  public void setLoginName(final String loginName) {
    this.loginName = loginName;
  }

  public boolean isSignedIn() {
    return loginName != null;
  }
}
