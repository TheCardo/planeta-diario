package com.ricardo.PlanetaDiario.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record LoginRequest(String username, String email, String password) {

    public LoginRequest(String username, String password) {
        this(username, null, password);
    }

    @JsonIgnore
    public String identificador() {
        if (username != null && !username.isBlank()) return username;
        return email;
    }
}
