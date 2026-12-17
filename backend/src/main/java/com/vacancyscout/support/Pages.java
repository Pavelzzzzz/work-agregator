package com.vacancyscout.support;

/** Resolves optional {@code page}/{@code pageSize} query parameters into concrete values. */
public final class Pages {

  public static final int DEFAULT_PAGE_SIZE = 20;

  private Pages() {}

  /** Returns the requested page number, defaulting to the first page. */
  public static int page(Integer page) {
    return page != null && page > 0 ? page : 0;
  }

  /** Returns the requested page size, defaulting to {@value #DEFAULT_PAGE_SIZE}. */
  public static int pageSize(Integer pageSize) {
    return pageSize != null && pageSize > 0 ? pageSize : DEFAULT_PAGE_SIZE;
  }
}
