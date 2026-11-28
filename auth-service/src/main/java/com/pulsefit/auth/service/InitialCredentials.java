package com.pulsefit.auth.service;

public final class InitialCredentials {
  private InitialCredentials() {}

  public static String password(String username, String phone) {
    return username.substring(0, 4) + phone.substring(phone.length() - 4);
  }
}
