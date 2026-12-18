package com.empresarial.auth.infrastructure.helpers.security;

/** Permission-code to Spring authority mapping; permission codes are not prefixed or rewritten. */
public final class RbacAuthorities {
    private RbacAuthorities() { }
    public static final String ROLE_READ = "ROLE_READ";
    public static final String ROLE_MANAGE = "ROLE_MANAGE";
    public static final String PERMISSION_READ = "PERMISSION_READ";
    public static final String PERMISSION_MANAGE = "PERMISSION_MANAGE";
    public static final String USER_READ = "USER_READ";
    public static final String USER_ROLE_MANAGE = "USER_ROLE_MANAGE";
}
