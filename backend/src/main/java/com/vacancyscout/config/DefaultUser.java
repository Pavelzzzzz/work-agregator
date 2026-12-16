package com.vacancyscout.config;

import java.util.UUID;

/**
 * The app has no authentication yet, so all user-owned rows (resumes, applications) belong to a
 * single implicit user. When real auth lands, this constant becomes the principal's id.
 */
public final class DefaultUser {

  public static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

  private DefaultUser() {}
}
