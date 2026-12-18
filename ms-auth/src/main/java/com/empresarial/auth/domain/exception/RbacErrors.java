package com.empresarial.auth.domain.exception;

public final class RbacErrors {
    private RbacErrors() { }
    public static AuthorizationException notFound(String kind) { return new AuthorizationException(kind + "_NOT_FOUND", kind + " was not found"); }
    public static AuthorizationException duplicate(String kind) { return new AuthorizationException(kind + "_ALREADY_EXISTS", kind + " code already exists"); }
    public static AuthorizationException inactive(String kind) { return new AuthorizationException(kind + "_INACTIVE", kind + " is inactive"); }
    public static AuthorizationException relationExists() { return new AuthorizationException("RELATION_ALREADY_EXISTS", "The relationship already exists"); }
    public static AuthorizationException relationMissing() { return new AuthorizationException("RELATION_NOT_FOUND", "The relationship was not found"); }
    public static AuthorizationException deletedUser() { return new AuthorizationException("USER_DELETED", "A deleted user cannot receive roles"); }
}
