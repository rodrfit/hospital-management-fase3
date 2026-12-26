package br.com.hospitalmanagement.agendamento.security;

public record IdentityAuthenticationRequest(String username, String password) {

    @Override
    public String toString() {
        return "IdentityAuthenticationRequest[username=" + username + ", password=[REDACTED]]";
    }
}
