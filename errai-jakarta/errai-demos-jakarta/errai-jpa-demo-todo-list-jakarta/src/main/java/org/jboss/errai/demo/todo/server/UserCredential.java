package org.jboss.errai.demo.todo.server;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * A user's password, kept on the server only. The demo stores a salted PBKDF2 hash, never the
 * password itself. Users sign in with their email address, kept in lower case.
 */
@Entity
public class UserCredential {

  private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
  private static final int ITERATIONS = 210_000;
  private static final int KEY_BITS = 256;
  private static final SecureRandom RANDOM = new SecureRandom();

  @Id
  private String loginName;

  private String salt;

  private String hash;

  protected UserCredential() {
  }

  public UserCredential(final String loginName, final String password) {
    final byte[] saltBytes = new byte[16];
    RANDOM.nextBytes(saltBytes);
    this.loginName = loginName;
    this.salt = Base64.getEncoder().encodeToString(saltBytes);
    this.hash = Base64.getEncoder().encodeToString(derive(password, saltBytes));
  }

  public String getLoginName() {
    return loginName;
  }

  public boolean matches(final String password) {
    final byte[] expected = Base64.getDecoder().decode(hash);
    final byte[] actual = derive(password, Base64.getDecoder().decode(salt));
    return MessageDigest.isEqual(expected, actual);
  }

  private static byte[] derive(final String password, final byte[] salt) {
    try {
      final PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
      return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
    }
    catch (GeneralSecurityException e) {
      throw new IllegalStateException(ALGORITHM + " is not available", e);
    }
  }
}
