package com.sarc.backend.security;

import com.sarc.backend.model.Enums;
import com.sarc.backend.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs
    ) {
        this.secretKey = crearClaveSecreta(secret);
        this.expirationMs = expirationMs;
    }

    public String generarToken(Usuario usuario) {
        Date ahora = new Date();
        Date expiracion = new Date(ahora.getTime() + expirationMs);

        return Jwts.builder()
                .subject(usuario.getIdentificacion())
                .claim("uid", usuario.getId())
                .claim("nombre", usuario.getNombre())
                .claim("rol", usuario.getTipo().name())
                .issuedAt(ahora)
                .expiration(expiracion)
                .signWith(secretKey)
                .compact();
    }

    public Optional<AuthenticatedUser> extraerUsuario(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Number uid = claims.get("uid", Number.class);
            String identificacion = claims.getSubject();
            String nombre = claims.get("nombre", String.class);
            String rol = claims.get("rol", String.class);

            if (uid == null || identificacion == null || rol == null) {
                return Optional.empty();
            }

            return Optional.of(new AuthenticatedUser(
                    uid.longValue(),
                    identificacion,
                    nombre == null ? "" : nombre,
                    Enums.TipoUsuario.valueOf(rol)
            ));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private SecretKey crearClaveSecreta(String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            try {
                bytes = MessageDigest.getInstance("SHA-256").digest(bytes);
            } catch (NoSuchAlgorithmException ex) {
                throw new IllegalStateException("No se pudo inicializar la clave JWT", ex);
            }
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}