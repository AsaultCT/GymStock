package co.gymstock;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@Configuration
class Seguridad {

    @Bean
    BCryptPasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }

    static boolean desarrollo(org.springframework.core.env.Environment env) {
        return (
            java.util.Arrays.equals(env.getActiveProfiles(), new String[] { "local" }) &&
            "127.0.0.1".equals(env.getProperty("server.address"))
        );
    }

    @Bean
    UserDetailsService usuarios(
        AdminRepository repo,
        BCryptPasswordEncoder encoder,
        org.springframework.core.env.Environment env
    ) {
        return usuario -> {
            String hash = repo.clave(usuario);
            if (
                hash == null || (!desarrollo(env) && encoder.matches("123", hash))
            ) throw new UsernameNotFoundException("Acceso denegado");
            return User.withUsername(usuario).password(hash).roles("ADMIN").build();
        };
    }

    @Bean
    ApplicationRunner bootstrap(
        AdminRepository repo,
        BCryptPasswordEncoder encoder,
        org.springframework.core.env.Environment env,
        @Value("${ADMIN_USER:admin}") String user,
        @Value("${ADMIN_PASSWORD:}") String configured
    ) {
        return args -> {
            boolean local = desarrollo(env);
            String password = local && configured.isEmpty() ? "123" : configured;
            if (!password.isEmpty()) {
                if (
                    !(local && user.equals("admin") && password.equals("123")) &&
                    (password.length() < 12 ||
                        password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
                ) throw new IllegalArgumentException(
                    "ADMIN_PASSWORD requiere 12 caracteres como mínimo y hasta 72 bytes"
                );
                String hash = repo.clave(user);
                if (hash == null) repo.crear(user, encoder.encode(password));
                else if (!encoder.matches(password, hash)) repo.actualizar(user, encoder.encode(password));
            } else if (repo.claves().isEmpty()) throw new IllegalStateException(
                "Configure ADMIN_PASSWORD para crear el administrador inicial"
            );
            if (!local) for (String hash : repo.claves())
                if (encoder.matches("123", hash)) throw new IllegalStateException(
                    "Cambie la clave local antes de utilizar esta base fuera de desarrollo"
                );
        };
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity h) throws Exception {
        return h
            .authorizeHttpRequests(a ->
                a
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/csrf",
                        "/api/productos/**",
                        "/api/categorias",
                        "/api/promociones"
                    )
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/pedidos", "/api/login")
                    .permitAll()
                    .requestMatchers("/api/**")
                    .denyAll()
                    .anyRequest()
                    .permitAll()
            )
            .formLogin(f ->
                f
                    .loginProcessingUrl("/api/login")
                    .successHandler((q, s, a) -> s.setStatus(204))
                    .failureHandler((q, s, e) -> s.setStatus(401))
            )
            .logout(l -> l.logoutUrl("/api/logout").logoutSuccessHandler((q, s, a) -> s.setStatus(204)))
            .exceptionHandling(e ->
                e
                    .authenticationEntryPoint((q, s, ex) -> s.setStatus(401))
                    .accessDeniedHandler((q, s, ex) -> s.setStatus(403))
            )
            .requestCache(c -> c.disable())
            .build();
    }
}

@RestController
class SesionController {

    @GetMapping("/api/csrf")
    Map<String, String> csrf(CsrfToken t) {
        return Map.of("token", t.getToken(), "header", t.getHeaderName());
    }

    @GetMapping("/api/admin/sesion")
    Map<String, String> sesion(java.security.Principal p) {
        return Map.of("usuario", p.getName());
    }
}
