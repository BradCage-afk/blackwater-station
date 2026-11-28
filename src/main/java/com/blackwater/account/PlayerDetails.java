package com.blackwater.account;

import java.util.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The signed-in player for password logins and for Google logins once a nickname exists. */
public record PlayerDetails(Player player, String passwordHash) implements UserDetails {
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_PLAYER")); }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return player.nickname(); }
}
