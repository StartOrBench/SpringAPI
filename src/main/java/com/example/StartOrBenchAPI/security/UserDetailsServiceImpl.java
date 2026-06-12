package com.example.StartOrBenchAPI.security;

import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    public UserDetailsServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        UserDto user = userRepository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + login));
        List<SimpleGrantedAuthority> authorities = userRepository.findRolesByUserId(user.Id())
                .stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
        return User.builder()
                .username(user.username())
                .password(user.password())
                .authorities(authorities)
                .build();
    }
}
