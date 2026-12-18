package com.corebanking.auth.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

@Component
public class JwtRoleConverter
        implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {

        String role = jwt.getClaimAsString("role");

        if (role == null) {
            return List.of();
        }

        return switch (role) {
            case "CUSTOMER", "ADMIN" ->
                    List.of(new SimpleGrantedAuthority("ROLE_" + role));
            default -> List.of();
        };
    }
}
