package com.empresarial.auth.application.usecase.identity;

public final class RegisterUserCommand {
    private final String username;
    private final String email;
    private final String rawPassword;

    public RegisterUserCommand(String username, String email, String rawPassword) {
        this.username = username;
        this.email = email;
        this.rawPassword = rawPassword;
    }

    public String username() { return username; }
    public String email() { return email; }
    public String rawPassword() { return rawPassword; }

    @Override
    public String toString() {
        return "RegisterUserCommand[username=" + username + ", email=" + email + ", rawPassword=[REDACTED]]";
    }
}
