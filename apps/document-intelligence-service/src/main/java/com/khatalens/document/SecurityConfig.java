package com.khatalens.document;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(a -> a.requestMatchers("/register", "/error").permitAll().anyRequest().authenticated())
                .formLogin(f -> f.defaultSuccessUrl("/", true))
                .logout(Customizer.withDefaults())
                .build();
    }
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean UserDetailsService users(JdbcTemplate db) {
        return email -> db.query("SELECT email, password_hash FROM app_users WHERE email = ?",
                        (rs, i) -> User.withUsername(rs.getString(1)).password(rs.getString(2)).roles("USER").build(),
                        email.trim().toLowerCase())
                .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }
}
